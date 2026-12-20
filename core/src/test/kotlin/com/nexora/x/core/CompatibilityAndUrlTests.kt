package com.nexora.x.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompatibilityAndUrlTests {

    @Test
    fun compatibilityPresetsContainRequiredCategories() {
        val ids = CompatibilityPresets.all.map { it.id }.toSet()
        assertTrue(ids.contains("windows_desktop"))
        assertTrue(ids.contains("macos_desktop"))
        assertTrue(ids.contains("linux_desktop"))
        assertTrue(ids.contains("android_mobile"))
        assertTrue(ids.contains("iphone_mobile"))
        assertTrue(ids.contains("tablet"))
        // Clearly labeled QA agent marker on custom presets
        CompatibilityPresets.all.filter { it.testUserAgent != null }.forEach { p ->
            assertTrue("Preset ${p.id} should carry transparent QA marker", p.testUserAgent!!.contains("NexoraQA/"))
        }
    }

    @Test
    fun urlSafetyHandlesLocalhostAndDomains() {
        assertEquals("http://127.0.0.1:8080/test", UrlSafety.normalize("127.0.0.1:8080/test"))
        assertTrue(UrlSafety.isLocalhost("http://127.0.0.1:9000/"))
        assertFalse(UrlSafety.isLocalhost("https://example.com"))
        assertEquals("https://example.com", UrlSafety.normalize("example.com"))
        assertNotNull(UrlSafety.normalize("nexora browser"))
    }

    @Test
    fun versionUpgradeDetected() {
        assertTrue(SemVer.isNewer("v1.1.0-beta.1", "1.0.0"))
        assertFalse(SemVer.isNewer("v1.1.0", "1.1.0"))
    }
}
