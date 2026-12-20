package com.nexora.x

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.PlaylistPlay
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Cookie
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Http
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModelProvider
import com.nexora.x.ui.NexoraViewModel
import com.nexora.x.ui.components.NexoraLogoMark
import com.nexora.x.ui.components.StatusPill
import com.nexora.x.ui.screens.AnimatedSplashOverlay
import com.nexora.x.ui.screens.AutomationLabScreen
import com.nexora.x.ui.screens.BrowserWorkspaceScreen
import com.nexora.x.ui.screens.CompatibilityLabScreen
import com.nexora.x.ui.screens.CookiesStorageScreen
import com.nexora.x.ui.screens.DashboardScreen
import com.nexora.x.ui.screens.ExtensionsScreen
import com.nexora.x.ui.screens.InteractionLabScreen
import com.nexora.x.ui.screens.PerformanceScreen
import com.nexora.x.ui.screens.PrivacyLabScreen
import com.nexora.x.ui.screens.ProfilesScreen
import com.nexora.x.ui.screens.ProxyCenterScreen
import com.nexora.x.ui.screens.SettingsScreen
import com.nexora.x.ui.screens.TaskManagerScreen
import com.nexora.x.ui.screens.WebsiteDebuggerScreen
import com.nexora.x.ui.screens.WebsiteQaScreen
import com.nexora.x.ui.theme.NexoraTheme
import com.nexora.x.ui.theme.NexoraXTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class NavDestination(val route: String, val label: String, val icon: ImageVector)

private val AllDestinations = listOf(
    NavDestination("dashboard", "Overview", Icons.Outlined.Dashboard),
    NavDestination("profiles", "Profiles", Icons.Outlined.Tab),
    NavDestination("proxies", "Proxies", Icons.Outlined.Public),
    NavDestination("workspace", "Browser", Icons.Outlined.GridView),
    NavDestination("tasks", "Tasks", Icons.AutoMirrored.Outlined.PlaylistPlay),
    NavDestination("interact", "Interact Lab", Icons.Outlined.TouchApp),
    NavDestination("debugger", "Debugger", Icons.Outlined.BugReport),
    NavDestination("automation", "Automation", Icons.Outlined.AutoAwesome),
    NavDestination("compat", "Compat Lab", Icons.Outlined.Devices),
    NavDestination("qa", "Request QA", Icons.Outlined.Http),
    NavDestination("privacy", "Privacy Lab", Icons.Outlined.Security),
    NavDestination("cookies", "Cookies", Icons.Outlined.Cookie),
    NavDestination("extensions", "Extensions", Icons.Outlined.Extension),
    NavDestination("performance", "Performance", Icons.Outlined.Speed),
    NavDestination("settings", "Settings", Icons.Outlined.Settings)
)

private val BottomDestinations = AllDestinations.take(5)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        runCatching { enableEdgeToEdge() }

        val vm = ViewModelProvider(
            this,
            ViewModelProvider.AndroidViewModelFactory.getInstance(application)
        )[NexoraViewModel::class.java]

        setContent {
            val prefs by vm.prefs.collectAsState()
            NexoraXTheme(darkTheme = prefs.darkTheme) {
                NexoraAppShell(vm)
            }
        }
    }
}

@Composable
private fun NexoraAppShell(vm: NexoraViewModel) {
    val c = NexoraTheme.colors
    val ctx = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val cfg = LocalConfiguration.current
    val isLandscape = cfg.orientation == Configuration.ORIENTATION_LANDSCAPE
    val isWide = cfg.screenWidthDp >= 600

    val prefs by vm.prefs.collectAsState()
    val lastCrash by vm.lastCrash.collectAsState()

    var showSplash by rememberSaveable { mutableStateOf(true) }
    var currentRoute by rememberSaveable { mutableStateOf("dashboard") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showNotifications by remember { mutableStateOf(false) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val banner by vm.statusBanner.collectAsState()
    val activities by vm.activities.collectAsState()

    LaunchedEffect(Unit) {
        delay(if (prefs.reducedMotion) 250L else 850L)
        showSplash = false
    }

    LaunchedEffect(banner) {
        if (banner.isNotBlank()) {
            snackbarHostState.showSnackbar(banner)
            vm.clearBanner()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = c.bgAlt,
                modifier = Modifier.width(276.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxHeight()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                        .verticalScroll(rememberScrollState())
                        .padding(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        NexoraLogoMark(size = 40.dp)
                        Column {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("NEXORA X", color = c.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold)
                                StatusPill(text = "v1.3", color = c.accent, dot = false)
                            }
                            Text("OLED Operations Suite", color = c.textMuted, fontSize = 10.sp)
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    AllDestinations.forEach { dest ->
                        val selected = currentRoute == dest.route
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) c.accentDim else Color.Transparent)
                                .border(
                                    width = if (selected) 1.dp else 0.dp,
                                    color = if (selected) c.borderGlow else Color.Transparent,
                                    shape = RoundedCornerShape(10.dp)
                                )
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentRoute = dest.route
                                    scope.launch { drawerState.close() }
                                }
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(dest.icon, contentDescription = null, tint = if (selected) c.accent else c.textSecondary, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(12.dp))
                            Text(
                                dest.label,
                                color = if (selected) c.accent else c.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        if (vm.firebaseStatus.configured) "● Firebase Connected" else "● Offline-Ready Local Mode",
                        color = c.accentSoft,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 12.dp)
                    )
                }
            }
        }
    ) {
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .background(c.bg)
                .windowInsetsPadding(WindowInsets.safeDrawing),
            containerColor = c.bg,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(c.bgAlt)
                        .border(0.6.dp, c.border)
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(onClick = { scope.launch { drawerState.open() } }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Menu, contentDescription = "Menu", tint = c.accent)
                    }
                    NexoraLogoMark(size = 26.dp)
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(c.bg)
                            .border(0.8.dp, c.border, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Search, contentDescription = null, tint = c.textMuted, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (searchQuery.isEmpty()) {
                                Text("Search profiles…", color = c.textMuted, fontSize = 12.sp)
                            }
                            BasicTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = c.textPrimary, fontSize = 12.sp),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (searchQuery.isNotEmpty()) {
                            Icon(
                                Icons.Outlined.Close,
                                contentDescription = "Clear",
                                tint = c.textMuted,
                                modifier = Modifier.size(15.dp).clickable { searchQuery = "" }
                            )
                        }
                    }
                    IconButton(onClick = { showNotifications = true }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Notifications, contentDescription = "Notifications", tint = c.textSecondary)
                    }
                }
            },
            bottomBar = {
                if (!isLandscape && !isWide) {
                    NavigationBar(containerColor = c.bgAlt, tonalElevation = 0.dp) {
                        BottomDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    currentRoute = dest.route
                                },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, fontSize = 10.sp, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = c.accent,
                                    selectedTextColor = c.accent,
                                    unselectedIconColor = c.textMuted,
                                    unselectedTextColor = c.textMuted,
                                    indicatorColor = c.accentDim
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                if (isLandscape || isWide) {
                    NavigationRail(containerColor = c.bgAlt) {
                        AllDestinations.take(7).forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentRoute = dest.route },
                                icon = { Icon(dest.icon, contentDescription = dest.label, modifier = Modifier.size(20.dp)) },
                                label = { Text(dest.label, fontSize = 9.sp, maxLines = 1) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = c.accent,
                                    selectedTextColor = c.accent,
                                    unselectedIconColor = c.textMuted,
                                    unselectedTextColor = c.textMuted,
                                    indicatorColor = c.accentDim
                                )
                            )
                        }
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    val animMs = if (prefs.reducedMotion) 0 else 180
                    AnimatedContent(
                        targetState = currentRoute,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(animMs)) togetherWith fadeOut(animationSpec = tween(animMs))
                        },
                        label = "routeTransition"
                    ) { route ->
                        when (route) {
                            "dashboard" -> DashboardScreen(vm, searchQuery, isWide || isLandscape) { currentRoute = it }
                            "profiles" -> ProfilesScreen(vm, searchQuery) { currentRoute = "workspace" }
                            "proxies" -> ProxyCenterScreen(vm)
                            "workspace" -> BrowserWorkspaceScreen(vm, isLandscape) { currentRoute = "profiles" }
                            "tasks" -> TaskManagerScreen(vm) { currentRoute = "workspace" }
                            "interact" -> InteractionLabScreen(vm)
                            "debugger" -> WebsiteDebuggerScreen(vm)
                            "automation" -> AutomationLabScreen(vm)
                            "compat" -> CompatibilityLabScreen(vm)
                            "qa" -> WebsiteQaScreen(vm)
                            "privacy" -> PrivacyLabScreen(vm)
                            "cookies" -> CookiesStorageScreen(vm)
                            "extensions" -> ExtensionsScreen(vm)
                            "performance" -> PerformanceScreen(vm)
                            "settings" -> SettingsScreen(vm)
                        }
                    }
                }
            }
        }
    }

    if (showNotifications) {
        AlertDialog(
            onDismissRequest = { showNotifications = false },
            containerColor = c.cardElevated,
            title = { Text("Notifications & Events", color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!lastCrash.isNullOrBlank()) {
                        Text("⚠ Crash diagnostic available", color = c.warning, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        TextButton(onClick = {
                            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cm.setPrimaryClip(ClipData.newPlainText("Nexora X Crash Log", lastCrash))
                            vm.showBanner("Crash report copied")
                        }) { Text("Copy Crash Log", color = c.accent, fontSize = 11.sp) }
                    }
                    if (activities.isEmpty()) {
                        Text("No notifications yet.", color = c.textMuted, fontSize = 12.sp)
                    } else {
                        activities.take(8).forEach { ev ->
                            Text("• [${ev.category}] ${ev.message}", color = c.textSecondary, fontSize = 11.sp)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotifications = false }) { Text("Close", color = c.accent) }
            }
        )
    }

    AnimatedVisibility(visible = showSplash, exit = fadeOut(tween(if (prefs.reducedMotion) 0 else 280))) {
        AnimatedSplashOverlay()
    }
}
