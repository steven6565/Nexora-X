package com.nexora.x.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QaGuardsTests {

    @Test
    fun blocksAdAndSponsoredInteractionTargets() {
        assertTrue(AdInteractionGuard.isBlockedTarget("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(AdInteractionGuard.isBlockedTarget(".sponsored-banner a"))
        assertTrue(AdInteractionGuard.isBlockedTarget("https://track.doubleclick.net/click"))
        assertFalse(AdInteractionGuard.isBlockedTarget("http://127.0.0.1:8080/qa-button"))
        assertFalse(AdInteractionGuard.isBlockedTarget("#test-submit-btn"))
    }

    @Test
    fun domCompletionRejectsBlankOrErrorPages() {
        assertTrue(DomCompletionVerifier.isVerifiedComplete(200, hadMainFrameError = false, domTextLength = 120))
        assertTrue(DomCompletionVerifier.isVerifiedComplete(null, hadMainFrameError = false, domTextLength = 25))
        assertFalse(DomCompletionVerifier.isVerifiedComplete(200, hadMainFrameError = false, domTextLength = 0))
        assertFalse(DomCompletionVerifier.isVerifiedComplete(404, hadMainFrameError = false, domTextLength = 300))
        assertFalse(DomCompletionVerifier.isVerifiedComplete(500, hadMainFrameError = false, domTextLength = 80))
        assertFalse(DomCompletionVerifier.isVerifiedComplete(200, hadMainFrameError = true, domTextLength = 100))
    }
}
