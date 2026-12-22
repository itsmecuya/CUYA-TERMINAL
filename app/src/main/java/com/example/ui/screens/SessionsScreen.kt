package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.db.SessionEntity
import com.example.data.model.RestartPolicy
import com.example.data.model.RuntimeKind
import com.example.data.model.SessionStatus
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.CuyaPanel
import com.example.ui.components.EmptyStateView
import com.example.ui.components.MonoPathPill
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmoledVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.StatusCrashed
import com.example.ui.theme.SurfaceElevated1
import com.example.ui.theme.SurfaceElevated2
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SessionsScreen(
    sessions: List<SessionEntity>,
    logsMap: Map<String, List<String>>,
    selectedLogSessionId: String?,
    onSelectLogSession: (String?) -> Unit,
    onStartSession: (String) -> Unit,
    onStopSession: (String) -> Unit,
    onRestartSession: (String) -> Unit,
    onStartAll: () -> Unit,
    onStopAll: () -> Unit,
    onRestartAll: () -> Unit,
    onClearLogs: (String) -> Unit
) {
    var confirmStopAll by remember { mutableStateOf(false) }

    if (confirmStopAll) {
        ConfirmActionDialog(
            title = "Stop All Sessions?",
            message = "This sends graceful shutdown signals to all active managed processes.",
            confirmLabel = "Stop All",
            onConfirm = {
                confirmStopAll = false
                onStopAll()
            },
            onDismiss = { confirmStopAll = false }
        )
    }

    val logSession = sessions.firstOrNull { it.id == selectedLogSessionId }
    if (logSession != null) {
        val lines = logsMap[logSession.id].orEmpty()
        AlertDialog(
            onDismissRequest = { onSelectLogSession(null) },
            containerColor = SurfaceElevated1,
            title = {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${logSession.name} Logs",
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onClearLogs(logSession.id) }) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear logs", tint = TextSecondary)
                    }
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(300.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(AmoledVoid)
                        .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
                        .padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (lines.isEmpty()) {
                        item {
                            Text(
                                "No log lines yet. Start this session to stream output.",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    } else {
                        items(lines) { line ->
                            Text(
                                text = line,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (line.contains("[ERROR]") || line.contains("exited")) StatusCrashed else TextPrimary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { onSelectLogSession(null) }) { Text("Close") }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledVoid),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(
                title = "Multi-Session Manager",
                subtitle = "Isolated processes with exponential backoff supervision"
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStartAll,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sessions_start_all")
                ) {
                    Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Start All")
                }
                OutlinedButton(
                    onClick = { confirmStopAll = true },
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("sessions_stop_all")
                ) {
                    Icon(Icons.Filled.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Stop All")
                }
                OutlinedButton(
                    onClick = onRestartAll,
                    modifier = Modifier.heightIn(min = 48.dp).testTag("sessions_restart_all")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Restart All", modifier = Modifier.size(18.dp))
                }
            }
        }

        if (sessions.isEmpty()) {
            item {
                CuyaPanel {
                    EmptyStateView(
                        icon = Icons.Filled.Layers,
                        title = "No managed sessions",
                        description = "Register a project in the Projects tab to create an isolated, supervised session with crash recovery and log streaming."
                    )
                }
            }
        } else {
            items(sessions, key = { it.id }) { session ->
                val status = SessionStatus.fromName(session.status)
                CuyaPanel {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                session.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${RuntimeKind.fromName(session.runtime).label}" +
                                    (session.pid?.let { " • PID $it" } ?: "") +
                                    (session.port?.let { " • :$it" } ?: ""),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        StatusBadge(status)
                    }

                    Spacer(modifier = Modifier.height(8.dp))
                    MonoPathPill(session.startupCommand.ifBlank { session.projectPath }, modifier = Modifier.fillMaxWidth())

                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Policy: ${RestartPolicy.fromName(session.restartPolicy).label} • Restarts: ${session.restartCount}/${session.maxRestarts}" +
                            (session.lastExitCode?.let { " • Last exit: $it" } ?: ""),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    session.lastError?.let { err ->
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusCrashed,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                if (status.isActive) onStopSession(session.id) else onStartSession(session.id)
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (status.isActive) StatusCrashed else MaterialTheme.colorScheme.primary,
                                contentColor = AmoledVoid
                            )
                        ) {
                            Icon(
                                if (status.isActive) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (status.isActive) "Stop" else "Start")
                        }
                        OutlinedButton(
                            onClick = { onRestartSession(session.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Restart session", modifier = Modifier.size(18.dp))
                        }
                        OutlinedButton(
                            onClick = { onSelectLogSession(session.id) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Filled.Article, contentDescription = "View logs", modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Logs")
                        }
                    }
                }
            }
        }
    }
}
