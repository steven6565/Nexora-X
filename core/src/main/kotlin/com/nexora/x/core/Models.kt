package com.nexora.x.core

enum class ProxyProtocol(val label: String) {
    HTTP("HTTP"),
    HTTPS("HTTPS"),
    SOCKS5("SOCKS5");

    companion object {
        fun fromString(value: String): ProxyProtocol =
            entries.firstOrNull { it.name.equals(value.trim(), ignoreCase = true) } ?: HTTP
    }
}

enum class ProxyStatus {
    UNKNOWN,
    CHECKING,
    LIVE,
    DEAD
}

enum class ProfileStatus {
    IDLE,
    RUNNING,
    SUSPENDED,
    ERROR
}

enum class WorkspaceLayout(val maxSlots: Int, val label: String) {
    SINGLE(1, "1×1"),
    DUAL(2, "1×2"),
    QUAD(4, "2×2"),
    SIX(6, "3×2"),
    TEN(10, "5+5")
}

enum class AutomationType(val label: String) {
    PROFILE_REMINDER("Profile Reminder"),
    LOCAL_BACKUP("Local Backup"),
    PROXY_HEALTH_CHECK("Proxy Health Check")
}

data class ParsedProxy(
    val protocol: ProxyProtocol,
    val host: String,
    val port: Int,
    val username: String? = null,
    val password: String? = null,
    val label: String = "$host:$port"
) {
    fun displayEndpoint(): String = "$host:$port"
    fun redactedSummary(): String =
        if (!username.isNullOrBlank()) "${protocol.label}://$username:***@$host:$port"
        else "${protocol.label}://$host:$port"
}

data class CountryGeo(
    val code: String,
    val name: String,
    val lat: Double,
    val lon: Double
)

data class HealthScoreInput(
    val totalProfiles: Int,
    val totalProxies: Int,
    val liveProxies: Int,
    val httpsOnlyEnabled: Boolean,
    val trackerProtectionEnabled: Boolean,
    val failClosedProxyEnabled: Boolean,
    val encryptionReady: Boolean,
    val ramUsageFraction: Float
)

data class HealthScoreResult(
    val score: Int,
    val label: String,
    val factors: List<String>
)
