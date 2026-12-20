package com.nexora.x

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.SystemClock
import com.nexora.x.database.AutomationTaskEntity
import com.nexora.x.database.ExtensionEntity
import com.nexora.x.database.NexoraDatabase
import com.nexora.x.diagnostics.SystemMetricsMonitor
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NexoraApplication : Application() {

    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        runCatching {
            SystemMetricsMonitor.recordNonFatal(this, "AppInitScope", throwable)
        }
    }

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)

    override fun onCreate() {
        appStartElapsedMs = SystemClock.elapsedRealtime()
        super.onCreate()
        runCatching { SystemMetricsMonitor.installCrashHandler(this) }
        runCatching { createNotificationChannels() }
        seedBuiltInDefinitionsSafe()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_AUTOMATION,
                getString(R.string.channel_automation),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        nm.createNotificationChannel(
            NotificationChannel(
                CHANNEL_UPDATES,
                getString(R.string.channel_updates),
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
    }

    private fun seedBuiltInDefinitionsSafe() {
        appScope.launch {
            runCatching {
                val db = NexoraDatabase.getInstance(this@NexoraApplication)
                if (db.extensionDao().getAll().isEmpty()) {
                    db.extensionDao().insertAll(
                        listOf(
                            ExtensionEntity(
                                id = "tracker-shield",
                                name = "Tracker Shield Lite",
                                description = "Blocks known analytics and tracking domains inside Nexora X.",
                                version = "1.1.0",
                                permissionSummary = "Local domain filter list",
                                enabled = true,
                                category = "Privacy"
                            ),
                            ExtensionEntity(
                                id = "https-enforcer",
                                name = "HTTPS Enforcer",
                                description = "Upgrades http:// navigation attempts to https:// automatically.",
                                version = "1.1.0",
                                permissionSummary = "URL scheme check",
                                enabled = true,
                                category = "Security"
                            ),
                            ExtensionEntity(
                                id = "dark-reader-css",
                                name = "Midnight CSS Mode",
                                description = "Applies a lightweight dark stylesheet for comfortable reading.",
                                version = "1.1.0",
                                permissionSummary = "CSS injection on loaded pages",
                                enabled = false,
                                category = "Appearance"
                            ),
                            ExtensionEntity(
                                id = "cookie-notice-dim",
                                name = "Clean Reader Margin",
                                description = "Reduces distracting fixed banners for cleaner reading.",
                                version = "1.1.0",
                                permissionSummary = "Local stylesheet rules",
                                enabled = false,
                                category = "Productivity"
                            )
                        )
                    )
                }
                if (db.automationDao().getTasks().isEmpty()) {
                    db.automationDao().insertTask(
                        AutomationTaskEntity(
                            name = "Proxy Health Check",
                            type = "PROXY_HEALTH_CHECK",
                            intervalMinutes = 30,
                            enabled = false,
                            status = "PAUSED",
                            lastResult = "Tap Run Now or toggle ON"
                        )
                    )
                    db.automationDao().insertTask(
                        AutomationTaskEntity(
                            name = "Encrypted Local Backup",
                            type = "LOCAL_BACKUP",
                            intervalMinutes = 1440,
                            retentionCount = 7,
                            enabled = false,
                            status = "PAUSED",
                            lastResult = "Tap Backup Now or toggle ON"
                        )
                    )
                    db.automationDao().insertTask(
                        AutomationTaskEntity(
                            name = "Profile Session Reminder",
                            type = "PROFILE_REMINDER",
                            intervalMinutes = 120,
                            enabled = false,
                            status = "PAUSED",
                            lastResult = "Paused"
                        )
                    )
                }
            }.onFailure {
                SystemMetricsMonitor.recordNonFatal(this@NexoraApplication, "SeedDatabase", it)
            }
        }
    }

    companion object {
        const val CHANNEL_AUTOMATION = "nexora_automation"
        const val CHANNEL_UPDATES = "nexora_updates"

        @Volatile
        var appStartElapsedMs: Long = 0L
    }
}
