package com.nexora.x.core

/**
 * Standard, clearly labeled responsive viewport & user-agent compatibility presets
 * for QA testing on authorized websites. Never impersonates devices for anti-fraud evasion.
 */
data class CompatibilityPreset(
    val id: String,
    val label: String,
    val category: String,
    val widthDp: Int,
    val heightDp: Int,
    val pixelRatio: Float,
    val isDesktop: Boolean,
    val testUserAgent: String?
)

object CompatibilityPresets {
    val all: List<CompatibilityPreset> = listOf(
        CompatibilityPreset(
            id = "windows_desktop",
            label = "Windows Desktop",
            category = "Desktop",
            widthDp = 1366,
            heightDp = 768,
            pixelRatio = 1.0f,
            isDesktop = true,
            testUserAgent = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.1"
        ),
        CompatibilityPreset(
            id = "macos_desktop",
            label = "macOS Desktop",
            category = "Desktop",
            widthDp = 1440,
            heightDp = 900,
            pixelRatio = 2.0f,
            isDesktop = true,
            testUserAgent = "Mozilla/5.0 (Macintosh; Intel Mac OS X 14_5) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.1"
        ),
        CompatibilityPreset(
            id = "linux_desktop",
            label = "Linux Desktop",
            category = "Desktop",
            widthDp = 1280,
            heightDp = 800,
            pixelRatio = 1.0f,
            isDesktop = true,
            testUserAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.1"
        ),
        CompatibilityPreset(
            id = "android_mobile",
            label = "Android Mobile",
            category = "Mobile",
            widthDp = 412,
            heightDp = 915,
            pixelRatio = 2.6f,
            isDesktop = false,
            testUserAgent = null // Uses real device WebView UA
        ),
        CompatibilityPreset(
            id = "iphone_mobile",
            label = "iPhone Viewport",
            category = "Mobile",
            widthDp = 390,
            heightDp = 844,
            pixelRatio = 3.0f,
            isDesktop = false,
            testUserAgent = "Mozilla/5.0 (iPhone; CPU iPhone OS 17_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/17.5 Mobile/15E148 Safari/604.1 NexoraQA/1.1"
        ),
        CompatibilityPreset(
            id = "tablet",
            label = "Tablet Viewport",
            category = "Tablet",
            widthDp = 820,
            heightDp = 1180,
            pixelRatio = 2.0f,
            isDesktop = false,
            testUserAgent = "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36 NexoraQA/1.1"
        )
    )

    fun byId(id: String): CompatibilityPreset = all.firstOrNull { it.id == id } ?: all[3]
}

object UrlSafety {
    fun normalize(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://example.com"
        return when {
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.startsWith("127.0.0.1") || trimmed.startsWith("localhost") -> "http://$trimmed"
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=" + java.net.URLEncoder.encode(trimmed, "UTF-8")
        }
    }

    fun isLocalhost(url: String): Boolean {
        val lower = url.trim().lowercase()
        return lower.startsWith("http://127.0.0.1") ||
            lower.startsWith("http://localhost") ||
            lower.startsWith("https://127.0.0.1") ||
            lower.startsWith("https://localhost")
    }
}
