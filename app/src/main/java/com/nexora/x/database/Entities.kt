package com.nexora.x.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "browser_profiles")
data class BrowserProfileEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val webProfileKey: String,
    val groupName: String = "General",
    val tags: String = "",
    val notes: String = "",
    val homeUrl: String = "https://example.com",
    val lastUrl: String = "https://example.com",
    val proxyId: Long? = null,
    val status: String = "IDLE",
    val desktopMode: Boolean = false,
    val zoomPercent: Int = 100,
    val colorHex: String = "#22FF66",
    val createdAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "proxies")
data class ProxyEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val protocol: String = "HTTP",
    val host: String,
    val port: Int,
    val username: String = "",
    val encryptedPassword: String = "",
    val status: String = "UNKNOWN",
    val externalIp: String = "",
    val countryCode: String = "",
    val countryName: String = "",
    val city: String = "",
    val isp: String = "",
    val latencyMs: Long = -1L,
    val lastError: String = "",
    val lastCheckedAt: Long = 0L,
    val expiresAt: Long? = null,
    val totalChecks: Int = 0,
    val successfulChecks: Int = 0
)

@Entity(tableName = "proxy_history")
data class ProxyHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val proxyId: Long,
    val proxyLabel: String,
    val status: String,
    val externalIp: String,
    val countryCode: String,
    val latencyMs: Long,
    val message: String,
    val checkedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long? = null,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "history_entries")
data class HistoryEntryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val profileId: Long,
    val profileName: String,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "automation_tasks")
data class AutomationTaskEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String, // PROFILE_REMINDER, LOCAL_BACKUP, PROXY_HEALTH_CHECK
    val profileId: Long? = null,
    val intervalMinutes: Int = 60,
    val retentionCount: Int = 7,
    val enabled: Boolean = false,
    val status: String = "PAUSED", // ACTIVE, PAUSED, STOPPED
    val lastRunAt: Long = 0L,
    val nextRunAt: Long = 0L,
    val lastResult: String = "Not run yet"
)

@Entity(tableName = "workflow_logs")
data class WorkflowLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val taskName: String,
    val event: String,
    val target: String,
    val result: String, // Success, Warning, Failed, Info
    val durationMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "extensions")
data class ExtensionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val version: String,
    val permissionSummary: String,
    val enabled: Boolean,
    val category: String
)

@Entity(tableName = "activity_events")
data class ActivityEventEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String,
    val message: String,
    val level: String = "INFO", // INFO, OK, WARN, ERR
    val timestamp: Long = System.currentTimeMillis()
)
