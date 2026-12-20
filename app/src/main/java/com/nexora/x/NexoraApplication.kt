package com.nexora.x

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.nexora.x.database.AutomationTaskEntity
import com.nexora.x.database.ExtensionEntity
import com.nexora.x.database.NexoraDatabase
import com.nexora.x.diagnostics.SystemMetricsMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NexoraApplication : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        SystemMetricsMonitor.installCrashHandler(this)
        createNotificationChannels()
        seedBuiltInDefinitions()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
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
    }

    private fun seedBuiltInDefinitions() {
        appScope.launch {
            val db = NexoraDatabase.getInstance(this@NexoraApplication)
            if (db.extensionDao().getAll().isEmpty()) {
                db.extensionDao().insertAll(
                    listOf(
                        ExtensionEntity(
                            id = "tracker-shield",
                            name = "Tracker Shield Lite",
                            description = "Blocks known analytics and tracking domains inside the Nexora X browser workspace.",
                            version = "1.0.0",
                            permissionSummary = "Network request filtering (local list)",
                            enabled = true,
                            category = "Privacy"
                        ),
                        ExtensionEntity(
                            id = "https-enforcer",
                            name = "HTTPS Enforcer",
                            description = "Upgrades http:// navigation attempts to https:// automatically when enabled.",
                            version = "1.0.0",
                            permissionSummary = "Navigation URL scheme inspection",
                            enabled = true,
                            category = "Security"
                        ),
                        ExtensionEntity(
                            id = "dark-reader-css",
                            name = "Midnight CSS Mode",
                            description = "Injects a lightweight dark-surface stylesheet for easier reading in low light.",
                            version = "1.0.0",
                            permissionSummary = "CSS injection on user-loaded pages",
                            enabled = false,
                            category = "Appearance"
                        ),
                        ExtensionEntity(
                            id = "cookie-notice-dim",
                            name = "Clean Reader Margin",
                            description = "Applies comfortable reading typography and hides common fixed banner overlays.",
                            version = "1.0.0",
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
                        lastResult = "Tap Play to enable"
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
                        lastResult = "Tap Backup Now or enable schedule"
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
        }
    }

    companion object {
        const val CHANNEL_AUTOMATION = "nexora_automation"
        const val CHANNEL_UPDATES = "nexora_updates"
    }
}
