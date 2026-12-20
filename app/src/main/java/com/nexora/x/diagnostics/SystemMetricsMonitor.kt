package com.nexora.x.diagnostics

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SystemMetrics(
    val cpuPercent: Float = 0f,
    val appRamMb: Float = 0f,
    val deviceUsedRamGb: Float = 0f,
    val deviceTotalRamGb: Float = 0f,
    val ramUsageFraction: Float = 0f,
    val lowMemory: Boolean = false,
    val uptimeSeconds: Long = 0L,
    val lastPageLoadMs: Long = 0L,
    val startupLatencyMs: Long = 0L,
    val timestamp: Long = System.currentTimeMillis()
)

data class ConsoleErrorEntry(
    val source: String,
    val message: String,
    val line: Int,
    val timestamp: Long = System.currentTimeMillis()
)

class SystemMetricsMonitor(context: Context) {
    private val appContext = context.applicationContext
    private val activityManager = appContext.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager

    private var lastProcTimeMs: Long = -1L
    private var lastWallTimeMs: Long = -1L

    private val _cpuHistory = MutableStateFlow<List<Float>>(emptyList())
    val cpuHistory: StateFlow<List<Float>> = _cpuHistory.asStateFlow()

    private val _ramHistory = MutableStateFlow<List<Float>>(emptyList())
    val ramHistory: StateFlow<List<Float>> = _ramHistory.asStateFlow()

    private val _consoleErrors = MutableStateFlow<List<ConsoleErrorEntry>>(emptyList())
    val consoleErrors: StateFlow<List<ConsoleErrorEntry>> = _consoleErrors.asStateFlow()

    @Volatile
    private var lastPageLoadMs: Long = 0L

    @Volatile
    private var startupLatencyMs: Long = 0L

    fun recordPageLoadTime(ms: Long) {
        if (ms in 1..120_000) lastPageLoadMs = ms
    }

    fun recordStartupLatency(ms: Long) {
        if (ms in 1..60_000 && startupLatencyMs == 0L) startupLatencyMs = ms
    }

    fun recordConsoleError(source: String, message: String, line: Int) {
        val current = _consoleErrors.value.toMutableList()
        current.add(0, ConsoleErrorEntry(source, message.take(240), line))
        if (current.size > 40) current.subList(40, current.size).clear()
        _consoleErrors.value = current
    }

    fun clearConsoleErrors() {
        _consoleErrors.value = emptyList()
    }

    fun sample(): SystemMetrics {
        return runCatching {
            val memInfo = ActivityManager.MemoryInfo()
            activityManager?.getMemoryInfo(memInfo)

            val totalBytes = memInfo.totalMem.coerceAtLeast(512L * 1024L * 1024L)
            val availBytes = memInfo.availMem.coerceAtLeast(0L)
            val totalGb = (totalBytes / (1024.0 * 1024.0 * 1024.0)).toFloat().coerceAtLeast(0.5f)
            val availGb = (availBytes / (1024.0 * 1024.0 * 1024.0)).toFloat()
            val usedGb = (totalGb - availGb).coerceAtLeast(0f)
            val fraction = (usedGb / totalGb).coerceIn(0f, 1f)

            val appRamMb = runCatching {
                val pssInfo = Debug.MemoryInfo()
                Debug.getMemoryInfo(pssInfo)
                (pssInfo.totalPss / 1024f).coerceAtLeast(0f)
            }.getOrDefault(
                ((Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / (1024f * 1024f))
                    .coerceAtLeast(0f)
            )

            val cpu = sampleAppCpuPercent()
            _cpuHistory.value = (_cpuHistory.value + cpu).takeLast(24)
            _ramHistory.value = (_ramHistory.value + (fraction * 100f)).takeLast(24)

            SystemMetrics(
                cpuPercent = cpu,
                appRamMb = appRamMb,
                deviceUsedRamGb = usedGb,
                deviceTotalRamGb = totalGb,
                ramUsageFraction = fraction,
                lowMemory = memInfo.lowMemory,
                uptimeSeconds = SystemClock.elapsedRealtime() / 1000L,
                lastPageLoadMs = lastPageLoadMs,
                startupLatencyMs = startupLatencyMs
            )
        }.getOrDefault(SystemMetrics(startupLatencyMs = startupLatencyMs))
    }

    private fun sampleAppCpuPercent(): Float {
        return runCatching {
            val nowWall = SystemClock.elapsedRealtime()
            val procTime = Process.getElapsedCpuTime()
            if (lastWallTimeMs < 0 || lastProcTimeMs < 0) {
                lastWallTimeMs = nowWall
                lastProcTimeMs = procTime
                return 0f
            }
            val wallDelta = (nowWall - lastWallTimeMs).coerceAtLeast(1L)
            val procDelta = (procTime - lastProcTimeMs).coerceAtLeast(0L)
            lastWallTimeMs = nowWall
            lastProcTimeMs = procTime
            val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
            ((procDelta.toFloat() / (wallDelta.toFloat() * cores)) * 100f).coerceIn(0f, 100f)
        }.getOrDefault(0f)
    }

    companion object {
        private const val CRASH_FILE = "last_crash_report.txt"

        fun installCrashHandler(context: Context) {
            val defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
            Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
                runCatching {
                    val file = File(context.filesDir, CRASH_FILE)
                    val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                    file.writeText(
                        "Time: $stamp\nThread: ${thread.name}\nError: ${throwable.stackTraceToString().take(5000)}"
                    )
                }
                defaultHandler?.uncaughtException(thread, throwable)
            }
        }

        fun recordNonFatal(context: Context, tag: String, throwable: Throwable) {
            runCatching {
                val file = File(context.filesDir, CRASH_FILE)
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                file.writeText(
                    "Non-fatal [$tag] @ $stamp\n${throwable.stackTraceToString().take(3000)}"
                )
            }
        }

        fun readLastCrashReport(context: Context): String? {
            return runCatching {
                val file = File(context.filesDir, CRASH_FILE)
                if (file.exists()) file.readText().takeIf { it.isNotBlank() } else null
            }.getOrNull()
        }

        fun clearLastCrashReport(context: Context) {
            runCatching { File(context.filesDir, CRASH_FILE).delete() }
        }
    }
}
