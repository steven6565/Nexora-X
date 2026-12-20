package com.nexora.x.updater

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.FileProvider
import com.google.gson.JsonParser
import com.nexora.x.BuildConfig
import com.nexora.x.core.SemVer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

data class ReleaseInfo(
    val tagName: String,
    val title: String,
    val notes: String,
    val isPreRelease: Boolean,
    val apkDownloadUrl: String?,
    val apkSizeBytes: Long,
    val publishedAt: String,
    val updateAvailable: Boolean,
    val required: Boolean = false
)

object GitHubUpdater {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    suspend fun checkLatestRelease(includePreReleases: Boolean = true): Result<ReleaseInfo> =
        withContext(Dispatchers.IO) {
            runCatching {
                val repo = BuildConfig.GITHUB_REPO
                val url = if (includePreReleases) {
                    "https://api.github.com/repos/$repo/releases"
                } else {
                    "https://api.github.com/repos/$repo/releases/latest"
                }
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "NexoraX/${BuildConfig.VERSION_NAME}")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        error("GitHub API HTTP ${resp.code} (if repo is private, configure token or public release mirror)")
                    }
                    val body = resp.body?.string().orEmpty()
                    val obj = if (includePreReleases) {
                        val arr = JsonParser.parseString(body).asJsonArray
                        if (arr.size() == 0) error("No releases published yet")
                        arr.get(0).asJsonObject
                    } else {
                        JsonParser.parseString(body).asJsonObject
                    }

                    val tag = obj.get("tag_name")?.asString.orEmpty()
                    val notes = obj.get("body")?.asString.orEmpty()
                    var apkUrl: String? = null
                    var apkSize = 0L
                    obj.getAsJsonArray("assets")?.forEach { el ->
                        val a = el.asJsonObject
                        val name = a.get("name")?.asString.orEmpty()
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = a.get("browser_download_url")?.asString
                            apkSize = a.get("size")?.asLong ?: 0L
                        }
                    }

                    ReleaseInfo(
                        tagName = tag,
                        title = obj.get("name")?.asString.orEmpty().ifBlank { tag },
                        notes = notes,
                        isPreRelease = obj.get("prerelease")?.asBoolean ?: false,
                        apkDownloadUrl = apkUrl,
                        apkSizeBytes = apkSize,
                        publishedAt = obj.get("published_at")?.asString.orEmpty(),
                        updateAvailable = SemVer.isNewer(tag, BuildConfig.VERSION_NAME),
                        required = notes.contains("[REQUIRED]", ignoreCase = true)
                    )
                }
            }
        }

    suspend fun downloadApk(
        context: Context,
        downloadUrl: String,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(dir, "nexora-x-update.apk")
            val req = Request.Builder().url(downloadUrl).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("Download failed: HTTP ${resp.code}")
                val body = resp.body ?: error("Empty download stream")
                val total = body.contentLength()
                var copied = 0L
                outFile.outputStream().use { out ->
                    body.byteStream().use { input ->
                        val buf = ByteArray(8192)
                        while (true) {
                            val read = input.read(buf)
                            if (read == -1) break
                            out.write(buf, 0, read)
                            copied += read
                            if (total > 0) onProgress((copied.toFloat() / total).coerceIn(0f, 1f))
                        }
                    }
                }
            }
            onProgress(1f)
            outFile
        }
    }

    fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { inp ->
            val buf = ByteArray(8192)
            while (true) {
                val n = inp.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    fun verifyPackageCompatible(context: Context, apkFile: File): Pair<Boolean, String> {
        return runCatching {
            val pm = context.packageManager
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val info = pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
                ?: return false to "Invalid or corrupt APK file."
            if (info.packageName != context.packageName) {
                return false to "Package mismatch: ${info.packageName} != ${context.packageName}"
            }
            true to "Verified package ${info.packageName} v${info.versionName} (SHA-256: ${sha256(apkFile).take(12)}…)"
        }.getOrElse { false to (it.message ?: "APK verification failed") }
    }

    fun launchSystemInstaller(context: Context, apkFile: File) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
