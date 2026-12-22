package com.example.supervisor

import android.content.Context
import android.content.Intent
import android.os.Build
import com.example.core.EnvRedactor
import com.example.core.TermuxBridge
import com.example.data.db.SessionEntity
import com.example.data.model.ActivityType
import com.example.data.model.RestartPolicy
import com.example.data.model.SessionStatus
import com.example.data.prefs.CuyaPreferences
import com.example.data.prefs.UserSettings
import com.example.data.repository.CuyaRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Independent process supervisor detached from Activity lifecycle.
 * Prevents duplicate execution, captures per-session logs, detects crashes,
 * applies exponential backoff restarts within configured limits, and persists state in Room.
 */
class ProcessSupervisor(
    private val context: Context,
    private val repository: CuyaRepository,
    private val termuxBridge: TermuxBridge,
    private val preferences: CuyaPreferences,
    private val notificationHelper: CuyaNotificationHelper
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val activeProcesses = ConcurrentHashMap<String, Process>()
    private val stopRequested = ConcurrentHashMap<String, AtomicBoolean>()
    private val retryJobs = ConcurrentHashMap<String, Job>()
    private val startingLocks = ConcurrentHashMap<String, AtomicBoolean>()
    private val sessionLogs = ConcurrentHashMap<String, ArrayDeque<String>>()

    private val _logsFlow = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    val logsFlow: StateFlow<Map<String, List<String>>> = _logsFlow.asStateFlow()

    private val _serviceRunning = MutableStateFlow(false)
    val serviceRunning: StateFlow<Boolean> = _serviceRunning.asStateFlow()

    fun markServiceRunning(running: Boolean) {
        _serviceRunning.value = running
    }

    /** Returns true only if a real live OS Process handle exists in memory for this session. */
    fun isProcessAlive(sessionId: String): Boolean {
        return activeProcesses[sessionId]?.isAlive == true
    }

    /** Snapshot of session IDs backed by actual live OS processes (distinct from Room metadata). */
    fun liveSessionIds(): Set<String> {
        return activeProcesses.entries.filter { it.value.isAlive }.map { it.key }.toSet()
    }

    fun getLogs(sessionId: String): List<String> {
        return sessionLogs[sessionId]?.toList() ?: readLogFileTail(sessionId)
    }

    suspend fun reconcileAfterAppRestart() {
        val sessions = repository.getAllSessions()
        var recoveredCount = 0
        sessions.forEach { session ->
            val status = SessionStatus.fromName(session.status)
            if (status.isActive && !activeProcesses.containsKey(session.id)) {
                repository.updateSessionState(
                    id = session.id,
                    status = SessionStatus.CRASHED.name,
                    pid = null,
                    exitCode = null,
                    error = "Previous process did not survive app termination.",
                    restartCount = session.restartCount,
                    nextRetryAt = null
                )
                recoveredCount++
            }
        }
        if (recoveredCount > 0) {
            repository.logActivity(
                type = ActivityType.RECOVERY,
                title = "Reconciled $recoveredCount interrupted session(s)",
                detail = "Marked stale active sessions as CRASHED after process restart.",
                isError = true
            )
        }
    }

    suspend fun startSession(sessionId: String, isAutoRetry: Boolean = false): Result<Unit> = runCatching {
        val lock = startingLocks.getOrPut(sessionId) { AtomicBoolean(false) }
        if (!lock.compareAndSet(false, true)) {
            throw IllegalStateException("Session is already starting.")
        }
        try {
            val session = repository.getSessionById(sessionId)
                ?: throw IllegalArgumentException("Session not found.")

            val currentStatus = SessionStatus.fromName(session.status)
            val alreadyRunning = activeProcesses[sessionId]?.isAlive == true
            if (!isAutoRetry && !BackoffPolicy.canStart(currentStatus, alreadyRunning)) {
                throw IllegalStateException("Session '${session.name}' is already active (${currentStatus.label}).")
            }
            if (alreadyRunning) {
                throw IllegalStateException("Duplicate execution blocked for '${session.name}'.")
            }

            retryJobs.remove(sessionId)?.cancel()
            stopRequested[sessionId] = AtomicBoolean(false)
            ensureForegroundService()

            val logFile = ensureLogFile(session)
            repository.updateSessionState(
                id = sessionId,
                status = SessionStatus.STARTING.name,
                pid = null,
                exitCode = null,
                error = null,
                restartCount = if (isAutoRetry) session.restartCount else 0,
                nextRetryAt = null
            )

            appendLog(sessionId, logFile, "[SUPERVISOR] Starting: ${session.startupCommand}")
            val envVars = EnvRedactor.parseEnvVars(session.envVarsRaw)
            val workDir = File(session.projectPath).takeIf { it.exists() && it.isDirectory }
                ?: termuxBridge.homeDirectory

            val process = try {
                termuxBridge.startManagedProcess(
                    command = session.startupCommand,
                    workingDir = workDir,
                    envVars = envVars
                )
            } catch (e: Exception) {
                val errMsg = EnvRedactor.redact(e.message ?: "Failed to launch process")
                appendLog(sessionId, logFile, "[ERROR] $errMsg")
                repository.updateSessionState(
                    id = sessionId,
                    status = SessionStatus.ERROR.name,
                    pid = null,
                    exitCode = 1,
                    error = errMsg,
                    restartCount = session.restartCount,
                    nextRetryAt = null
                )
                repository.logActivity(
                    type = ActivityType.PROCESS,
                    title = "Launch failed: ${session.name}",
                    detail = errMsg,
                    projectId = session.projectId,
                    sessionId = sessionId,
                    isError = true
                )
                val settings = preferences.settings.first()
                notificationHelper.postEvent(
                    EventNotificationKind.RUNTIME_ERROR,
                    "Runtime error: ${session.name}",
                    errMsg,
                    settings
                )
                throw e
            }

            activeProcesses[sessionId] = process
            val pid = extractPidSafely(process)
            repository.updateSessionState(
                id = sessionId,
                status = SessionStatus.RUNNING.name,
                pid = pid,
                exitCode = null,
                error = null,
                restartCount = if (isAutoRetry) session.restartCount else 0,
                nextRetryAt = null
            )

            val settings = preferences.settings.first()
            if (isAutoRetry) {
                repository.logActivity(
                    type = ActivityType.RECOVERY,
                    title = "Recovered: ${session.name}",
                    detail = "Auto-restart attempt #${session.restartCount} succeeded.",
                    projectId = session.projectId,
                    sessionId = sessionId
                )
                notificationHelper.postEvent(
                    EventNotificationKind.RECOVERED,
                    "Recovery successful: ${session.name}",
                    "Session restarted on attempt #${session.restartCount}.",
                    settings
                )
            } else {
                repository.logActivity(
                    type = ActivityType.PROCESS,
                    title = "Started: ${session.name}",
                    detail = "Shell ${termuxBridge.activeShellPath}${pid?.let { " • PID $it" } ?: ""}",
                    projectId = session.projectId,
                    sessionId = sessionId
                )
                notificationHelper.postEvent(
                    EventNotificationKind.STARTED,
                    "Project started: ${session.name}",
                    "Running under supervisor.",
                    settings
                )
            }
            refreshServiceNotification()
            monitorProcess(sessionId, process, logFile)
        } finally {
            lock.set(false)
        }
    }

    private fun monitorProcess(sessionId: String, process: Process, logFile: File) {
        scope.launch {
            val readerJob = launch {
                runCatching {
                    BufferedReader(InputStreamReader(process.inputStream)).useLines { lines ->
                        lines.forEach { line ->
                            appendLog(sessionId, logFile, line)
                        }
                    }
                }
            }

            val exitCode = runCatching { process.waitFor() }.getOrDefault(-1)
            readerJob.join()
            activeProcesses.remove(sessionId)

            val userStopped = stopRequested[sessionId]?.get() == true
            val session = repository.getSessionById(sessionId) ?: return@launch
            val settings = preferences.settings.first()

            if (userStopped) {
                appendLog(sessionId, logFile, "[SUPERVISOR] Stopped gracefully (exit=$exitCode).")
                repository.updateSessionState(
                    id = sessionId,
                    status = SessionStatus.STOPPED.name,
                    pid = null,
                    exitCode = exitCode,
                    error = null,
                    restartCount = 0,
                    nextRetryAt = null
                )
                repository.logActivity(
                    type = ActivityType.PROCESS,
                    title = "Stopped: ${session.name}",
                    detail = "Graceful shutdown (exit=$exitCode).",
                    projectId = session.projectId,
                    sessionId = sessionId
                )
                notificationHelper.postEvent(
                    EventNotificationKind.STOPPED,
                    "Project stopped: ${session.name}",
                    "Exit code: $exitCode",
                    settings
                )
                refreshServiceNotification()
                return@launch
            }

            val policy = RestartPolicy.fromName(session.restartPolicy)
            val crashed = exitCode != 0
            appendLog(
                sessionId,
                logFile,
                "[SUPERVISOR] Process exited (code=$exitCode, policy=${policy.label})."
            )

            val maxAllowed = if (session.maxRestarts > 0) session.maxRestarts else settings.defaultMaxRestarts
            val shouldRestart = BackoffPolicy.shouldAutoRestart(
                policy = policy,
                userRequestedStop = false,
                exitCode = exitCode,
                currentRestartCount = session.restartCount,
                maxRestarts = maxAllowed,
                autoRecoveryEnabled = settings.autoRecoveryEnabled
            )

            if (shouldRestart) {
                val nextAttempt = session.restartCount + 1
                val delayMs = BackoffPolicy.calculateDelayMs(nextAttempt)
                val retryAt = System.currentTimeMillis() + delayMs

                repository.updateSessionState(
                    id = sessionId,
                    status = SessionStatus.RESTARTING.name,
                    pid = null,
                    exitCode = exitCode,
                    error = "Exited ($exitCode). Retrying in ${delayMs / 1000}s ($nextAttempt/$maxAllowed).",
                    restartCount = nextAttempt,
                    nextRetryAt = retryAt
                )
                repository.logActivity(
                    type = ActivityType.RECOVERY,
                    title = "Auto-restart scheduled: ${session.name}",
                    detail = "Exit=$exitCode • Attempt $nextAttempt/$maxAllowed in ${delayMs / 1000}s.",
                    projectId = session.projectId,
                    sessionId = sessionId,
                    isError = crashed
                )
                notificationHelper.postEvent(
                    EventNotificationKind.CRASHED,
                    "Auto-restarting: ${session.name}",
                    "Attempt $nextAttempt/$maxAllowed in ${delayMs / 1000}s (exit $exitCode).",
                    settings
                )

                val job = scope.launch {
                    delay(delayMs)
                    if (stopRequested[sessionId]?.get() != true) {
                        startSession(sessionId, isAutoRetry = true)
                    }
                }
                retryJobs[sessionId] = job
            } else {
                val finalStatus = if (crashed) SessionStatus.CRASHED else SessionStatus.STOPPED
                val errorNote = if (crashed) {
                    if (session.restartCount >= maxAllowed && maxAllowed > 0) {
                        "Crash limit reached ($maxAllowed/$maxAllowed). Auto-restart paused."
                    } else {
                        "Process exited unexpectedly (code=$exitCode)."
                    }
                } else {
                    null
                }
                repository.updateSessionState(
                    id = sessionId,
                    status = finalStatus.name,
                    pid = null,
                    exitCode = exitCode,
                    error = errorNote,
                    restartCount = session.restartCount,
                    nextRetryAt = null
                )
                if (crashed) {
                    repository.logActivity(
                        type = ActivityType.PROCESS,
                        title = "Crashed: ${session.name}",
                        detail = errorNote ?: "Exit code $exitCode",
                        projectId = session.projectId,
                        sessionId = sessionId,
                        isError = true
                    )
                    notificationHelper.postEvent(
                        EventNotificationKind.CRASHED,
                        "Project crashed: ${session.name}",
                        errorNote ?: "Exit code $exitCode",
                        settings
                    )
                } else {
                    repository.logActivity(
                        type = ActivityType.PROCESS,
                        title = "Completed: ${session.name}",
                        detail = "Process exited cleanly (code=0).",
                        projectId = session.projectId,
                        sessionId = sessionId
                    )
                }
            }
            refreshServiceNotification()
        }
    }

    suspend fun stopSession(sessionId: String): Result<Unit> = runCatching {
        stopRequested.getOrPut(sessionId) { AtomicBoolean(false) }.set(true)
        retryJobs.remove(sessionId)?.cancel()

        val session = repository.getSessionById(sessionId)
        val process = activeProcesses[sessionId]
        if (process == null) {
            if (session != null) {
                repository.updateSessionState(
                    id = sessionId,
                    status = SessionStatus.STOPPED.name,
                    pid = null,
                    exitCode = session.lastExitCode,
                    error = null,
                    restartCount = 0,
                    nextRetryAt = null
                )
            }
            refreshServiceNotification()
            return@runCatching
        }

        repository.updateSessionState(
            id = sessionId,
            status = SessionStatus.STOPPING.name,
            pid = extractPidSafely(process),
            exitCode = null,
            error = null,
            restartCount = 0,
            nextRetryAt = null
        )

        process.destroy()
        val stopped = runCatching { process.waitFor(2, TimeUnit.SECONDS) }.getOrDefault(false)
        if (!stopped && process.isAlive) {
            process.destroyForcibly()
        }
        activeProcesses.remove(sessionId)
        repository.updateSessionState(
            id = sessionId,
            status = SessionStatus.STOPPED.name,
            pid = null,
            exitCode = runCatching { process.exitValue() }.getOrNull(),
            error = null,
            restartCount = 0,
            nextRetryAt = null
        )
        refreshServiceNotification()
    }

    suspend fun restartSession(sessionId: String): Result<Unit> {
        stopSession(sessionId)
        delay(250)
        return startSession(sessionId, isAutoRetry = false)
    }

    suspend fun startAll() {
        val sessions = repository.getAllSessions()
        sessions.forEach { session ->
            if (activeProcesses[session.id]?.isAlive != true) {
                startSession(session.id)
            }
        }
    }

    suspend fun stopAll() {
        val sessions = repository.getAllSessions()
        sessions.forEach { session ->
            stopSession(session.id)
        }
        stopServiceIfIdle()
    }

    suspend fun restartAll() {
        val sessions = repository.getAllSessions()
        sessions.forEach { session ->
            restartSession(session.id)
        }
    }

    fun clearSessionLogs(sessionId: String) {
        sessionLogs.remove(sessionId)
        val file = File(termuxBridge.logsDirectory, "${sessionId}.log")
        if (file.exists()) {
            file.writeText("")
        }
        _logsFlow.value = sessionLogs.mapValues { it.value.toList() }
    }

    private fun appendLog(sessionId: String, logFile: File, rawLine: String) {
        val safeLine = EnvRedactor.redact(rawLine)
        val deque = sessionLogs.getOrPut(sessionId) { ArrayDeque() }
        synchronized(deque) {
            if (deque.size >= 300) deque.removeFirst()
            deque.addLast(safeLine)
            _logsFlow.value = _logsFlow.value + (sessionId to deque.toList())
        }
        runCatching {
            if (logFile.length() > 512 * 1024L) {
                logFile.writeText(safeLine + "\n")
            } else {
                logFile.appendText(safeLine + "\n")
            }
        }
    }

    private fun readLogFileTail(sessionId: String): List<String> {
        val file = File(termuxBridge.logsDirectory, "${sessionId}.log")
        if (!file.exists()) return emptyList()
        return runCatching {
            file.readLines().takeLast(200)
        }.getOrDefault(emptyList())
    }

    private fun ensureLogFile(session: SessionEntity): File {
        val target = if (session.logFilePath.isNotBlank()) {
            File(session.logFilePath)
        } else {
            File(termuxBridge.logsDirectory, "${session.id}.log")
        }
        target.parentFile?.mkdirs()
        if (!target.exists()) target.createNewFile()
        return target
    }

    private fun extractPidSafely(process: Process): Long? {
        return try {
            val pidMethod = Process::class.java.getMethod("pid")
            (pidMethod.invoke(process) as? Long)
        } catch (_: Exception) {
            // Android API < 35 fallback: parse UNIXProcess toString "pid=1234"
            Regex("pid=(\\d+)").find(process.toString())?.groupValues?.getOrNull(1)?.toLongOrNull()
        }
    }

    private fun ensureForegroundService() {
        runCatching {
            val intent = Intent(context, CuyaSupervisorService::class.java).apply {
                action = CuyaSupervisorService.ACTION_START_FOREGROUND
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
    }

    private suspend fun refreshServiceNotification() {
        val all = repository.getAllSessions()
        val running = activeProcesses.count { it.value.isAlive }
        notificationHelper.updateSupervisorNotification(running, all.size)
    }

    private fun stopServiceIfIdle() {
        if (activeProcesses.isEmpty()) {
            runCatching {
                context.stopService(Intent(context, CuyaSupervisorService::class.java))
            }
        }
    }
}
