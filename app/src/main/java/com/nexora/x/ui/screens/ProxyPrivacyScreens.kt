package com.nexora.x.ui.screens

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.JsonParser
import com.nexora.x.core.CountryCatalog
import com.nexora.x.core.ProxyProtocol
import com.nexora.x.privacy.PrivacyDiagnostics
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProxyCenterScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val proxies by vm.proxies.collectAsState()
    val history by vm.proxyHistory.collectAsState()
    val testing by vm.testingProxy.collectAsState()
    val directIp by vm.directIpResult.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val caps by vm.engineCapabilities.collectAsState()

    var showAdd by remember { mutableStateOf(false) }
    var showBulk by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Proxy Control Center", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("HTTP / HTTPS / SOCKS5 • Fail-closed tests (no direct fallback)", color = c.textSecondary, fontSize = 11.sp)
                }
                if (testing) {
                    CircularProgressIndicator(color = c.accent, modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { showAdd = true },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A)),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                }
                OutlinedButton(onClick = { showBulk = true }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Import", fontSize = 12.sp)
                }
                OutlinedButton(onClick = { vm.testAllProxies() }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Outlined.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Test All", fontSize = 12.sp)
                }
            }
        }

        item {
            NexoraCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Fail-Closed Proxy Guard", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text("Explicitly blocks direct connection fallback if a configured proxy fails.", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = prefs.failClosedProxy,
                        onCheckedChange = { vm.setFailClosedProxy(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(caps.proxyStatusNote, color = c.warning, fontSize = 10.sp)
                Spacer(Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { vm.checkDirectIp() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(32.dp)) {
                        Text("Check Device IP", fontSize = 11.sp)
                    }
                    directIp?.let { d ->
                        Text(
                            if (d.live) "${CountryCatalog.flagEmoji(d.countryCode)} ${d.externalIp} • ${d.city} (${d.latencyMs}ms)"
                            else "Failed: ${d.error.take(40)}",
                            color = if (d.live) c.accentSoft else c.danger,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (proxies.isEmpty()) {
            item {
                NexoraCard {
                    Text("No proxies in inventory.", color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Add a single HTTP/HTTPS/SOCKS5 endpoint or paste a bulk proxy list (host:port or host:port:user:pass). Passwords are encrypted with Android Keystore AES-256-GCM.", color = c.textMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(proxies, key = { it.id }) { proxy ->
                val isLive = proxy.status == "LIVE"
                val isDead = proxy.status == "DEAD"
                val pillColor = when {
                    isLive -> c.accent
                    isDead -> c.danger
                    proxy.status == "CHECKING" -> c.info
                    else -> c.textMuted
                }
                NexoraCard(glow = isLive) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    "${CountryCatalog.flagEmoji(proxy.countryCode)} ${proxy.host}:${proxy.port}",
                                    color = c.textPrimary,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                StatusPill(text = proxy.protocol, color = c.info, dot = false)
                            }
                            Spacer(Modifier.height(3.dp))
                            if (proxy.externalIp.isNotBlank()) {
                                Text("External IP: ${proxy.externalIp} • ${proxy.countryName} ${proxy.city}", color = c.accentSoft, fontSize = 11.sp)
                            }
                            if (proxy.isp.isNotBlank()) {
                                Text("ISP: ${proxy.isp}", color = c.textMuted, fontSize = 10.sp)
                            }
                            val latText = if (proxy.latencyMs >= 0) "${proxy.latencyMs}ms" else "Untested"
                            Text("Latency: $latText • Checks: ${proxy.successfulChecks}/${proxy.totalChecks}", color = c.textSecondary, fontSize = 10.sp)
                            if (isDead && proxy.lastError.isNotBlank()) {
                                Text("Error: ${proxy.lastError}", color = c.danger, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                            proxy.expiresAt?.let { exp ->
                                val fmt = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
                                val daysLeft = (exp - System.currentTimeMillis()) / 86_400_000L
                                Text(
                                    "Expires: ${fmt.format(Date(exp))} (${daysLeft}d left)",
                                    color = if (daysLeft <= 3) c.warning else c.textMuted,
                                    fontSize = 10.sp
                                )
                            }
                        }
                        StatusPill(text = proxy.status, color = pillColor)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Button(
                            onClick = { vm.testProxy(proxy) },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentDim, contentColor = c.accent),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Test", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                        Spacer(Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteProxy(proxy) }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader("Connection Check History", "Real logged outcomes")
        }
        items(history.take(15), key = { it.id }) { h ->
            NexoraCard(padding = 9.dp) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("${h.proxyLabel} • ${h.externalIp.ifBlank { h.message }}", color = c.textSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Spacer(Modifier.width(6.dp))
                    StatusPill(text = h.status, color = if (h.status == "LIVE") c.accent else c.danger)
                }
            }
        }
    }

    if (showAdd) {
        AddProxyDialog(
            onDismiss = { showAdd = false },
            onAdd = { label, proto, host, port, user, pass, expDays ->
                val exp = expDays?.let { System.currentTimeMillis() + it * 86_400_000L }
                vm.addProxy(label, proto, host, port, user, pass, exp)
                showAdd = false
            }
        )
    }

    if (showBulk) {
        BulkProxyDialog(
            onDismiss = { showBulk = false },
            onImport = { text, proto ->
                vm.importBulkProxies(text, proto)
                showBulk = false
            }
        )
    }
}

@Composable
private fun AddProxyDialog(
    onDismiss: () -> Unit,
    onAdd: (String, ProxyProtocol, String, Int, String, String, Long?) -> Unit
) {
    val c = NexoraTheme.colors
    var label by remember { mutableStateOf("") }
    var proto by remember { mutableStateOf(ProxyProtocol.HTTP) }
    var host by remember { mutableStateOf("") }
    var port by remember { mutableStateOf("8080") }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var expDays by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardElevated,
        title = { Text("Add Proxy Endpoint", color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProxyProtocol.entries.forEach { p ->
                        FilterChip(selected = proto == p, onClick = { proto = p }, label = { Text(p.label, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(value = host, onValueChange = { host = it }, label = { Text("Host / IP") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = port, onValueChange = { port = it.filter(Char::isDigit) }, label = { Text("Port") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = user, onValueChange = { user = it }, label = { Text("Username (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = pass, onValueChange = { pass = it }, label = { Text("Password (optional)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = label, onValueChange = { label = it }, label = { Text("Label (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = expDays, onValueChange = { expDays = it.filter(Char::isDigit) }, label = { Text("Expires in days (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = port.toIntOrNull() ?: return@Button
                    if (host.isNotBlank() && p in 1..65535) {
                        onAdd(label, proto, host, p, user, pass, expDays.toLongOrNull())
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textSecondary) } }
    )
}

@Composable
private fun BulkProxyDialog(
    onDismiss: () -> Unit,
    onImport: (String, ProxyProtocol) -> Unit
) {
    val c = NexoraTheme.colors
    var text by remember { mutableStateOf("") }
    var proto by remember { mutableStateOf(ProxyProtocol.HTTP) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardElevated,
        title = { Text("Bulk Import Proxies", color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Formats: host:port, host:port:user:pass, socks5://user:pass@host:port", color = c.textMuted, fontSize = 11.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ProxyProtocol.entries.forEach { p ->
                        FilterChip(selected = proto == p, onClick = { proto = p }, label = { Text(p.label, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Paste proxy list") },
                    minLines = 5,
                    maxLines = 8,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onImport(text, proto) },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
            ) { Text("Import", fontWeight = FontWeight.Bold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", color = c.textSecondary) } }
    )
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun PrivacyLabScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val prefs by vm.prefs.collectAsState()
    val trackersBlocked by vm.trackersBlockedCount.collectAsState()

    var webDiagMap by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var diagTrigger by remember { mutableStateOf(0) }

    val nativeItems = remember(prefs) {
        PrivacyDiagnostics.collectNativeDiagnostics(
            ctx,
            prefs.httpsOnly,
            prefs.trackerProtection,
            prefs.failClosedProxy,
            prefs.blockThirdPartyCookies
        )
    }

    // Real invisible diagnostic WebView that inspects genuine browser APIs (zero spoofing)
    AndroidView(
        factory = { context ->
            WebView(context).apply {
                settings.javaScriptEnabled = true
                webViewClient = object : WebViewClient() {
                    override fun onPageFinished(view: WebView?, url: String?) {
                        view?.evaluateJavascript(PrivacyDiagnostics.WEB_DIAGNOSTIC_JS) { raw ->
                            runCatching {
                                val unquoted = JsonParser.parseString(raw).asString
                                val obj = JsonParser.parseString(unquoted).asJsonObject
                                webDiagMap = obj.entrySet().associate { it.key to it.value.toString().trim('"') }
                            }
                        }
                    }
                }
                loadDataWithBaseURL("https://diagnostics.local/", "<html><body>NexoraX</body></html>", "text/html", "utf-8", null)
            }
        },
        update = { wv ->
            if (diagTrigger > 0) {
                wv.evaluateJavascript(PrivacyDiagnostics.WEB_DIAGNOSTIC_JS) { raw ->
                    runCatching {
                        val unquoted = JsonParser.parseString(raw).asString
                        val obj = JsonParser.parseString(unquoted).asJsonObject
                        webDiagMap = obj.entrySet().associate { it.key to it.value.toString().trim('"') }
                    }
                }
            }
        },
        modifier = Modifier.size(1.dp)
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Browser Privacy Lab", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Real browser diagnostics — zero deceptive spoofing", color = c.textSecondary, fontSize = 11.sp)
                }
                IconButton(onClick = { diagTrigger++ }) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Re-run diagnostics", tint = c.accent)
                }
                IconButton(onClick = {
                    val report = buildString {
                        appendLine("Nexora X Privacy Diagnostics Report")
                        nativeItems.forEach { appendLine("[${it.status}] ${it.category} / ${it.label}: ${it.value}") }
                        webDiagMap.forEach { (k, v) -> appendLine("[WEB] $k: $v") }
                    }
                    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Nexora X Privacy Report", report))
                    vm.showBanner("Privacy report copied to clipboard")
                }) {
                    Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy report", tint = c.accentSoft)
                }
            }
        }

        // Real Privacy Controls
        item {
            NexoraCard(glow = true) {
                SectionHeader("Standard Privacy Protections", "$trackersBlocked tracker request(s) blocked this session")
                Spacer(Modifier.height(6.dp))
                ToggleRow("HTTPS-Only Browsing", "Upgrades http:// links to https://", prefs.httpsOnly) { vm.setHttpsOnly(it) }
                ToggleRow("Tracker Protection", "Blocks known analytics/ad tracker domains", prefs.trackerProtection) { vm.setTrackerProtection(it) }
                ToggleRow("Fail-Closed Proxy Guard", "Prevents direct fallback when proxy fails", prefs.failClosedProxy) { vm.setFailClosedProxy(it) }
                ToggleRow("Block Third-Party Cookies", "Restricts cross-site cookies in WebView", prefs.blockThirdPartyCookies) { vm.setBlockThirdPartyCookies(it) }
            }
        }

        item { SectionHeader("System & Engine Diagnostics", "Live Android hardware & WebView report") }
        items(nativeItems) { item ->
            NexoraCard(padding = 10.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("${item.category} • ${item.label}", color = c.textMuted, fontSize = 10.sp)
                        Text(item.value, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    }
                    StatusPill(
                        text = item.status,
                        color = when (item.status) {
                            "OK" -> c.accent
                            "WARN" -> c.warning
                            else -> c.info
                        }
                    )
                }
            }
        }

        item { SectionHeader("WebView API Diagnostics", "Measured directly inside Android WebView") }
        if (webDiagMap.isEmpty()) {
            item { NexoraCard { Text("Running Canvas / WebGL / Audio / WebRTC diagnostic probe…", color = c.textMuted, fontSize = 12.sp) } }
        } else {
            items(webDiagMap.entries.toList()) { (k, v) ->
                NexoraCard(padding = 10.dp) {
                    Text(k, color = c.accentSoft, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text(v, color = c.textPrimary, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ToggleRow(title: String, desc: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    val c = NexoraTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
            Text(desc, color = c.textMuted, fontSize = 10.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
        )
    }
}
