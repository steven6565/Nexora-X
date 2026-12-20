package com.nexora.x.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color as AndroidColor
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Environment
import android.webkit.ConsoleMessage
import android.webkit.RenderProcessGoneDetail
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.gson.JsonParser
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.core.BrowserSessionState
import com.nexora.x.core.CompatibilityPresets
import com.nexora.x.core.CountryCatalog
import com.nexora.x.core.DomCompletionVerifier
import com.nexora.x.core.RetryPolicy
import com.nexora.x.core.TrackerBlocklist
import com.nexora.x.core.UrlSafety
import com.nexora.x.core.WorkspaceLayout
import com.nexora.x.database.BrowserProfileEntity
import com.nexora.x.privacy.PrivacyDiagnostics
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Nexora X v1.3.0 — Chrome-style full-size tabbed browser workspace (default),
 * with lazy single-active WebView rendering to prevent OOM crashes and an optional Grid Overview toggle.
 */
@Composable
fun BrowserWorkspaceScreen(
    vm: NexoraViewModel,
    isLandscape: Boolean,
    onCreateProfile: () -> Unit
) {
    val c = NexoraTheme.colors
    val haptic = LocalHapticFeedback.current
    val profiles by vm.profiles.collectAsState()
    val proxies by vm.proxies.collectAsState()
    val openIds by vm.openProfileIds.collectAsState()
    val focusedId by vm.focusedProfileId.collectAsState()
    val layout by vm.workspaceLayout.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val extensions by vm.extensions.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val caps by vm.engineCapabilities.collectAsState()
    val presetId by vm.workspacePresetId.collectAsState()
    val syncSignal by vm.syncRefreshSignal.collectAsState()
    val lastClosed by vm.lastClosedSessionIds.collectAsState()

    val darkCssEnabled = extensions.any { it.id == "dark-reader-css" && it.enabled }
    val cleanReaderEnabled = extensions.any { it.id == "cookie-notice-dim" && it.enabled }
    val openProfiles = openIds.mapNotNull { id -> profiles.firstOrNull { it.id == id } }

    var gridOverview by rememberSaveable { mutableStateOf(false) }
    var fullScreen by rememberSaveable { mutableStateOf(false) }
    var showTabSearch by rememberSaveable { mutableStateOf(false) }
    var tabQuery by rememberSaveable { mutableStateOf("") }

    // Default active tab in Chrome-style mode
    val activeProfile = focusedId?.let { id -> openProfiles.firstOrNull { it.id == id } } ?: openProfiles.firstOrNull()
    val displayedTabs = if (tabQuery.isBlank()) openProfiles else openProfiles.filter {
        it.name.contains(tabQuery, true) || it.lastUrl.contains(tabQuery, true)
    }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // Chrome-style horizontally scrollable TOP TAB BAR
        if (!fullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgAlt)
                    .border(0.6.dp, c.border)
                    .padding(horizontal = 6.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                // Total open tab counter badge
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.accentDim)
                        .border(1.dp, c.borderGlow, RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Text("${openProfiles.size}", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                }

                // Horizontally scrollable tab chips
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    displayedTabs.forEach { tab ->
                        val isActive = !gridOverview && activeProfile?.id == tab.id
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (isActive) c.cardElevated else c.card)
                                .border(
                                    width = if (isActive) 1.1.dp else 0.7.dp,
                                    color = if (isActive) c.borderGlow else c.border,
                                    shape = RoundedCornerShape(9.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    gridOverview = false
                                    vm.setFocusedProfile(tab.id)
                                }
                                .padding(horizontal = 8.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            // Favicon initial circle
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(if (isActive) c.accent else c.border),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    tab.name.take(1).uppercase(),
                                    color = if (isActive) Color(0xFF001A09) else c.textPrimary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                            Text(
                                text = tab.name,
                                color = if (isActive) c.textPrimary else c.textSecondary,
                                fontSize = 11.sp,
                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Close tab",
                                tint = c.textMuted,
                                modifier = Modifier
                                    .size(13.dp)
                                    .clickable { vm.stopProfile(tab.id) }
                            )
                        }
                    }
                }

                // Add New Tab button
                IconButton(
                    onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        gridOverview = false
                        vm.addNewBrowserTab()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "New Tab", tint = c.accent, modifier = Modifier.size(19.dp))
                }
                IconButton(
                    onClick = { showTabSearch = !showTabSearch },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search tabs", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(
                    onClick = { gridOverview = !gridOverview },
                    modifier = Modifier.size(26.dp)
                ) {
                    Icon(
                        if (gridOverview) Icons.Outlined.Tab else Icons.Outlined.GridView,
                        contentDescription = "Toggle Grid",
                        tint = if (gridOverview) c.accent else c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                if (openProfiles.isNotEmpty()) {
                    IconButton(onClick = { vm.stopAllSessions() }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Outlined.Stop, contentDescription = "Close all tabs", tint = c.danger, modifier = Modifier.size(16.dp))
                    }
                } else if (lastClosed.isNotEmpty()) {
                    IconButton(onClick = { vm.restoreLastSession() }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Outlined.Restore, contentDescription = "Restore session", tint = c.accent, modifier = Modifier.size(17.dp))
                    }
                }
            }

            AnimatedVisibility(visible = showTabSearch) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.card)
                        .border(0.6.dp, c.border)
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(6.dp))
                    BasicTextField(
                        value = tabQuery,
                        onValueChange = { tabQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.textPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.weight(1f)
                    )
                    if (tabQuery.isNotEmpty()) {
                        Icon(Icons.Outlined.Close, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(15.dp).clickable { tabQuery = "" })
                    }
                }
            }

            if (gridOverview) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bgAlt)
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WorkspaceLayout.entries.forEach { mode ->
                        FilterChip(
                            selected = layout == mode,
                            onClick = { vm.setWorkspaceLayout(mode) },
                            label = { Text(mode.label, fontSize = 10.sp) }
                        )
                    }
                    FilterChip(
                        selected = false,
                        onClick = { vm.triggerSyncRefresh() },
                        label = { Text("Sync Refresh", fontSize = 10.sp) }
                    )
                    if (metrics.lowMemory) StatusPill(text = "LOW RAM", color = c.danger)
                }
            }
        }

        if (openProfiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                NexoraCard(glow = true, padding = 20.dp) {
                    Text("Chrome-Style Browser Workspace", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "One full-size browser visible by default with instant top tab switching, lazy single-tab WebView rendering (low RAM), verified DOM completion checks, and optional Grid Overview.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { vm.addNewBrowserTab() },
                            colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("New Tab", fontWeight = FontWeight.Bold)
                        }
                        if (lastClosed.isNotEmpty()) {
                            OutlinedButton(onClick = { vm.restoreLastSession() }) { Text("Restore") }
                        } else if (profiles.isNotEmpty()) {
                            OutlinedButton(onClick = { vm.launchProfileInWorkspace(profiles.first()) }) { Text("Open Saved") }
                        } else {
                            OutlinedButton(onClick = onCreateProfile) { Text("Create Profile") }
                        }
                    }
                }
            }
            return
        }

        if (!gridOverview && activeProfile != null) {
            val animMs = if (prefs.reducedMotion) 0 else 150
            AnimatedContent(
                targetState = activeProfile.id,
                transitionSpec = { fadeIn(tween(animMs)) togetherWith fadeOut(tween(animMs)) },
                label = "activeTab",
                modifier = Modifier.weight(1f).fillMaxWidth()
            ) { tabId ->
                val tab = openProfiles.firstOrNull { it.id == tabId } ?: activeProfile
                val proxy = proxies.firstOrNull { it.id == tab.proxyId }
                VerifiedBrowserPane(
                    profile = tab,
                    proxyCountryCode = proxy?.countryCode,
                    proxyLabel = proxy?.let { "${it.host}:${it.port}" },
                    proxyBlockedByGuard = prefs.failClosedProxy && proxy != null && proxy.status == "DEAD",
                    httpsOnly = prefs.httpsOnly,
                    trackerProtection = prefs.trackerProtection,
                    blockThirdPartyCookies = prefs.blockThirdPartyCookies,
                    darkCssEnabled = darkCssEnabled,
                    cleanReaderEnabled = cleanReaderEnabled,
                    presetId = presetId,
                    engineName = "${caps.webViewPackage} (${caps.webViewVersion})",
                    multiProfileActive = caps.multiProfileSupported,
                    appRamMb = metrics.appRamMb,
                    syncSignal = syncSignal,
                    fullScreen = fullScreen,
                    compact = false,
                    onToggleFullScreen = { fullScreen = !fullScreen },
                    onClose = { vm.stopProfile(tab.id) },
                    vm = vm,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            val visible = openProfiles.take(layout.maxSlots)
            val cols = when (layout) {
                WorkspaceLayout.SINGLE -> 1
                WorkspaceLayout.DUAL -> if (isLandscape) 2 else 1
                WorkspaceLayout.QUAD -> 2
                WorkspaceLayout.SIX -> if (isLandscape) 3 else 2
                WorkspaceLayout.TEN -> if (isLandscape) 5 else 2
            }
            val rows = visible.chunked(cols)
            Column(
                modifier = Modifier.weight(1f).fillMaxWidth().padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowProfiles ->
                    Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        rowProfiles.forEach { p ->
                            val proxy = proxies.firstOrNull { it.id == p.proxyId }
                            VerifiedBrowserPane(
                                profile = p,
                                proxyCountryCode = proxy?.countryCode,
                                proxyLabel = proxy?.let { "${it.host}:${it.port}" },
                                proxyBlockedByGuard = prefs.failClosedProxy && proxy != null && proxy.status == "DEAD",
                                httpsOnly = prefs.httpsOnly,
                                trackerProtection = prefs.trackerProtection,
                                blockThirdPartyCookies = prefs.blockThirdPartyCookies,
                                darkCssEnabled = darkCssEnabled,
                                cleanReaderEnabled = cleanReaderEnabled,
                                presetId = presetId,
                                engineName = "${caps.webViewPackage} (${caps.webViewVersion})",
                                multiProfileActive = caps.multiProfileSupported,
                                appRamMb = metrics.appRamMb,
                                syncSignal = syncSignal,
                                fullScreen = false,
                                compact = cols >= 3,
                                onToggleFullScreen = {
                                    gridOverview = false
                                    vm.setFocusedProfile(p.id)
                                },
                                onClose = { vm.stopProfile(p.id) },
                                vm = vm,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                        if (rowProfiles.size < cols) {
                            repeat(cols - rowProfiles.size) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.card.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) { Text("Empty", color = c.textMuted, fontSize = 10.sp) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun VerifiedBrowserPane(
    profile: BrowserProfileEntity,
    proxyCountryCode: String?,
    proxyLabel: String?,
    proxyBlockedByGuard: Boolean,
    httpsOnly: Boolean,
    trackerProtection: Boolean,
    blockThirdPartyCookies: Boolean,
    darkCssEnabled: Boolean,
    cleanReaderEnabled: Boolean,
    presetId: String,
    engineName: String,
    multiProfileActive: Boolean,
    appRamMb: Float,
    syncSignal: Long,
    fullScreen: Boolean,
    compact: Boolean,
    onToggleFullScreen: () -> Unit,
    onClose: () -> Unit,
    vm: NexoraViewModel,
    modifier: Modifier = Modifier
) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val preset = CompatibilityPresets.byId(presetId)
    val timeFmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }

    var urlText by remember(profile.id) { mutableStateOf(profile.lastUrl.ifBlank { profile.homeUrl }) }
    var pageTitle by remember(profile.id) { mutableStateOf(profile.name) }
    var loadProgress by remember(profile.id) { mutableIntStateOf(0) }
    var desktopMode by remember(profile.id) { mutableStateOf(preset.isDesktop || profile.desktopMode) }
    var zoomPercent by remember(profile.id) { mutableIntStateOf(profile.zoomPercent) }
    var paused by remember(profile.id) { mutableStateOf(false) }
    var showDiagnostics by remember(profile.id) { mutableStateOf(false) }

    var sessionState by remember(profile.id) { mutableStateOf(BrowserSessionState.INITIALIZING) }
    var hadMainError by remember(profile.id) { mutableStateOf(false) }
    var httpStatusCode by remember(profile.id) { mutableStateOf<Int?>(null) }
    var loadErrorText by remember(profile.id) { mutableStateOf("") }
    var lastLoadMs by remember(profile.id) { mutableLongStateOf(0L) }
    var pageStartMs by remember(profile.id) { mutableLongStateOf(0L) }
    var lastRefreshTs by remember(profile.id) { mutableLongStateOf(0L) }
    var retryAttempt by remember(profile.id) { mutableIntStateOf(0) }
    var diagSnapshot by remember(profile.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var webViewRef by remember(profile.id) { mutableStateOf<WebView?>(null) }
    val sessionStartTs = remember(profile.id) { System.currentTimeMillis() }

    // 25s Timeout Watchdog
    LaunchedEffect(sessionState, pageStartMs) {
        if (sessionState == BrowserSessionState.LOADING || sessionState == BrowserSessionState.CONNECTED) {
            delay(25_000L)
            if (sessionState == BrowserSessionState.LOADING || sessionState == BrowserSessionState.CONNECTED) {
                hadMainError = true
                sessionState = BrowserSessionState.TIMEOUT
                loadErrorText = "Navigation timed out after 25s."
                webViewRef?.stopLoading()
                vm.recordResourceFailure(profile.name, urlText, "ERR_TIMED_OUT (25s watchdog)")
                vm.recordTileNavigationOutcome(false, urlText)
            }
        }
    }

    // Controlled exponential backoff retry
    LaunchedEffect(sessionState, retryAttempt) {
        if (sessionState == BrowserSessionState.TIMEOUT && !paused && RetryPolicy.shouldRetry(retryAttempt)) {
            val waitMs = RetryPolicy.backoffMillis(retryAttempt)
            delay(waitMs)
            retryAttempt++
            hadMainError = false
            sessionState = BrowserSessionState.LOADING
            pageStartMs = System.currentTimeMillis()
            webViewRef?.reload()
        }
    }

    LaunchedEffect(syncSignal) {
        if (syncSignal > 0L && !paused && !proxyBlockedByGuard) {
            hadMainError = false
            lastRefreshTs = System.currentTimeMillis()
            sessionState = BrowserSessionState.LOADING
            pageStartMs = System.currentTimeMillis()
            loadErrorText = ""
            webViewRef?.reload()
        }
    }

    val stateColor = when (sessionState) {
        BrowserSessionState.COMPLETED -> c.accent
        BrowserSessionState.CONNECTED -> c.accentSoft
        BrowserSessionState.LOADING, BrowserSessionState.INITIALIZING -> c.info
        BrowserSessionState.TIMEOUT -> c.warning
        BrowserSessionState.FAILED -> c.danger
        BrowserSessionState.STOPPED -> c.textMuted
    }

    Column(
        modifier = modifier
            .background(c.card)
            .border(if (compact) 0.8.dp else 0.dp, c.border)
    ) {
        // Redesigned Compact Toolbar
        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.cardElevated)
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.textSecondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Forward", tint = c.textSecondary, modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = {
                    retryAttempt = 0
                    hadMainError = false
                    loadErrorText = ""
                    lastRefreshTs = System.currentTimeMillis()
                    sessionState = BrowserSessionState.LOADING
                    pageStartMs = System.currentTimeMillis()
                    webViewRef?.reload()
                }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload", tint = c.accent, modifier = Modifier.size(17.dp))
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.bg)
                        .border(0.9.dp, if (sessionState == BrowserSessionState.COMPLETED) c.borderGlow else c.border, RoundedCornerShape(10.dp))
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (proxyBlockedByGuard) c.danger else stateColor))
                    BasicTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.textPrimary, fontSize = 12.sp),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val target = vm.normalizeUrl(urlText)
                            val safe = if (httpsOnly && !UrlSafety.isLocalhost(target) && target.startsWith("http://", true)) {
                                "https://" + target.substring(7)
                            } else target
                            urlText = safe
                            retryAttempt = 0
                            hadMainError = false
                            loadErrorText = ""
                            sessionState = BrowserSessionState.LOADING
                            pageStartMs = System.currentTimeMillis()
                            webViewRef?.loadUrl(safe)
                        }),
                        modifier = Modifier.weight(1f)
                    )
                    if (!proxyCountryCode.isNullOrBlank()) {
                        Text(CountryCatalog.flagEmoji(proxyCountryCode), fontSize = 11.sp)
                    }
                }
                IconButton(onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.apply {
                        settings.userAgentString = if (desktopMode) preset.testUserAgent ?: CompatibilityPresets.byId("windows_desktop").testUserAgent else null
                        settings.useWideViewPort = desktopMode
                        reload()
                    }
                }, modifier = Modifier.size(28.dp)) {
                    Icon(if (desktopMode) Icons.Outlined.DesktopWindows else Icons.Outlined.Smartphone, contentDescription = "Mode", tint = if (desktopMode) c.accent else c.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { vm.addBookmark(profile.id, pageTitle, urlText) }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark", tint = c.accentSoft, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = onToggleFullScreen, modifier = Modifier.size(28.dp)) {
                    Icon(if (fullScreen) Icons.Outlined.CloseFullscreen else Icons.Outlined.OpenInFull, contentDescription = "Fullscreen", tint = c.accent, modifier = Modifier.size(16.dp))
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().background(c.bgAlt).padding(horizontal = 5.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(stateColor))
                Text(profile.name, color = c.textPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold, maxLines = 1, modifier = Modifier.weight(1f))
                Text(sessionState.label, color = stateColor, fontSize = 7.sp, fontWeight = FontWeight.Bold)
                Icon(Icons.Outlined.OpenInFull, contentDescription = "Open", tint = c.accent, modifier = Modifier.size(13.dp).clickable { onToggleFullScreen() })
                Icon(Icons.Outlined.Close, contentDescription = "Close", tint = c.textMuted, modifier = Modifier.size(13.dp).clickable { onClose() })
            }
        }

        if (loadProgress in 1..99 && !paused) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = stateColor,
                trackColor = c.bg,
                modifier = Modifier.fillMaxWidth().height(2.5.dp)
            )
        }

        // Main Browser Viewport
        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(c.bg)) {
            if (proxyBlockedByGuard) {
                PaneErrorOverlay("PROXY DEAD — BLOCKED", "Fail-closed guard prevented direct connection fallback.", c.danger, compact, null)
            } else {
                AndroidView(
                    factory = { context ->
                        WebView(context).apply {
                            setBackgroundColor(AndroidColor.BLACK)
                            BrowserEngineManager.applyProfileIsolation(this, profile.webProfileKey)
                            val cm = BrowserEngineManager.cookieManagerFor(profile.webProfileKey)
                            cm.setAcceptCookie(true)
                            cm.setAcceptThirdPartyCookies(this, !blockThirdPartyCookies)

                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.databaseEnabled = true
                            settings.setSupportZoom(true)
                            settings.builtInZoomControls = true
                            settings.displayZoomControls = false
                            settings.loadWithOverviewMode = true
                            settings.useWideViewPort = desktopMode
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                            settings.textZoom = zoomPercent
                            settings.allowFileAccess = false
                            if (desktopMode && preset.testUserAgent != null) {
                                settings.userAgentString = preset.testUserAgent
                            }

                            setDownloadListener { url, userAgent, contentDisposition, mimetype, _ ->
                                runCatching {
                                    val req = DownloadManager.Request(Uri.parse(url))
                                        .setMimeType(mimetype)
                                        .addRequestHeader("User-Agent", userAgent)
                                        .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                        .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, URLUtil.guessFileName(url, contentDisposition, mimetype))
                                    val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                                    dm.enqueue(req)
                                    vm.showBanner("Download started")
                                }
                            }

                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    loadProgress = newProgress
                                    if (newProgress in 15..95 && sessionState == BrowserSessionState.LOADING) {
                                        sessionState = BrowserSessionState.CONNECTED
                                    }
                                }
                                override fun onReceivedTitle(view: WebView?, title: String?) {
                                    if (!title.isNullOrBlank()) pageTitle = title
                                }
                                override fun onConsoleMessage(msg: ConsoleMessage?): Boolean {
                                    val text = msg?.message().orEmpty()
                                    if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        vm.metricsMonitor.recordConsoleError(profile.name, text, msg.lineNumber())
                                        if (text.contains("Content Security Policy", true) || text.contains("Refused to", true)) {
                                            vm.recordResourceFailure(profile.name, urlText, text)
                                        }
                                    }
                                    return super.onConsoleMessage(msg)
                                }
                            }

                            webViewClient = object : WebViewClient() {
                                override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                                    if (trackerProtection && TrackerBlocklist.isTrackerHost(request?.url?.host)) {
                                        vm.incrementTrackerBlocked()
                                        return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                    }
                                    return super.shouldInterceptRequest(view, request)
                                }

                                override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                    val target = request?.url?.toString() ?: return false
                                    if (httpsOnly && !UrlSafety.isLocalhost(target) && target.startsWith("http://", true)) {
                                        view?.loadUrl("https://" + target.substring(7))
                                        return true
                                    }
                                    return false
                                }

                                override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                    pageStartMs = System.currentTimeMillis()
                                    hadMainError = false
                                    loadErrorText = ""
                                    httpStatusCode = null
                                    sessionState = BrowserSessionState.LOADING
                                    if (!url.isNullOrBlank()) urlText = url
                                }

                                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                                    val code = errorResponse?.statusCode
                                    val rUrl = request?.url?.toString().orEmpty()
                                    if (request?.isForMainFrame == true) {
                                        httpStatusCode = code
                                        if ((code ?: 200) >= 400) {
                                            hadMainError = true
                                            loadErrorText = "HTTP $code: ${errorResponse?.reasonPhrase}"
                                        }
                                    }
                                    if ((code ?: 200) >= 400) {
                                        vm.recordResourceFailure(profile.name, rUrl, "HTTP $code", code)
                                    }
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    val desc = error?.description?.toString().orEmpty().ifBlank { "Network error" }
                                    val rUrl = request?.url?.toString().orEmpty()
                                    vm.recordResourceFailure(profile.name, rUrl, desc)
                                    if (request?.isForMainFrame == true) {
                                        hadMainError = true
                                        sessionState = if (desc.contains("TIMED_OUT", true)) BrowserSessionState.TIMEOUT else BrowserSessionState.FAILED
                                        loadErrorText = desc
                                        vm.recordTileNavigationOutcome(false, urlText)
                                    }
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                    handler?.cancel()
                                    hadMainError = true
                                    val reason = "SSL certificate error (${error?.primaryError ?: "rejected"})"
                                    sessionState = BrowserSessionState.FAILED
                                    loadErrorText = reason
                                    vm.recordResourceFailure(profile.name, urlText, reason)
                                    vm.recordTileNavigationOutcome(false, urlText)
                                }

                                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                    hadMainError = true
                                    sessionState = BrowserSessionState.FAILED
                                    loadErrorText = "WebView renderer stopped — tap Retry to recover."
                                    vm.recordResourceFailure(profile.name, urlText, loadErrorText)
                                    return true
                                }

                                override fun onPageFinished(view: WebView?, url: String?) {
                                    val elapsed = if (pageStartMs > 0L) (System.currentTimeMillis() - pageStartMs).coerceAtLeast(1L) else 0L
                                    lastLoadMs = elapsed
                                    vm.metricsMonitor.recordPageLoadTime(elapsed)
                                    if (!url.isNullOrBlank()) {
                                        urlText = url
                                        vm.recordUrlVisited(profile.id, profile.name, pageTitle, url)
                                    }

                                    // Verify REAL DOM text rendered before reporting COMPLETED!
                                    view?.evaluateJavascript("(document.body ? (document.body.innerText||'').trim().length : 0)") { lenRaw ->
                                        val len = lenRaw?.trim()?.toIntOrNull() ?: 0
                                        val ok = DomCompletionVerifier.isVerifiedComplete(httpStatusCode, hadMainError, len)
                                        if (ok) {
                                            sessionState = BrowserSessionState.COMPLETED
                                            retryAttempt = 0
                                            if (httpStatusCode == null) httpStatusCode = 200
                                            vm.recordTileNavigationOutcome(true, urlText)
                                        } else if (sessionState != BrowserSessionState.TIMEOUT) {
                                            sessionState = BrowserSessionState.FAILED
                                            if (loadErrorText.isBlank()) loadErrorText = "Blank page detected (0 rendered text bytes)"
                                            vm.recordTileNavigationOutcome(false, urlText)
                                        }
                                    }

                                    view?.evaluateJavascript(PrivacyDiagnostics.WEB_DIAGNOSTIC_JS) { raw ->
                                        runCatching {
                                            val unquoted = JsonParser.parseString(raw).asString
                                            val obj = JsonParser.parseString(unquoted).asJsonObject
                                            diagSnapshot = obj.entrySet().associate { it.key to it.value.toString().trim('"') }
                                        }
                                    }
                                    if (darkCssEnabled) {
                                        view?.evaluateJavascript("(function(){var s=document.createElement('style');s.innerHTML='html{filter:invert(0.92) hue-rotate(180deg)!important;} img,video{filter:invert(1) hue-rotate(180deg)!important;}';document.head.appendChild(s);})();", null)
                                    }
                                    if (cleanReaderEnabled) {
                                        view?.evaluateJavascript("(function(){var s=document.createElement('style');s.innerHTML='[class*=cookie],[id*=cookie],[class*=consent]{display:none!important;}';document.head.appendChild(s);})();", null)
                                    }
                                }
                            }

                            val initial = vm.normalizeUrl(profile.lastUrl.ifBlank { profile.homeUrl })
                            val safeInit = if (httpsOnly && !UrlSafety.isLocalhost(initial) && initial.startsWith("http://", true)) "https://" + initial.substring(7) else initial
                            sessionState = BrowserSessionState.LOADING
                            pageStartMs = System.currentTimeMillis()
                            loadUrl(safeInit)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                if (sessionState == BrowserSessionState.FAILED || sessionState == BrowserSessionState.TIMEOUT) {
                    PaneErrorOverlay(
                        title = sessionState.label,
                        detail = loadErrorText.ifBlank { "Unable to load page." },
                        color = if (sessionState == BrowserSessionState.TIMEOUT) c.warning else c.danger,
                        compact = compact,
                        onRetry = {
                            retryAttempt = 0
                            hadMainError = false
                            loadErrorText = ""
                            sessionState = BrowserSessionState.LOADING
                            pageStartMs = System.currentTimeMillis()
                            webViewRef?.reload()
                        }
                    )
                }
            }
        }

        // Expandable Live Diagnostics Bar beneath the currently active browser
        if (!compact && !fullScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgAlt)
                    .border(0.6.dp, c.border)
                    .clickable { showDiagnostics = !showDiagnostics }
                    .padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.weight(1f)) {
                    StatusPill(text = sessionState.label, color = stateColor)
                    Text(
                        "${profile.webProfileKey} • HTTP ${httpStatusCode ?: "—"} • ${if (lastLoadMs > 0) "${lastLoadMs}ms" else "—"}",
                        color = c.textSecondary,
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(
                        if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                        contentDescription = "Pause/Resume",
                        tint = c.textSecondary,
                        modifier = Modifier.size(16.dp).clickable {
                            paused = !paused
                            if (paused) { webViewRef?.onPause(); sessionState = BrowserSessionState.STOPPED }
                            else { webViewRef?.onResume(); sessionState = BrowserSessionState.LOADING; webViewRef?.reload() }
                        }
                    )
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", tint = c.textSecondary, modifier = Modifier.size(16.dp).clickable {
                        zoomPercent = (zoomPercent - 15).coerceAtLeast(60); webViewRef?.settings?.textZoom = zoomPercent
                    })
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", tint = c.textSecondary, modifier = Modifier.size(16.dp).clickable {
                        zoomPercent = (zoomPercent + 15).coerceAtMost(200); webViewRef?.settings?.textZoom = zoomPercent
                    })
                    Icon(if (showDiagnostics) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore, contentDescription = "Diagnostics", tint = c.accent, modifier = Modifier.size(18.dp))
                }
            }
            AnimatedVisibility(visible = showDiagnostics) {
                val durSec = ((System.currentTimeMillis() - sessionStartTs) / 1000L)
                val diagLines = listOf(
                    "Session ID" to profile.webProfileKey,
                    "Actual Engine" to engineName,
                    "User-Agent" to (diagSnapshot["userAgent"] ?: "Loading…"),
                    "Compatibility Preset" to "${preset.label} (${preset.widthDp}×${preset.heightDp})",
                    "OS" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    "Viewport / DPR" to "${diagSnapshot["screen"] ?: "—"} • Preset DPR ${preset.pixelRatio}x",
                    "Canvas Hash" to (diagSnapshot["canvas"] ?: "Pending"),
                    "WebGL" to "${diagSnapshot["webglVendor"] ?: "—"} / ${diagSnapshot["webglRenderer"] ?: "—"}",
                    "Timezone / Lang" to "${TimeZone.getDefault().id} • ${Locale.getDefault().toLanguageTag()}",
                    "Connection / HTTP" to "${sessionState.label} • HTTP ${httpStatusCode ?: "—"}",
                    "Load Time / Session" to "${lastLoadMs}ms • ${durSec}s",
                    "Last Refresh / RAM" to "${if (lastRefreshTs > 0) timeFmt.format(Date(lastRefreshTs)) else "Initial"} • ${String.format(Locale.US, "%.1f MB", appRamMb)}",
                    "Cookie Isolation" to if (multiProfileActive) "ProfileStore isolated" else "Shared fallback",
                    "Proxy" to (proxyLabel ?: "Direct Local")
                )
                Column(
                    modifier = Modifier.fillMaxWidth().background(c.bg).padding(8.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    diagLines.forEach { (k, v) ->
                        Text("$k: $v", color = c.textSecondary, fontSize = 10.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = {
                        val txt = diagLines.joinToString("\n") { "${it.first}: ${it.second}" }
                        val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Nexora X Diagnostics", txt))
                        vm.showBanner("Diagnostics copied")
                    }, modifier = Modifier.height(30.dp)) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(13.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copy Diagnostics", fontSize = 10.sp)
                    }
                }
            }
        }
    }

    DisposableEffect(profile.id) {
        onDispose {
            webViewRef?.apply { stopLoading(); destroy() }
            webViewRef = null
        }
    }
}

@Composable
private fun PaneErrorOverlay(title: String, detail: String, color: Color, compact: Boolean, onRetry: (() -> Unit)?) {
    val c = NexoraTheme.colors
    Box(
        modifier = Modifier.fillMaxSize().background(c.bg.copy(alpha = 0.94f)).padding(12.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, color = color, fontSize = if (compact) 10.sp else 14.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = c.textMuted, fontSize = if (compact) 8.sp else 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09)),
                    modifier = Modifier.height(if (compact) 26.dp else 34.dp)
                ) { Text("Retry", fontSize = if (compact) 9.sp else 12.sp, fontWeight = FontWeight.Bold) }
            }
        }
    }
}
