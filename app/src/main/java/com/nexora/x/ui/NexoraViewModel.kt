package com.nexora.x.ui

import android.app.Application
import android.content.Context
import android.os.SystemClock
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nexora.x.NexoraApplication
import com.nexora.x.automation.AutomationScheduler
import com.nexora.x.automation.BackupManager
import com.nexora.x.browser.BrowserEngineManager
import com.nexora.x.browser.EngineCapabilities
import com.nexora.x.core.HealthScoreCalculator
import com.nexora.x.core.HealthScoreInput
import com.nexora.x.core.HealthScoreResult
import com.nexora.x.core.ProxyParser
import com.nexora.x.core.ProxyProtocol
import com.nexora.x.core.TaskRunConfig
import com.nexora.x.core.UrlSafety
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
import com.nexora.x.qa.QaRequestResult
import com.nexora.x.qa.WebsiteQaTester
import com.nexora.x.security.KeystoreCrypto
import com.nexora.x.updater.GitHubUpdater
import com.nexora.x.updater.ReleaseInfo
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

private val Context.nexoraPrefs by preferencesDataStore(name = "nexora_settings")

data class PrivacyPrefs(
    val darkTheme: Boolean = true,
    val httpsOnly: Boolean = true,
    val trackerProtection: Boolean = true,
    val failClosedProxy: Boolean = true,
    val blockThirdPartyCookies: Boolean = true,
    val reducedMotion: Boolean = false,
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

data class TaskHistoryRecord(
    val id: Long = System.currentTimeMillis(),
    val taskName: String,
    val targetUrl: String,
    val tabCount: Int,
    val iterationsDone: Int,
    val successCount: Int,
    val failCount: Int,
    val status: String,
    val finishedAt: Long = System.currentTimeMillis()
)

data class TaskRuntimeState(
    val config: TaskRunConfig = TaskRunConfig(),
    val running: Boolean = false,
    val paused: Boolean = false,
    val iteration: Int = 0,
    val elapsedSeconds: Int = 0,
    val successCount: Int = 0,
    val failCount: Int = 0,
    val statusLabel: String = "IDLE"
)

data class ResourceFailureEntry(
    val source: String,
    val url: String,
    val reason: String,
    val statusCode: Int? = null,
    val timestamp: Long = System.currentTimeMillis()
)

class NexoraViewModel(app: Application) : AndroidViewModel(app) {

    private val ctx: Context = app.applicationContext
    private val db by lazy { NexoraDatabase.getInstance(ctx) }
    val metricsMonitor = SystemMetricsMonitor(ctx)

    private val safeHandler = CoroutineExceptionHandler { _, throwable ->
        SystemMetricsMonitor.recordNonFatal(ctx, "ViewModel", throwable)
        _statusBanner.value = "Recovered from error: ${throwable.message?.take(80) ?: "unknown"}"
    }

    private val fallbackPrefs by lazy {
        ctx.getSharedPreferences("nexora_fallback_prefs", Context.MODE_PRIVATE)
    }

    // DataStore keys
    private val kDarkTheme = booleanPreferencesKey("dark_theme")
    private val kHttpsOnly = booleanPreferencesKey("https_only")
    private val kTracker = booleanPreferencesKey("tracker_protection")
    private val kFailClosed = booleanPreferencesKey("fail_closed_proxy")
    private val kBlock3p = booleanPreferencesKey("block_3p_cookies")
    private val kReducedMotion = booleanPreferencesKey("reduced_motion")

    // Database StateFlows (safe lazy emission)
    val profiles: StateFlow<List<BrowserProfileEntity>> =
        runCatching { db.profileDao().observeAll() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proxies: StateFlow<List<ProxyEntity>> =
        runCatching { db.proxyDao().observeAll() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val proxyHistory: StateFlow<List<ProxyHistoryEntity>> =
        runCatching { db.proxyDao().observeHistory() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<BookmarkEntity>> =
        runCatching { db.browserDataDao().observeBookmarks() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val browserHistory: StateFlow<List<HistoryEntryEntity>> =
        runCatching { db.browserDataDao().observeHistory() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val automationTasks: StateFlow<List<AutomationTaskEntity>> =
        runCatching { db.automationDao().observeTasks() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val workflowLogs: StateFlow<List<WorkflowLogEntity>> =
        runCatching { db.automationDao().observeLogs() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val extensions: StateFlow<List<ExtensionEntity>> =
        runCatching { db.extensionDao().observeAll() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val activities: StateFlow<List<ActivityEventEntity>> =
        runCatching { db.activityDao().observeRecent() }
            .getOrDefault(MutableStateFlow(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Live system metrics (initialized safely with zero blocking disk/TEE I/O on Main thread)
    private val _metrics = MutableStateFlow(SystemMetrics())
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

    private val _backups = MutableStateFlow<List<File>>(emptyList())
    val backups: StateFlow<List<File>> = _backups.asStateFlow()

    private val _updateState = MutableStateFlow(UpdateState())
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    private val _lastCrash = MutableStateFlow<String?>(null)
    val lastCrash: StateFlow<String?> = _lastCrash.asStateFlow()

    private val _engineCapabilities = MutableStateFlow(EngineCapabilities())
    val engineCapabilities: StateFlow<EngineCapabilities> = _engineCapabilities.asStateFlow()

    private val _keystoreReady = MutableStateFlow(false)
    val keystoreReady: StateFlow<Boolean> = _keystoreReady.asStateFlow()

    val firebaseStatus: FirebaseStatus = FirebaseBridge.detect()

    // Website Request QA Tester state
    private val _localQaUrl = MutableStateFlow<String?>(null)
    val localQaUrl: StateFlow<String?> = _localQaUrl.asStateFlow()

    private val _qaResults = MutableStateFlow<List<QaRequestResult>>(emptyList())
    val qaResults: StateFlow<List<QaRequestResult>> = _qaResults.asStateFlow()

    private val _qaTesting = MutableStateFlow(false)
    val qaTesting: StateFlow<Boolean> = _qaTesting.asStateFlow()

    private val _bootReady = MutableStateFlow(false)
    val bootReady: StateFlow<Boolean> = _bootReady.asStateFlow()

    // Task Manager & Synchronized Workspace state (v1.2.0)
    private val _taskState = MutableStateFlow(TaskRuntimeState())
    val taskState: StateFlow<TaskRuntimeState> = _taskState.asStateFlow()

    private val _taskHistory = MutableStateFlow<List<TaskHistoryRecord>>(emptyList())
    val taskHistory: StateFlow<List<TaskHistoryRecord>> = _taskHistory.asStateFlow()

    private val _syncRefreshSignal = MutableStateFlow(0L)
    val syncRefreshSignal: StateFlow<Long> = _syncRefreshSignal.asStateFlow()

    private val _workspacePresetId = MutableStateFlow("android_mobile")
    val workspacePresetId: StateFlow<String> = _workspacePresetId.asStateFlow()

    private val _savedTargetUrl = MutableStateFlow("https://example.com")
    val savedTargetUrl: StateFlow<String> = _savedTargetUrl.asStateFlow()

    // v1.3.0: Chrome-style session restore & Website/Ad Debugger logs
    private val _lastClosedSessionIds = MutableStateFlow<List<Long>>(emptyList())
    val lastClosedSessionIds: StateFlow<List<Long>> = _lastClosedSessionIds.asStateFlow()

    private val _resourceFailures = MutableStateFlow<List<ResourceFailureEntry>>(emptyList())
    val resourceFailures: StateFlow<List<ResourceFailureEntry>> = _resourceFailures.asStateFlow()

    private val _cspWarnings = MutableStateFlow<List<String>>(emptyList())
    val cspWarnings: StateFlow<List<String>> = _cspWarnings.asStateFlow()

    private var taskJob: Job? = null

    val healthScore: StateFlow<HealthScoreResult> = combine(
        profiles, proxies, prefs, metrics, _keystoreReady
    ) { profList, proxList, pref, m, ks ->
        HealthScoreCalculator.compute(
            HealthScoreInput(
                totalProfiles = profList.size,
                totalProxies = proxList.size,
                liveProxies = proxList.count { it.status == "LIVE" },
                httpsOnlyEnabled = pref.httpsOnly,
                trackerProtectionEnabled = pref.trackerProtection,
                failClosedProxyEnabled = pref.failClosedProxy,
                encryptionReady = ks,
                ramUsageFraction = m.ramUsageFraction
            )
        )
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        HealthScoreCalculator.compute(HealthScoreInput(0, 0, 0, true, true, true, true, 0.3f))
    )

    init {
        // Defer ALL disk, Keystore, DataStore, and WebView capability checks to Dispatchers.IO
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            // Load preferences safely (DataStore with SharedPreferences fallback)
            val loadedPrefs = runCatching {
                val saved = ctx.nexoraPrefs.data.first()
                PrivacyPrefs(
                    darkTheme = saved[kDarkTheme] ?: true,
                    httpsOnly = saved[kHttpsOnly] ?: true,
                    trackerProtection = saved[kTracker] ?: true,
                    failClosedProxy = saved[kFailClosed] ?: true,
                    blockThirdPartyCookies = saved[kBlock3p] ?: true,
                    reducedMotion = saved[kReducedMotion] ?: false
                )
            }.getOrElse {
                PrivacyPrefs(
                    darkTheme = fallbackPrefs.getBoolean("dark_theme", true),
                    httpsOnly = fallbackPrefs.getBoolean("https_only", true),
                    trackerProtection = fallbackPrefs.getBoolean("tracker_protection", true),
                    failClosedProxy = fallbackPrefs.getBoolean("fail_closed_proxy", true),
                    blockThirdPartyCookies = fallbackPrefs.getBoolean("block_3p_cookies", true),
                    reducedMotion = fallbackPrefs.getBoolean("reduced_motion", false)
                )
            }
            _prefs.value = loadedPrefs
            _savedTargetUrl.value = fallbackPrefs.getString("saved_target_url", "https://example.com") ?: "https://example.com"
            _taskState.value = _taskState.value.copy(
                config = _taskState.value.config.copy(targetUrl = _savedTargetUrl.value)
            )
            _lastCrash.value = SystemMetricsMonitor.readLastCrashReport(ctx)
            _backups.value = runCatching { BackupManager.listBackups(ctx) }.getOrDefault(emptyList())
            _keystoreReady.value = runCatching { KeystoreCrypto.isAvailable() }.getOrDefault(false)
            _engineCapabilities.value = runCatching { BrowserEngineManager.inspectCapabilitiesSafe(ctx) }
                .getOrDefault(EngineCapabilities())

            val startRef = NexoraApplication.appStartElapsedMs
            if (startRef > 0L) {
                metricsMonitor.recordStartupLatency((SystemClock.elapsedRealtime() - startRef).coerceAtLeast(1L))
            }
            _metrics.value = metricsMonitor.sample()
            _bootReady.value = true

            while (true) {
                delay(2500L)
                _metrics.value = metricsMonitor.sample()
            }
        }
    }

    override fun onCleared() {
        taskJob?.cancel()
        WebsiteQaTester.stopLocalTestServer()
        super.onCleared()
    }

    // ---- Task Manager & Synchronized Browser Control (v1.2.0) ----
    fun saveTargetUrl(url: String) {
        val clean = normalizeUrl(url)
        _savedTargetUrl.value = clean
        _taskState.value = _taskState.value.copy(config = _taskState.value.config.copy(targetUrl = clean))
        fallbackPrefs.edit().putString("saved_target_url", clean).apply()
        showBanner("Target URL saved")
    }

    fun setWorkspacePreset(presetId: String) {
        _workspacePresetId.value = presetId
    }

    fun triggerSyncRefresh() {
        _syncRefreshSignal.value = System.currentTimeMillis()
    }

    fun stopAllSessions() {
        viewModelScope.launch(safeHandler) {
            val open = _openProfileIds.value
            if (open.isNotEmpty()) _lastClosedSessionIds.value = open
            _openProfileIds.value = emptyList()
            _focusedProfileId.value = null
            withContext(Dispatchers.IO) {
                open.forEach { id -> db.profileDao().updateStatus(id, "STOPPED") }
            }
            stopTaskRun()
            showBanner("All browser tabs closed (tap Restore to reopen)")
        }
    }

    fun addNewBrowserTab(url: String = _savedTargetUrl.value) {
        viewModelScope.launch(safeHandler) {
            val normalized = normalizeUrl(url)
            val idx = profiles.value.size + 1
            val entity = BrowserProfileEntity(
                name = "Tab $idx",
                webProfileKey = "nx_tab_${UUID.randomUUID().toString().take(8)}",
                groupName = "Tabs",
                homeUrl = normalized,
                lastUrl = normalized,
                status = "RUNNING"
            )
            val id = withContext(Dispatchers.IO) { db.profileDao().insert(entity) }
            val next = (_openProfileIds.value + id).distinct().take(15)
            _openProfileIds.value = next
            _focusedProfileId.value = id
            showBanner("Opened new tab #$idx")
        }
    }

    fun restoreLastSession() {
        val last = _lastClosedSessionIds.value
        if (last.isEmpty()) {
            showBanner("No closed session to restore")
            return
        }
        viewModelScope.launch(safeHandler) {
            val existingIds = profiles.value.map { it.id }.toSet()
            val valid = last.filter { it in existingIds }
            if (valid.isEmpty()) {
                showBanner("Previous tabs no longer exist")
                return@launch
            }
            _openProfileIds.value = valid
            _focusedProfileId.value = valid.firstOrNull()
            withContext(Dispatchers.IO) {
                valid.forEach { db.profileDao().updateStatus(it, "RUNNING") }
            }
            showBanner("Restored ${valid.size} tab(s)")
        }
    }

    fun recordResourceFailure(source: String, url: String, reason: String, statusCode: Int? = null) {
        val entry = ResourceFailureEntry(source, url.take(200), reason.take(180), statusCode)
        _resourceFailures.value = (listOf(entry) + _resourceFailures.value).take(60)
        if (reason.contains("Content Security Policy", true) ||
            reason.contains("iframe", true) ||
            reason.contains("Refused to", true) ||
            reason.contains("mixed content", true)
        ) {
            _cspWarnings.value = (listOf("[$source] $reason") + _cspWarnings.value).take(40)
        }
    }

    fun clearDebuggerLogs() {
        _resourceFailures.value = emptyList()
        _cspWarnings.value = emptyList()
        metricsMonitor.clearConsoleErrors()
        showBanner("Debugger logs cleared")
    }

    fun recordTileNavigationOutcome(success: Boolean, url: String) {
        val cur = _taskState.value
        if (cur.running) {
            _taskState.value = cur.copy(
                successCount = cur.successCount + if (success) 1 else 0,
                failCount = cur.failCount + if (success) 0 else 1
            )
        }
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            logActivity("Browser", "${if (success) "OK" else "FAIL"} $url", if (success) "OK" else "WARN")
        }
    }

    fun startTaskRun(rawConfig: TaskRunConfig) {
        val cfg = rawConfig.sanitized()
        if (!cfg.authorizedConfirmed) {
            showBanner("Confirm you own or are authorized to test this target URL.")
            return
        }
        saveTargetUrl(cfg.targetUrl)
        _workspacePresetId.value = cfg.presetId

        taskJob?.cancel()
        taskJob = viewModelScope.launch(safeHandler) {
            // Ensure enough isolated browser profiles exist for the requested tab count
            val existing = withContext(Dispatchers.IO) { db.profileDao().getAll() }.toMutableList()
            while (existing.size < cfg.tabCount) {
                val idx = existing.size + 1
                val entity = BrowserProfileEntity(
                    name = "QA Tab $idx",
                    webProfileKey = "nx_qa_${UUID.randomUUID().toString().take(8)}",
                    groupName = "QA Task",
                    tags = "task",
                    homeUrl = cfg.targetUrl,
                    lastUrl = cfg.targetUrl,
                    status = "RUNNING"
                )
                val id = withContext(Dispatchers.IO) { db.profileDao().insert(entity) }
                existing.add(entity.copy(id = id))
            }

            val selected = existing.take(cfg.tabCount)
            withContext(Dispatchers.IO) {
                selected.forEach { p ->
                    db.profileDao().updateLastUrl(p.id, cfg.targetUrl)
                    db.profileDao().updateStatus(p.id, "RUNNING")
                }
            }

            _openProfileIds.value = selected.map { it.id }
            _focusedProfileId.value = null
            _workspaceLayout.value = when {
                cfg.tabCount >= 7 -> WorkspaceLayout.TEN
                cfg.tabCount >= 5 -> WorkspaceLayout.SIX
                cfg.tabCount >= 3 -> WorkspaceLayout.QUAD
                cfg.tabCount == 2 -> WorkspaceLayout.DUAL
                else -> WorkspaceLayout.SINGLE
            }

            _taskState.value = TaskRuntimeState(
                config = cfg,
                running = true,
                paused = false,
                iteration = 0,
                elapsedSeconds = 0,
                successCount = 0,
                failCount = 0,
                statusLabel = "RUNNING"
            )
            withContext(Dispatchers.IO) {
                logActivity("TaskManager", "Started '${cfg.taskName}' (${cfg.tabCount} tabs -> ${cfg.targetUrl})", "OK")
            }

            val startWall = System.currentTimeMillis()
            var iter = 0
            while (iter < cfg.maxIterations) {
                val elapsedSec = ((System.currentTimeMillis() - startWall) / 1000L).toInt()
                if (elapsedSec >= cfg.durationSeconds) break

                while (_taskState.value.paused && _taskState.value.running) {
                    delay(400L)
                }
                if (!_taskState.value.running) break

                iter++
                _taskState.value = _taskState.value.copy(
                    iteration = iter,
                    elapsedSeconds = elapsedSec,
                    statusLabel = "REFRESH $iter/${cfg.maxIterations}"
                )
                triggerSyncRefresh()

                var waited = 0
                while (waited < cfg.refreshIntervalSeconds && _taskState.value.running) {
                    delay(1000L)
                    if (!_taskState.value.paused) waited++
                    _taskState.value = _taskState.value.copy(
                        elapsedSeconds = ((System.currentTimeMillis() - startWall) / 1000L).toInt()
                    )
                }
            }

            val done = _taskState.value
            val finalStatus = if (done.running) "COMPLETED" else "STOPPED"
            _taskState.value = done.copy(running = false, paused = false, statusLabel = finalStatus)
            _taskHistory.value = (listOf(
                TaskHistoryRecord(
                    taskName = cfg.taskName,
                    targetUrl = cfg.targetUrl,
                    tabCount = cfg.tabCount,
                    iterationsDone = done.iteration,
                    successCount = done.successCount,
                    failCount = done.failCount,
                    status = finalStatus
                )
            ) + _taskHistory.value).take(40)
            showBanner("Task '${cfg.taskName}' $finalStatus (${done.successCount} ok / ${done.failCount} fail)")
        }
    }

    fun pauseTaskRun() {
        if (!_taskState.value.running) return
        _taskState.value = _taskState.value.copy(paused = true, statusLabel = "PAUSED")
    }

    fun resumeTaskRun() {
        if (!_taskState.value.running) return
        _taskState.value = _taskState.value.copy(paused = false, statusLabel = "RUNNING")
    }

    fun stopTaskRun() {
        taskJob?.cancel()
        val cur = _taskState.value
        if (cur.running) {
            _taskState.value = cur.copy(running = false, paused = false, statusLabel = "STOPPED")
        }
    }

    fun exportTaskReport(): String {
        val sb = StringBuilder("Nexora X v1.2.0 Task Manager Report\n===================================\n")
        val cur = _taskState.value
        sb.append("Active/Last Task: ${cur.config.taskName} (${cur.statusLabel})\n")
        sb.append("Target URL: ${cur.config.targetUrl}\n")
        sb.append("Tabs: ${cur.config.tabCount} | Iterations: ${cur.iteration}/${cur.config.maxIterations}\n")
        sb.append("Verified Loads: ${cur.successCount} OK / ${cur.failCount} FAIL\n\nHistory:\n")
        _taskHistory.value.forEach { h ->
            sb.append("- [${h.status}] ${h.taskName} | ${h.tabCount} tabs | ${h.targetUrl} | OK:${h.successCount} FAIL:${h.failCount}\n")
        }
        val file = File(File(ctx.filesDir, "reports").apply { mkdirs() }, "nexora_task_report.txt")
        file.writeText(sb.toString())
        return file.absolutePath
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
    fun setReducedMotion(v: Boolean) = updatePref { copy(reducedMotion = v) }

    private fun updatePref(transform: PrivacyPrefs.() -> PrivacyPrefs) {
        val next = _prefs.value.transform()
        _prefs.value = next
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            fallbackPrefs.edit()
                .putBoolean("dark_theme", next.darkTheme)
                .putBoolean("https_only", next.httpsOnly)
                .putBoolean("tracker_protection", next.trackerProtection)
                .putBoolean("fail_closed_proxy", next.failClosedProxy)
                .putBoolean("block_3p_cookies", next.blockThirdPartyCookies)
                .putBoolean("reduced_motion", next.reducedMotion)
                .apply()
            runCatching {
                ctx.nexoraPrefs.edit {
                    it[kDarkTheme] = next.darkTheme
                    it[kHttpsOnly] = next.httpsOnly
                    it[kTracker] = next.trackerProtection
                    it[kFailClosed] = next.failClosedProxy
                    it[kBlock3p] = next.blockThirdPartyCookies
                    it[kReducedMotion] = next.reducedMotion
                }
            }
        }
    }

    // ---- Website Request QA Tester ----
    fun startLocalQaServer() {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            val url = WebsiteQaTester.startLocalTestServer()
            _localQaUrl.value = url
            showBanner(if (url.startsWith("http")) "Local QA server live at $url" else url)
        }
    }

    fun stopLocalQaServer() {
        WebsiteQaTester.stopLocalTestServer()
        _localQaUrl.value = null
        showBanner("Local QA server stopped")
    }

    fun runQaHttpTest(rawUrl: String, userAgent: String? = null) {
        val normalized = normalizeUrl(rawUrl)
        viewModelScope.launch(safeHandler) {
            _qaTesting.value = true
            val res = WebsiteQaTester.runHttpCheck(normalized, userAgent)
            _qaResults.value = (listOf(res) + _qaResults.value).take(30)
            _qaTesting.value = false
            showBanner(
                if (res.success) "HTTP ${res.statusCode} • ${res.latencyMs}ms"
                else "Request failed: ${res.error.take(60)}"
            )
        }
    }

    fun clearQaResults() {
        _qaResults.value = emptyList()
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            db.profileDao().update(profile.copy(homeUrl = normalizeUrl(profile.homeUrl)))
            logActivity("Profiles", "Updated profile '${profile.name}'", "INFO")
            showBanner("Profile updated")
        }
    }

    fun cloneProfile(profile: BrowserProfileEntity) {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        viewModelScope.launch(safeHandler) {
            _openProfileIds.value = _openProfileIds.value - profile.id
            if (_focusedProfileId.value == profile.id) _focusedProfileId.value = null
            withContext(Dispatchers.IO) { db.profileDao().delete(profile) }
            BrowserEngineManager.clearProfileCookiesAndStorage(profile.webProfileKey)
            withContext(Dispatchers.IO) { logActivity("Profiles", "Deleted profile '${profile.name}'", "WARN") }
            showBanner("Deleted '${profile.name}'")
        }
    }

    fun launchProfileInWorkspace(profile: BrowserProfileEntity, openAllMode: Boolean = false) {
        viewModelScope.launch(safeHandler) {
            val current = _openProfileIds.value.toMutableList()
            if (!current.contains(profile.id)) current.add(profile.id)
            _openProfileIds.value = current.take(10)
            _focusedProfileId.value = if (openAllMode) null else profile.id
            withContext(Dispatchers.IO) { db.profileDao().updateStatus(profile.id, "RUNNING") }
            applyProxyForProfile(profile)
            withContext(Dispatchers.IO) { logActivity("Workspace", "Launched '${profile.name}'", "OK") }
        }
    }

    fun launchAllProfiles(targetUrl: String? = null) {
        viewModelScope.launch(safeHandler) {
            val list = profiles.value.take(10)
            if (list.isEmpty()) {
                showBanner("Create at least one profile first.")
                return@launch
            }
            withContext(Dispatchers.IO) {
                list.forEach { p ->
                    val url = if (!targetUrl.isNullOrBlank()) normalizeUrl(targetUrl) else p.lastUrl
                    db.profileDao().updateLastUrl(p.id, url)
                    db.profileDao().updateStatus(p.id, "RUNNING")
                }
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
        viewModelScope.launch(safeHandler) {
            _openProfileIds.value = _openProfileIds.value - profileId
            if (_focusedProfileId.value == profileId) _focusedProfileId.value = null
            withContext(Dispatchers.IO) { db.profileDao().updateStatus(profileId, "IDLE") }
        }
    }

    fun suspendLowPrioritySessions() {
        viewModelScope.launch(safeHandler) {
            val open = _openProfileIds.value
            val maxSafe = if (_metrics.value.lowMemory) 1 else 2
            if (open.size > maxSafe) {
                val keep = open.take(maxSafe)
                withContext(Dispatchers.IO) {
                    open.drop(maxSafe).forEach { id -> db.profileDao().updateStatus(id, "SUSPENDED") }
                }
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
            viewModelScope.launch(Dispatchers.IO + safeHandler) {
                logActivity("Proxy", msg, if (ok) "OK" else "ERR")
            }
        }
    }

    fun recordUrlVisited(profileId: Long, profileName: String, title: String, url: String) {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            db.profileDao().updateLastUrl(profileId, url)
            db.browserDataDao().insertHistory(
                HistoryEntryEntity(profileId = profileId, profileName = profileName, title = title.take(80), url = url)
            )
        }
    }

    fun addBookmark(profileId: Long?, title: String, url: String) {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            db.browserDataDao().insertBookmark(BookmarkEntity(profileId = profileId, title = title.ifBlank { url }, url = url))
            showBanner("Bookmark saved")
        }
    }

    fun deleteBookmark(bookmark: BookmarkEntity) {
        viewModelScope.launch(Dispatchers.IO + safeHandler) { db.browserDataDao().deleteBookmark(bookmark) }
    }

    fun clearAllBrowserHistory() {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            db.browserDataDao().clearAllHistory()
            showBanner("Browsing history cleared")
        }
    }

    fun incrementTrackerBlocked() {
        _trackersBlockedCount.value += 1
    }

    // ---- Proxies ----
    fun addProxy(label: String, protocol: ProxyProtocol, host: String, port: Int, user: String, pass: String, expiresAt: Long? = null) {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            val encrypted = if (pass.isNotEmpty() && _keystoreReady.value) KeystoreCrypto.encrypt(pass) else pass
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            parsed.forEach { p ->
                val rawPass = p.password.orEmpty()
                val enc = if (rawPass.isNotEmpty() && _keystoreReady.value) KeystoreCrypto.encrypt(rawPass) else rawPass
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            db.proxyDao().delete(proxy)
            showBanner("Proxy removed")
        }
    }

    fun testProxy(proxy: ProxyEntity) {
        viewModelScope.launch(safeHandler) {
            _testingProxy.value = true
            withContext(Dispatchers.IO) { db.proxyDao().update(proxy.copy(status = "CHECKING")) }
            val res = ProxyTester.testProxy(proxy, 10L)
            withContext(Dispatchers.IO) { persistProxyResult(proxy, res) }
            _testingProxy.value = false
            showBanner(
                if (res.live) "LIVE • ${res.externalIp} (${res.countryCode}) • ${res.latencyMs}ms"
                else "DEAD • ${res.error.take(60)}"
            )
        }
    }

    fun testAllProxies() {
        viewModelScope.launch(safeHandler) {
            val all = proxies.value
            if (all.isEmpty()) {
                showBanner("No proxies to test")
                return@launch
            }
            _testingProxy.value = true
            var live = 0
            all.forEach { p ->
                withContext(Dispatchers.IO) { db.proxyDao().update(p.copy(status = "CHECKING")) }
                val res = ProxyTester.testProxy(p, 10L)
                if (res.live) live++
                withContext(Dispatchers.IO) { persistProxyResult(p, res) }
            }
            _testingProxy.value = false
            showBanner("Checked ${all.size} proxies • $live LIVE")
        }
    }

    fun checkDirectIp() {
        viewModelScope.launch(safeHandler) {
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        runCatching {
            AutomationScheduler.runOnceNow(ctx, task.id, task.type, task.name, task.retentionCount)
            showBanner("Running '${task.name}'…")
        }.onFailure {
            showBanner("Could not start job: ${it.message}")
        }
    }

    fun pauseAllAutomation() {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            runCatching { AutomationScheduler.cancelAll(ctx) }
            automationTasks.value.forEach { t ->
                db.automationDao().updateTask(t.copy(enabled = false, status = "PAUSED"))
            }
            showBanner("All automation schedules paused")
        }
    }

    fun createBackupNow() {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
            file.delete()
            _backups.value = BackupManager.listBackups(ctx)
            showBanner("Backup deleted")
        }
    }

    fun clearWorkflowLogs() {
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        viewModelScope.launch(Dispatchers.IO + safeHandler) {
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
        viewModelScope.launch(safeHandler) {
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
        viewModelScope.launch(safeHandler) {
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
        runCatching { GitHubUpdater.launchSystemInstaller(ctx, apk) }
            .onFailure { showBanner("Installer error: ${it.message}") }
    }

    private suspend fun logActivity(category: String, message: String, level: String) {
        runCatching {
            db.activityDao().insert(ActivityEventEntity(category = category, message = message, level = level))
        }
    }

    fun normalizeUrl(raw: String): String = UrlSafety.normalize(raw)
}
