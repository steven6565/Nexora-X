package com.nexora.x.core

/**
 * Accurate, verified browser session states.
 * Never reports COMPLETED/CONNECTED before actual page load completes.
 */
enum class BrowserSessionState(val label: String) {
    INITIALIZING("INITIALIZING"),
    LOADING("LOADING"),
    CONNECTED("CONNECTED"),
    COMPLETED("COMPLETED"),
    TIMEOUT("TIMEOUT"),
    FAILED("FAILED"),
    STOPPED("STOPPED")
}

object RetryPolicy {
    const val MAX_AUTO_RETRIES = 3

    /**
     * Controlled exponential backoff in milliseconds (2s, 4s, 8s capped at 15s).
     */
    fun backoffMillis(attempt: Int, baseMs: Long = 2_000L, maxMs: Long = 15_000L): Long {
        if (attempt <= 0) return baseMs
        val shift = attempt.coerceAtMost(5)
        return (baseMs * (1L shl shift)).coerceAtMost(maxMs)
    }

    fun shouldRetry(attempt: Int, maxAttempts: Int = MAX_AUTO_RETRIES): Boolean =
        attempt in 0 until maxAttempts
}

data class TaskRunConfig(
    val taskName: String = "Authorized QA Run",
    val targetUrl: String = "https://example.com",
    val tabCount: Int = 2,
    val maxConcurrent: Int = 2,
    val durationSeconds: Int = 60,
    val refreshIntervalSeconds: Int = 15,
    val maxIterations: Int = 5,
    val presetId: String = "android_mobile",
    val authorizedConfirmed: Boolean = false
) {
    /**
     * Clamps values to safe, rate-limited bounds to avoid excessive requests or OOM.
     */
    fun sanitized(): TaskRunConfig = copy(
        taskName = taskName.trim().ifBlank { "Authorized QA Run" }.take(60),
        targetUrl = UrlSafety.normalize(targetUrl),
        tabCount = tabCount.coerceIn(1, 10),
        maxConcurrent = maxConcurrent.coerceIn(1, tabCount.coerceIn(1, 10)),
        durationSeconds = durationSeconds.coerceIn(10, 3600),
        refreshIntervalSeconds = refreshIntervalSeconds.coerceIn(5, 600),
        maxIterations = maxIterations.coerceIn(1, 100)
    )
}
