package com.example.ui.state

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.CuyaApplication
import com.example.core.CommandPresets
import com.example.core.EnvRedactor
import com.example.core.FileOperations
import com.example.core.ProjectDetector
import com.example.core.ProjectLaunchPipeline
import com.example.core.RuntimeEngineMode
import com.example.core.StorageBoundary
import com.example.core.StorageBoundaryKind
import com.example.core.TermuxCompatibilityReport
import com.example.data.db.ActivityEventEntity
import com.example.data.db.CustomCommandEntity
import com.example.data.db.FolderBookmarkEntity
import com.example.data.db.ProjectEntity
import com.example.data.db.SessionEntity
import com.example.data.model.ActivityType
import com.example.data.model.DetectedProjectConfig
import com.example.data.model.FileItem
import com.example.data.model.RestartPolicy
import com.example.data.model.RuntimeKind
import com.example.data.model.RuntimeStatus
import com.example.data.model.SessionStatus
import com.example.data.model.SystemTelemetry
import com.example.data.model.TerminalLine
import com.example.data.model.TerminalTab
import com.example.data.prefs.UserSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong

data class FileBrowserState(
    val currentPath: String = "",
    val rootPath: String = "",
    val items: List<FileItem> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val clipboardPaths: List<String> = emptyList(),
    val clipboardMove: Boolean = false,
    val searchQuery: String = "",
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val previewFile: FileItem? = null,
    val previewContent: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as CuyaApplication).container
    private val repository = container.repository
    private val preferences = container.preferences
    private val termuxBridge = container.termuxBridge
    private val telemetryProvider = container.telemetryProvider
    val supervisor = container.supervisor

    private val lineSeq = AtomicLong(1L)

    val projects: StateFlow<List<ProjectEntity>> = repository.projects
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val sessions: StateFlow<List<SessionEntity>> = repository.sessions
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val customCommands: StateFlow<List<CustomCommandEntity>> = repository.customCommands
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recentActivities: StateFlow<List<ActivityEventEntity>> = repository.recentActivities
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks: StateFlow<List<FolderBookmarkEntity>> = repository.bookmarks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<UserSettings> = preferences.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserSettings())

    val sessionLogs: StateFlow<Map<String, List<String>>> = supervisor.logsFlow
    val serviceRunning: StateFlow<Boolean> = supervisor.serviceRunning

    private val _telemetry = MutableStateFlow(telemetryProvider.sample())
    val telemetry: StateFlow<SystemTelemetry> = _telemetry.asStateFlow()

    private val _compatibilityReport = MutableStateFlow(termuxBridge.buildCompatibilityReport())
    val compatibilityReport: StateFlow<TermuxCompatibilityReport> = _compatibilityReport.asStateFlow()

    private val _runtimes = MutableStateFlow<List<RuntimeStatus>>(emptyList())
    val runtimes: StateFlow<List<RuntimeStatus>> = _runtimes.asStateFlow()

    private val _runtimesLoading = MutableStateFlow(false)
    val runtimesLoading: StateFlow<Boolean> = _runtimesLoading.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _terminalTabs = MutableStateFlow(
        listOf(
            TerminalTab(
                id = "tab-main",
                title = "shell-1",
                workingDir = termuxBridge.homeDirectory.absolutePath,
                lines = listOf(
                    TerminalLine(
                        id = lineSeq.getAndIncrement(),
                        text = "CUYA TERMINAL MOD • ${termuxBridge.engineModeLabel}"
                    ),
                    TerminalLine(
                        id = lineSeq.getAndIncrement(),
                        text = "Shell: ${termuxBridge.activeShellPath}"
                    ),
                    TerminalLine(
                        id = lineSeq.getAndIncrement(),
                        text = "Home:  ${termuxBridge.homeDirectory.absolutePath}"
                    ),
                    TerminalLine(
                        id = lineSeq.getAndIncrement(),
                        text = "Type any Linux/POSIX command (e.g. ls -la, pwd, uname -a, env)."
                    )
                )
            )
        )
    )
    val terminalTabs: StateFlow<List<TerminalTab>> = _terminalTabs.asStateFlow()

    private val _activeTabId = MutableStateFlow("tab-main")
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _secondaryTabId = MutableStateFlow<String?>(null)
    val secondaryTabId: StateFlow<String?> = _secondaryTabId.asStateFlow()

    private val _fileState = MutableStateFlow(
        FileBrowserState(
            currentPath = termuxBridge.homeDirectory.absolutePath,
            rootPath = termuxBridge.homeDirectory.absolutePath
        )
    )
    val fileState: StateFlow<FileBrowserState> = _fileState.asStateFlow()

    init {
        viewModelScope.launch {
            supervisor.reconcileAfterAppRestart()
            ensureDefaultBookmarks()
            refreshDirectory(termuxBridge.homeDirectory.absolutePath, showHidden = settings.value.showHiddenFiles)
            scanRuntimes()
        }
        viewModelScope.launch {
            while (true) {
                _telemetry.value = withContext(Dispatchers.IO) { telemetryProvider.sample() }
                delay(4000)
            }
        }
    }

    private suspend fun ensureDefaultBookmarks() {
        val home = termuxBridge.homeDirectory.absolutePath
        val projectsDir = File(termuxBridge.homeDirectory, "projects").apply { mkdirs() }.absolutePath
        val scriptsDir = File(termuxBridge.homeDirectory, "scripts").apply { mkdirs() }.absolutePath
        repository.upsertBookmark(FolderBookmarkEntity(home, "Home", isFavorite = true))
        repository.upsertBookmark(FolderBookmarkEntity(projectsDir, "Projects", isFavorite = true))
        repository.upsertBookmark(FolderBookmarkEntity(scriptsDir, "Scripts", isFavorite = false))
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun emitMessage(msg: String) {
        _toastMessage.value = msg
    }

    fun refreshTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            _telemetry.value = telemetryProvider.sample()
            _compatibilityReport.value = termuxBridge.buildCompatibilityReport()
        }
    }

    fun dispatchCommandToTermux(command: String, workingDir: String, label: String = "Terminal Command", projectId: String? = null) {
        viewModelScope.launch {
            termuxBridge.dispatchToExternalTermux(
                command = command,
                workingDir = workingDir,
                background = false,
                label = label,
                projectId = projectId
            ).onSuccess {
                repository.logActivity(
                    type = ActivityType.COMMAND,
                    title = "Dispatched via RUN_COMMAND",
                    detail = command,
                    projectId = projectId
                )
                _toastMessage.value = "Sent command to official Termux."
            }.onFailure { err ->
                _toastMessage.value = err.message ?: "Could not dispatch to Termux."
            }
        }
    }

    fun scanRuntimes() {
        viewModelScope.launch {
            _runtimesLoading.value = true
            _runtimes.value = termuxBridge.detectRuntimes()
            _compatibilityReport.value = termuxBridge.buildCompatibilityReport()
            _runtimesLoading.value = false
        }
    }

    // --- Terminal Operations ---

    fun selectTerminalTab(tabId: String) {
        _activeTabId.value = tabId
    }

    fun createTerminalTab(title: String? = null, workingDir: String = termuxBridge.homeDirectory.absolutePath) {
        val index = _terminalTabs.value.size + 1
        val newTab = TerminalTab(
            id = "tab-${UUID.randomUUID().toString().take(8)}",
            title = title ?: "shell-$index",
            workingDir = workingDir,
            lines = listOf(
                TerminalLine(
                    id = lineSeq.getAndIncrement(),
                    text = "New session opened in $workingDir"
                )
            )
        )
        _terminalTabs.update { it + newTab }
        _activeTabId.value = newTab.id
        if (_secondaryTabId.value == null && _terminalTabs.value.size >= 2) {
            _secondaryTabId.value = newTab.id
        }
    }

    fun closeTerminalTab(tabId: String) {
        val current = _terminalTabs.value
        if (current.size <= 1) {
            clearTerminalTab(tabId)
            return
        }
        val remaining = current.filterNot { it.id == tabId }
        _terminalTabs.value = remaining
        if (_activeTabId.value == tabId) {
            _activeTabId.value = remaining.first().id
        }
        if (_secondaryTabId.value == tabId) {
            _secondaryTabId.value = remaining.firstOrNull { it.id != _activeTabId.value }?.id
        }
    }

    fun clearTerminalTab(tabId: String) {
        _terminalTabs.update { tabs ->
            tabs.map { if (it.id == tabId) it.copy(lines = emptyList()) else it }
        }
    }

    fun runTerminalCommand(tabId: String, rawCommand: String) {
        val command = rawCommand.trim()
        if (command.isEmpty()) return

        if (command == "clear") {
            clearTerminalTab(tabId)
            return
        }

        val targetTab = _terminalTabs.value.firstOrNull { it.id == tabId } ?: return
        val promptLine = TerminalLine(
            id = lineSeq.getAndIncrement(),
            text = "${File(targetTab.workingDir).name.ifBlank { "~" }} $ $command",
            isCommand = true
        )

        _terminalTabs.update { tabs ->
            tabs.map {
                if (it.id == tabId) it.copy(lines = (it.lines + promptLine).takeLast(500), isRunningCommand = true)
                else it
            }
        }

        viewModelScope.launch {
            // Honestly block fake pkg/apt success claims when running in fallback POSIX shell
            if (ProjectLaunchPipeline.isTermuxPackageCommand(command) &&
                !termuxBridge.engineMode.supportsTermuxPackages &&
                _runtimes.value.none { (it.id == "pkg" || it.id == "apt") && it.installed }
            ) {
                val warnLine = TerminalLine(
                    id = lineSeq.getAndIncrement(),
                    text = "[ENGINE] '${command.substringBefore(' ')}' requires official Termux bootstrap. Current mode: ${termuxBridge.engineMode.displayLabel}.",
                    isError = true
                )
                _terminalTabs.update { tabs ->
                    tabs.map {
                        if (it.id == tabId) it.copy(
                            lines = (it.lines + warnLine).takeLast(500),
                            isRunningCommand = false,
                            lastExitCode = 127
                        ) else it
                    }
                }
                return@launch
            }

            repository.logActivity(
                type = ActivityType.COMMAND,
                title = "Executed in ${targetTab.title}",
                detail = command
            )

            // Handle `cd <dir>` persistently within the tab
            if (command == "cd" || command.startsWith("cd ")) {
                val arg = command.removePrefix("cd").trim()
                val resolved = when {
                    arg.isEmpty() || arg == "~" -> termuxBridge.homeDirectory
                    arg.startsWith("/") -> File(arg)
                    arg.startsWith("~/") -> File(termuxBridge.homeDirectory, arg.removePrefix("~/"))
                    else -> File(targetTab.workingDir, arg)
                }.canonicalFile

                val outputLine = if (resolved.exists() && resolved.isDirectory) {
                    _terminalTabs.update { tabs ->
                        tabs.map {
                            if (it.id == tabId) it.copy(
                                workingDir = resolved.absolutePath,
                                isRunningCommand = false,
                                lastExitCode = 0
                            ) else it
                        }
                    }
                    return@launch
                } else {
                    TerminalLine(
                        id = lineSeq.getAndIncrement(),
                        text = "cd: no such directory: ${arg.ifBlank { resolved.absolutePath }}",
                        isError = true
                    )
                }
                _terminalTabs.update { tabs ->
                    tabs.map {
                        if (it.id == tabId) it.copy(
                            lines = (it.lines + outputLine).takeLast(500),
                            isRunningCommand = false,
                            lastExitCode = 1
                        ) else it
                    }
                }
                return@launch
            }

            val result = termuxBridge.executeCommand(
                command = command,
                workingDir = File(targetTab.workingDir)
            )

            val newLines = mutableListOf<TerminalLine>()
            if (result.stdout.isNotBlank()) {
                result.stdout.lineSequence().forEach { line ->
                    newLines += TerminalLine(lineSeq.getAndIncrement(), EnvRedactor.redact(line))
                }
            }
            if (result.stderr.isNotBlank()) {
                result.stderr.lineSequence().forEach { line ->
                    newLines += TerminalLine(lineSeq.getAndIncrement(), EnvRedactor.redact(line), isError = true)
                }
            }
            if (newLines.isEmpty() && result.exitCode != 0) {
                newLines += TerminalLine(lineSeq.getAndIncrement(), "Exited with status ${result.exitCode}", isError = true)
            }

            _terminalTabs.update { tabs ->
                tabs.map {
                    if (it.id == tabId) it.copy(
                        lines = (it.lines + newLines).takeLast(500),
                        isRunningCommand = false,
                        lastExitCode = result.exitCode
                    ) else it
                }
            }
        }
    }

    // --- Project Manager & Command Center ---

    fun detectProjectAt(path: String): DetectedProjectConfig {
        return ProjectDetector.detect(File(path))
    }

    fun registerProject(
        id: String? = null,
        name: String,
        path: String,
        runtime: RuntimeKind,
        startupCommand: String,
        workingDirectory: String,
        envVarsRaw: String,
        restartPolicy: RestartPolicy,
        maxRestarts: Int,
        port: Int?,
        manifestFile: String? = null,
        isFavorite: Boolean = false
    ) {
        viewModelScope.launch {
            val cleanName = name.trim().ifBlank { File(path).name.ifBlank { "Untitled Project" } }
            val cleanPath = path.trim().ifBlank { termuxBridge.homeDirectory.absolutePath }
            val cleanCwd = workingDirectory.trim().ifBlank { cleanPath }
            val projectId = id ?: "proj-${UUID.randomUUID().toString().take(8)}"

            File(cleanCwd).mkdirs()
            val project = ProjectEntity(
                id = projectId,
                name = cleanName,
                path = cleanPath,
                runtime = runtime.name,
                startupCommand = startupCommand.trim(),
                workingDirectory = cleanCwd,
                envVarsRaw = envVarsRaw.trim(),
                restartPolicy = restartPolicy.name,
                maxRestarts = maxRestarts.coerceIn(0, 10),
                port = port,
                manifestFile = manifestFile,
                isFavorite = isFavorite,
                lastAccessedAt = System.currentTimeMillis()
            )
            repository.upsertProject(project)

            val existingSession = repository.getSessionByProjectId(projectId)
            val session = (existingSession ?: SessionEntity(
                id = "sess-${UUID.randomUUID().toString().take(8)}",
                projectId = projectId,
                name = cleanName,
                projectPath = cleanCwd,
                runtime = runtime.name,
                startupCommand = startupCommand.trim(),
                envVarsRaw = envVarsRaw.trim(),
                port = port,
                logFilePath = File(termuxBridge.logsDirectory, "$projectId.log").absolutePath,
                restartPolicy = restartPolicy.name,
                maxRestarts = maxRestarts.coerceIn(0, 10),
                status = SessionStatus.STOPPED.name
            )).copy(
                name = cleanName,
                projectPath = cleanCwd,
                runtime = runtime.name,
                startupCommand = startupCommand.trim(),
                envVarsRaw = envVarsRaw.trim(),
                port = port,
                restartPolicy = restartPolicy.name,
                maxRestarts = maxRestarts.coerceIn(0, 10)
            )
            repository.upsertSession(session)
            repository.logActivity(
                type = ActivityType.PROJECT,
                title = if (id == null) "Registered project: $cleanName" else "Updated project: $cleanName",
                detail = "${runtime.label} • $cleanCwd",
                projectId = projectId,
                sessionId = session.id
            )
            _toastMessage.value = if (id == null) "Project '$cleanName' registered." else "Project '$cleanName' updated."
        }
    }

    fun removeProject(project: ProjectEntity) {
        viewModelScope.launch {
            val linked = repository.getSessionByProjectId(project.id)
            if (linked != null) {
                supervisor.stopSession(linked.id)
                repository.deleteSession(linked.id)
            }
            repository.deleteProject(project.id)
            repository.logActivity(
                type = ActivityType.PROJECT,
                title = "Removed project: ${project.name}",
                detail = "Unregistered from Cuya (files on disk preserved)."
            )
            _toastMessage.value = "Unregistered '${project.name}'. Files on disk were kept."
        }
    }

    fun toggleProjectFavorite(project: ProjectEntity) {
        viewModelScope.launch {
            repository.setProjectFavorite(project.id, !project.isFavorite)
        }
    }

    fun startProject(project: ProjectEntity) {
        viewModelScope.launch {
            val runtimeMatched = _runtimes.value.firstOrNull {
                when (RuntimeKind.fromName(project.runtime)) {
                    RuntimeKind.NODEJS -> it.id == "nodejs"
                    RuntimeKind.PYTHON -> it.id == "python"
                    RuntimeKind.PHP -> it.id == "php"
                    RuntimeKind.RUBY -> it.id == "ruby"
                    RuntimeKind.PERL -> it.id == "perl"
                    RuntimeKind.JAVA -> it.id == "java"
                    else -> true
                }
            }?.installed

            val preflight = ProjectLaunchPipeline.evaluate(
                project = project,
                appHomePath = termuxBridge.homeDirectory.absolutePath,
                engineMode = termuxBridge.engineMode,
                runtimeAvailable = runtimeMatched
            )
            if (!preflight.canProceed) {
                repository.logActivity(
                    type = ActivityType.PROJECT,
                    title = "Preflight blocked: ${project.name}",
                    detail = preflight.blockingReason ?: "Validation failed",
                    projectId = project.id,
                    isError = true
                )
                _toastMessage.value = preflight.blockingReason ?: "Preflight validation failed."
                return@launch
            }

            if (termuxBridge.engineMode == RuntimeEngineMode.ANDROID_POSIX_FALLBACK &&
                StorageBoundary.classify(preflight.resolvedDirectory, termuxBridge.homeDirectory.absolutePath) == StorageBoundaryKind.TERMUX_PRIVATE_HOME
            ) {
                _toastMessage.value = "Termux home requires RUN_COMMAND IPC or full termux-app fork."
                return@launch
            }

            repository.touchProject(project.id)
            val session = repository.getSessionByProjectId(project.id) ?: run {
                val created = SessionEntity(
                    id = "sess-${UUID.randomUUID().toString().take(8)}",
                    projectId = project.id,
                    name = project.name,
                    projectPath = project.workingDirectory,
                    runtime = project.runtime,
                    startupCommand = project.startupCommand,
                    envVarsRaw = project.envVarsRaw,
                    port = project.port,
                    logFilePath = File(termuxBridge.logsDirectory, "${project.id}.log").absolutePath,
                    restartPolicy = project.restartPolicy,
                    maxRestarts = project.maxRestarts
                )
                repository.upsertSession(created)
                created
            }
            supervisor.startSession(session.id)
                .onFailure { _toastMessage.value = it.message ?: "Failed to start session." }
        }
    }

    fun stopProject(project: ProjectEntity) {
        viewModelScope.launch {
            val session = repository.getSessionByProjectId(project.id) ?: return@launch
            supervisor.stopSession(session.id)
        }
    }

    fun restartProject(project: ProjectEntity) {
        viewModelScope.launch {
            val session = repository.getSessionByProjectId(project.id) ?: return@launch
            supervisor.restartSession(session.id)
        }
    }

    fun runCommandInNewTerminal(title: String, command: String, workingDir: String) {
        val dir = workingDir.ifBlank { termuxBridge.homeDirectory.absolutePath }
        createTerminalTab(title = title.take(16), workingDir = dir)
        val tabId = _activeTabId.value
        runTerminalCommand(tabId, command)
    }

    fun saveCustomCommand(
        label: String,
        command: String,
        workingDir: String,
        projectId: String?,
        description: String,
        destructiveOverride: Boolean
    ): String? {
        val error = CommandPresets.validateCustomCommand(label, command)
        if (error != null) return error
        val flagged = destructiveOverride || CommandPresets.isPotentiallyDestructive(command)
        viewModelScope.launch {
            repository.upsertCustomCommand(
                CustomCommandEntity(
                    id = "cmd-${UUID.randomUUID().toString().take(8)}",
                    label = label.trim(),
                    command = command.trim(),
                    workingDirectory = workingDir.trim(),
                    projectId = projectId,
                    isDestructive = flagged,
                    description = description.trim()
                )
            )
            _toastMessage.value = "Saved command button '${label.trim()}'."
        }
        return null
    }

    fun deleteCustomCommand(id: String) {
        viewModelScope.launch {
            repository.deleteCustomCommand(id)
        }
    }

    // --- Session Manager ---

    fun startSession(id: String) {
        viewModelScope.launch {
            supervisor.startSession(id)
                .onFailure { _toastMessage.value = it.message ?: "Unable to start session." }
        }
    }

    fun stopSession(id: String) {
        viewModelScope.launch { supervisor.stopSession(id) }
    }

    fun restartSession(id: String) {
        viewModelScope.launch { supervisor.restartSession(id) }
    }

    fun startAllSessions() {
        viewModelScope.launch { supervisor.startAll() }
    }

    fun stopAllSessions() {
        viewModelScope.launch { supervisor.stopAll() }
    }

    fun restartAllSessions() {
        viewModelScope.launch { supervisor.restartAll() }
    }

    fun clearSessionLogs(id: String) {
        supervisor.clearSessionLogs(id)
    }

    // --- File Explorer ---

    fun refreshDirectory(path: String = _fileState.value.currentPath, showHidden: Boolean = settings.value.showHiddenFiles) {
        viewModelScope.launch {
            _fileState.update { it.copy(isLoading = true, errorMessage = null) }
            val result = withContext(Dispatchers.IO) {
                FileOperations.listDirectory(File(path), showHidden)
            }
            result.onSuccess { list ->
                _fileState.update {
                    it.copy(
                        currentPath = path,
                        items = list,
                        selectedPaths = emptySet(),
                        isLoading = false,
                        errorMessage = null
                    )
                }
                repository.upsertBookmark(
                    FolderBookmarkEntity(
                        path = path,
                        label = File(path).name.ifBlank { "root" },
                        isFavorite = bookmarks.value.firstOrNull { b -> b.path == path }?.isFavorite ?: false,
                        lastAccessedAt = System.currentTimeMillis()
                    )
                )
            }.onFailure { err ->
                _fileState.update {
                    it.copy(isLoading = false, errorMessage = err.message ?: "Cannot open folder.")
                }
            }
        }
    }

    fun updateFileSearch(query: String) {
        _fileState.update { it.copy(searchQuery = query) }
    }

    fun toggleFileSelection(path: String) {
        _fileState.update { state ->
            val next = if (path in state.selectedPaths) state.selectedPaths - path else state.selectedPaths + path
            state.copy(selectedPaths = next)
        }
    }

    fun clearFileSelection() {
        _fileState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun stageClipboard(move: Boolean) {
        val selected = _fileState.value.selectedPaths.toList()
        if (selected.isEmpty()) return
        _fileState.update { it.copy(clipboardPaths = selected, clipboardMove = move, selectedPaths = emptySet()) }
        _toastMessage.value = "${selected.size} item(s) ready to ${if (move) "move" else "copy"}."
    }

    fun pasteClipboard() {
        val state = _fileState.value
        if (state.clipboardPaths.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val dest = File(state.currentPath)
            var ok = 0
            state.clipboardPaths.forEach { srcPath ->
                val src = File(srcPath)
                val res = if (state.clipboardMove) FileOperations.move(src, dest) else FileOperations.copy(src, dest)
                if (res.isSuccess) ok++
            }
            _fileState.update { it.copy(clipboardPaths = emptyList(), clipboardMove = false) }
            refreshDirectory(state.currentPath)
            repository.logActivity(
                type = ActivityType.FILE,
                title = "${if (state.clipboardMove) "Moved" else "Copied"} $ok item(s)",
                detail = state.currentPath
            )
            _toastMessage.value = "${if (state.clipboardMove) "Moved" else "Copied"} $ok item(s)."
        }
    }

    fun createFolder(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            FileOperations.createDirectory(File(_fileState.value.currentPath), name)
                .onSuccess {
                    refreshDirectory(_fileState.value.currentPath)
                    _toastMessage.value = "Created folder '$name'."
                }
                .onFailure { _toastMessage.value = it.message ?: "Could not create folder." }
        }
    }

    fun createFile(name: String) {
        viewModelScope.launch(Dispatchers.IO) {
            FileOperations.createFile(File(_fileState.value.currentPath), name)
                .onSuccess {
                    refreshDirectory(_fileState.value.currentPath)
                    _toastMessage.value = "Created file '$name'."
                }
                .onFailure { _toastMessage.value = it.message ?: "Could not create file." }
        }
    }

    fun renameFile(item: FileItem, newName: String) {
        viewModelScope.launch(Dispatchers.IO) {
            FileOperations.rename(File(item.path), newName)
                .onSuccess {
                    refreshDirectory(_fileState.value.currentPath)
                    _toastMessage.value = "Renamed to '$newName'."
                }
                .onFailure { _toastMessage.value = it.message ?: "Rename failed." }
        }
    }

    fun deletePaths(paths: List<String>) {
        viewModelScope.launch(Dispatchers.IO) {
            var count = 0
            paths.forEach { path ->
                if (FileOperations.delete(File(path)).isSuccess) count++
            }
            refreshDirectory(_fileState.value.currentPath)
            repository.logActivity(
                type = ActivityType.FILE,
                title = "Deleted $count item(s)",
                detail = _fileState.value.currentPath
            )
            _toastMessage.value = "Deleted $count item(s)."
        }
    }

    fun openPreview(item: FileItem) {
        viewModelScope.launch(Dispatchers.IO) {
            FileOperations.readPreview(File(item.path))
                .onSuccess { content ->
                    _fileState.update { it.copy(previewFile = item, previewContent = content) }
                }
                .onFailure { _toastMessage.value = it.message ?: "Cannot preview file." }
        }
    }

    fun closePreview() {
        _fileState.update { it.copy(previewFile = null, previewContent = "") }
    }

    fun savePreviewContent(content: String) {
        val target = _fileState.value.previewFile ?: return
        viewModelScope.launch(Dispatchers.IO) {
            FileOperations.writeTextFile(File(target.path), content)
                .onSuccess {
                    _fileState.update { it.copy(previewContent = content) }
                    refreshDirectory(_fileState.value.currentPath)
                    _toastMessage.value = "Saved '${target.name}'."
                }
                .onFailure { _toastMessage.value = it.message ?: "Failed to save file." }
        }
    }

    fun toggleCurrentFolderFavorite() {
        val path = _fileState.value.currentPath
        val existing = bookmarks.value.firstOrNull { it.path == path }
        viewModelScope.launch {
            repository.upsertBookmark(
                FolderBookmarkEntity(
                    path = path,
                    label = File(path).name.ifBlank { "home" },
                    isFavorite = !(existing?.isFavorite ?: false),
                    lastAccessedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveSafTreeUri(uriString: String) {
        viewModelScope.launch {
            preferences.setSafTreeUri(uriString)
            repository.upsertBookmark(
                FolderBookmarkEntity(
                    path = uriString,
                    label = "SAF Folder",
                    isFavorite = true,
                    isSafUri = true
                )
            )
            _toastMessage.value = "External folder access granted via SAF."
        }
    }

    // --- Settings ---

    fun setAccentPreset(id: String) = viewModelScope.launch { preferences.setAccentPreset(id) }
    fun setTerminalFontSize(sizeSp: Int) = viewModelScope.launch { preferences.setTerminalFontSize(sizeSp) }
    fun setShowExtraKeys(enabled: Boolean) = viewModelScope.launch { preferences.setShowExtraKeys(enabled) }
    fun setSplitTerminal(enabled: Boolean) = viewModelScope.launch { preferences.setSplitTerminal(enabled) }
    fun setAutoRecovery(enabled: Boolean) = viewModelScope.launch { preferences.setAutoRecovery(enabled) }
    fun setBootRecovery(enabled: Boolean) = viewModelScope.launch { preferences.setBootRecovery(enabled) }
    fun setMaxRestarts(count: Int) = viewModelScope.launch { preferences.setMaxRestarts(count) }
    fun setNotificationToggle(key: String, enabled: Boolean) = viewModelScope.launch { preferences.setNotificationToggle(key, enabled) }
    fun setFileGridMode(enabled: Boolean) = viewModelScope.launch { preferences.setFileGridMode(enabled) }
    fun setShowHiddenFiles(enabled: Boolean) = viewModelScope.launch {
        preferences.setShowHiddenFiles(enabled)
        refreshDirectory(_fileState.value.currentPath, showHidden = enabled)
    }
    fun setHapticFeedback(enabled: Boolean) = viewModelScope.launch { preferences.setHapticFeedback(enabled) }
    fun clearActivities() = viewModelScope.launch { repository.clearActivities() }
}
