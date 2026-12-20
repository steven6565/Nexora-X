package com.nexora.x.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CoreUnitTests {

    @Test
    fun parsesCommonProxyFormats() {
        val p1 = ProxyParser.parseLine("185.220.101.24:8080")
        assertNotNull(p1)
        assertEquals(ProxyProtocol.HTTP, p1!!.protocol)
        assertEquals("185.220.101.24", p1.host)
        assertEquals(8080, p1.port)

        val p2 = ProxyParser.parseLine("socks5://alice:secret@proxy.example.com:1080")
        assertNotNull(p2)
        assertEquals(ProxyProtocol.SOCKS5, p2!!.protocol)
        assertEquals("alice", p2.username)
        assertEquals("secret", p2.password)
        assertEquals(1080, p2.port)
        assertFalse(p2.redactedSummary().contains("secret"))

        val p3 = ProxyParser.parseLine("10.0.0.2:3128:bob:pw123")
        assertNotNull(p3)
        assertEquals("bob", p3!!.username)
        assertEquals("pw123", p3.password)

        assertNull(ProxyParser.parseLine("not-a-proxy"))
        assertNull(ProxyParser.parseLine("1.2.3.4:99999"))
        assertNull(ProxyParser.parseLine("# comment line"))
    }

    @Test
    fun bulkParseDeduplicates() {
        val text = """
            # Sample list
            1.1.1.1:8080
            1.1.1.1:8080
            https://u:p@2.2.2.2:443
            badline
        """.trimIndent()
        val parsed = ProxyParser.parseBulk(text)
        assertEquals(2, parsed.size)
    }

    @Test
    fun flagsAndGeoResolve() {
        assertEquals("🇺🇸", CountryCatalog.flagEmoji("US"))
        assertEquals("🇩🇪", CountryCatalog.flagEmoji("de"))
        assertEquals("🌐", CountryCatalog.flagEmoji(""))
        assertNotNull(CountryCatalog.geoFor("PK"))
    }

    @Test
    fun healthScoreReflectsRealInputs() {
        val high = HealthScoreCalculator.compute(
            HealthScoreInput(
                totalProfiles = 4,
                totalProxies = 4,
                liveProxies = 4,
                httpsOnlyEnabled = true,
                trackerProtectionEnabled = true,
                failClosedProxyEnabled = true,
                encryptionReady = true,
                ramUsageFraction = 0.25f
            )
        )
        assertTrue(high.score >= 85)
        assertEquals("Optimal", high.label)

        val low = HealthScoreCalculator.compute(
            HealthScoreInput(
                totalProfiles = 1,
                totalProxies = 2,
                liveProxies = 0,
                httpsOnlyEnabled = false,
                trackerProtectionEnabled = false,
                failClosedProxyEnabled = false,
                encryptionReady = false,
                ramUsageFraction = 0.96f
            )
        )
        assertTrue(low.score < 45)
    }

    @Test
    fun semverComparisonWorks() {
        assertTrue(SemVer.isNewer("v1.0.1", "1.0.0"))
        assertTrue(SemVer.isNewer("1.2.0-beta.1", "1.0.9"))
        assertFalse(SemVer.isNewer("1.0.0", "1.0.0"))
        assertFalse(SemVer.isNewer("0.9.9", "1.0.0"))
    }

    @Test
    fun trackerBlocklistMatchesSubdomains() {
        assertTrue(TrackerBlocklist.isTrackerHost("www.google-analytics.com"))
        assertTrue(TrackerBlocklist.isTrackerHost("doubleclick.net"))
        assertFalse(TrackerBlocklist.isTrackerHost("example.com"))
        assertFalse(TrackerBlocklist.isTrackerHost("notdoubleclick.net"))
    }
}
