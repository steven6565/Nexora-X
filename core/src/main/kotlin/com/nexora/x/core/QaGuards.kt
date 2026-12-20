package com.nexora.x.core

/**
 * Prevents automated QA interaction tests from ever touching advertisements,
 * sponsored widgets, or monetization redirects.
 */
object AdInteractionGuard {
    private val blockedKeywords = listOf(
        "doubleclick",
        "googlesyndication",
        "googleadservices",
        "adservice",
        "adsbygoogle",
        "pagead",
        "sponsored",
        "taboola",
        "outbrain",
        "adnxs",
        "criteo",
        "monetiz"
    )

    fun isBlockedTarget(urlOrSelector: String?): Boolean {
        val lower = urlOrSelector?.trim()?.lowercase().orEmpty()
        if (lower.isEmpty()) return false
        return blockedKeywords.any { lower.contains(it) } || TrackerBlocklist.isTrackerHost(lower)
    }
}

/**
 * Verifies a page actually rendered real content without HTTP/network errors
 * before permitting a COMPLETED status indicator.
 */
object DomCompletionVerifier {
    fun isVerifiedComplete(
        httpStatusCode: Int?,
        hadMainFrameError: Boolean,
        domTextLength: Int
    ): Boolean {
        if (hadMainFrameError) return false
        if (httpStatusCode != null && httpStatusCode >= 400) return false
        return domTextLength > 0
    }
}
