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
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.ExpandLess
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.Stop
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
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

@Composable
fun BrowserWorkspaceScreen(
    vm: NexoraViewModel,
    isLandscape: Boolean,
    onCreateProfile: () -> Unit
) {
    val c = NexoraTheme.colors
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

    val darkCssEnabled = extensions.any { it.id == "dark-reader-css" && it.enabled }
    val cleanReaderEnabled = extensions.any { it.id == "cookie-notice-dim" && it.enabled }
    val openProfiles = openIds.mapNotNull { id -> profiles.firstOrNull { it.id == id } }
    val focusedProfile = focusedId?.let { id -> openProfiles.firstOrNull { it.id == id } }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // Compact Workspace Toolbar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgAlt)
                .border(0.6.dp, c.border)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = "${openProfiles.size} OPEN",
                color = if (openProfiles.isNotEmpty()) c.accent else c.textMuted
            )
            WorkspaceLayout.entries.forEach { mode ->
                FilterChip(
                    selected = focusedProfile == null && layout == mode,
                    onClick = {
                        vm.setFocusedProfile(null)
                        vm.setWorkspaceLayout(mode)
                    },
                    label = { Text(mode.label, fontSize = 10.sp) }
                )
            }
            if (openProfiles.isNotEmpty()) {
                FilterChip(
                    selected = false,
                    onClick = { vm.triggerSyncRefresh() },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Sync Refresh", fontSize = 10.sp)
                        }
                    }
                )
                FilterChip(
                    selected = false,
                    onClick = { vm.stopAllSessions() },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Stop, contentDescription = null, tint = c.danger, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Stop All", color = c.danger, fontSize = 10.sp)
                        }
                    }
                )
            }
            if (openProfiles.size > 2) {
                FilterChip(
                    selected = false,
                    onClick = { vm.suspendLowPrioritySessions() },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("RAM Guard", fontSize = 10.sp)
                        }
                    }
                )
            }
            if (metrics.lowMemory) {
                StatusPill(text = "LOW RAM", color = c.danger)
            }
        }

        if (openProfiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                NexoraCard(glow = true, padding = 20.dp) {
                    Text("Multi-Browser Workspace (v1.2)", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Accurate 7-state lifecycle (INITIALIZING → LOADING → CONNECTED → COMPLETED / TIMEOUT / FAILED / STOPPED), SSL strict protection, exponential backoff retry, and live collapsible diagnostics beneath every tile.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (profiles.isNotEmpty()) {
                            Button(
                                onClick = { vm.launchAllProfiles() },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09))
                            ) { Text("Open Profiles", fontWeight = FontWeight.Bold) }
                        }
                        OutlinedButton(onClick = onCreateProfile) { Text("Create Profile") }
                    }
                }
            }
            return
        }

        if (focusedProfile != null) {
            val proxy = proxies.firstOrNull { it.id == focusedProfile.proxyId }
            RealBrowserTileV12(
                profile = focusedProfile,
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
                expanded = true,
                compact = false,
                onToggleExpand = { vm.setFocusedProfile(null) },
                onClose = { vm.stopProfile(focusedProfile.id) },
                vm = vm,
                modifier = Modifier.fillMaxSize().padding(4.dp)
            )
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
                modifier = Modifier.fillMaxSize().padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowProfiles ->
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowProfiles.forEach { p ->
                            val proxy = proxies.firstOrNull { it.id == p.proxyId }
                            RealBrowserTileV12(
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
                                expanded = false,
                                compact = cols >= 3,
                                onToggleExpand = { vm.setFocusedProfile(p.id) },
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
                                        .background(c.card.copy(alpha = 0.35f))
                                        .border(0.6.dp, c.border.copy(alpha = 0.4f), RoundedCornerShape(8.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text("Slot", color = c.textMuted, fontSize = 10.sp)
                                }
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
private fun RealBrowserTileV12(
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
    expanded: Boolean,
    compact: Boolean,
    onToggleExpand: () -> Unit,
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
    var httpStatusCode by remember(profile.id) { mutableStateOf<Int?>(null) }
    var loadErrorText by remember(profile.id) { mutableStateOf("") }
    var lastLoadMs by remember(profile.id) { mutableLongStateOf(0L) }
    var pageStartMs by remember(profile.id) { mutableLongStateOf(0L) }
    var lastRefreshTs by remember(profile.id) { mutableLongStateOf(0L) }
    var retryAttempt by remember(profile.id) { mutableIntStateOf(0) }
    var diagSnapshot by remember(profile.id) { mutableStateOf<Map<String, String>>(emptyMap()) }
    var webViewRef by remember(profile.id) { mutableStateOf<WebView?>(null) }
    val sessionStartTs = remember(profile.id) { System.currentTimeMillis() }

    // Navigation timeout watchdog (25s) prevents stuck "LOADING" forever
    LaunchedEffect(sessionState, pageStartMs) {
        if (sessionState == BrowserSessionState.LOADING || sessionState == BrowserSessionState.CONNECTED) {
            delay(25_000L)
            if (sessionState == BrowserSessionState.LOADING || sessionState == BrowserSessionState.CONNECTED) {
                sessionState = BrowserSessionState.TIMEOUT
                loadErrorText = "Navigation exceeded 25s timeout."
                webViewRef?.stopLoading()
                vm.recordTileNavigationOutcome(false, urlText)
            }
        }
    }

    // Controlled exponential backoff retry on TIMEOUT
    LaunchedEffect(sessionState, retryAttempt) {
        if (sessionState == BrowserSessionState.TIMEOUT && !paused && RetryPolicy.shouldRetry(retryAttempt)) {
            val waitMs = RetryPolicy.backoffMillis(retryAttempt)
            loadErrorText = "Timeout — retrying in ${waitMs / 1000}s (${retryAttempt + 1}/${RetryPolicy.MAX_AUTO_RETRIES})"
            delay(waitMs)
            retryAttempt++
            sessionState = BrowserSessionState.LOADING
            pageStartMs = System.currentTimeMillis()
            webViewRef?.reload()
        }
    }

    // Synchronized refresh signal from Task Manager / toolbar
    LaunchedEffect(syncSignal) {
        if (syncSignal > 0L && !paused && !proxyBlockedByGuard) {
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
            .clip(RoundedCornerShape(9.dp))
            .background(c.card)
            .border(1.dp, if (sessionState == BrowserSessionState.COMPLETED) c.borderGlow else c.border, RoundedCornerShape(9.dp))
    ) {
        // Compact header bar with ACCURATE verified status indicator
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgAlt)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (proxyBlockedByGuard) c.danger else stateColor))
            Text(
                text = profile.name,
                color = c.textPrimary,
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (paused) "PAUSED" else sessionState.label,
                color = if (paused) c.warning else stateColor,
                fontSize = if (compact) 7.sp else 9.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            if (!proxyCountryCode.isNullOrBlank()) {
                Text(CountryCatalog.flagEmoji(proxyCountryCode), fontSize = if (compact) 10.sp else 12.sp)
            }
            if (!compact) {
                Icon(
                    if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = "Pause/Resume",
                    tint = c.textSecondary,
                    modifier = Modifier.size(15.dp).clickable {
                        paused = !paused
                        if (paused) {
                            webViewRef?.onPause()
                            sessionState = BrowserSessionState.STOPPED
                        } else {
                            webViewRef?.onResume()
                            sessionState = BrowserSessionState.LOADING
                            webViewRef?.reload()
                        }
                    }
                )
            }
            Icon(
                if (expanded) Icons.Outlined.CloseFullscreen else Icons.Outlined.OpenInFull,
                contentDescription = "Expand",
                tint = c.accent,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp).clickable { onToggleExpand() }
            )
            Icon(
                Icons.Outlined.Close,
                contentDescription = "Close",
                tint = c.textMuted,
                modifier = Modifier.size(if (compact) 14.dp else 16.dp).clickable { onClose() }
            )
        }

        // Address bar & controls
        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.cardElevated)
                    .padding(horizontal = 4.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowForward, contentDescription = "Forward", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = {
                    retryAttempt = 0
                    loadErrorText = ""
                    lastRefreshTs = System.currentTimeMillis()
                    sessionState = BrowserSessionState.LOADING
                    webViewRef?.reload()
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload", tint = c.accent, modifier = Modifier.size(15.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.bg)
                        .border(0.8.dp, c.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 7.dp, vertical = 4.dp)
                ) {
                    BasicTextField(
                        value = urlText,
                        onValueChange = { urlText = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.textPrimary, fontSize = 11.sp),
                        cursorBrush = SolidColor(c.accent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = {
                            val target = vm.normalizeUrl(urlText)
                            val safe = if (httpsOnly && !UrlSafety.isLocalhost(target) && target.startsWith("http://", true)) {
                                "https://" + target.substring(7)
                            } else target
                            urlText = safe
                            retryAttempt = 0
                            loadErrorText = ""
                            sessionState = BrowserSessionState.LOADING
                            webViewRef?.loadUrl(safe)
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.apply {
                        settings.userAgentString = if (desktopMode) preset.testUserAgent ?: CompatibilityPresets.byId("windows_desktop").testUserAgent else null
                        settings.useWideViewPort = desktopMode
                        reload()
                    }
                }, modifier = Modifier.size(26.dp)) {
                    Icon(
                        if (desktopMode) Icons.Outlined.DesktopWindows else Icons.Outlined.Smartphone,
                        contentDescription = "Mode",
                        tint = if (desktopMode) c.accent else c.textSecondary,
                        modifier = Modifier.size(15.dp)
                    )
                }
                IconButton(onClick = {
                    zoomPercent = (zoomPercent + 15).coerceAtMost(200)
                    webViewRef?.settings?.textZoom = zoomPercent
                }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = {
                    zoomPercent = (zoomPercent - 15).coerceAtLeast(60)
                    webViewRef?.settings?.textZoom = zoomPercent
                }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", tint = c.textSecondary, modifier = Modifier.size(14.dp))
                }
                IconButton(onClick = { vm.addBookmark(profile.id, pageTitle, urlText) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark", tint = c.accentSoft, modifier = Modifier.size(14.dp))
                }
            }
        }

        if (loadProgress in 1..99 && !paused) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = stateColor,
                trackColor = c.bg,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }

        // Main viewport area (WebView OR explicit error/blocked recovery card)
        Box(modifier = Modifier.weight(1f).fillMaxWidth().background(c.bg)) {
            if (proxyBlockedByGuard) {
                ErrorRecoveryOverlay(
                    title = "PROXY DEAD — BLOCKED",
                    detail = "Fail-closed guard prevented direct connection fallback.",
                    color = c.danger,
                    compact = compact,
                    onRetry = null
                )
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
                                        .setDestinationInExternalPublicDir(
                                            Environment.DIRECTORY_DOWNLOADS,
                                            URLUtil.guessFileName(url, contentDisposition, mimetype)
                                        )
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
                                    if (msg?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                        vm.metricsMonitor.recordConsoleError(profile.name, msg.message().orEmpty(), msg.lineNumber())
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
                                    loadErrorText = ""
                                    httpStatusCode = null
                                    sessionState = BrowserSessionState.LOADING
                                    if (!url.isNullOrBlank()) urlText = url
                                }

                                override fun onReceivedHttpError(view: WebView?, request: WebResourceRequest?, errorResponse: WebResourceResponse?) {
                                    if (request?.isForMainFrame == true) {
                                        httpStatusCode = errorResponse?.statusCode
                                        if ((errorResponse?.statusCode ?: 200) >= 400) {
                                            loadErrorText = "HTTP ${errorResponse?.statusCode}: ${errorResponse?.reasonPhrase}"
                                        }
                                    }
                                }

                                override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: WebResourceError?) {
                                    if (request?.isForMainFrame == true) {
                                        val desc = error?.description?.toString().orEmpty()
                                        sessionState = if (desc.contains("TIMED_OUT", true)) {
                                            BrowserSessionState.TIMEOUT
                                        } else {
                                            BrowserSessionState.FAILED
                                        }
                                        loadErrorText = desc.ifBlank { "Network error" }
                                        vm.recordTileNavigationOutcome(false, urlText)
                                    }
                                }

                                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                                    // Never ignore SSL errors
                                    handler?.cancel()
                                    sessionState = BrowserSessionState.FAILED
                                    loadErrorText = "SSL certificate rejected (${error?.primaryError ?: "error"})"
                                    vm.recordTileNavigationOutcome(false, urlText)
                                }

                                override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                                    sessionState = BrowserSessionState.FAILED
                                    loadErrorText = "Renderer stopped — tap Retry to recover."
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
                                    if (sessionState != BrowserSessionState.FAILED && sessionState != BrowserSessionState.TIMEOUT) {
                                        sessionState = BrowserSessionState.COMPLETED
                                        retryAttempt = 0
                                        if (httpStatusCode == null) httpStatusCode = 200
                                        vm.recordTileNavigationOutcome(true, urlText)
                                    }
                                    // Collect real live JS diagnostics
                                    view?.evaluateJavascript(PrivacyDiagnostics.WEB_DIAGNOSTIC_JS) { raw ->
                                        runCatching {
                                            val unquoted = JsonParser.parseString(raw).asString
                                            val obj = JsonParser.parseString(unquoted).asJsonObject
                                            diagSnapshot = obj.entrySet().associate { it.key to it.value.toString().trim('"') }
                                        }
                                    }
                                    if (darkCssEnabled) {
                                        view?.evaluateJavascript(
                                            "(function(){var s=document.createElement('style');s.innerHTML='html{filter:invert(0.92) hue-rotate(180deg)!important;} img,video{filter:invert(1) hue-rotate(180deg)!important;}';document.head.appendChild(s);})();",
                                            null
                                        )
                                    }
                                    if (cleanReaderEnabled) {
                                        view?.evaluateJavascript(
                                            "(function(){var s=document.createElement('style');s.innerHTML='[class*=cookie],[id*=cookie],[class*=consent]{display:none!important;}';document.head.appendChild(s);})();",
                                            null
                                        )
                                    }
                                }
                            }

                            val initial = vm.normalizeUrl(profile.lastUrl.ifBlank { profile.homeUrl })
                            val safeInit = if (httpsOnly && !UrlSafety.isLocalhost(initial) && initial.startsWith("http://", true)) {
                                "https://" + initial.substring(7)
                            } else initial
                            sessionState = BrowserSessionState.LOADING
                            pageStartMs = System.currentTimeMillis()
                            loadUrl(safeInit)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize().clickable { if (!expanded) onToggleExpand() }
                )

                // Visible recovery overlay on TIMEOUT / FAILED (prevents blank screen!)
                if (sessionState == BrowserSessionState.FAILED || sessionState == BrowserSessionState.TIMEOUT) {
                    ErrorRecoveryOverlay(
                        title = sessionState.label,
                        detail = loadErrorText.ifBlank { "Unable to load page." },
                        color = if (sessionState == BrowserSessionState.TIMEOUT) c.warning else c.danger,
                        compact = compact,
                        onRetry = {
                            retryAttempt = 0
                            loadErrorText = ""
                            sessionState = BrowserSessionState.LOADING
                            pageStartMs = System.currentTimeMillis()
                            webViewRef?.reload()
                        }
                    )
                }
            }
        }

        // Collapsible Live Diagnostics Panel directly beneath every browser tile
        if (!compact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(c.bgAlt)
                    .border(0.6.dp, c.border)
                    .clickable { showDiagnostics = !showDiagnostics }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "Live Diagnostics • ${profile.webProfileKey} • ${if (lastLoadMs > 0) "${lastLoadMs}ms" else "—"}",
                    color = c.accentSoft,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    if (showDiagnostics) Icons.Outlined.ExpandLess else Icons.Outlined.ExpandMore,
                    contentDescription = "Toggle diagnostics",
                    tint = c.accent,
                    modifier = Modifier.size(16.dp)
                )
            }
            AnimatedVisibility(visible = showDiagnostics) {
                val durSec = ((System.currentTimeMillis() - sessionStartTs) / 1000L)
                val tz = TimeZone.getDefault().id
                val lang = Locale.getDefault().toLanguageTag()
                val diagLines = listOf(
                    "Session ID" to profile.webProfileKey,
                    "Preset (selected)" to "${preset.label} (${preset.widthDp}×${preset.heightDp})",
                    "Actual Engine" to engineName,
                    "User-Agent" to (diagSnapshot["userAgent"] ?: "Loading…"),
                    "OS" to "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                    "Viewport / DPR" to "${diagSnapshot["screen"] ?: "—"} • DPR preset ${preset.pixelRatio}x",
                    "Canvas Hash" to (diagSnapshot["canvas"] ?: "Pending"),
                    "WebGL" to "${diagSnapshot["webglVendor"] ?: "—"} / ${diagSnapshot["webglRenderer"] ?: "—"}",
                    "Timezone / Lang" to "$tz • $lang",
                    "Status / HTTP" to "${sessionState.label} • HTTP ${httpStatusCode ?: "—"}",
                    "Load / App RAM" to "${lastLoadMs}ms • ${String.format(Locale.US, "%.1f MB", appRamMb)}",
                    "Cookie Isolation" to if (multiProfileActive) "ProfileStore isolated" else "Shared fallback",
                    "Proxy" to (proxyLabel ?: "Direct Local"),
                    "Last Refresh / Dur" to "${if (lastRefreshTs > 0) timeFmt.format(Date(lastRefreshTs)) else "Initial"} • ${durSec}s"
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bg)
                        .padding(8.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    diagLines.forEach { (k, v) ->
                        Text("$k: $v", color = c.textSecondary, fontSize = 9.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            val txt = diagLines.joinToString("\n") { "${it.first}: ${it.second}" }
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Nexora X Tile Diagnostics", txt))
                            vm.showBanner("Tile diagnostics copied")
                        },
                        modifier = Modifier.height(28.dp)
                    ) {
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
            webViewRef?.apply {
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }
}

@Composable
private fun ErrorRecoveryOverlay(
    title: String,
    detail: String,
    color: Color,
    compact: Boolean,
    onRetry: (() -> Unit)?
) {
    val c = NexoraTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg.copy(alpha = 0.94f))
            .padding(10.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Text(title, color = color, fontSize = if (compact) 9.sp else 13.sp, fontWeight = FontWeight.Bold)
            Text(detail, color = c.textMuted, fontSize = if (compact) 8.sp else 11.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
            if (onRetry != null) {
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF001A09)),
                    modifier = Modifier.height(if (compact) 26.dp else 32.dp)
                ) {
                    Text("Retry", fontSize = if (compact) 9.sp else 11.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
