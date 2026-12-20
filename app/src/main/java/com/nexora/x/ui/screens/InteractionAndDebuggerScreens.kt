package com.nexora.x.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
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
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.nexora.x.core.AdInteractionGuard
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Deterministic Website Interaction Testing Lab strictly for owned/controlled QA pages.
 * Uses AdInteractionGuard to block automated interactions with ads, sponsored widgets, or monetization links.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun InteractionLabScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val localQaUrl by vm.localQaUrl.collectAsState()
    var urlInput by remember(localQaUrl) { mutableStateOf(localQaUrl ?: "http://127.0.0.1") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageLoaded by remember { mutableStateOf(false) }
    val logs = remember { mutableStateListOf<String>() }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    fun log(msg: String) {
        logs.add(0, "${fmt.format(Date())} • $msg")
        if (logs.size > 40) logs.removeAt(logs.lastIndex)
    }

    fun safeRunJs(label: String, targetDesc: String, js: String) {
        if (AdInteractionGuard.isBlockedTarget(targetDesc)) {
            log("BLOCKED ($label): Ad/sponsored target rejected by AdInteractionGuard")
            return
        }
        val wv = webViewRef ?: run {
            log("Load a controlled QA page first")
            return
        }
        wv.evaluateJavascript(js) { res ->
            log("$label -> ${res?.take(80)}")
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Interaction Testing Lab", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Deterministic QA checks on owned/local pages • Ads & sponsored widgets blocked", color = c.textSecondary, fontSize = 11.sp)
        }

        item {
            NexoraCard(glow = true) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("Owned / Local QA Test URL") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            if (localQaUrl == null) {
                                vm.startLocalQaServer()
                                log("Starting built-in loopback QA server…")
                            } else {
                                urlInput = localQaUrl!!
                                webViewRef?.loadUrl(localQaUrl!!)
                                log("Loaded local QA server: $localQaUrl")
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                    ) { Text(if (localQaUrl == null) "Start Local QA" else "Load Local QA", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = {
                        val u = vm.normalizeUrl(urlInput)
                        webViewRef?.loadUrl(u)
                        log("Navigating to $u")
                    }) { Text("Load URL", fontSize = 11.sp) }
                }
            }
        }

        item {
            Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = { safeRunJs("Scroll Down", "window.scroll", "window.scrollBy(0,400);window.scrollY;") }) {
                    Icon(Icons.Outlined.ArrowDownward, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp)); Text("Scroll Down", fontSize = 10.sp)
                }
                OutlinedButton(onClick = { safeRunJs("Scroll Up", "window.scroll", "window.scrollBy(0,-400);window.scrollY;") }) {
                    Icon(Icons.Outlined.ArrowUpward, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp)); Text("Scroll Up", fontSize = 10.sp)
                }
                OutlinedButton(onClick = {
                    safeRunJs("Test Button", "#qa-btn", "(function(){var b=document.getElementById('qa-btn');if(b){b.click();return document.getElementById('btn-out')?.textContent||'clicked';}return 'no #qa-btn';})()")
                }) { Text("Test Button", fontSize = 10.sp) }
                OutlinedButton(onClick = {
                    safeRunJs("Test Form", "#qa-form", "(function(){var f=document.getElementById('qa-form');if(f){f.dispatchEvent(new Event('submit',{cancelable:true}));return document.getElementById('form-out')?.textContent||'submitted';}return 'no #qa-form';})()")
                }) { Text("Test Form", fontSize = 10.sp) }
                OutlinedButton(onClick = {
                    safeRunJs("JS Check", "document.title", "'title='+document.title+', vp='+window.innerWidth+'x'+window.innerHeight")
                }) { Text("JS Check", fontSize = 10.sp) }
                OutlinedButton(onClick = { webViewRef?.reload(); log("Page refreshed") }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                    Spacer(Modifier.width(4.dp)); Text("Refresh", fontSize = 10.sp)
                }
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(250.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.bg)
                    .border(1.dp, if (pageLoaded) c.borderGlow else c.border, RoundedCornerShape(12.dp))
            ) {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            setBackgroundColor(AndroidColor.BLACK)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webChromeClient = object : WebChromeClient() {
                                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                    if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        log("CONSOLE ERR: ${msg.message()?.take(90)}")
                                    }
                                    return super.onConsoleMessage(msg)
                                }
                            }
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    pageLoaded = true
                                    log("Loaded: $url")
                                }
                            }
                            if (localQaUrl != null) loadUrl(localQaUrl!!)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        item { SectionHeader("Deterministic QA Log (${logs.size})") }
        if (logs.isEmpty()) {
            item { NexoraCard { Text("Start the local QA server and click any interaction check above.", color = c.textMuted, fontSize = 11.sp) } }
        } else {
            items(logs) { line ->
                Text(line, color = c.textSecondary, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 4.dp))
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

/**
 * Manual Website & Ad Integration Debugger for diagnosing failed resources,
 * CSP errors, SSL/DNS issues, console errors, and cookie restrictions on owned sites.
 */
@Composable
fun WebsiteDebuggerScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val consoleErrors by vm.consoleErrors.collectAsState()
    val resourceFailures by vm.resourceFailures.collectAsState()
    val cspWarnings by vm.cspWarnings.collectAsState()
    val trackersBlocked by vm.trackersBlockedCount.collectAsState()
    val prefs by vm.prefs.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Website & Ad Debugger", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Inspect real console, CSP, SSL, DNS & resource failures on owned sites", color = c.textSecondary, fontSize = 11.sp)
                }
                IconButton(onClick = {
                    val report = buildString {
                        appendLine("Nexora X Website & Ad Debugger Report")
                        appendLine("3rd-Party Cookies Blocked: ${prefs.blockThirdPartyCookies}")
                        appendLine("Tracker Shield Blocked Count: $trackersBlocked")
                        appendLine("Console Errors: ${consoleErrors.size}")
                        consoleErrors.forEach { appendLine("  [JS] ${it.source}:L${it.line} ${it.message}") }
                        appendLine("CSP / Iframe Warnings: ${cspWarnings.size}")
                        cspWarnings.forEach { appendLine("  [CSP] $it") }
                        appendLine("Failed Resources: ${resourceFailures.size}")
                        resourceFailures.forEach { appendLine("  [NET] ${it.source} | ${it.statusCode ?: "-"} | ${it.reason} | ${it.url}") }
                    }
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Nexora X Debugger Report", report))
                    vm.showBanner("Debugger report copied")
                }) { Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy report", tint = c.accent) }
                IconButton(onClick = { vm.clearDebuggerLogs() }) {
                    Icon(Icons.Outlined.Delete, contentDescription = "Clear logs", tint = c.danger)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Console Errors", color = c.textMuted, fontSize = 10.sp)
                    Text("${consoleErrors.size}", color = if (consoleErrors.isEmpty()) c.accent else c.danger, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Failed Resources", color = c.textMuted, fontSize = 10.sp)
                    Text("${resourceFailures.size}", color = if (resourceFailures.isEmpty()) c.accent else c.warning, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Blocked Trackers", color = c.textMuted, fontSize = 10.sp)
                    Text("$trackersBlocked", color = c.info, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            NexoraCard(padding = 10.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Cookie Policy", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    StatusPill(text = if (prefs.blockThirdPartyCookies) "3P BLOCKED" else "3P ALLOWED", color = if (prefs.blockThirdPartyCookies) c.warning else c.accent)
                }
                Text("If test ad scripts or embeds fail on your site, check whether 3P cookies, Tracker Shield, CSP headers, or SSL rules blocked them.", color = c.textMuted, fontSize = 10.sp)
            }
        }

        item { SectionHeader("CSP & Iframe Notices (${cspWarnings.size})") }
        if (cspWarnings.isEmpty()) {
            item { NexoraCard(padding = 10.dp) { Text("No CSP or iframe block messages captured.", color = c.accentSoft, fontSize = 11.sp) } }
        } else {
            items(cspWarnings) { w -> NexoraCard(padding = 9.dp) { Text(w, color = c.warning, fontSize = 10.sp) } }
        }

        item { SectionHeader("Failed Network Resources / SSL / DNS (${resourceFailures.size})") }
        if (resourceFailures.isEmpty()) {
            item { NexoraCard(padding = 10.dp) { Text("No failed network resources captured yet.", color = c.accentSoft, fontSize = 11.sp) } }
        } else {
            items(resourceFailures) { f ->
                NexoraCard(padding = 9.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(f.source, color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        StatusPill(text = f.statusCode?.let { "HTTP $it" } ?: "NET ERR", color = c.danger)
                    }
                    Text(f.reason, color = c.danger, fontSize = 10.sp)
                    Text(f.url, color = c.textMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item { SectionHeader("JS Console Errors (${consoleErrors.size})") }
        items(consoleErrors) { e ->
            NexoraCard(padding = 9.dp) {
                Text("${e.source} (Line ${e.line})", color = c.danger, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                Text(e.message, color = c.textSecondary, fontSize = 10.sp)
            }
        }
    }
}
