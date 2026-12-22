package com.example.core

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.StatFs
import android.os.SystemClock
import com.example.data.model.SystemTelemetry
import java.io.File

/**
 * Samples real Android device metrics using ActivityManager, StatFs, Build, and Runtime.
 * Handles Android SELinux /proc/stat restrictions honestly without fabricating CPU load.
 */
class SystemTelemetryProvider(
    private val context: Context,
    private val termuxBridge: TermuxBridge
) {
    private var prevTotalCpu: Long? = null
    private var prevIdleCpu: Long? = null

    fun sample(): SystemTelemetry {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager.getMemoryInfo(memInfo)

        val storagePath = termuxBridge.homeDirectory.absolutePath
        val statFs = runCatching { StatFs(storagePath) }.getOrNull()
        val storageTotal = statFs?.totalBytes ?: 0L
        val storageFree = statFs?.availableBytes ?: 0L
        val storageUsed = (storageTotal - storageFree).coerceAtLeast(0L)

        val (cpuPercent, cpuNote) = readCpuPercent()

        return SystemTelemetry(
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuLoadPercent = cpuPercent,
            cpuNote = cpuNote,
            ramUsedBytes = (memInfo.totalMem - memInfo.availMem).coerceAtLeast(0L),
            ramTotalBytes = memInfo.totalMem,
            storageUsedBytes = storageUsed,
            storageTotalBytes = storageTotal,
            deviceModel = "${Build.MANUFACTURER.replaceFirstChar { it.uppercase() }} ${Build.MODEL}",
            androidVersion = "Android ${Build.VERSION.RELEASE}",
            sdkInt = Build.VERSION.SDK_INT,
            abi = Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown",
            uptimeMillis = SystemClock.elapsedRealtime(),
            termuxInstalled = termuxBridge.isPackageInstalled("com.termux"),
            termuxApiInstalled = termuxBridge.isPackageInstalled("com.termux.api"),
            termuxBootInstalled = termuxBridge.isPackageInstalled("com.termux.boot"),
            activeShellPath = termuxBridge.activeShellPath,
            engineModeLabel = termuxBridge.engineModeLabel,
            sampledAtMillis = System.currentTimeMillis()
        )
    }

    private fun readCpuPercent(): Pair<Float?, String> {
        return try {
            val file = File("/proc/stat")
            if (!file.canRead()) {
                return null to "SELinux restricted /proc/stat"
            }
            val line = file.bufferedReader().use { it.readLine() } ?: return null to "Unavailable"
            val tokens = line.trim().split(Regex("\\s+")).drop(1).mapNotNull { it.toLongOrNull() }
            if (tokens.size < 4) return null to "Unavailable"
            val idle = tokens[3] + (tokens.getOrNull(4) ?: 0L)
            val total = tokens.sum()

            val lastTotal = prevTotalCpu
            val lastIdle = prevIdleCpu
            prevTotalCpu = total
            prevIdleCpu = idle

            if (lastTotal == null || lastIdle == null || total <= lastTotal) {
                null to "Sampling /proc/stat..."
            } else {
                val deltaTotal = (total - lastTotal).toFloat()
                val deltaIdle = (idle - lastIdle).toFloat()
                val usage = ((deltaTotal - deltaIdle) / deltaTotal).coerceIn(0f, 1f)
                usage to "Live /proc/stat"
            }
        } catch (_: Exception) {
            null to "Restricted by Android OS"
        }
    }
}
