package com.nexora.x.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nexora.x.core.CountryCatalog
import com.nexora.x.database.BrowserProfileEntity
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.GlobalOperationsMap
import com.nexora.x.ui.components.HealthRadialGauge
import com.nexora.x.ui.components.MetricKpiCard
import com.nexora.x.ui.components.NexoraCard
import com.nexora.x.ui.components.NexoraLogoMark
import com.nexora.x.ui.components.SectionHeader
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.theme.NexoraTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AnimatedSplashOverlay() {
    val c = NexoraTheme.colors
    val pulse = rememberInfiniteTransition(label = "splash")
    val scale by pulse.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale"
    )
    val alpha by pulse.animateFloat(
        initialValue = 0.65f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "alpha"
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(modifier = Modifier.scale(scale).alpha(alpha)) {
                NexoraLogoMark(size = 96.dp)
            }
            Spacer(Modifier.height(18.dp))
            Text("NEXORA X", color = c.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 4.sp)
            Spacer(Modifier.height(6.dp))
            Text("PRIVATE OPERATIONS • v1.1.0", color = c.accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 2.sp)
        }
    }
}

@Composable
fun DashboardScreen(
    vm: NexoraViewModel,
    searchQuery: String,
    isWide: Boolean,
    onNavigate: (String) -> Unit
) {
    val c = NexoraTheme.colors
    val profiles by vm.profiles.collectAsState()
    val proxies by vm.proxies.collectAsState()
    val metrics by vm.metrics.collectAsState()
    val cpuHist by vm.cpuHistory.collectAsState()
    val ramHist by vm.ramHistory.collectAsState()
    val health by vm.healthScore.collectAsState()
    val activities by vm.activities.collectAsState()
    val prefs by vm.prefs.collectAsState()
    val trackersBlocked by vm.trackersBlockedCount.collectAsState()
    val keystoreReady by vm.keystoreReady.collectAsState()
    val caps by vm.engineCapabilities.collectAsState()

    val runningCount = profiles.count { it.status == "RUNNING" }
    val liveProxies = proxies.count { it.status == "LIVE" }
    val filteredProfiles = profiles.filter {
        searchQuery.isBlank() || it.name.contains(searchQuery, true) || it.groupName.contains(searchQuery, true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Operations Overview", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Live device metrics • ${if (vm.firebaseStatus.configured) "Firebase Ready" else "Local Encrypted Mode"}",
                        color = c.textSecondary,
                        fontSize = 11.sp
                    )
                }
                StatusPill(
                    text = if (keystoreReady) "AES-256" else "STD",
                    color = if (keystoreReady) c.accent else c.warning
                )
            }
        }

        // 6 Real KPI Cards
        item {
            val cols = if (isWide) 3 else 2
            val kpis = listOf(
                Triple("Profiles", "${profiles.size}", "${profiles.count { it.status == "IDLE" }} idle") to Icons.Outlined.Tab,
                Triple("Running", "$runningCount", "Active workspace") to Icons.Outlined.PlayArrow,
                Triple("Proxies LIVE", "$liveProxies / ${proxies.size}", if (proxies.isEmpty()) "Direct mode" else "${(liveProxies * 100 / proxies.size)}% healthy") to Icons.Outlined.Public,
                Triple("Health Score", "${health.score}%", health.label) to Icons.Outlined.Security,
                Triple("App CPU", String.format("%.1f%%", metrics.cpuPercent), "Live proc delta") to Icons.Outlined.Speed,
                Triple("RAM Used", String.format("%.1f/%.1fG", metrics.deviceUsedRamGb, metrics.deviceTotalRamGb), String.format("App %.0f MB", metrics.appRamMb)) to Icons.Outlined.Memory
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                kpis.chunked(cols).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowItems.forEachIndexed { _, (triple, icon) ->
                            val spark = when (triple.first) {
                                "App CPU" -> cpuHist
                                "RAM Used" -> ramHist
                                else -> emptyList()
                            }
                            val accent = when {
                                triple.first == "Proxies LIVE" && proxies.isNotEmpty() && liveProxies == 0 -> c.danger
                                triple.first == "Health Score" && health.score < 50 -> c.warning
                                else -> c.accent
                            }
                            MetricKpiCard(
                                title = triple.first,
                                value = triple.second,
                                subtitle = triple.third,
                                icon = icon,
                                sparkValues = spark,
                                accentColor = accent,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowItems.size < cols) {
                            repeat(cols - rowItems.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                }
            }
        }

        // Global Map + Quick Actions (side-by-side on wide/landscape screens)
        item {
            if (isWide) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    NexoraCard(modifier = Modifier.weight(1.45f), glow = true) {
                        SectionHeader("Global Operations Map", "Verified proxy endpoints only")
                        Spacer(Modifier.height(10.dp))
                        GlobalOperationsMap(proxies = proxies)
                    }
                    QuickActionsCard(
                        modifier = Modifier.weight(1f),
                        keystoreReady = keystoreReady,
                        httpsOnly = prefs.httpsOnly,
                        trackersBlocked = trackersBlocked,
                        onToggleHttps = { vm.setHttpsOnly(it) },
                        onNavigate = onNavigate,
                        onBackup = { vm.createBackupNow() },
                        onLaunchAll = {
                            vm.launchAllProfiles()
                            onNavigate("workspace")
                        }
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    NexoraCard(glow = true) {
                        SectionHeader("Global Operations Map", "Verified proxy endpoints only")
                        Spacer(Modifier.height(10.dp))
                        GlobalOperationsMap(proxies = proxies)
                    }
                    QuickActionsCard(
                        keystoreReady = keystoreReady,
                        httpsOnly = prefs.httpsOnly,
                        trackersBlocked = trackersBlocked,
                        onToggleHttps = { vm.setHttpsOnly(it) },
                        onNavigate = onNavigate,
                        onBackup = { vm.createBackupNow() },
                        onLaunchAll = {
                            vm.launchAllProfiles()
                            onNavigate("workspace")
                        }
                    )
                }
            }
        }

        // Connection Health Breakdown
        item {
            NexoraCard {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    HealthRadialGauge(score = health.score, label = health.label, size = 96.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Connection & Privacy Health", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        if (health.factors.isEmpty()) {
                            Text("All core privacy protections and proxy checks look optimal.", color = c.accentSoft, fontSize = 12.sp)
                        } else {
                            health.factors.take(3).forEach {
                                Text("• $it", color = c.textSecondary, fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // Active Profiles Table
        item {
            SectionHeader(
                title = "Browser Profiles (${filteredProfiles.size})",
                subtitle = "$runningCount running • tap Launch to open in workspace",
                trailing = {
                    TextButton(onClick = { onNavigate("profiles") }) {
                        Text("View All", color = c.accent, fontSize = 12.sp)
                    }
                }
            )
        }

        if (filteredProfiles.isEmpty()) {
            item {
                NexoraCard {
                    Text("No profiles created yet.", color = c.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(4.dp))
                    Text("Create your first isolated browser profile to start organizing sessions, bookmarks, and proxies.", color = c.textMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = { onNavigate("profiles") },
                        colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
                    ) {
                        Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            items(filteredProfiles.take(6), key = { it.id }) { profile ->
                val proxy = proxies.firstOrNull { it.id == profile.proxyId }
                NexoraCard(padding = 10.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(9.dp))
                                .background(c.accentDim)
                                .border(1.dp, c.borderGlow, RoundedCornerShape(9.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(profile.name.take(1).uppercase(), color = c.accent, fontWeight = FontWeight.Bold)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(profile.name, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            val proxyText = proxy?.let { "${CountryCatalog.flagEmoji(it.countryCode)} ${it.host}:${it.port}" } ?: "Direct Local"
                            Text("${profile.groupName} • $proxyText", color = c.textMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        StatusPill(
                            text = profile.status,
                            color = when (profile.status) {
                                "RUNNING" -> c.accent
                                "SUSPENDED" -> c.warning
                                else -> c.textMuted
                            }
                        )
                        Button(
                            onClick = {
                                vm.launchProfileInWorkspace(profile)
                                onNavigate("workspace")
                            },
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = c.accentDim, contentColor = c.accent),
                            modifier = Modifier.height(32.dp)
                        ) {
                            Text("Launch", fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Recent Activity
        item {
            Spacer(Modifier.height(4.dp))
            SectionHeader("Recent Activity", "Real local events recorded by Nexora X")
        }
        if (activities.isEmpty()) {
            item {
                NexoraCard(padding = 12.dp) {
                    Text("No events recorded yet.", color = c.textMuted, fontSize = 12.sp)
                }
            }
        } else {
            items(activities.take(8), key = { it.id }) { ev ->
                val fmt = remember { SimpleDateFormat("HH:mm:ss", Locale.US) }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(8.dp))
                        .background(c.card)
                        .border(0.8.dp, c.border, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "[${ev.category}] ${ev.message}",
                        color = c.textSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(fmt.format(Date(ev.timestamp)), color = c.textMuted, fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickActionsCard(
    modifier: Modifier = Modifier,
    keystoreReady: Boolean,
    httpsOnly: Boolean,
    trackersBlocked: Int,
    onToggleHttps: (Boolean) -> Unit,
    onNavigate: (String) -> Unit,
    onBackup: () -> Unit,
    onLaunchAll: () -> Unit
) {
    val c = NexoraTheme.colors
    NexoraCard(modifier = modifier, glow = true) {
        SectionHeader("Quick Actions", "$trackersBlocked tracker request(s) blocked")
        Spacer(Modifier.height(8.dp))
        val actions = listOf(
            Triple("New Browser Profile", "Create isolated session", Icons.Outlined.Add) to { onNavigate("profiles") },
            Triple("Connect Proxy", "Add & verify HTTP/SOCKS5", Icons.Outlined.Public) to { onNavigate("proxies") },
            Triple("5+5 Browser Workspace", "Tile real browser sessions", Icons.Outlined.GridView) to onLaunchAll,
            Triple("Run Privacy Diagnostics", "Live Canvas/WebGL/WebRTC", Icons.Outlined.Security) to { onNavigate("privacy") },
            Triple("Automation Lab", "Schedules & WorkManager", Icons.Outlined.AutoAwesome) to { onNavigate("automation") },
            Triple("Encrypted Backup", "Save local Keystore archive", Icons.Outlined.Backup) to onBackup
        )
        actions.forEach { (meta, action) ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .clickable { action() }
                    .padding(horizontal = 6.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(c.accentDim),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(meta.third, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(meta.first, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(meta.second, color = c.textMuted, fontSize = 10.sp)
                }
                Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(18.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(c.accentDim)
                .border(0.8.dp, c.borderGlow, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Lock, contentDescription = null, tint = c.accent, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Column {
                    Text("HTTPS-Only Mode", color = c.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                    Text(if (keystoreReady) "Keystore AES-256 active" else "Standard storage", color = c.textMuted, fontSize = 9.sp)
                }
            }
            Switch(
                checked = httpsOnly,
                onCheckedChange = onToggleHttps,
                colors = SwitchDefaults.colors(checkedThumbColor = c.bg, checkedTrackColor = c.accent)
            )
        }
    }
}

@Composable
fun ProfilesScreen(
    vm: NexoraViewModel,
    searchQuery: String,
    onOpenWorkspace: () -> Unit
) {
    val c = NexoraTheme.colors
    val profiles by vm.profiles.collectAsState()
    val proxies by vm.proxies.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    val history by vm.browserHistory.collectAsState()
    val caps by vm.engineCapabilities.collectAsState()

    var showDialog by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<BrowserProfileEntity?>(null) }
    var selectedGroup by remember { mutableStateOf("All") }
    var tabIndex by remember { mutableStateOf(0) } // 0=Profiles, 1=Bookmarks, 2=History

    val groups = listOf("All") + profiles.map { it.groupName }.distinct()
    val filtered = profiles.filter {
        (selectedGroup == "All" || it.groupName == selectedGroup) &&
            (searchQuery.isBlank() || it.name.contains(searchQuery, true) || it.tags.contains(searchQuery, true) || it.notes.contains(searchQuery, true))
    }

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
                    Text("Browser Profiles", color = c.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (caps.multiProfileSupported) "Genuine WebView ProfileStore isolation active"
                        else "Standard WebView isolation fallback",
                        color = if (caps.multiProfileSupported) c.accentSoft else c.warning,
                        fontSize = 11.sp
                    )
                }
                Button(
                    onClick = { editing = null; showDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("New", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Profiles (${profiles.size})", "Bookmarks (${bookmarks.size})", "History (${history.size})").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = tabIndex == idx,
                        onClick = { tabIndex = idx },
                        label = { Text(label, fontSize = 11.sp) }
                    )
                }
            }
        }

        if (tabIndex == 0) {
            item {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    groups.forEach { g ->
                        FilterChip(
                            selected = selectedGroup == g,
                            onClick = { selectedGroup = g },
                            label = { Text(g, fontSize = 11.sp) }
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    NexoraCard {
                        Text("No matching browser profiles.", color = c.textPrimary, fontWeight = FontWeight.SemiBold)
                        Spacer(Modifier.height(4.dp))
                        Text("Tap 'New' to create an isolated profile with its own cookies, storage, bookmarks, and optional proxy.", color = c.textMuted, fontSize = 12.sp)
                    }
                }
            } else {
                items(filtered, key = { it.id }) { profile ->
                    val proxy = proxies.firstOrNull { it.id == profile.proxyId }
                    NexoraCard(glow = profile.status == "RUNNING") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(profile.name, color = c.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                                    StatusPill(
                                        text = profile.status,
                                        color = if (profile.status == "RUNNING") c.accent else c.textMuted
                                    )
                                }
                                Spacer(Modifier.height(3.dp))
                                Text("Group: ${profile.groupName} • Store: ${profile.webProfileKey}", color = c.textMuted, fontSize = 10.sp)
                                Text(
                                    proxy?.let { "Proxy: ${CountryCatalog.flagEmoji(it.countryCode)} ${it.protocol}://${it.host}:${it.port} (${it.status})" }
                                        ?: "Proxy: Direct Local Connection",
                                    color = c.textSecondary,
                                    fontSize = 11.sp
                                )
                                if (profile.tags.isNotBlank()) {
                                    Text("Tags: ${profile.tags}", color = c.accentSoft, fontSize = 10.sp)
                                }
                                if (profile.notes.isNotBlank()) {
                                    Text(profile.notes, color = c.textMuted, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    vm.launchProfileInWorkspace(profile)
                                    onOpenWorkspace()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(34.dp)
                            ) {
                                Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (profile.status == "RUNNING") "Resume" else "Start", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                            if (profile.status == "RUNNING") {
                                OutlinedButton(
                                    onClick = { vm.stopProfile(profile.id) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.height(34.dp)
                                ) {
                                    Icon(Icons.Outlined.Stop, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Stop", fontSize = 11.sp)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            IconButton(onClick = { editing = profile; showDialog = true }) {
                                Icon(Icons.Outlined.Edit, contentDescription = "Edit", tint = c.textSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { vm.cloneProfile(profile) }) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = "Clone", tint = c.accentSoft, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { vm.deleteProfile(profile) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = "Delete", tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else if (tabIndex == 1) {
            if (bookmarks.isEmpty()) {
                item { NexoraCard { Text("No bookmarks saved yet. Tap the bookmark icon in the browser workspace.", color = c.textMuted, fontSize = 12.sp) } }
            } else {
                items(bookmarks, key = { it.id }) { bm ->
                    NexoraCard(padding = 10.dp) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(bm.title, color = c.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(bm.url, color = c.accentSoft, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { vm.deleteBookmark(bm) }) {
                                Icon(Icons.Outlined.Delete, contentDescription = null, tint = c.danger, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = { vm.clearAllBrowserHistory() }) {
                        Text("Clear History", color = c.danger, fontSize = 12.sp)
                    }
                }
            }
            if (history.isEmpty()) {
                item { NexoraCard { Text("Browsing history is empty.", color = c.textMuted, fontSize = 12.sp) } }
            } else {
                items(history, key = { it.id }) { h ->
                    NexoraCard(padding = 10.dp) {
                        Text(h.title.ifBlank { h.url }, color = c.textPrimary, fontSize = 12.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${h.profileName} • ${h.url}", color = c.textMuted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }

    if (showDialog) {
        ProfileEditorDialog(
            initial = editing,
            proxies = proxies,
            onDismiss = { showDialog = false },
            onSave = { name, group, tags, notes, homeUrl, proxyId ->
                if (editing == null) {
                    vm.createProfile(name, group, tags, notes, homeUrl, proxyId)
                } else {
                    vm.updateProfile(
                        editing!!.copy(
                            name = name,
                            groupName = group,
                            tags = tags,
                            notes = notes,
                            homeUrl = homeUrl,
                            proxyId = proxyId
                        )
                    )
                }
                showDialog = false
            }
        )
    }
}

@Composable
private fun ProfileEditorDialog(
    initial: BrowserProfileEntity?,
    proxies: List<com.nexora.x.database.ProxyEntity>,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, Long?) -> Unit
) {
    val c = NexoraTheme.colors
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var group by remember { mutableStateOf(initial?.groupName ?: "General") }
    var tags by remember { mutableStateOf(initial?.tags ?: "") }
    var notes by remember { mutableStateOf(initial?.notes ?: "") }
    var homeUrl by remember { mutableStateOf(initial?.homeUrl ?: "https://example.com") }
    var selectedProxyId by remember { mutableStateOf(initial?.proxyId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = c.cardElevated,
        title = { Text(if (initial == null) "New Browser Profile" else "Edit Profile", color = c.textPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Profile Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = group, onValueChange = { group = it }, label = { Text("Group") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = homeUrl, onValueChange = { homeUrl = it }, label = { Text("Start URL") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tags, onValueChange = { tags = it }, label = { Text("Tags (comma separated)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, maxLines = 2, modifier = Modifier.fillMaxWidth())
                Text("Assigned Proxy", color = c.textSecondary, fontSize = 11.sp)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(selected = selectedProxyId == null, onClick = { selectedProxyId = null }, label = { Text("Direct", fontSize = 11.sp) })
                    proxies.forEach { p ->
                        FilterChip(
                            selected = selectedProxyId == p.id,
                            onClick = { selectedProxyId = p.id },
                            label = { Text("${p.host}:${p.port}", fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, group, tags, notes, homeUrl, selectedProxyId) },
                colors = ButtonDefaults.buttonColors(containerColor = c.accent, contentColor = Color(0xFF021A0A))
            ) { Text("Save", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = c.textSecondary) }
        }
    )
}
