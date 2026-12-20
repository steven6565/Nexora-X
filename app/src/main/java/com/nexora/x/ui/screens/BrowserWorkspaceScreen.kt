package com.nexora.x.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.ConsoleMessage
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.ArrowForward
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.CloseFullscreen
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.OpenInFull
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.core.CountryCatalog
import com.nexora.x.core.TrackerBlocklist
import com.nexora.x.core.WorkspaceLayout
import com.nexora.x.database.BrowserProfileEntity
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import java.io.ByteArrayInputStream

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

    val darkCssEnabled = extensions.any { it.id == "dark-reader-css" && it.enabled }
    val cleanReaderEnabled = extensions.any { it.id == "cookie-notice-dim" && it.enabled }

    val openProfiles = openIds.mapNotNull { id -> profiles.firstOrNull { it.id == id } }
    val focusedProfile = focusedId?.let { id -> openProfiles.firstOrNull { it.id == id } }

    Column(modifier = Modifier.fillMaxSize().background(c.bg)) {
        // Workspace Control Strip (inspired by Bidnex 5+5 top bar)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgAlt)
                .border(0.8.dp, c.border)
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            StatusPill(
                text = "${openProfiles.size} LIVE",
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
            if (openProfiles.size > 2) {
                FilterChip(
                    selected = false,
                    onClick = { vm.suspendLowPrioritySessions() },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Memory, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Optimize RAM", fontSize = 10.sp)
                        }
                    }
                )
            }
            if (metrics.lowMemory) {
                StatusPill(text = "LOW RAM", color = c.danger)
            }
            // Quick button to launch additional profiles
            if (profiles.size > openProfiles.size) {
                FilterChip(
                    selected = false,
                    onClick = { vm.launchAllProfiles() },
                    label = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(13.dp))
                            Spacer(Modifier.width(3.dp))
                            Text("Open All", fontSize = 10.sp)
                        }
                    }
                )
            }
        }

        if (openProfiles.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                NexoraCard(glow = true, padding = 20.dp) {
                    Text("Multi-Screen Browser Workspace", color = c.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Open up to 10 real isolated WebView browser sessions in responsive 1×1, 1×2, 2×2, 3×2, or 5+5 tiling layouts.",
                        color = c.textSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Note: On Android, simultaneous active WebView engines are resource-aware. Use 'Optimize RAM' anytime on lower-memory devices.",
                        color = c.textMuted,
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (profiles.isNotEmpty()) {
                            Button(
                                onClick = { vm.launchAllProfiles() },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
                            ) { Text("Launch Profiles", fontWeight = FontWeight.Bold) }
                        }
                        Button(
                            onClick = onCreateProfile,
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentDim, contentColor = c.accent)
                        ) { Text("Create Profile") }
                    }
                }
            }
            return
        }

        // Single expanded full-screen tile OR responsive tiled grid (including 5+5!)
        if (focusedProfile != null) {
            val proxy = proxies.firstOrNull { it.id == focusedProfile.proxyId }
            RealBrowserTile(
                profile = focusedProfile,
                proxyCountryCode = proxy?.countryCode,
                proxyLabel = proxy?.let { "${it.host}:${it.port} (${it.status})" },
                proxyBlockedByGuard = prefs.failClosedProxy && proxy != null && proxy.status == "DEAD",
                httpsOnly = prefs.httpsOnly,
                trackerProtection = prefs.trackerProtection,
                blockThirdPartyCookies = prefs.blockThirdPartyCookies,
                darkCssEnabled = darkCssEnabled,
                cleanReaderEnabled = cleanReaderEnabled,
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
                WorkspaceLayout.TEN -> if (isLandscape) 5 else 2 // Exact 5+5 in landscape!
            }
            val rows = visible.chunked(cols)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                rows.forEach { rowProfiles ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        rowProfiles.forEach { p ->
                            val proxy = proxies.firstOrNull { it.id == p.proxyId }
                            RealBrowserTile(
                                profile = p,
                                proxyCountryCode = proxy?.countryCode,
                                proxyLabel = proxy?.let { "${it.host}:${it.port}" },
                                proxyBlockedByGuard = prefs.failClosedProxy && proxy != null && proxy.status == "DEAD",
                                httpsOnly = prefs.httpsOnly,
                                trackerProtection = prefs.trackerProtection,
                                blockThirdPartyCookies = prefs.blockThirdPartyCookies,
                                darkCssEnabled = darkCssEnabled,
                                cleanReaderEnabled = cleanReaderEnabled,
                                expanded = false,
                                compact = cols >= 3,
                                onToggleExpand = { vm.setFocusedProfile(p.id) },
                                onClose = { vm.stopProfile(p.id) },
                                vm = vm,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                            )
                        }
                        if (rowProfiles.size < cols) {
                            repeat(cols - rowProfiles.size) {
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(c.card.copy(alpha = 0.4f))
                                        .border(0.6.dp, c.border.copy(alpha = 0.5f), RoundedCornerShape(8.dp)),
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
private fun RealBrowserTile(
    profile: BrowserProfileEntity,
    proxyCountryCode: String?,
    proxyLabel: String?,
    proxyBlockedByGuard: Boolean,
    httpsOnly: Boolean,
    trackerProtection: Boolean,
    blockThirdPartyCookies: Boolean,
    darkCssEnabled: Boolean,
    cleanReaderEnabled: Boolean,
    expanded: Boolean,
    compact: Boolean,
    onToggleExpand: () -> Unit,
    onClose: () -> Unit,
    vm: NexoraViewModel,
    modifier: Modifier = Modifier
) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current

    var urlText by remember(profile.id) { mutableStateOf(profile.lastUrl.ifBlank { profile.homeUrl }) }
    var pageTitle by remember(profile.id) { mutableStateOf(profile.name) }
    var loadProgress by remember(profile.id) { mutableIntStateOf(0) }
    var desktopMode by remember(profile.id) { mutableStateOf(profile.desktopMode) }
    var zoomPercent by remember(profile.id) { mutableIntStateOf(profile.zoomPercent) }
    var webViewRef by remember(profile.id) { mutableStateOf<WebView?>(null) }
    var pageStartMs by remember(profile.id) { mutableStateOf(0L) }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(c.card)
            .border(1.dp, c.borderGlow, RoundedCornerShape(8.dp))
    ) {
        // Tile title bar matching Bidnex 5+5 screenshot header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(c.bgAlt)
                .padding(horizontal = 6.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (proxyBlockedByGuard) c.danger else c.accent))
            Text(
                text = profile.name,
                color = c.textPrimary,
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (!proxyCountryCode.isNullOrBlank()) {
                Text(CountryCatalog.flagEmoji(proxyCountryCode), fontSize = if (compact) 10.sp else 12.sp)
            }
            if (!compact && proxyLabel != null) {
                Text(proxyLabel, color = c.accentSoft, fontSize = 9.sp, maxLines = 1)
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
                    .padding(horizontal = 4.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = { webViewRef?.goBack() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ArrowBack, contentDescription = "Back", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { webViewRef?.goForward() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.ArrowForward, contentDescription = "Forward", tint = c.textSecondary, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { webViewRef?.reload() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Reload", tint = c.accent, modifier = Modifier.size(16.dp))
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .background(c.bg)
                        .border(0.8.dp, c.border, RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 5.dp)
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
                            val safe = if (httpsOnly && target.startsWith("http://", true)) "https://" + target.substring(7) else target
                            urlText = safe
                            webViewRef?.loadUrl(safe)
                        }),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                IconButton(onClick = {
                    desktopMode = !desktopMode
                    webViewRef?.apply {
                        settings.userAgentString = if (desktopMode) {
                            "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
                        } else null
                        settings.useWideViewPort = desktopMode
                        reload()
                    }
                }, modifier = Modifier.size(28.dp)) {
                    Icon(
                        if (desktopMode) Icons.Outlined.DesktopWindows else Icons.Outlined.Smartphone,
                        contentDescription = "Desktop/Mobile",
                        tint = if (desktopMode) c.accent else c.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = {
                    zoomPercent = (zoomPercent + 15).coerceAtMost(200)
                    webViewRef?.settings?.textZoom = zoomPercent
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Outlined.ZoomIn, contentDescription = "Zoom in", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = {
                    zoomPercent = (zoomPercent - 15).coerceAtLeast(60)
                    webViewRef?.settings?.textZoom = zoomPercent
                }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Outlined.ZoomOut, contentDescription = "Zoom out", tint = c.textSecondary, modifier = Modifier.size(15.dp))
                }
                IconButton(onClick = { vm.addBookmark(profile.id, pageTitle, urlText) }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Outlined.BookmarkAdd, contentDescription = "Bookmark", tint = c.accentSoft, modifier = Modifier.size(15.dp))
                }
            }
        }

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                color = c.accent,
                trackColor = c.bg,
                modifier = Modifier.fillMaxWidth().height(2.dp)
            )
        }

        // Fail-closed proxy guard block view
        if (proxyBlockedByGuard) {
            Box(
                modifier = Modifier.fillMaxSize().background(c.bg).padding(12.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("PROXY DEAD — BLOCKED", color = c.danger, fontSize = if (compact) 9.sp else 13.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "Fail-closed guard prevented direct connection fallback.",
                        color = c.textMuted,
                        fontSize = if (compact) 8.sp else 11.sp
                    )
                }
            }
            return@Column
        }

        // Real isolated Android WebView engine
        AndroidView(
            factory = { context ->
                WebView(context).apply {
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
                    settings.useWideViewPort = true
                    settings.textZoom = zoomPercent
                    settings.allowFileAccess = false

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
                        }.onFailure {
                            vm.showBanner("Download error: ${it.message}")
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            loadProgress = newProgress
                        }
                        override fun onReceivedTitle(view: WebView?, title: String?) {
                            if (!title.isNullOrBlank()) pageTitle = title
                        }
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                vm.metricsMonitor.recordConsoleError(
                                    profile.name,
                                    consoleMessage.message().orEmpty(),
                                    consoleMessage.lineNumber()
                                )
                            }
                            return super.onConsoleMessage(consoleMessage)
                        }
                    }

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            if (trackerProtection) {
                                val host = request?.url?.host
                                if (TrackerBlocklist.isTrackerHost(host)) {
                                    vm.incrementTrackerBlocked()
                                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                                }
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val target = request?.url?.toString() ?: return false
                            if (httpsOnly && target.startsWith("http://", true)) {
                                val upgraded = "https://" + target.substring(7)
                                view?.loadUrl(upgraded)
                                return true
                            }
                            return false
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            pageStartMs = System.currentTimeMillis()
                            if (!url.isNullOrBlank()) urlText = url
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            if (pageStartMs > 0L) {
                                vm.metricsMonitor.recordPageLoadTime(System.currentTimeMillis() - pageStartMs)
                            }
                            if (!url.isNullOrBlank()) {
                                urlText = url
                                vm.recordUrlVisited(profile.id, profile.name, pageTitle, url)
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
                    loadUrl(if (httpsOnly && initial.startsWith("http://", true)) "https://" + initial.substring(7) else initial)
                    webViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .clickable { if (!expanded) onToggleExpand() }
        )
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
