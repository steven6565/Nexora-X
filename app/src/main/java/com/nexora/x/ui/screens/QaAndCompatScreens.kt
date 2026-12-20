package com.nexora.x.ui.screens

import android.annotation.SuppressLint
import android.webkit.ConsoleMessage
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.JsonParser
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.core.CompatibilityPresets
import com.nexora.x.privacy.PrivacyDiagnostics
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CompatibilityLabScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val haptic = LocalHapticFeedback.current
    val caps by vm.engineCapabilities.collectAsState()
    val localUrl by vm.localQaUrl.collectAsState()

    var selectedPresetId by remember { mutableStateOf("android_mobile") }
    var customW by remember { mutableStateOf("1024") }
    var customH by remember { mutableStateOf("768") }
    var targetUrl by remember { mutableStateOf(localUrl ?: "https://example.com") }
    var useCustom by remember { mutableStateOf(false) }
    var loadTrigger by remember { mutableStateOf(0) }
    var diagMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val preset = CompatibilityPresets.byId(selectedPresetId)
    val effectiveW = if (useCustom) (customW.toIntOrNull() ?: 1024).coerceIn(320, 2560) else preset.widthDp
    val effectiveH = if (useCustom) (customH.toIntOrNull() ?: 768).coerceIn(320, 2560) else preset.heightDp

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Compatibility Testing Lab", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(
                "Responsive viewport QA presets • Engine: ${caps.webViewPackage} (${caps.webViewVersion})",
                color = c.textSecondary,
                fontSize = 11.sp
            )
            Text(
                "Clearly labeled test presets only — no randomized fingerprint spoofing or anti-fraud evasion.",
                color = c.textMuted,
                fontSize = 10.sp
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                CompatibilityPresets.all.forEach { p ->
                    FilterChip(
                        selected = !useCustom && selectedPresetId == p.id,
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            useCustom = false
                            selectedPresetId = p.id
                        },
                        label = { Text("${p.label} (${p.widthDp}×${p.heightDp})", fontSize = 10.sp) }
                    )
                }
                FilterChip(
                    selected = useCustom,
                    onClick = { useCustom = true },
                    label = { Text("Custom", fontSize = 10.sp) }
                )
            }
        }

        if (useCustom) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = customW,
                        onValueChange = { customW = it.filter(Char::isDigit) },
                        label = { Text("Width px/dp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = customH,
                        onValueChange = { customH = it.filter(Char::isDigit) },
                        label = { Text("Height px/dp") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            NexoraCard(glow = true) {
                OutlinedTextField(
                    value = targetUrl,
                    onValueChange = { targetUrl = it },
                    label = { Text("Authorized Test URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            loadTrigger++
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Load Preview", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = {
                        val u = localUrl ?: run { vm.startLocalQaServer(); "http://127.0.0.1/" }
                        if (localUrl != null) {
                            targetUrl = u
                            loadTrigger++
                        }
                    }) {
                        Text(if (localUrl != null) "Use Local QA" else "Start Local QA", fontSize = 11.sp)
                    }
                }
            }
        }

        // Preset metadata vs actual browser engine clearly separated
        item {
            NexoraCard(padding = 10.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Selected Preset: ${if (useCustom) "Custom" else preset.label}", color = c.accentSoft, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    StatusPill(text = "${effectiveW}×${effectiveH}", color = c.info, dot = false)
                }
                Text("Actual Engine: ${caps.webViewPackage} • Multi-Profile: ${if (caps.multiProfileSupported) "YES" else "Fallback"}", color = c.textMuted, fontSize = 10.sp)
                Text("Test UA: ${preset.testUserAgent ?: "Device default WebView UA"}", color = c.textMuted, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }

        // Real WebView preview container
        if (loadTrigger > 0) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(c.card)
                        .border(1.dp, c.borderGlow, RoundedCornerShape(12.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            WebView(ctx).apply {
                                BrowserEngineManager.applyProfileIsolation(this, "nx_compat_lab")
                                settings.javaScriptEnabled = true
                                settings.domStorageEnabled = true
                                settings.loadWithOverviewMode = true
                                settings.useWideViewPort = preset.isDesktop
                                settings.userAgentString = preset.testUserAgent
                                webChromeClient = object : WebChromeClient() {
                                    override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                        if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                            vm.metricsMonitor.recordConsoleError("CompatLab", msg.message().orEmpty(), msg.lineNumber())
                                        }
                                        return super.onConsoleMessage(msg)
                                    }
                                }
                                webViewClient = object : WebViewClient() {
                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        view?.evaluateJavascript(PrivacyDiagnostics.WEB_DIAGNOSTIC_JS) { raw ->
                                            runCatching {
                                                val unquoted = JsonParser.parseString(raw).asString
                                                val obj = JsonParser.parseString(unquoted).asJsonObject
                                                diagMap = obj.entrySet().associate { it.key to it.value.toString().trim('"') }
                                            }
                                        }
                                    }
                                }
                                loadUrl(vm.normalizeUrl(targetUrl))
                                webViewRef = this
                            }
                        },
                        update = { wv ->
                            wv.settings.useWideViewPort = preset.isDesktop
                            wv.settings.userAgentString = preset.testUserAgent
                            if (wv.url != vm.normalizeUrl(targetUrl)) {
                                wv.loadUrl(vm.normalizeUrl(targetUrl))
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (diagMap.isNotEmpty()) {
            item { SectionHeader("Session Verification Readout", "Real API values from preview WebView") }
            items(diagMap.entries.toList()) { (k, v) ->
                NexoraCard(padding = 9.dp) {
                    Text(k, color = c.accentSoft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text(v, color = c.textPrimary, fontSize = 11.sp)
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.apply { stopLoading(); destroy() }
            webViewRef = null
        }
    }
}

@Composable
fun WebsiteQaScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val haptic = LocalHapticFeedback.current
    val localUrl by vm.localQaUrl.collectAsState()
    val results by vm.qaResults.collectAsState()
    val testing by vm.qaTesting.collectAsState()

    var urlInput by remember { mutableStateOf("https://example.com") }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Website Request QA", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Real HTTP status, redirects, headers, cookies & latency checks — zero simulated hits.", color = c.textSecondary, fontSize = 11.sp)
        }

        // Built-in loopback server (127.0.0.1)
        item {
            NexoraCard(glow = localUrl != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Built-In Local Test Server", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        Text(
                            localUrl ?: "Stopped (binds strictly to 127.0.0.1)",
                            color = if (localUrl != null) c.accentSoft else c.textMuted,
                            fontSize = 11.sp
                        )
                    }
                    if (localUrl == null) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                vm.startLocalQaServer()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                        ) { Text("Start", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    } else {
                        OutlinedButton(onClick = { vm.stopLocalQaServer() }) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop", fontSize = 11.sp)
                        }
                    }
                }
                if (localUrl != null) {
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { vm.runQaHttpTest(localUrl!!) }) {
                            Text("Test /200 OK", fontSize = 11.sp)
                        }
                        OutlinedButton(onClick = { vm.runQaHttpTest("${localUrl}redirect") }) {
                            Text("Test /302 Redirect", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Custom authorized endpoint check
        item {
            NexoraCard {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Authorized Website URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Button(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            vm.runQaHttpTest(urlInput)
                        },
                        enabled = !testing,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                    ) {
                        if (testing) {
                            CircularProgressIndicator(color = Color(0xFF001A09), modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(15.dp))
                        }
                        Spacer(Modifier.width(5.dp))
                        Text("Run HTTP Test", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    if (results.isNotEmpty()) {
                        IconButton(onClick = { vm.clearQaResults() }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Clear", tint = c.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item { SectionHeader("Request Log (${results.size})", "Measured directly via OkHttp") }
        if (results.isEmpty()) {
            item {
                NexoraCard {
                    Text("No requests executed yet. Start the local loopback server or test an authorized URL above.", color = c.textMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(results) { r ->
                NexoraCard(glow = r.success, padding = 11.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                            Icon(
                                Icons.Outlined.CheckCircle,
                                contentDescription = null,
                                tint = if (r.success) c.accent else c.danger,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(r.url, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusPill(
                            text = if (r.statusCode > 0) "HTTP ${r.statusCode}" else "ERR",
                            color = if (r.success) c.accent else c.danger
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Latency: ${r.latencyMs}ms • Redirects: ${r.redirectCount} • Size: ${r.contentLength} B • ${r.contentType}",
                        color = c.textSecondary,
                        fontSize = 10.sp
                    )
                    if (r.finalUrl != r.url) {
                        Text("Final URL: ${r.finalUrl}", color = c.accentSoft, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (r.cookiesReceived.isNotEmpty()) {
                        Text("Set-Cookie: ${r.cookiesReceived.joinToString("; ").take(120)}", color = c.info, fontSize = 10.sp)
                    }
                    if (r.error.isNotBlank()) {
                        Text("Error: ${r.error}", color = c.danger, fontSize = 10.sp)
                    }
                }
            }
        }
    }
}
