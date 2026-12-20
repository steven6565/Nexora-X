package com.nexora.x.privacy

import android.content.Context
import android.os.Build
import android.util.DisplayMetrics
import android.view.WindowManager
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.core.TrackerBlocklist
import java.util.Locale
import java.util.TimeZone

data class DiagnosticItem(
    val category: String,
    val label: String,
    val value: String,
    val status: String // OK, INFO, WARN
)

/**
 * Provides genuine, non-spoofed browser & device privacy diagnostics.
 * Never attempts deceptive fingerprint spoofing or anti-fraud evasion.
 */
object PrivacyDiagnostics {

    fun collectNativeDiagnostics(
        context: Context,
        httpsOnly: Boolean,
        trackerProtection: Boolean,
        failClosedProxy: Boolean,
        blockThirdPartyCookies: Boolean
    ): List<DiagnosticItem> {
        val wm = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val dm = DisplayMetrics()
        @Suppress("DEPRECATION")
        wm.defaultDisplay.getRealMetrics(dm)

        val engine = BrowserEngineManager.inspectCapabilitiesSafe(context)
        val tz = TimeZone.getDefault()
        val locale = Locale.getDefault()

        return listOf(
            DiagnosticItem("System", "Device / Model", "${Build.MANUFACTURER} ${Build.MODEL}", "INFO"),
            DiagnosticItem("System", "Android OS", "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})", "INFO"),
            DiagnosticItem("System", "ABI Architecture", Build.SUPPORTED_ABIS.joinToString(", "), "INFO"),
            DiagnosticItem("Browser", "WebView Engine", "${engine.webViewPackage} (${engine.webViewVersion})", "OK"),
            DiagnosticItem(
                "Browser",
                "Multi-Profile Isolation",
                if (engine.multiProfileSupported) "Supported (${engine.activeProfileCount} profile store(s))" else "Fallback mode (older WebView)",
                if (engine.multiProfileSupported) "OK" else "WARN"
            ),
            DiagnosticItem(
                "Browser",
                "Proxy Override API",
                if (engine.proxyOverrideSupported) "Supported (process-wide)" else "Unavailable on WebView",
                if (engine.proxyOverrideSupported) "OK" else "WARN"
            ),
            DiagnosticItem("Display", "Screen Resolution", "${dm.widthPixels} × ${dm.heightPixels} px (${dm.densityDpi} dpi)", "INFO"),
            DiagnosticItem("Locale", "Timezone", "${tz.id} (${tz.displayName})", "INFO"),
            DiagnosticItem("Locale", "Language / Locale", locale.toLanguageTag(), "INFO"),
            DiagnosticItem(
                "Privacy",
                "HTTPS-Only Browsing",
                if (httpsOnly) "Enabled (HTTP upgrades/blocks)" else "Disabled",
                if (httpsOnly) "OK" else "WARN"
            ),
            DiagnosticItem(
                "Privacy",
                "Tracker Protection",
                if (trackerProtection) "Enabled (${TrackerBlocklist.domainCount()} curated tracker hosts)" else "Disabled",
                if (trackerProtection) "OK" else "WARN"
            ),
            DiagnosticItem(
                "Privacy",
                "Fail-Closed Proxy Guard",
                if (failClosedProxy) "Enabled (no direct fallback)" else "Disabled",
                if (failClosedProxy) "OK" else "WARN"
            ),
            DiagnosticItem(
                "Privacy",
                "Third-Party Cookies",
                if (blockThirdPartyCookies) "Blocked" else "Allowed",
                if (blockThirdPartyCookies) "OK" else "WARN"
            )
        )
    }

    /**
     * Real in-browser JS diagnostic probe (Canvas support, WebGL vendor/renderer,
     * AudioContext metadata, WebRTC API availability, userAgent, fonts count).
     */
    const val WEB_DIAGNOSTIC_JS: String = """
        (function() {
            var res = {};
            try {
                res.userAgent = navigator.userAgent || '';
                res.platform = navigator.platform || '';
                res.languages = (navigator.languages || [navigator.language]).join(', ');
                res.hardwareConcurrency = navigator.hardwareConcurrency || 0;
                res.deviceMemory = navigator.deviceMemory || 'N/A';
                res.cookieEnabled = !!navigator.cookieEnabled;
                res.doNotTrack = navigator.doNotTrack || 'unset';
                res.screen = window.screen.width + 'x' + window.screen.height + ' (depth ' + window.screen.colorDepth + ')';
                res.timezone = Intl.DateTimeFormat().resolvedOptions().timeZone || '';
                res.protocol = window.location.protocol;
            } catch(e) { res.basicError = String(e); }

            // Real Canvas diagnostic
            try {
                var c = document.createElement('canvas');
                c.width = 180; c.height = 40;
                var ctx = c.getContext('2d');
                ctx.fillStyle = '#0B120E'; ctx.fillRect(0, 0, 180, 40);
                ctx.fillStyle = '#22FF66'; ctx.font = '14px sans-serif';
                ctx.fillText('NexoraX Diag', 10, 25);
                var data = c.toDataURL();
                var hash = 0;
                for (var i = 0; i < data.length; i++) { hash = ((hash << 5) - hash) + data.charCodeAt(i); hash |= 0; }
                res.canvas = 'Supported (crc ' + (hash >>> 0).toString(16) + ')';
            } catch(e) { res.canvas = 'Unavailable'; }

            // Real WebGL vendor/renderer
            try {
                var glc = document.createElement('canvas');
                var gl = glc.getContext('webgl') || glc.getContext('experimental-webgl');
                if (gl) {
                    var dbg = gl.getExtension('WEBGL_debug_renderer_info');
                    res.webglVendor = dbg ? gl.getParameter(dbg.UNMASKED_VENDOR_WEBGL) : gl.getParameter(gl.VENDOR);
                    res.webglRenderer = dbg ? gl.getParameter(dbg.UNMASKED_RENDERER_WEBGL) : gl.getParameter(gl.RENDERER);
                } else { res.webglVendor = 'Unavailable'; res.webglRenderer = 'Unavailable'; }
            } catch(e) { res.webglVendor = 'Error'; res.webglRenderer = String(e); }

            // Real AudioContext diagnostic
            try {
                var AC = window.AudioContext || window.webkitAudioContext;
                if (AC) {
                    var ac = new AC();
                    res.audio = 'sampleRate=' + ac.sampleRate + 'Hz, state=' + ac.state;
                    ac.close();
                } else { res.audio = 'Unavailable'; }
            } catch(e) { res.audio = 'Blocked/Unavailable'; }

            // WebRTC API presence check
            try {
                res.webrtc = (typeof RTCPeerConnection !== 'undefined') ? 'RTCPeerConnection present' : 'Unavailable';
            } catch(e) { res.webrtc = 'Unknown'; }

            // DNS/Font info check
            try {
                res.fontsLoaded = (document.fonts && document.fonts.size !== undefined) ? document.fonts.size : 'Standard system fonts';
            } catch(e) { res.fontsLoaded = 'Unknown'; }

            return JSON.stringify(res);
        })();
    """
}
