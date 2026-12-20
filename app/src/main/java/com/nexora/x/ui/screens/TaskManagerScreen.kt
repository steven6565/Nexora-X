package com.nexora.x.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.x.core.CompatibilityPresets
import com.nexora.x.core.TaskRunConfig
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme

@Composable
fun TaskManagerScreen(
    vm: NexoraViewModel,
    onOpenWorkspace: () -> Unit
) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val task by vm.taskState.collectAsState()
    val history by vm.taskHistory.collectAsState()
    val savedUrl by vm.savedTargetUrl.collectAsState()
    val localQaUrl by vm.localQaUrl.collectAsState()

    var taskName by remember { mutableStateOf(task.config.taskName) }
    var targetUrl by remember(savedUrl) { mutableStateOf(savedUrl) }
    var tabsText by remember { mutableStateOf(task.config.tabCount.toString()) }
    var concText by remember { mutableStateOf(task.config.maxConcurrent.toString()) }
    var durationText by remember { mutableStateOf(task.config.durationSeconds.toString()) }
    var intervalText by remember { mutableStateOf(task.config.refreshIntervalSeconds.toString()) }
    var maxIterText by remember { mutableStateOf(task.config.maxIterations.toString()) }
    var presetId by remember { mutableStateOf(task.config.presetId) }
    var authorized by remember { mutableStateOf(false) }

    var showStartDialog by remember { mutableStateOf(false) }
    var dialogTabs by remember { mutableStateOf("2") }

    val progress = if (task.config.maxIterations > 0) {
        (task.iteration.toFloat() / task.config.maxIterations.toFloat()).coerceIn(0f, 1f)
    } else 0f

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
                    Text("Task Manager", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("Controlled multi-tab QA runner for owned or authorized URLs", color = c.textSecondary, fontSize = 11.sp)
                }
                StatusPill(
                    text = task.statusLabel,
                    color = when {
                        task.running && !task.paused -> c.accent
                        task.paused -> c.warning
                        task.statusLabel == "COMPLETED" -> c.accentSoft
                        else -> c.textMuted
                    }
                )
            }
        }

        // Live Progress Card
        item {
            NexoraCard(glow = task.running) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Iteration ${task.iteration} / ${task.config.maxIterations}", color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    Text("${task.elapsedSeconds}s / ${task.config.durationSeconds}s", color = c.textSecondary, fontSize = 11.sp)
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress },
                    color = c.accent,
                    trackColor = c.border,
                    modifier = Modifier.fillMaxWidth().height(8.dp)
                )
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("✓ Loaded: ${task.successCount}", color = c.accent, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Text("✕ Failed: ${task.failCount}", color = c.danger, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.weight(1f))
                    Text("${task.config.tabCount} tabs", color = c.textMuted, fontSize = 11.sp)
                }
            }
        }

        // Task Configuration Form
        item {
            NexoraCard(glow = true) {
                SectionHeader("Task Configuration", "Minimum refresh interval enforced at ≥ 5s")
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(value = taskName, onValueChange = { taskName = it }, label = { Text("Task Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(value = targetUrl, onValueChange = { targetUrl = it }, label = { Text("Target URL") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { vm.saveTargetUrl(targetUrl) }, modifier = Modifier.height(50.dp)) {
                        Icon(Icons.Outlined.Save, contentDescription = "Save URL", modifier = Modifier.size(18.dp))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = {
                        if (localQaUrl != null) targetUrl = localQaUrl!!
                        else vm.startLocalQaServer()
                    }) {
                        Text(if (localQaUrl != null) "Use Local QA Server" else "Start Local QA Server", color = c.accent, fontSize = 11.sp)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = tabsText, onValueChange = { tabsText = it.filter(Char::isDigit) }, label = { Text("Tabs (1-10)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = concText, onValueChange = { concText = it.filter(Char::isDigit) }, label = { Text("Concurrent") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(6.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = durationText, onValueChange = { durationText = it.filter(Char::isDigit) }, label = { Text("Duration (s)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = intervalText, onValueChange = { intervalText = it.filter(Char::isDigit) }, label = { Text("Refresh (≥5s)") }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxIterText, onValueChange = { maxIterText = it.filter(Char::isDigit) }, label = { Text("Max Runs") }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Text("Compatibility Preset", color = c.textSecondary, fontSize = 11.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CompatibilityPresets.all.forEach { p ->
                        FilterChip(
                            selected = presetId == p.id,
                            onClick = { presetId = p.id },
                            label = { Text(p.label, fontSize = 10.sp) }
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = authorized,
                        onCheckedChange = { authorized = it },
                        colors = CheckboxDefaults.colors(checkedColor = c.accent, checkmarkColor = Color(0xFF001A09))
                    )
                    Text(
                        "I own or am explicitly authorized to test this target URL.",
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!task.running) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dialogTabs = tabsText.ifBlank { "2" }
                                showStartDialog = true
                            },
                            enabled = authorized,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Start Task", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = { if (task.paused) vm.resumeTaskRun() else vm.pauseTaskRun() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.warning, contentColor = Color(0xFF1A1000)),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(if (task.paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (task.paused) "Resume" else "Pause", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = { vm.stopTaskRun() }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Stop")
                        }
                    }
                }
            }
        }

        item {
            SectionHeader(
                title = "Task History (${history.size})",
                subtitle = "Verified navigation runs",
                trailing = {
                    TextButton(onClick = {
                        val path = vm.exportTaskReport()
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Nexora X Task Report", "Saved report: $path"))
                        vm.showBanner("Exported report to $path")
                    }) {
                        Icon(Icons.Outlined.FileDownload, contentDescription = null, tint = c.accent, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", color = c.accent, fontSize = 11.sp)
                    }
                }
            )
        }

        if (history.isEmpty()) {
            item { NexoraCard { Text("No completed task runs yet.", color = c.textMuted, fontSize = 12.sp) } }
        } else {
            items(history, key = { it.id }) { h ->
                NexoraCard(padding = 10.dp) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(h.taskName, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            Text("${h.tabCount} tabs • ${h.iterationsDone} iter • OK ${h.successCount} / Fail ${h.failCount}", color = c.accentSoft, fontSize = 10.sp)
                            Text(h.targetUrl, color = c.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusPill(text = h.status, color = if (h.status == "COMPLETED") c.accent else c.warning)
                    }
                }
            }
        }
    }

    if (showStartDialog) {
        AlertDialog(
            onDismissRequest = { showStartDialog = false },
            containerColor = c.cardElevated,
            title = { Text("Launch Browser Task", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("How many isolated browser tabs should be opened for this authorized QA run? (1–10)", color = c.textSecondary, fontSize = 12.sp)
                    OutlinedTextField(
                        value = dialogTabs,
                        onValueChange = { dialogTabs = it.filter(Char::isDigit) },
                        label = { Text("Number of Tabs") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Target: $targetUrl", color = c.accentSoft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val tabs = (dialogTabs.toIntOrNull() ?: 2).coerceIn(1, 10)
                        tabsText = tabs.toString()
                        val cfg = TaskRunConfig(
                            taskName = taskName,
                            targetUrl = targetUrl,
                            tabCount = tabs,
                            maxConcurrent = (concText.toIntOrNull() ?: tabs).coerceIn(1, tabs),
                            durationSeconds = (durationText.toIntOrNull() ?: 60),
                            refreshIntervalSeconds = (intervalText.toIntOrNull() ?: 15),
                            maxIterations = (maxIterText.toIntOrNull() ?: 5),
                            presetId = presetId,
                            authorizedConfirmed = true
                        )
                        showStartDialog = false
                        vm.startTaskRun(cfg)
                        onOpenWorkspace()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                ) { Text("Launch", fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showStartDialog = false }) { Text("Cancel", color = c.textSecondary) }
            }
        )
    }
}
