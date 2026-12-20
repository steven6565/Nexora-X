package com.nexora.x.ui.screens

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
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.x.BuildConfig
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.HealthRadialGauge
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.SparklineChart
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AutomationLabScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val tasks by vm.automationTasks.collectAsState()
    val logs by vm.workflowLogs.collectAsState()
    val proxies by vm.proxies.collectAsState()
    val health by vm.healthScore.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val backups by vm.backups.collectAsState()

    val liveProxies = proxies.count { it.status == "LIVE" }
    val deadProxies = proxies.count { it.status == "DEAD" }
    val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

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
                    Text("Automation Lab", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Android WorkManager scheduler • reminders, backups & health checks", color = c.textSecondary, fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { vm.pauseAllAutomation() },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.height(34.dp)
                ) {
                    Icon(Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Pause All", fontSize = 11.sp)
                }
            }
        }

        // System Health Summary Gauge (matches Automation Lab reference left rail)
        item {
            NexoraCard(glow = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HealthRadialGauge(score = health.score, label = health.label, size = 94.dp)
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Engine Summary", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Active Schedules: ${tasks.count { it.enabled }} / ${tasks.size}", color = c.accentSoft, fontSize = 11.sp)
                        Text("CPU: ${String.format("%.1f%%", metrics.cpuPercent)} • RAM: ${String.format("%.0f%%", metrics.ramUsageFraction * 100)}", color = c.textSecondary, fontSize = 11.sp)
                        Text("Backups Stored: ${backups.size} encrypted archive(s)", color = c.textMuted, fontSize = 10.sp)
                    }
                }
            }
        }

        // Schedule Cards
        items(tasks, key = { it.id }) { task ->
            NexoraCard(glow = task.enabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(task.name, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        Text("Every ${task.intervalMinutes} min • ${task.type.replace('_', ' ')}", color = c.textSecondary, fontSize = 11.sp)
                        Text("Last: ${task.lastResult}", color = c.textMuted, fontSize = 10.sp)
                    }
                    Switch(
                        checked = task.enabled,
                        onCheckedChange = { vm.toggleAutomationTask(task, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatusPill(text = task.status, color = if (task.enabled) c.accent else c.warning)
                    Spacer(Modifier.weight(1f))
                    Button(
                        onClick = { vm.runAutomationNow(task) },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accentDim, contentColor = c.accent),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.height(32.dp)
                    ) {
                        Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Run Now", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        // Proxy Health Check Bar + Quick Backup Card
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Backup Automation", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Retention: last 7 files", color = c.textMuted, fontSize = 10.sp)
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { vm.createBackupNow() },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A)),
                        modifier = Modifier.fillMaxWidth().height(34.dp),
                        contentPadding = PaddingValues(4.dp)
                    ) {
                        Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Backup Now", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                }
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Proxy Health Status", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Live: $liveProxies • Dead: $deadProxies", color = c.accentSoft, fontSize = 11.sp)
                    Spacer(Modifier.height(8.dp))
                    val ratio = if (proxies.isEmpty()) 0f else liveProxies.toFloat() / proxies.size
                    LinearProgressIndicator(
                        progress = { ratio },
                        color = if (ratio >= 0.5f) c.accent else c.danger,
                        trackColor = c.border,
                        modifier = Modifier.fillMaxWidth().height(8.dp)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text("Total checked: ${proxies.size}", color = c.textMuted, fontSize = 10.sp)
                }
            }
        }

        // Workflow History Log
        item {
            SectionHeader(
                title = "Workflow History Log (${logs.size})",
                subtitle = "Android WorkManager background runs",
                trailing = {
                    Row {
                        IconButton(onClick = {
                            val path = vm.exportLogsText()
                            vm.showBanner("Exported logs to $path")
                        }) { Icon(Icons.Outlined.FileDownload, contentDescription = "Export", tint = c.accent, modifier = Modifier.size(18.dp)) }
                        IconButton(onClick = { vm.clearWorkflowLogs() }) {
                            Icon(Icons.Outlined.Delete, contentDescription = "Clear", tint = c.danger, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            )
        }
        if (logs.isEmpty()) {
            item { NexoraCard { Text("No workflow history entries yet. Tap 'Run Now' or enable a schedule.", color = c.textMuted, fontSize = 12.sp) } }
        } else {
            items(logs.take(20), key = { it.id }) { log ->
                NexoraCard(padding = 9.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${log.taskName} • ${log.event}", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                            Text("${fmt.format(Date(log.timestamp))} • ${log.target} • ${log.durationMs}ms", color = c.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusPill(text = log.result, color = if (log.result == "Success") c.accent else c.danger)
                    }
                }
            }
        }
    }
}

@Composable
fun CookiesStorageScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val profiles by vm.profiles.collectAsState()
    val backups by vm.backups.collectAsState()

    var inspectUrl by remember { mutableStateOf("https://example.com") }
    var inspectedCookies by remember { mutableStateOf("") }
    val storageBytes = remember(backups.size) { BrowserEngineManager.computeAppStorageBytes(ctx) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Cookies & Storage", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Real local storage usage: ${BrowserEngineManager.formatBytes(storageBytes)}", color = c.accentSoft, fontSize = 12.sp)
        }

        item {
            NexoraCard(glow = true) {
                SectionHeader("Inspect Locally Stored Cookies", "Checks real Android CookieManager per profile")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = inspectUrl, onValueChange = { inspectUrl = it }, label = { Text("Site URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val key = profiles.firstOrNull()?.webProfileKey ?: "default"
                            val raw = BrowserEngineManager.getCookiesForUrl(key, inspectUrl)
                            inspectedCookies = raw.ifBlank { "No cookies stored for $inspectUrl" }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
                    ) { Text("Inspect", fontWeight = FontWeight.Bold) }
                    OutlinedButton(onClick = { vm.createBackupNow() }) { Text("Create Backup") }
                }
                if (inspectedCookies.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(inspectedCookies, color = c.textSecondary, fontSize = 11.sp)
                }
            }
        }

        item { SectionHeader("Per-Profile Storage Controls") }
        if (profiles.isEmpty()) {
            item { NexoraCard { Text("Create a browser profile to manage isolated cookies & storage.", color = c.textMuted, fontSize = 12.sp) } }
        } else {
            items(profiles, key = { it.id }) { p ->
                NexoraCard(padding = 10.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(p.name, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("Store ID: ${p.webProfileKey}", color = c.textMuted, fontSize = 10.sp)
                        }
                        OutlinedButton(
                            onClick = { vm.clearProfileStorage(p) },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Clear", fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        item { SectionHeader("Encrypted Backups (${backups.size})", "AES-256-GCM Keystore archives (.nxbackup)") }
        items(backups, key = { it.absolutePath }) { f ->
            NexoraCard(padding = 10.dp) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(f.name, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                        Text(BrowserEngineManager.formatBytes(f.length()), color = c.textMuted, fontSize = 10.sp)
                    }
                    IconButton(onClick = { vm.deleteBackup(f) }) {
                        Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun ExtensionsScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val extensions by vm.extensions.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Extensions Center", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Native Android WebView tools (Windows Chrome .crx extensions are not supported on Android WebView).", color = c.warning, fontSize = 11.sp)
        }
        items(extensions, key = { it.id }) { ext ->
            NexoraCard(glow = ext.enabled) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(ext.name, color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                            StatusPill(text = ext.category, color = c.info, dot = false)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(ext.description, color = c.textSecondary, fontSize = 11.sp)
                        Spacer(Modifier.height(3.dp))
                        Text("v${ext.version} • Permission: ${ext.permissionSummary}", color = c.textMuted, fontSize = 10.sp)
                    }
                    Spacer(Modifier.width(8.dp))
                    Switch(
                        checked = ext.enabled,
                        onCheckedChange = { vm.toggleExtension(ext, it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
                    )
                }
            }
        }
    }
}

@Composable
fun PerformanceScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val metrics by vm.metrics.collectAsState()
    val cpuHist by vm.cpuHistory.collectAsState()
    val ramHist by vm.ramHistory.collectAsState()
    val errors by vm.consoleErrors.collectAsState()
    val proxies by vm.proxies.collectAsState()
    val crash by vm.lastCrash.collectAsState()

    val totalChecks = proxies.sumOf { it.totalChecks }
    val okChecks = proxies.sumOf { it.successfulChecks }
    val successRate = if (totalChecks > 0) "${okChecks * 100 / totalChecks}%" else "N/A"

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Performance Center", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Real-time CPU, RAM, page load & console error telemetry", color = c.textSecondary, fontSize = 11.sp)
                }
                OutlinedButton(onClick = { vm.suspendLowPrioritySessions() }, contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp), modifier = Modifier.height(34.dp)) {
                    Text("Optimize", fontSize = 11.sp)
                }
            }
        }

        item {
            NexoraCard(glow = true) {
                Text("App CPU Utilization: ${String.format("%.1f%%", metrics.cpuPercent)}", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SparklineChart(cpuHist, c.accent, modifier = Modifier.fillMaxWidth().height(64.dp))
            }
        }

        item {
            NexoraCard(glow = true) {
                Text("Memory Usage: ${String.format("%.2f / %.2f GB", metrics.deviceUsedRamGb, metrics.deviceTotalRamGb)} (App PSS: ${String.format("%.1f MB", metrics.appRamMb)})", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                SparklineChart(ramHist, c.info, modifier = Modifier.fillMaxWidth().height(64.dp))
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Startup Time", color = c.textMuted, fontSize = 10.sp)
                    Text(if (metrics.startupLatencyMs > 0) "${metrics.startupLatencyMs} ms" else "—", color = c.accent, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Last Page Load", color = c.textMuted, fontSize = 10.sp)
                    Text(if (metrics.lastPageLoadMs > 0) "${metrics.lastPageLoadMs} ms" else "—", color = c.info, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                NexoraCard(modifier = Modifier.weight(1f)) {
                    Text("Proxy Success", color = c.textMuted, fontSize = 10.sp)
                    Text(successRate, color = c.accentSoft, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (!crash.isNullOrBlank()) {
            item {
                NexoraCard {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Last Crash Recovery Log", color = c.danger, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = { vm.clearCrashReport() }) { Text("Clear", color = c.textSecondary, fontSize = 11.sp) }
                    }
                    Text(crash!!.take(500), color = c.textSecondary, fontSize = 10.sp)
                }
            }
        }

        item { SectionHeader("Browser Console Errors (${errors.size})") }
        if (errors.isEmpty()) {
            item { NexoraCard { Text("Zero WebView console errors captured.", color = c.accentSoft, fontSize = 12.sp) } }
        } else {
            items(errors) { e ->
                NexoraCard(padding = 9.dp) {
                    Text("${e.source} (L${e.line})", color = c.danger, fontSize = 10.sp, fontWeight = FontWeight.SemiBold)
                    Text(e.message, color = c.textSecondary, fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val prefs by vm.prefs.collectAsState()
    val upd by vm.updateState.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("Settings & Updates", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text("Nexora X v${BuildConfig.VERSION_NAME} • Package ${BuildConfig.APPLICATION_ID}", color = c.textSecondary, fontSize = 11.sp)
        }

        // Theme & Accessibility
        item {
            NexoraCard {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Deep OLED Dark Theme", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Switch between pure OLED black and Light theme", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = prefs.darkTheme,
                        onCheckedChange = { vm.toggleDarkTheme() },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Reduced Motion", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text("Minimize transitions and splash duration", color = c.textMuted, fontSize = 11.sp)
                    }
                    Switch(
                        checked = prefs.reducedMotion,
                        onCheckedChange = { vm.setReducedMotion(it) },
                        colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
                    )
                }
            }
        }

        // Firebase Status
        item {
            NexoraCard(glow = vm.firebaseStatus.configured) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Firebase Backend", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    StatusPill(text = if (vm.firebaseStatus.configured) "CONNECTED" else "LOCAL MODE", color = if (vm.firebaseStatus.configured) c.accent else c.info)
                }
                Spacer(Modifier.height(4.dp))
                Text(vm.firebaseStatus.details, color = c.textSecondary, fontSize = 11.sp)
            }
        }

        // GitHub Release Updater
        item {
            NexoraCard(glow = true) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.SystemUpdate, contentDescription = null, tint = c.accent)
                    Text("In-App GitHub Updater", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(4.dp))
                Text("Source: github.com/${BuildConfig.GITHUB_REPO}", color = c.textMuted, fontSize = 11.sp)
                Text("Installed: v${BuildConfig.VERSION_NAME}", color = c.textSecondary, fontSize = 11.sp)
                if (upd.message.isNotBlank()) {
                    Spacer(Modifier.height(6.dp))
                    Text(upd.message, color = c.accentSoft, fontSize = 11.sp)
                }
                if (upd.downloading) {
                    Spacer(Modifier.height(6.dp))
                    LinearProgressIndicator(progress = { upd.progress }, color = c.accent, modifier = Modifier.fillMaxWidth())
                }
                upd.release?.let { rel ->
                    Spacer(Modifier.height(6.dp))
                    Text("Latest: ${rel.tagName} (${if (rel.isPreRelease) "pre-release" else "stable"})", color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    if (rel.notes.isNotBlank()) {
                        Text(rel.notes.take(280), color = c.textMuted, fontSize = 10.sp)
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { vm.checkForUpdates() },
                        enabled = !upd.checking,
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
                    ) { Text(if (upd.checking) "Checking…" else "Check Updates", fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    if (upd.release?.apkDownloadUrl != null && upd.downloadedApk == null) {
                        OutlinedButton(onClick = { vm.downloadAndVerifyUpdate() }, enabled = !upd.downloading) {
                            Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(15.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Download", fontSize = 12.sp)
                        }
                    }
                    if (upd.downloadedApk != null) {
                        Button(onClick = { vm.installVerifiedUpdate() }, colors = ButtonDefaults.buttonColors(containerColor = c.accentSoft, contentColor = Color(0xFF021A0A))) {
                            Text("Install APK", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Honest Platform Support Summary
        item {
            NexoraCard {
                Text("Platform Capabilities & Limitations", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(4.dp))
                Text("• Supported: Multi-profile WebView isolation (when WebView supports ProfileStore), 1×1 to 5+5 tiling, real OkHttp HTTP/HTTPS/SOCKS5 proxy tests with fail-closed guard, Android Keystore AES-256-GCM encryption, WorkManager automation, real Privacy Lab diagnostics, GitHub updater.", color = c.textSecondary, fontSize = 11.sp)
                Spacer(Modifier.height(4.dp))
                Text("• Limitations: Android WebView ProxyController applies process-wide (not different proxies simultaneously inside the same process). Desktop Chrome .crx extensions are unsupported. Deceptive fingerprint spoofing & ad-fraud automation are intentionally omitted.", color = c.textMuted, fontSize = 11.sp)
            }
        }
    }
}
