package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.navigation.CuyaRoute
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FileExplorerScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.RuntimesScreen
import com.example.ui.screens.SessionsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.state.MainViewModel
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AmoledBase
import com.example.ui.theme.AmoledVoid
import com.example.ui.theme.CuyaTerminalTheme
import com.example.ui.theme.SurfacePurpleTint
import com.example.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CuyaRootApp(viewModel: MainViewModel = viewModel()) {
    val context = LocalContext.current
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val sessions by viewModel.sessions.collectAsStateWithLifecycle()
    val customCommands by viewModel.customCommands.collectAsStateWithLifecycle()
    val activities by viewModel.recentActivities.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val compatibilityReport by viewModel.compatibilityReport.collectAsStateWithLifecycle()
    val runtimes by viewModel.runtimes.collectAsStateWithLifecycle()
    val runtimesLoading by viewModel.runtimesLoading.collectAsStateWithLifecycle()
    val terminalTabs by viewModel.terminalTabs.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val secondaryTabId by viewModel.secondaryTabId.collectAsStateWithLifecycle()
    val fileState by viewModel.fileState.collectAsStateWithLifecycle()
    val logsMap by viewModel.sessionLogs.collectAsStateWithLifecycle()
    val serviceRunning by viewModel.serviceRunning.collectAsStateWithLifecycle()
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    var currentRoute by remember { mutableStateOf(CuyaRoute.DASHBOARD) }
    var pendingProjectPath by remember { mutableStateOf<String?>(null) }
    var selectedLogSessionId by remember { mutableStateOf<String?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Graceful handling: Supervisor works without banner if denied */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    if (currentRoute != CuyaRoute.DASHBOARD) {
        BackHandler {
            currentRoute = CuyaRoute.DASHBOARD
        }
    }

    val accent = AccentPreset.fromId(settings.accentPresetId)
    val bottomRoutes = remember { CuyaRoute.entries.filter { it.showInBottomNav } }
    val isSecondaryRoute = !currentRoute.showInBottomNav

    CuyaTerminalTheme(accentPreset = accent) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(AmoledVoid)
        ) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = AmoledVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    if (isSecondaryRoute) {
                        TopAppBar(
                            title = { Text(currentRoute.label) },
                            navigationIcon = {
                                IconButton(
                                    onClick = { currentRoute = CuyaRoute.DASHBOARD },
                                    modifier = Modifier.testTag("secondary_back_btn")
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = "Back to dashboard"
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = AmoledBase,
                                titleContentColor = MaterialTheme.colorScheme.onBackground
                            )
                        )
                    }
                },
                bottomBar = {
                    if (!useRail && !isSecondaryRoute) {
                        NavigationBar(
                            containerColor = AmoledBase,
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            bottomRoutes.forEach { dest ->
                                val selected = currentRoute == dest
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentRoute = dest },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.tertiary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = SurfacePurpleTint,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    ),
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail && !isSecondaryRoute) {
                        NavigationRail(
                            containerColor = AmoledBase,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            bottomRoutes.forEach { dest ->
                                val selected = currentRoute == dest
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentRoute = dest },
                                    icon = {
                                        Icon(
                                            if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.tertiary,
                                        selectedTextColor = MaterialTheme.colorScheme.tertiary,
                                        indicatorColor = SurfacePurpleTint,
                                        unselectedIconColor = TextSecondary,
                                        unselectedTextColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        Crossfade(targetState = currentRoute, label = "cuya_nav") { route ->
                            when (route) {
                                CuyaRoute.DASHBOARD -> DashboardScreen(
                                    telemetry = telemetry,
                                    projects = projects,
                                    sessions = sessions,
                                    activities = activities,
                                    serviceRunning = serviceRunning,
                                    onOpenTerminal = { currentRoute = CuyaRoute.TERMINAL },
                                    onAddProject = { currentRoute = CuyaRoute.PROJECTS },
                                    onOpenFiles = { currentRoute = CuyaRoute.FILES },
                                    onOpenRuntimes = { currentRoute = CuyaRoute.RUNTIMES },
                                    onOpenSettings = { currentRoute = CuyaRoute.SETTINGS },
                                    onOpenSessions = { currentRoute = CuyaRoute.SESSIONS },
                                    onOpenProject = { currentRoute = CuyaRoute.PROJECTS },
                                    onStartAll = viewModel::startAllSessions,
                                    onStopAll = viewModel::stopAllSessions,
                                    onRestartAll = viewModel::restartAllSessions,
                                    onRefreshTelemetry = viewModel::refreshTelemetry
                                )
                                CuyaRoute.TERMINAL -> TerminalScreen(
                                    tabs = terminalTabs,
                                    activeTabId = activeTabId,
                                    secondaryTabId = secondaryTabId,
                                    settings = settings,
                                    activeShellPath = telemetry.activeShellPath,
                                    compatibilityReport = compatibilityReport,
                                    onSelectTab = viewModel::selectTerminalTab,
                                    onNewTab = { viewModel.createTerminalTab() },
                                    onCloseTab = viewModel::closeTerminalTab,
                                    onClearTab = viewModel::clearTerminalTab,
                                    onToggleSplit = viewModel::setSplitTerminal,
                                    onRunCommand = viewModel::runTerminalCommand,
                                    onSendToTermux = { cmd, cwd -> viewModel.dispatchCommandToTermux(cmd, cwd) },
                                    onNotify = viewModel::emitMessage
                                )
                                CuyaRoute.PROJECTS -> ProjectsScreen(
                                    projects = projects,
                                    sessions = sessions,
                                    customCommands = customCommands,
                                    defaultHomeDir = fileState.rootPath,
                                    initialDialogPath = pendingProjectPath,
                                    onConsumeInitialDialogPath = { pendingProjectPath = null },
                                    onDetectProject = viewModel::detectProjectAt,
                                    onRegisterProject = viewModel::registerProject,
                                    onRemoveProject = viewModel::removeProject,
                                    onToggleFavorite = viewModel::toggleProjectFavorite,
                                    onStartProject = viewModel::startProject,
                                    onStopProject = viewModel::stopProject,
                                    onRestartProject = viewModel::restartProject,
                                    onOpenInTerminal = { title, cmd, cwd ->
                                        viewModel.runCommandInNewTerminal(title, cmd, cwd)
                                        currentRoute = CuyaRoute.TERMINAL
                                    },
                                    onOpenFolder = { path ->
                                        viewModel.refreshDirectory(path)
                                        currentRoute = CuyaRoute.FILES
                                    },
                                    onViewLogs = { sess ->
                                        selectedLogSessionId = sess?.id
                                        currentRoute = CuyaRoute.SESSIONS
                                    },
                                    onSaveCustomCommand = viewModel::saveCustomCommand,
                                    onDeleteCustomCommand = viewModel::deleteCustomCommand
                                )
                                CuyaRoute.FILES -> FileExplorerScreen(
                                    fileState = fileState,
                                    bookmarks = bookmarks,
                                    settings = settings,
                                    onNavigate = { viewModel.refreshDirectory(it) },
                                    onSearchChange = viewModel::updateFileSearch,
                                    onToggleGrid = viewModel::setFileGridMode,
                                    onToggleSelect = viewModel::toggleFileSelection,
                                    onClearSelection = viewModel::clearFileSelection,
                                    onStageCopy = { viewModel.stageClipboard(move = false) },
                                    onStageMove = { viewModel.stageClipboard(move = true) },
                                    onPaste = viewModel::pasteClipboard,
                                    onCreateFolder = viewModel::createFolder,
                                    onCreateFile = viewModel::createFile,
                                    onRename = viewModel::renameFile,
                                    onDeletePaths = viewModel::deletePaths,
                                    onPreview = viewModel::openPreview,
                                    onClosePreview = viewModel::closePreview,
                                    onSavePreview = viewModel::savePreviewContent,
                                    onToggleFavorite = viewModel::toggleCurrentFolderFavorite,
                                    onSaveSafUri = viewModel::saveSafTreeUri,
                                    onOpenInTerminal = { path ->
                                        viewModel.createTerminalTab(workingDir = path)
                                        currentRoute = CuyaRoute.TERMINAL
                                    },
                                    onRegisterAsProject = { path ->
                                        pendingProjectPath = path
                                        currentRoute = CuyaRoute.PROJECTS
                                    }
                                )
                                CuyaRoute.SESSIONS -> SessionsScreen(
                                    sessions = sessions,
                                    logsMap = logsMap,
                                    selectedLogSessionId = selectedLogSessionId,
                                    onSelectLogSession = { selectedLogSessionId = it },
                                    onStartSession = viewModel::startSession,
                                    onStopSession = viewModel::stopSession,
                                    onRestartSession = viewModel::restartSession,
                                    onStartAll = viewModel::startAllSessions,
                                    onStopAll = viewModel::stopAllSessions,
                                    onRestartAll = viewModel::restartAllSessions,
                                    onClearLogs = viewModel::clearSessionLogs
                                )
                                CuyaRoute.RUNTIMES -> RuntimesScreen(
                                    runtimes = runtimes,
                                    isLoading = runtimesLoading,
                                    onRescan = viewModel::scanRuntimes,
                                    onNotify = viewModel::emitMessage
                                )
                                CuyaRoute.SETTINGS -> SettingsScreen(
                                    settings = settings,
                                    telemetry = telemetry,
                                    compatibilityReport = compatibilityReport,
                                    onAccentChange = viewModel::setAccentPreset,
                                    onFontSizeChange = viewModel::setTerminalFontSize,
                                    onExtraKeysToggle = viewModel::setShowExtraKeys,
                                    onSplitToggle = viewModel::setSplitTerminal,
                                    onShowHiddenToggle = viewModel::setShowHiddenFiles,
                                    onAutoRecoveryToggle = viewModel::setAutoRecovery,
                                    onBootRecoveryToggle = viewModel::setBootRecovery,
                                    onMaxRestartsChange = viewModel::setMaxRestarts,
                                    onNotificationToggle = viewModel::setNotificationToggle,
                                    onHapticToggle = viewModel::setHapticFeedback,
                                    onClearActivities = viewModel::clearActivities
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
