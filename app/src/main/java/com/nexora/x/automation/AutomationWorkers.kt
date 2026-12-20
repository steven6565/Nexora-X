package com.nexora.x.automation

import android.app.NotificationManager
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.google.gson.Gson
import com.nexora.x.NexoraApplication
import com.nexora.x.database.ActivityEventEntity
import com.nexora.x.database.NexoraDatabase
import com.nexora.x.database.ProxyHistoryEntity
import com.nexora.x.database.WorkflowLogEntity
import com.nexora.x.network.ProxyTester
import com.nexora.x.security.KeystoreCrypto
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class BackupPayload(
    val appVersion: String = "1.0.0",
    val createdAt: Long = System.currentTimeMillis(),
    val profiles: List<Map<String, Any?>>,
    val proxyCount: Int,
    val bookmarkCount: Int
)

object BackupManager {
    fun backupsDir(context: Context): File =
        File(context.filesDir, "backups").apply { mkdirs() }

    suspend fun createEncryptedBackup(context: Context, retentionCount: Int = 7): File {
        val db = NexoraDatabase.getInstance(context)
        val profiles = db.profileDao().getAll().map {
            mapOf(
                "name" to it.name,
                "groupName" to it.groupName,
                "tags" to it.tags,
                "notes" to it.notes,
                "homeUrl" to it.homeUrl,
                "desktopMode" to it.desktopMode,
                "zoomPercent" to it.zoomPercent
            )
        }
        val proxies = db.proxyDao().getAll()
        val payload = BackupPayload(
            profiles = profiles,
            proxyCount = proxies.size,
            bookmarkCount = 0
        )
        val jsonBytes = Gson().toJson(payload).toByteArray(Charsets.UTF_8)
        val bytesToSave = if (KeystoreCrypto.isAvailable()) {
            KeystoreCrypto.encryptBytes(jsonBytes)
        } else jsonBytes

        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val ext = if (KeystoreCrypto.isAvailable()) "nxbackup" else "json"
        val target = File(backupsDir(context), "nexora_backup_$stamp.$ext")
        target.writeBytes(bytesToSave)

        // Apply retention policy
        val files = backupsDir(context).listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
        files.drop(retentionCount.coerceAtLeast(1)).forEach { it.delete() }
        return target
    }

    fun listBackups(context: Context): List<File> =
        backupsDir(context).listFiles()?.sortedByDescending { it.lastModified() }.orEmpty()
}

class AutomationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val taskId = inputData.getLong("task_id", -1L)
        val type = inputData.getString("task_type") ?: return Result.failure()
        val taskName = inputData.getString("task_name") ?: type
        val retention = inputData.getInt("retention", 7)

        val db = NexoraDatabase.getInstance(applicationContext)
        val start = System.currentTimeMillis()

        return try {
            val (event, target, summary) = when (type) {
                "PROXY_HEALTH_CHECK" -> {
                    val proxies = db.proxyDao().getAll()
                    var live = 0
                    var dead = 0
                    for (proxy in proxies) {
                        val res = ProxyTester.testProxy(proxy, 10L)
                        val status = if (res.live) "LIVE" else "DEAD"
                        if (res.live) live++ else dead++
                        db.proxyDao().update(
                            proxy.copy(
                                status = status,
                                externalIp = res.externalIp.ifBlank { proxy.externalIp },
                                countryCode = res.countryCode.ifBlank { proxy.countryCode },
                                countryName = res.countryName.ifBlank { proxy.countryName },
                                city = res.city.ifBlank { proxy.city },
                                isp = res.isp.ifBlank { proxy.isp },
                                latencyMs = res.latencyMs,
                                lastError = res.error,
                                lastCheckedAt = System.currentTimeMillis(),
                                totalChecks = proxy.totalChecks + 1,
                                successfulChecks = proxy.successfulChecks + if (res.live) 1 else 0
                            )
                        )
                        db.proxyDao().insertHistory(
                            ProxyHistoryEntity(
                                proxyId = proxy.id,
                                proxyLabel = proxy.label,
                                status = status,
                                externalIp = res.externalIp,
                                countryCode = res.countryCode,
                                latencyMs = res.latencyMs,
                                message = if (res.live) "OK (${res.latencyMs}ms)" else res.error
                            )
                        )
                    }
                    Triple("Health Check Completed", "${proxies.size} Proxies", "Live: $live, Dead: $dead")
                }

                "LOCAL_BACKUP" -> {
                    val file = BackupManager.createEncryptedBackup(applicationContext, retention)
                    Triple("Backup Created", file.name, "${file.length() / 1024} KB encrypted")
                }

                else -> {
                    sendNotification(taskName, "Scheduled profile check reminder triggered.")
                    Triple("Reminder Sent", taskName, "Notification delivered")
                }
            }

            val dur = System.currentTimeMillis() - start
            db.automationDao().insertLog(
                WorkflowLogEntity(
                    taskName = taskName,
                    event = event,
                    target = target,
                    result = "Success",
                    durationMs = dur
                )
            )
            db.activityDao().insert(
                ActivityEventEntity(
                    category = "Automation",
                    message = "$taskName: $summary",
                    level = "OK"
                )
            )
            if (taskId > 0) {
                db.automationDao().getTaskById(taskId)?.let { t ->
                    db.automationDao().updateTask(
                        t.copy(
                            lastRunAt = System.currentTimeMillis(),
                            nextRunAt = System.currentTimeMillis() + t.intervalMinutes * 60_000L,
                            lastResult = summary
                        )
                    )
                }
            }
            Result.success()
        } catch (e: Exception) {
            db.automationDao().insertLog(
                WorkflowLogEntity(
                    taskName = taskName,
                    event = "Task Failed",
                    target = type,
                    result = "Failed",
                    durationMs = System.currentTimeMillis() - start
                )
            )
            Result.retry()
        }
    }

    private fun sendNotification(title: String, body: String) {
        val nm = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notif = NotificationCompat.Builder(applicationContext, NexoraApplication.CHANNEL_AUTOMATION)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(body)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()
        nm.notify((System.currentTimeMillis() % 100_000).toInt(), notif)
    }
}

object AutomationScheduler {
    fun schedulePeriodic(context: Context, taskId: Long, type: String, name: String, intervalMinutes: Int, retention: Int = 7) {
        val safeMinutes = intervalMinutes.coerceAtLeast(15).toLong()
        val request = PeriodicWorkRequestBuilder<AutomationWorker>(safeMinutes, TimeUnit.MINUTES)
            .setInputData(
                workDataOf(
                    "task_id" to taskId,
                    "task_type" to type,
                    "task_name" to name,
                    "retention" to retention
                )
            )
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            "nexora_auto_$taskId",
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    fun runOnceNow(context: Context, taskId: Long, type: String, name: String, retention: Int = 7) {
        val request = OneTimeWorkRequestBuilder<AutomationWorker>()
            .setInputData(
                workDataOf(
                    "task_id" to taskId,
                    "task_type" to type,
                    "task_name" to name,
                    "retention" to retention
                )
            )
            .build()
        WorkManager.getInstance(context).enqueue(request)
    }

    fun cancel(context: Context, taskId: Long) {
        WorkManager.getInstance(context).cancelUniqueWork("nexora_auto_$taskId")
    }

    fun cancelAll(context: Context) {
        WorkManager.getInstance(context).cancelAllWork()
    }
}
