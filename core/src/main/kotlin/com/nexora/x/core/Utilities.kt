package com.nexora.x.core

object CountryCatalog {
    private val map = mapOf(
        "US" to CountryGeo("US", "United States", 39.8, -98.5),
        "CA" to CountryGeo("CA", "Canada", 56.1, -106.3),
        "GB" to CountryGeo("GB", "United Kingdom", 54.0, -2.5),
        "DE" to CountryGeo("DE", "Germany", 51.1, 10.4),
        "FR" to CountryGeo("FR", "France", 46.2, 2.2),
        "NL" to CountryGeo("NL", "Netherlands", 52.1, 5.3),
        "ES" to CountryGeo("ES", "Spain", 40.4, -3.7),
        "IT" to CountryGeo("IT", "Italy", 41.9, 12.6),
        "CH" to CountryGeo("CH", "Switzerland", 46.8, 8.2),
        "SE" to CountryGeo("SE", "Sweden", 60.1, 18.6),
        "NO" to CountryGeo("NO", "Norway", 60.5, 8.5),
        "PL" to CountryGeo("PL", "Poland", 51.9, 19.1),
        "RU" to CountryGeo("RU", "Russia", 61.5, 105.3),
        "TR" to CountryGeo("TR", "Turkey", 39.0, 35.2),
        "AE" to CountryGeo("AE", "UAE", 23.4, 53.8),
        "SA" to CountryGeo("SA", "Saudi Arabia", 23.9, 45.1),
        "IN" to CountryGeo("IN", "India", 20.6, 78.9),
        "PK" to CountryGeo("PK", "Pakistan", 30.4, 69.3),
        "SG" to CountryGeo("SG", "Singapore", 1.35, 103.8),
        "JP" to CountryGeo("JP", "Japan", 36.2, 138.2),
        "KR" to CountryGeo("KR", "South Korea", 35.9, 127.8),
        "HK" to CountryGeo("HK", "Hong Kong", 22.3, 114.2),
        "AU" to CountryGeo("AU", "Australia", -25.3, 133.8),
        "BR" to CountryGeo("BR", "Brazil", -14.2, -51.9),
        "MX" to CountryGeo("MX", "Mexico", 23.6, -102.5),
        "AR" to CountryGeo("AR", "Argentina", -38.4, -63.6),
        "ZA" to CountryGeo("ZA", "South Africa", -30.5, 22.9),
        "EG" to CountryGeo("EG", "Egypt", 26.8, 30.8),
        "ID" to CountryGeo("ID", "Indonesia", -0.8, 113.9),
        "MY" to CountryGeo("MY", "Malaysia", 4.2, 101.9),
        "TH" to CountryGeo("TH", "Thailand", 15.9, 100.9),
        "VN" to CountryGeo("VN", "Vietnam", 14.1, 108.3),
        "PH" to CountryGeo("PH", "Philippines", 12.9, 121.8),
        "UA" to CountryGeo("UA", "Ukraine", 48.4, 31.2),
        "RO" to CountryGeo("RO", "Romania", 45.9, 25.0),
        "FI" to CountryGeo("FI", "Finland", 61.9, 25.7),
        "IE" to CountryGeo("IE", "Ireland", 53.4, -8.2),
        "PT" to CountryGeo("PT", "Portugal", 39.4, -8.2),
        "BE" to CountryGeo("BE", "Belgium", 50.5, 4.5),
        "AT" to CountryGeo("AT", "Austria", 47.5, 14.5),
        "IL" to CountryGeo("IL", "Israel", 31.0, 34.9),
        "NG" to CountryGeo("NG", "Nigeria", 9.1, 8.7),
        "KE" to CountryGeo("KE", "Kenya", -0.02, 37.9)
    )

    fun flagEmoji(countryCode: String?): String {
        val code = countryCode?.trim()?.uppercase().orEmpty()
        if (code.length != 2 || !code[0].isLetter() || !code[1].isLetter()) return "🌐"
        val first = Character.toChars(0x1F1E6 + (code[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (code[1] - 'A'))
        return String(first) + String(second)
    }

    fun geoFor(countryCode: String?): CountryGeo? =
        countryCode?.trim()?.uppercase()?.let { map[it] }
}

object HealthScoreCalculator {
    fun compute(input: HealthScoreInput): HealthScoreResult {
        var score = 0
        val notes = mutableListOf<String>()

        // Security baseline (45 pts)
        if (input.httpsOnlyEnabled) {
            score += 15
        } else {
            notes += "Enable HTTPS-only mode (+15)"
        }
        if (input.trackerProtectionEnabled) {
            score += 15
        } else {
            notes += "Enable tracker protection (+15)"
        }
        if (input.failClosedProxyEnabled) {
            score += 10
        } else {
            notes += "Enable fail-closed proxy guard (+10)"
        }
        if (input.encryptionReady) {
            score += 5
        } else {
            notes += "Keystore encryption unavailable"
        }

        // Proxy health (30 pts)
        if (input.totalProxies > 0) {
            val ratio = (input.liveProxies.toFloat() / input.totalProxies).coerceIn(0f, 1f)
            score += (ratio * 30f).toInt()
            if (ratio < 1f) notes += "${input.totalProxies - input.liveProxies} proxy endpoint(s) offline"
        } else {
            // Neutral baseline when operating in direct local mode
            score += 20
            notes += "No proxies configured (local mode)"
        }

        // Memory headroom (25 pts)
        val freeRatio = (1f - input.ramUsageFraction).coerceIn(0f, 1f)
        score += (freeRatio * 25f).toInt()
        if (input.ramUsageFraction > 0.85f) notes += "High memory usage detected"

        val finalScore = score.coerceIn(0, 100)
        val label = when {
            finalScore >= 85 -> "Optimal"
            finalScore >= 65 -> "Good"
            finalScore >= 45 -> "Fair"
            else -> "Attention"
        }
        return HealthScoreResult(finalScore, label, notes)
    }
}

object SemVer {
    fun isNewer(candidate: String, current: String): Boolean {
        val c = parse(candidate)
        val cur = parse(current)
        for (i in 0 until 3) {
            if (c[i] != cur[i]) return c[i] > cur[i]
        }
        return false
    }

    private fun parse(raw: String): IntArray {
        val clean = raw.trim().removePrefix("v").removePrefix("V")
            .substringBefore('-').substringBefore('+')
        val parts = clean.split('.')
        return IntArray(3) { idx -> parts.getOrNull(idx)?.toIntOrNull() ?: 0 }
    }
}

object TrackerBlocklist {
    private val blockedHosts = setOf(
        "doubleclick.net",
        "googlesyndication.com",
        "googleadservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "connect.facebook.net",
        "analytics.tiktok.com",
        "ads.twitter.com",
        "scorecardresearch.com",
        "quantserve.com",
        "taboola.com",
        "outbrain.com",
        "criteo.com",
        "adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "hotjar.com",
        "mixpanel.com",
        "amplitude.com",
        "branch.io",
        "adjust.com",
        "appsflyer.com",
        "bugsnag.com",
        "sentry-cdn.com"
    )

    fun isTrackerHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase()?.removeSuffix(".") ?: return false
        return blockedHosts.any { h == it || h.endsWith(".$it") }
    }

    fun domainCount(): Int = blockedHosts.size
}
