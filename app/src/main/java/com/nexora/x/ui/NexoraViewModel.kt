package com.nexora.x.ui

import android.app.Application
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.x.automation.AutomationScheduler
import com.nexora.x.automation.BackupManager
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.browser.EngineCapabilities
import com.nexora.x.core.HealthScoreCalculator
import com.nexora.x.core.HealthScoreInput
import com.nexora.x.core.HealthScoreResult
import com.nexora.x.core.ProxyParser
import com.nexora.x.core.ProxyProtocol
import com.nexora.x.core.WorkspaceLayout
import com.nexora.x.database.ActivityEventEntity
import com.nexora.x.database.AutomationTaskEntity
import com.nexora.x.database.BookmarkEntity
import com.nexora.x.database.BrowserProfileEntity
import com.nexora.x.database.ExtensionEntity
import com.nexora.x.database.HistoryEntryEntity
import com.nexora.x.database.NexoraDatabase
import com.nexora.x.database.ProxyEntity
import com.nexora.x.database.ProxyHistoryEntity
import com.nexora.x.database.WorkflowLogEntity
import com.nexora.x.diagnostics.ConsoleErrorEntry
import com.nexora.x.diagnostics.SystemMetrics
import com.nexora.x.diagnostics.SystemMetricsMonitor
import com.nexora.x.firebase.FirebaseBridge
import com.nexora.x.firebase.FirebaseStatus
import com.nexora.x.network.ProxyCheckResult
import com.nexora.x.network.ProxyTester
import com.nexora.x.security.KeystoreCrypto
import com.nexora.x.updater.GitHubUpdater
import com.nexora.x.updater.ReleaseInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

private val Context.nexoraPrefs by preferencesDataStore(name = "nexora_settings")

data class PrivacyPrefs(
    val darkTheme: Boolean = true,
    val httpsOnly: Boolean = true,
    val trackerProtection: Boolean = true,
    val failClosedProxy: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val maxActiveBrowsers: Int = 4
)

data class UpdateState(
    val checking: Boolean = false,
    val downloading: Boolean = false,
    val progress: Float = 0f,
    val release: ReleaseInfo? = null,
    val downloadedApk: File? = null,
    val message: String = ""
)

class NexoraViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx = app.applicationContext
    private val db = NexoraDatabase.getInstance(ctx)
    val metricsMonitor = SystemMetricsMonitor(ctx)

    // DataStore keys
    private val kDarkTheme = booleanPreferencesKey("dark_theme")
    private val kHttpsOnly = booleanPreferencesKey("https_only")
    private val kTracker = booleanPreferencesKey("tracker_protection")
    private val kFailClosed = booleanPreferencesKey("fail_closed_proxy")
    private val kBlock3p = booleanPreferencesKey("block_3p_cookies")

    // Database StateFlows
    val profiles: StateFlow<List<BrowserProfileEntity>> =
        db.profileDao().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proxies: StateFlow<List<ProxyEntity>> =
        db.proxyDao().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proxyHistory: StateFlow<List<ProxyHistoryEntity>> =
        db.proxyDao().observeHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        db.browserDataDao().observeBookmarks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserHistory: StateFlow<List<HistoryEntryEntity>> =
        db.browserDataDao().observeHistory().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationTasks: StateFlow<List<AutomationTaskEntity>> =
        db.automationDao().observeTasks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workflowLogs: StateFlow<List<WorkflowLogEntity>> =
        db.automationDao().observeLogs().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extensions: StateFlow<List<ExtensionEntity>> =
        db.extensionDao().observeAll().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activities: StateFlow<List<ActivityEventEntity>> =
        db.activityDao().observeRecent().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live system metrics & diagnostics
    private val _metrics = MutableStateFlow(metricsMonitor.sample())
    val metrics: StateFlow<SystemMetrics> = _metrics.asStateFlow()

    val cpuHistory: StateFlow<List<Float>> = metricsMonitor.cpuHistory
    val ramHistory: StateFlow<List<Float>> = metricsMonitor.ramHistory
    val consoleErrors: StateFlow<List<ConsoleErrorEntry>> = metricsMonitor.consoleErrors

    // Settings / UI state
    private val _prefs = MutableStateFlow(PrivacyPrefs())
    val prefs: StateFlow<PrivacyPrefs> = _prefs.asStateFlow()

    private val _workspaceLayout = MutableStateFlow(WorkspaceLayout.SINGLE)
    val workspaceLayout: StateFlow<WorkspaceLayout> = _workspaceLayout.asStateFlow()

    private val _openProfileIds = MutableStateFlow<List<Long>>(emptyList())
    val openProfileIds: StateFlow<List<Long>> = _openProfileIds.asStateFlow()

    private val _focusedProfileId = MutableStateFlow<Long?>(null)
    val focusedProfileId: StateFlow<Long?> = _focusedProfileId.asStateFlow()

    private val _testingProxy = MutableStateFlow(false)
    val testingProxy: StateFlow<Boolean> = _testingProxy.asStateFlow()

    private val _directIpResult = MutableStateFlow<ProxyCheckResult?>(null)
    val directIpResult: StateFlow<ProxyCheckResult?> = _directIpResult.asStateFlow()

    private val _trackersBlockedCount = MutableStateFlow(0)
    val trackersBlockedCount: StateFlow<Int> = _trackersBlockedCount.asStateFlow()

    private val _statusBanner = MutableStateFlow("")
    val statusBanner: StateFlow<String> = _statusBanner.asStateFlow()

    private val _backups = MutableStateFlow<List<File>>(BackupManager.listBackups(ctx))
    val backups: StateFlow<List<File>> = _backups.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _lastCrash = MutableStateFlow(SystemMetricsMonitor.readLastCrashReport(ctx))
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()

    val engineCapabilities: EngineCapabilities = BrowserEngineManager.inspectCapabilities(ctx)
    val firebaseStatus: FirebaseStatus = FirebaseBridge.detect(ctx)
    val keystoreReady: Boolean = KeystoreCrypto.isAvailable()

    val healthScore: StateFlow<HealthScoreResult> = combine(
        profiles, proxies, prefs, metrics
    ) { profList, proxList, pref, m ->
        HealthScoreCalculator.compute(
            HealthScoreInput(
                totalProfiles = profList.size,
                totalProxies = proxList.size,
                liveProxies = proxList.count { it.status == "LIVE" },
                httpsOnlyEnabled = pref.httpsOnly,
                trackerProtectionEnabled = pref.trackerProtection,
                failClosedProxyEnabled = pref.failClosedProxy,
                encryptionReady = keystoreReady,
                ramUsageFraction = m.ramUsageFraction
            )
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HealthScoreCalculator.compute(HealthScoreInput(0, 0, 0, true, true, true, keystoreReady, 0.3f))
    )

    init {
        viewModelScope.launch {
            val saved = ctx.nexoraPrefs.data.first()
            _prefs.value = PrivacyPrefs(
                darkTheme = saved[kDarkTheme] ?: true,
                httpsOnly = saved[kHttpsOnly] ?: true,
                trackerProtection = saved[kTracker] ?: true,
                failClosedProxy = saved[kFailClosed] ?: true,
                blockThirdPartyCookies = saved[kBlock3p] ?: true
            )
        }
        viewModelScope.launch {
            while (true) {
                _metrics.value = metricsMonitor.sample()
                delay(2000L)
            }
        }
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    fun clearBanner() {
        _statusBanner.value = ""
    }

    fun toggleDarkTheme() = updatePref { copy(darkTheme = !darkTheme) }
    fun setHttpsOnly(v: Boolean) = updatePref { copy(httpsOnly = v) }
    fun setTrackerProtection(v: Boolean) = updatePref { copy(trackerProtection = v) }
    fun setFailClosedProxy(v: Boolean) = updatePref { copy(failClosedProxy = v) }
    fun setBlockThirdPartyCookies(v: Boolean) = updatePref { copy(blockThirdPartyCookies = v) }

    private fun updatePref(transform: PrivacyPrefs.() -> PrivacyPrefs) {
        val next = _prefs.value.transform()
        _prefs.value = next
        viewModelScope.launch {
            ctx.nexoraPrefs.edit {
                it[kDarkTheme] = next.darkTheme
                it[kHttpsOnly] = next.httpsOnly
                it[kTracker] = next.trackerProtection
                it[kFailClosed] = next.failClosedProxy
                it[kBlock3p] = next.blockThirdPartyCookies
            }
        }
    }

    // ---- Profiles ----
    fun createProfile(
        name: String,
        group: String,
        tags: String,
        notes: String,
        homeUrl: String,
        proxyId: Long?
    ) {
        if (name.isBlank()) return
        val normalizedUrl = normalizeUrl(homeUrl)
        viewModelScope.launch {
            val key = "nx_${UUID.randomUUID().toString().take(8)}"
            val id = db.profileDao().insert(
                BrowserProfileEntity(
                    name = name.trim(),
                    webProfileKey = key,
                    groupName = group.ifBlank { "General" },
                    tags = tags.trim(),
                    notes = notes.trim(),
                    homeUrl = normalizedUrl,
                    lastUrl = normalizedUrl,
                    proxyId = proxyId
                )
            )
            logActivity("Profiles", "Created profile '${name.trim()}'", "OK")
            if (_openProfileIds.value.isEmpty()) {
                _openProfileIds.value = listOf(id)
                _focusedProfileId.value = id
            }
            showBanner("Profile '${name.trim()}' created")
        }
    }

    fun updateProfile(profile: BrowserProfileEntity) {
        viewModelScope.launch {
            db.profileDao().update(profile.copy(homeUrl = normalizeUrl(profile.homeUrl)))
            logActivity("Profiles", "Updated profile '${profile.name}'", "INFO")
            showBanner("Profile updated")
        }
    }

    fun cloneProfile(profile: BrowserProfileEntity) {
        viewModelScope.launch {
            val cloneName = "${profile.name} Copy"
            db.profileDao().insert(
                profile.copy(
                    id = 0,
                    name = cloneName,
                    webProfileKey = "nx_${UUID.randomUUID().toString().take(8)}",
                    status = "IDLE",
                    createdAt = System.currentTimeMillis(),
                    lastUsedAt = System.currentTimeMillis()
                )
            )
            logActivity("Profiles", "Cloned profile '${profile.name}'", "OK")
            showBanner("Cloned '$cloneName'")
        }
    }

    fun deleteProfile(profile: BrowserProfileEntity) {
        viewModelScope.launch {
            _openProfileIds.value = _openProfileIds.value - profile.id
            if (_focusedProfileId.value == profile.id) _focusedProfileId.value = null
            db.profileDao().delete(profile)
            BrowserEngineManager.clearProfileCookiesAndStorage(profile.webProfileKey)
            logActivity("Profiles", "Deleted profile '${profile.name}'", "WARN")
            showBanner("Deleted '${profile.name}'")
        }
    }

    fun launchProfileInWorkspace(profile: BrowserProfileEntity, openAllMode: Boolean = false) {
        viewModelScope.launch {
            val current = _openProfileIds.value.toMutableList()
            if (!current.contains(profile.id)) {
                current.add(profile.id)
            }
            _openProfileIds.value = current.take(10)
            _focusedProfileId.value = if (openAllMode) null else profile.id
            db.profileDao().updateStatus(profile.id, "RUNNING")
            applyProxyForProfile(profile)
            logActivity("Workspace", "Launched '${profile.name}'", "OK")
        }
    }

    fun launchAllProfiles(targetUrl: String? = null) {
        viewModelScope.launch {
            val list = profiles.value.take(10)
            if (list.isEmpty()) {
                showBanner("Create at least one profile first.")
                return@launch
            }
            list.forEach { p ->
                val url = if (!targetUrl.isNullOrBlank()) normalizeUrl(targetUrl) else p.lastUrl
                db.profileDao().updateLastUrl(p.id, url)
                db.profileDao().updateStatus(p.id, "RUNNING")
            }
            _openProfileIds.value = list.map { it.id }
            _focusedProfileId.value = null
            _workspaceLayout.value = when {
                list.size >= 7 -> WorkspaceLayout.TEN
                list.size >= 5 -> WorkspaceLayout.SIX
                list.size >= 3 -> WorkspaceLayout.QUAD
                list.size == 2 -> WorkspaceLayout.DUAL
                else -> WorkspaceLayout.SINGLE
            }
            showBanner("Opened ${list.size} profiles in ${_workspaceLayout.value.label} workspace")
        }
    }

    fun setWorkspaceLayout(layout: WorkspaceLayout) {
        _workspaceLayout.value = layout
    }

    fun setFocusedProfile(id: Long?) {
        _focusedProfileId.value = id
    }

    fun stopProfile(profileId: Long) {
        viewModelScope.launch {
            _openProfileIds.value = _openProfileIds.value - profileId
            if (_focusedProfileId.value == profileId) _focusedProfileId.value = null
            db.profileDao().updateStatus(profileId, "IDLE")
        }
    }

    fun suspendLowPrioritySessions() {
        viewModelScope.launch {
            val open = _openProfileIds.value
            val maxSafe = if (_metrics.value.lowMemory) 1 else 2
            if (open.size > maxSafe) {
                val keep = open.take(maxSafe)
                open.drop(maxSafe).forEach { id -> db.profileDao().updateStatus(id, "SUSPENDED") }
                _openProfileIds.value = keep
                showBanner("Suspended ${open.size - maxSafe} session(s) to save RAM")
            } else {
                showBanner("Memory usage is already optimized")
            }
        }
    }

    private fun applyProxyForProfile(profile: BrowserProfileEntity) {
        val proxy = profile.proxyId?.let { id -> proxies.value.firstOrNull { it.id == id } }
        BrowserEngineManager.applyProxyOverride(proxy, _prefs.value.failClosedProxy) { ok, msg ->
            if (!ok) showBanner(msg)
            viewModelScope.launch {
                logActivity("Proxy", msg, if (ok) "OK" else "ERR")
            }
        }
    }

    fun recordUrlVisited(profileId: Long, profileName: String, title: String, url: String) {
        viewModelScope.launch {
            db.profileDao().updateLastUrl(profileId, url)
            db.browserDataDao().insertHistory(
                HistoryEntryEntity(profileId = profileId, profileName = profileName, title = title.take(80), url = url)
            )
        }
    }

    fun addBookmark(profileId: Long?, title: String, url: String) {
        viewModelScope.launch {
            db.browserDataDao().insertBookmark(BookmarkEntity(profileId = profileId, title = title.ifBlank { url }, url = url))
            showBanner("Bookmark saved")
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch { db.browserDataDao().deleteBookmark(bookmark) }
    }

    fun clearAllBrowserHistory() {
        viewModelScope.launch {
            db.browserDataDao().clearAllHistory()
            showBanner("Browsing history cleared")
        }
    }

    fun incrementTrackerBlocked() {
        _trackersBlockedCount.value += 1
    }

    // ---- Proxies ----
    fun addProxy(label: String, protocol: ProxyProtocol, host: String, port: Int, user: String, pass: String, expiresAt: Long? = null) {
        viewModelScope.launch {
            val encrypted = if (pass.isNotEmpty() && keystoreReady) KeystoreCrypto.encrypt(pass) else pass
            db.proxyDao().insert(
                ProxyEntity(
                    label = label.ifBlank { "$host:$port" },
                    protocol = protocol.name,
                    host = host.trim(),
                    port = port,
                    username = user.trim(),
                    encryptedPassword = encrypted,
                    expiresAt = expiresAt
                )
            )
            logActivity("Proxy", "Added ${protocol.label} proxy $host:$port", "INFO")
            showBanner("Proxy added")
        }
    }

    fun importBulkProxies(rawText: String, defaultProtocol: ProxyProtocol) {
        val parsed = ProxyParser.parseBulk(rawText, defaultProtocol)
        if (parsed.isEmpty()) {
            showBanner("No valid proxy entries found")
            return
        }
        viewModelScope.launch {
            parsed.forEach { p ->
                val enc = if (!p.password.isNullOrEmpty() && keystoreReady) KeystoreCrypto.encrypt(p.password!!) else p.password.orEmpty()
                db.proxyDao().insert(
                    ProxyEntity(
                        label = p.displayEndpoint(),
                        protocol = p.protocol.name,
                        host = p.host,
                        port = p.port,
                        username = p.username.orEmpty(),
                        encryptedPassword = enc
                    )
                )
            }
            logActivity("Proxy", "Imported ${parsed.size} proxies", "OK")
            showBanner("Imported ${parsed.size} proxies")
        }
    }

    fun deleteProxy(proxy: ProxyEntity) {
        viewModelScope.launch {
            db.proxyDao().delete(proxy)
            showBanner("Proxy removed")
        }
    }

    fun testProxy(proxy: ProxyEntity) {
        viewModelScope.launch {
            _testingProxy.value = true
            db.proxyDao().update(proxy.copy(status = "CHECKING"))
            val res = ProxyTester.testProxy(proxy, 10L)
            persistProxyResult(proxy, res)
            _testingProxy.value = false
            showBanner(
                if (res.live) "LIVE • ${res.externalIp} (${res.countryCode}) • ${res.latencyMs}ms"
                else "DEAD • ${res.error.take(60)}"
            )
        }
    }

    fun testAllProxies() {
        viewModelScope.launch {
            val all = proxies.value
            if (all.isEmpty()) {
                showBanner("No proxies to test")
                return@launch
            }
            _testingProxy.value = true
            var live = 0
            all.forEach { p ->
                db.proxyDao().update(p.copy(status = "CHECKING"))
                val res = ProxyTester.testProxy(p, 10L)
                if (res.live) live++
                persistProxyResult(p, res)
            }
            _testingProxy.value = false
            showBanner("Checked ${all.size} proxies • $live LIVE")
        }
    }

    fun checkDirectIp() {
        viewModelScope.launch {
            _testingProxy.value = true
            val res = ProxyTester.checkDirectIp()
            _directIpResult.value = res
            _testingProxy.value = false
            showBanner(if (res.live) "Direct IP: ${res.externalIp} (${res.countryCode})" else "Direct check failed: ${res.error}")
        }
    }

    private suspend fun persistProxyResult(proxy: ProxyEntity, res: ProxyCheckResult) {
        val status = if (res.live) "LIVE" else "DEAD"
        db.proxyDao().update(
            proxy.copy(
                status = status,
                externalIp = res.externalIp.ifBlank { proxy.externalIp },
                countryCode = res.countryCode.ifBlank { proxy.countryCode },
                countryName = res.countryName.ifBlank { proxy.countryName },
                city = res.city.ifBlank { proxy.city },
                isp = res.isp.ifBlank { proxy.isp },
                latencyMs = res.latencyMs,
                lastError = res.error,
                lastCheckedAt = System.currentTimeMillis(),
                totalChecks = proxy.totalChecks + 1,
                successfulChecks = proxy.successfulChecks + if (res.live) 1 else 0
            )
        )
        db.proxyDao().insertHistory(
            ProxyHistoryEntity(
                proxyId = proxy.id,
                proxyLabel = proxy.label,
                status = status,
                externalIp = res.externalIp,
                countryCode = res.countryCode,
                latencyMs = res.latencyMs,
                message = if (res.live) "Verified via ${res.countryCode} (${res.latencyMs}ms)" else res.error
            )
        )
        logActivity("Proxy", "${proxy.host}:${proxy.port} -> $status", if (res.live) "OK" else "ERR")
    }

    // ---- Automation ----
    fun toggleAutomationTask(task: AutomationTaskEntity, enabled: Boolean) {
        viewModelScope.launch {
            val status = if (enabled) "ACTIVE" else "PAUSED"
            val nextRun = if (enabled) System.currentTimeMillis() + task.intervalMinutes * 60_000L else 0L
            db.automationDao().updateTask(task.copy(enabled = enabled, status = status, nextRunAt = nextRun))
            if (enabled) {
                AutomationScheduler.schedulePeriodic(ctx, task.id, task.type, task.name, task.intervalMinutes, task.retentionCount)
                logActivity("Automation", "Started '${task.name}' (${task.intervalMinutes}m)", "OK")
            } else {
                AutomationScheduler.cancel(ctx, task.id)
                logActivity("Automation", "Paused '${task.name}'", "INFO")
            }
        }
    }

    fun runAutomationNow(task: AutomationTaskEntity) {
        AutomationScheduler.runOnceNow(ctx, task.id, task.type, task.name, task.retentionCount)
        showBanner("Running '${task.name}'…")
    }

    fun pauseAllAutomation() {
        viewModelScope.launch {
            AutomationScheduler.cancelAll(ctx)
            automationTasks.value.forEach { t ->
                db.automationDao().updateTask(t.copy(enabled = false, status = "PAUSED"))
            }
            showBanner("All automation schedules paused")
        }
    }

    fun createBackupNow() {
        viewModelScope.launch {
            val file = BackupManager.createEncryptedBackup(ctx, 7)
            _backups.value = BackupManager.listBackups(ctx)
            db.automationDao().insertLog(
                WorkflowLogEntity(
                    taskName = "Manual Backup",
                    event = "Backup Created",
                    target = file.name,
                    result = "Success",
                    durationMs = 120L
                )
            )
            logActivity("Backup", "Saved ${file.name}", "OK")
            showBanner("Encrypted backup saved: ${file.name}")
        }
    }

    fun deleteBackup(file: File) {
        file.delete()
        _backups.value = BackupManager.listBackups(ctx)
        showBanner("Backup deleted")
    }

    fun clearWorkflowLogs() {
        viewModelScope.launch {
            db.automationDao().clearLogs()
            showBanner("Workflow logs cleared")
        }
    }

    fun exportLogsText(): String {
        val sb = StringBuilder("Nexora X Workflow Log Export\n")
        workflowLogs.value.forEach {
            sb.append("[${it.result}] ${it.taskName} | ${it.event} | ${it.target} | ${it.durationMs}ms\n")
        }
        val file = File(File(ctx.filesDir, "logs").apply { mkdirs() }, "nexora_workflow_logs.txt")
        file.writeText(sb.toString())
        return file.absolutePath
    }

    // ---- Extensions ----
    fun toggleExtension(ext: ExtensionEntity, enabled: Boolean) {
        viewModelScope.launch {
            db.extensionDao().setEnabled(ext.id, enabled)
            when (ext.id) {
                "tracker-shield" -> setTrackerProtection(enabled)
                "https-enforcer" -> setHttpsOnly(enabled)
            }
            logActivity("Extensions", "${ext.name} ${if (enabled) "enabled" else "disabled"}", "INFO")
        }
    }

    // ---- Cookies / Storage ----
    fun clearProfileStorage(profile: BrowserProfileEntity) {
        BrowserEngineManager.clearProfileCookiesAndStorage(profile.webProfileKey) {
            showBanner("Cleared cookies & storage for '${profile.name}'")
        }
    }

    fun clearCrashReport() {
        SystemMetricsMonitor.clearLastCrashReport(ctx)
        _lastCrash.value = null
    }

    // ---- Updater ----
    fun checkForUpdates() {
        viewModelScope.launch {
            _updateState.value = UpdateState(checking = true, message = "Checking GitHub Releases…")
            val result = GitHubUpdater.checkLatestRelease(includePreReleases = true)
            _updateState.value = result.fold(
                onSuccess = { info ->
                    UpdateState(
                        checking = false,
                        release = info,
                        message = if (info.updateAvailable) "Update available: ${info.tagName}" else "You are on the latest release (${info.tagName})"
                    )
                },
                onFailure = { err ->
                    UpdateState(checking = false, message = err.message ?: "Update check failed")
                }
            )
        }
    }

    fun downloadAndVerifyUpdate() {
        val url = _updateState.value.release?.apkDownloadUrl ?: return
        viewModelScope.launch {
            _updateState.value = _updateState.value.copy(downloading = true, progress = 0f, message = "Downloading APK…")
            val dl = GitHubUpdater.downloadApk(ctx, url) { p ->
                _updateState.value = _updateState.value.copy(progress = p)
            }
            dl.fold(
                onSuccess = { file ->
                    val (ok, msg) = GitHubUpdater.verifyPackageCompatible(ctx, file)
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        downloadedApk = if (ok) file else null,
                        message = msg
                    )
                },
                onFailure = { err ->
                    _updateState.value = _updateState.value.copy(
                        downloading = false,
                        message = err.message ?: "Download failed"
                    )
                }
            )
        }
    }

    fun installVerifiedUpdate() {
        val apk = _updateState.value.downloadedApk ?: return
        GitHubUpdater.launchSystemInstaller(ctx, apk)
    }

    private suspend fun logActivity(category: String, message: String, level: String) {
        db.activityDao().insert(ActivityEventEntity(category = category, message = message, level = level))
    }

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return "https://example.com"
        return when {
            trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true) -> trimmed
            trimmed.contains('.') && !trimmed.contains(' ') -> "https://$trimmed"
            else -> "https://duckduckgo.com/?q=${java.net.URLEncoder.encode(trimmed, "UTF-8")}"
        }
    }
}
