package com.nexora.x

import com.nexora.x.firebase.FirebaseBridge
import com.nexora.x.qa.WebsiteQaTester
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StartupAndQaUnitTests {

    @Test
    fun firebaseFallsBackSafelyWithoutConfig() {
        val status = FirebaseBridge.detect()
        assertFalse(status.configured)
        assertTrue(status.modeLabel.contains("Local Mode"))
    }

    @Test
    fun localQaServerServes200And302Redirect() = runTest {
        val url = WebsiteQaTester.startLocalTestServer()
        try {
            assertTrue(url.startsWith("http://127.0.0.1:"))
            val ok = WebsiteQaTester.runHttpCheck(url)
            assertTrue("Expected 200 OK, got ${ok.statusCode} ${ok.error}", ok.success)
            assertEquals(200, ok.statusCode)
            assertTrue(ok.cookiesReceived.any { it.contains("nexora_qa_session=active") })

            val redir = WebsiteQaTester.runHttpCheck("${url}redirect")
            assertTrue(redir.success)
            assertEquals(200, redir.statusCode)
            assertTrue("Expected at least 1 redirect", redir.redirectCount >= 1)
        } finally {
            WebsiteQaTester.stopLocalTestServer()
        }
    }
}
