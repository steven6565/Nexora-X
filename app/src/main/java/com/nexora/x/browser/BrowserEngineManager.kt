package com.nexora.x.browser

import android.annotation.SuppressLint
import android.content.Context
import android.webkit.CookieManager
import android.webkit.WebStorage
import android.webkit.WebView
import androidx.webkit.ProfileStore
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.nexora.x.database.ProxyEntity
import java.io.File
import java.util.concurrent.Executor

data class EngineCapabilities(
    val webViewPackage: String = "Checking…",
    val webViewVersion: String = "—",
    val multiProfileSupported: Boolean = false,
    val proxyOverrideSupported: Boolean = false,
    val activeProfileCount: Int = 1,
    val proxyStatusNote: String = "WebView engine check deferred until needed for fast, crash-free startup."
)

/**
 * Manages real Android WebView capabilities without initializing Chromium during app cold startup.
 * Every WebViewFeature call is explicitly guarded before invoking ProfileStore or ProxyController.
 */
object BrowserEngineManager {

    private val mainExecutor = Executor { it.run() }

    @Volatile
    private var currentProxyLabel: String? = null

    /**
     * Lightweight check safe for background startup: does NOT call ProfileStore.getInstance(),
     * preventing premature Chromium native process initialization on Android 15 / OEM devices.
     */
    fun inspectCapabilitiesSafe(context: Context): EngineCapabilities {
        val pkg = runCatching { WebViewCompat.getCurrentWebViewPackage(context) }.getOrNull()
        val multiProfile = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)
        }.getOrDefault(false)
        val proxyOverride = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
        }.getOrDefault(false)

        val proxyNote = if (proxyOverride) {
            "ProxyController supported (process-wide active proxy; HTTP/HTTPS full, SOCKS5 auth limited by Chromium WebView)"
        } else {
            "ProxyController unavailable on this WebView version — OkHttp proxy tests still run independently"
        }

        return EngineCapabilities(
            webViewPackage = pkg?.packageName ?: "Android System WebView",
            webViewVersion = pkg?.versionName ?: "Unavailable",
            multiProfileSupported = multiProfile,
            proxyOverrideSupported = proxyOverride,
            activeProfileCount = if (multiProfile) 1 else 1,
            proxyStatusNote = proxyNote
        )
    }

    @SuppressLint("RequiresFeature")
    fun applyProfileIsolation(webView: WebView, profileKey: String): Boolean {
        return runCatching {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return@runCatching false
            val cleanKey = profileKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
            WebViewCompat.setProfile(webView, cleanKey)
            true
        }.getOrDefault(false)
    }

    @SuppressLint("RequiresFeature")
    fun cookieManagerFor(profileKey: String): CookieManager {
        return runCatching {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) {
                val cleanKey = profileKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
                ProfileStore.getInstance().getOrCreateProfile(cleanKey).cookieManager
            } else {
                CookieManager.getInstance()
            }
        }.getOrElse { CookieManager.getInstance() }
    }

    @SuppressLint("RequiresFeature")
    fun clearProfileCookiesAndStorage(profileKey: String, onDone: () -> Unit = {}) {
        val clearedViaMulti = runCatching {
            if (!WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)) return@runCatching false
            val cleanKey = profileKey.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)
            val profile = ProfileStore.getInstance().getProfile(cleanKey)
            if (profile != null) {
                profile.webStorage.deleteAllData()
                profile.cookieManager.removeAllCookies {
                    profile.cookieManager.flush()
                    onDone()
                }
            } else {
                onDone()
            }
            true
        }.getOrDefault(false)

        if (!clearedViaMulti) {
            runCatching {
                WebStorage.getInstance().deleteAllData()
                CookieManager.getInstance().removeAllCookies {
                    CookieManager.getInstance().flush()
                    onDone()
                }
            }.onFailure { onDone() }
        }
    }

    fun getCookiesForUrl(profileKey: String, url: String): String {
        return runCatching {
            cookieManagerFor(profileKey).getCookie(url).orEmpty()
        }.getOrDefault("")
    }

    @SuppressLint("RequiresFeature")
    fun applyProxyOverride(
        proxy: ProxyEntity?,
        failClosed: Boolean,
        onResult: (Boolean, String) -> Unit
    ) {
        val supported = runCatching {
            WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)
        }.getOrDefault(false)

        if (!supported) {
            if (proxy != null && failClosed) {
                onResult(false, "WebView ProxyController unavailable. Blocking direct load (fail-closed).")
            } else {
                onResult(true, "Direct mode (ProxyController unsupported on this device).")
            }
            return
        }

        if (proxy == null) {
            runCatching {
                ProxyController.getInstance().clearProxyOverride(mainExecutor) {
                    currentProxyLabel = null
                    onResult(true, "Direct connection mode active.")
                }
            }.onFailure {
                onResult(false, it.message ?: "Failed to clear proxy override")
            }
            return
        }

        val scheme = when (proxy.protocol.uppercase()) {
            "HTTPS" -> "https"
            "SOCKS5" -> "socks5"
            else -> "http"
        }
        val rule = "$scheme://${proxy.host}:${proxy.port}"

        runCatching {
            val builder = ProxyConfig.Builder().addProxyRule(rule)
            if (!failClosed) builder.addDirect()
            ProxyController.getInstance().setProxyOverride(builder.build(), mainExecutor) {
                currentProxyLabel = rule
                onResult(true, "WebView routed via $rule" + if (failClosed) " (no direct fallback)" else "")
            }
        }.onFailure {
            onResult(false, "Proxy override rejected: ${it.message}. Direct fallback blocked.")
        }
    }

    fun activeProxyRule(): String? = currentProxyLabel

    fun computeAppStorageBytes(context: Context): Long {
        fun dirSize(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            return file.listFiles()?.sumOf { dirSize(it) } ?: 0L
        }
        return runCatching {
            dirSize(context.filesDir) + dirSize(context.cacheDir) + dirSize(context.getDir("webview", Context.MODE_PRIVATE))
        }.getOrDefault(0L)
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024) return String.format(java.util.Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        return String.format(java.util.Locale.US, "%.2f MB", mb)
    }
}
