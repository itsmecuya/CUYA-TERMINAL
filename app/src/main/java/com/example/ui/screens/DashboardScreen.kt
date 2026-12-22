package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.History
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.ActivityEventEntity
import com.example.data.db.ProjectEntity
import com.example.data.db.SessionEntity
import com.example.data.model.RuntimeKind
import com.example.data.model.SessionStatus
import com.example.data.model.SystemTelemetry
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CuyaPanel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MetricBar
import com.example.ui.components.QuickActionTile
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatBytes
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.StatusCrashed
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.StatusStopped
import com.example.ui.theme.SurfaceElevated1
import com.example.ui.theme.SurfaceElevated2
import com.example.ui.theme.SurfacePurpleTint
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    telemetry: SystemTelemetry,
    projects: List<ProjectEntity>,
    sessions: List<SessionEntity>,
    activities: List<ActivityEventEntity>,
    serviceRunning: Boolean,
    onOpenTerminal: () -> Unit,
    onAddProject: () -> Unit,
    onOpenFiles: () -> Unit,
    onOpenRuntimes: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenSessions: () -> Unit,
    onOpenProject: (ProjectEntity) -> Unit,
    onStartAll: () -> Unit,
    onStopAll: () -> Unit,
    onRestartAll: () -> Unit,
    onRefreshTelemetry: () -> Unit
) {
    var showStopAllConfirm by remember { mutableStateOf(false) }

    val runningCount = sessions.count { SessionStatus.fromName(it.status) == SessionStatus.RUNNING }
    val stoppedCount = sessions.count { SessionStatus.fromName(it.status) == SessionStatus.STOPPED }
    val crashedCount = sessions.count {
        val st = SessionStatus.fromName(it.status)
        st == SessionStatus.CRASHED || st == SessionStatus.ERROR
    }
    val favoriteOrRecentProjects = projects.take(4)

    if (showStopAllConfirm) {
        ConfirmActionDialog(
            title = "Stop All Sessions?",
            message = "Gracefully stops all running supervised sessions ($runningCount active).",
            confirmLabel = "Stop All",
            onConfirm = {
                showStopAllConfirm = false
                onStopAll()
            },
            onDismiss = { showStopAllConfirm = false }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 840.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Minimal Hero Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(
                                    if (serviceRunning || runningCount > 0) StatusRunning
                                    else MaterialTheme.colorScheme.primary
                                )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (runningCount > 0) "SUPERVISOR ACTIVE" else "TERMUX MOD READY",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Cuya Terminal Mod",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = telemetry.engineModeLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row {
                    IconButton(
                        onClick = onOpenRuntimes,
                        modifier = Modifier.testTag("dashboard_runtimes_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Memory,
                            contentDescription = "Runtime & Package Manager",
                            tint = TextSecondary
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = "Settings",
                            tint = TextSecondary
                        )
                    }
                }
            }
        }

        // Session Overview Strip
        item {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onOpenSessions)
                    .testTag("dashboard_session_overview"),
                shape = RoundedCornerShape(18.dp),
                color = SurfaceElevated1,
                border = BorderStroke(1.dp, OutlineSubtle)
            ) {
                Row(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(SurfacePurpleTint.copy(alpha = 0.55f), SurfaceElevated1)
                            )
                        )
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SessionStatCell("TOTAL", sessions.size.toString(), MaterialTheme.colorScheme.onBackground)
                    SessionStatCell("RUNNING", runningCount.toString(), StatusRunning)
                    SessionStatCell("STOPPED", stoppedCount.toString(), StatusStopped)
                    SessionStatCell("CRASHED", crashedCount.toString(), StatusCrashed)
                }
            }
        }

        // Quick Actions
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(title = "Quick Actions", subtitle = "One-tap developer control")
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.Terminal,
                        label = "Terminal",
                        testTag = "quick_open_terminal",
                        accented = true,
                        onClick = onOpenTerminal,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Add,
                        label = "Add Project",
                        testTag = "quick_add_project",
                        onClick = onAddProject,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.FolderOpen,
                        label = "File Explorer",
                        testTag = "quick_open_files",
                        onClick = onOpenFiles,
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.PlayArrow,
                        label = "Start All",
                        testTag = "quick_start_all",
                        onClick = onStartAll,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        icon = Icons.Filled.Stop,
                        label = "Stop All",
                        testTag = "quick_stop_all",
                        onClick = { showStopAllConfirm = true },
                        modifier = Modifier.weight(1f)
                    )
                    QuickActionTile(
                        icon = Icons.Filled.Refresh,
                        label = "Restart All",
                        testTag = "quick_restart_all",
                        onClick = onRestartAll,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // System Overview (Real Android Telemetry)
        item {
            CuyaPanel {
                SectionHeader(
                    title = "System Overview",
                    subtitle = "${telemetry.deviceModel} • ${telemetry.androidVersion}",
                    actionLabel = "Refresh",
                    actionTestTag = "refresh_telemetry_btn",
                    onAction = onRefreshTelemetry
                )
                Spacer(modifier = Modifier.height(10.dp))
                MetricBar(
                    label = "CPU (${telemetry.cpuCores} cores • ${telemetry.abi})",
                    valueText = telemetry.cpuLoadPercent?.let { "${(it * 100).toInt()}%" } ?: "N/A",
                    progress = telemetry.cpuLoadPercent,
                    note = telemetry.cpuNote
                )
                Spacer(modifier = Modifier.height(12.dp))
                MetricBar(
                    label = "RAM Usage",
                    valueText = "${formatBytes(telemetry.ramUsedBytes)} / ${formatBytes(telemetry.ramTotalBytes)}",
                    progress = telemetry.ramPercent
                )
                Spacer(modifier = Modifier.height(12.dp))
                MetricBar(
                    label = "Workspace Storage",
                    valueText = "${formatBytes(telemetry.storageUsedBytes)} / ${formatBytes(telemetry.storageTotalBytes)}",
                    progress = telemetry.storagePercent
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    RuntimePill(
                        label = "Termux",
                        value = if (telemetry.termuxInstalled) "Installed" else "Standalone",
                        active = telemetry.termuxInstalled,
                        modifier = Modifier.weight(1f)
                    )
                    RuntimePill(
                        label = "Termux:API",
                        value = if (telemetry.termuxApiInstalled) "Detected" else "Absent",
                        active = telemetry.termuxApiInstalled,
                        modifier = Modifier.weight(1f)
                    )
                    RuntimePill(
                        label = "Shell",
                        value = telemetry.activeShellPath.substringAfterLast('/'),
                        active = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Projects Overview
        item {
            SectionHeader(
                title = "Projects",
                subtitle = if (projects.isEmpty()) "No projects registered yet" else "${projects.size} registered",
                actionLabel = if (projects.isNotEmpty()) "Manage" else null,
                onAction = onAddProject
            )
        }

        if (favoriteOrRecentProjects.isEmpty()) {
            item {
                CuyaPanel {
                    EmptyStateView(
                        icon = Icons.Filled.Terminal,
                        title = "Register your first project",
                        description = "Point to a Node.js, Python, PHP, Ruby, or shell folder for auto-detection and one-tap supervision.",
                        actionLabel = "Add Project",
                        actionTestTag = "empty_add_project_btn",
                        onAction = onAddProject
                    )
                }
            }
        } else {
            items(favoriteOrRecentProjects, key = { it.id }) { project ->
                val linkedSession = sessions.firstOrNull { it.projectId == project.id }
                val status = linkedSession?.let { SessionStatus.fromName(it.status) } ?: SessionStatus.STOPPED
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenProject(project) }
                        .testTag("dashboard_project_${project.id}"),
                    shape = RoundedCornerShape(14.dp),
                    color = SurfaceElevated1,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(SurfaceElevated2)
                                .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (project.isFavorite) Icons.Filled.Star else Icons.Filled.Terminal,
                                contentDescription = null,
                                tint = if (project.isFavorite) MaterialTheme.colorScheme.tertiary else TextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = project.name,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${RuntimeKind.fromName(project.runtime).label} • ${project.startupCommand.ifBlank { "Manual" }}",
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = JetBrainsMonoFontFamily,
                                color = TextTertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StatusBadge(status)
                    }
                }
            }
        }

        // Recent Activity
        item {
            SectionHeader(
                title = "Recent Activity",
                subtitle = "Commands, process events & recoveries"
            )
        }

        if (activities.isEmpty()) {
            item {
                CuyaPanel {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(Icons.Outlined.History, contentDescription = null, tint = TextTertiary)
                        Text(
                            text = "No events recorded yet. Run a command or start a project to populate activity.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else {
            items(activities.take(8), key = { it.id }) { event ->
                val timeStr = remember(event.timestamp) {
                    SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(event.timestamp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(SurfaceElevated1)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(12.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .padding(top = 5.dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (event.isError) StatusCrashed else MaterialTheme.colorScheme.primary)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = event.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = if (event.isError) StatusCrashed else MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = event.detail,
                            style = MaterialTheme.typography.labelSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            color = TextTertiary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = timeStr,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = TextTertiary
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SessionStatCell(label: String, count: String, color: androidx.compose.ui.graphics.Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Text(
            text = count,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}

@Composable
private fun RuntimePill(
    label: String,
    value: String,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(SurfaceElevated2)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onBackground else TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
