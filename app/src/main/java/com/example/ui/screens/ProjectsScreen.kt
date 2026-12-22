package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import com.example.core.CommandPresets
import com.example.data.db.CustomCommandEntity
import com.example.data.db.ProjectEntity
import com.example.data.db.SessionEntity
import com.example.data.model.CommandPreset
import com.example.data.model.DetectedProjectConfig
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
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun ProjectsScreen(
    projects: List<ProjectEntity>,
    sessions: List<SessionEntity>,
    customCommands: List<CustomCommandEntity>,
    defaultHomeDir: String,
    initialDialogPath: String? = null,
    onConsumeInitialDialogPath: () -> Unit,
    onDetectProject: (String) -> DetectedProjectConfig,
    onRegisterProject: (
        id: String?,
        name: String,
        path: String,
        runtime: RuntimeKind,
        startupCommand: String,
        workingDir: String,
        envVarsRaw: String,
        restartPolicy: RestartPolicy,
        maxRestarts: Int,
        port: Int?,
        manifestFile: String?,
        isFavorite: Boolean
    ) -> Unit,
    onRemoveProject: (ProjectEntity) -> Unit,
    onToggleFavorite: (ProjectEntity) -> Unit,
    onStartProject: (ProjectEntity) -> Unit,
    onStopProject: (ProjectEntity) -> Unit,
    onRestartProject: (ProjectEntity) -> Unit,
    onOpenInTerminal: (String, String, String) -> Unit,
    onOpenFolder: (String) -> Unit,
    onViewLogs: (SessionEntity?) -> Unit,
    onSaveCustomCommand: (String, String, String, String?, String, Boolean) -> String?,
    onDeleteCustomCommand: (String) -> Unit
) {
    var editingProject by remember { mutableStateOf<ProjectEntity?>(null) }
    var showProjectDialog by remember(initialDialogPath) { mutableStateOf(initialDialogPath != null) }
    var projectToDelete by remember { mutableStateOf<ProjectEntity?>(null) }
    var pendingPreset by remember { mutableStateOf<Pair<ProjectEntity, CommandPreset>?>(null) }
    var pendingCustomCmd by remember { mutableStateOf<CustomCommandEntity?>(null) }
    var showCustomCmdDialog by remember { mutableStateOf(false) }

    if (showProjectDialog) {
        ProjectEditorDialog(
            existing = editingProject,
            initialPath = initialDialogPath ?: editingProject?.path ?: "$defaultHomeDir/projects/my-app",
            onDetect = onDetectProject,
            onSave = { id, name, path, runtime, cmd, cwd, env, policy, maxR, port, manifest, fav ->
                onRegisterProject(id, name, path, runtime, cmd, cwd, env, policy, maxR, port, manifest, fav)
                showProjectDialog = false
                editingProject = null
                onConsumeInitialDialogPath()
            },
            onDismiss = {
                showProjectDialog = false
                editingProject = null
                onConsumeInitialDialogPath()
            }
        )
    }

    if (showCustomCmdDialog) {
        CustomCommandDialog(
            defaultWorkingDir = projects.firstOrNull()?.workingDirectory ?: defaultHomeDir,
            onSave = { label, cmd, cwd, desc, destructive ->
                val err = onSaveCustomCommand(label, cmd, cwd, null, desc, destructive)
                if (err == null) showCustomCmdDialog = false
                err
            },
            onDismiss = { showCustomCmdDialog = false }
        )
    }

    projectToDelete?.let { proj ->
        ConfirmActionDialog(
            title = "Unregister '${proj.name}'?",
            message = "Removes project registration and stops its managed session. Project files on disk will NOT be deleted.",
            confirmLabel = "Unregister",
            onConfirm = {
                onRemoveProject(proj)
                projectToDelete = null
            },
            onDismiss = { projectToDelete = null }
        )
    }

    pendingPreset?.let { (proj, preset) ->
        ConfirmActionDialog(
            title = preset.title,
            message = preset.confirmationMessage ?: "Run `${preset.command}` inside ${proj.name}?",
            confirmLabel = "Run Command",
            isDestructive = preset.isDestructive,
            onConfirm = {
                onOpenInTerminal(preset.title, preset.command, proj.workingDirectory)
                pendingPreset = null
            },
            onDismiss = { pendingPreset = null }
        )
    }

    pendingCustomCmd?.let { cmd ->
        ConfirmActionDialog(
            title = "Run '${cmd.label}'?",
            message = "This command is flagged as potentially destructive:\n${cmd.command}",
            confirmLabel = "Execute",
            onConfirm = {
                onOpenInTerminal(cmd.label, cmd.command, cmd.workingDirectory.ifBlank { defaultHomeDir })
                pendingCustomCmd = null
            },
            onDismiss = { pendingCustomCmd = null }
        )
    }

    Scaffold(
        containerColor = AmoledVoid,
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingProject = null
                    showProjectDialog = true
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = AmoledVoid,
                modifier = Modifier.testTag("projects_add_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = "Add project")
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SectionHeader(
                    title = "Projects & Command Center",
                    subtitle = "Auto-detect runtimes & run actions in one tap",
                    actionLabel = "+ Custom Btn",
                    actionTestTag = "add_custom_command_btn",
                    onAction = { showCustomCmdDialog = true }
                )
            }

            // Custom Command Builder Buttons
            if (customCommands.isNotEmpty()) {
                item {
                    CuyaPanel {
                        Text(
                            text = "Custom Command Buttons",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            customCommands.forEach { cmd ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SurfaceElevated2)
                                        .border(1.dp, OutlineSubtle, RoundedCornerShape(10.dp))
                                        .clickable {
                                            if (cmd.isDestructive) pendingCustomCmd = cmd
                                            else onOpenInTerminal(cmd.label, cmd.command, cmd.workingDirectory.ifBlank { defaultHomeDir })
                                        }
                                        .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = if (cmd.isDestructive) StatusCrashed else MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(cmd.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onBackground)
                                        Text(
                                            cmd.command,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextTertiary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(onClick = { onDeleteCustomCommand(cmd.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete custom command", tint = TextTertiary, modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (projects.isEmpty()) {
                item {
                    CuyaPanel {
                        EmptyStateView(
                            icon = Icons.Filled.Workspaces,
                            title = "No registered projects",
                            description = "Add an existing directory or create a new project folder. Supports package.json, requirements.txt, pyproject.toml, composer.json, Gemfile, and shell scripts.",
                            actionLabel = "Add Project",
                            actionTestTag = "projects_empty_add_btn",
                            onAction = {
                                editingProject = null
                                showProjectDialog = true
                            }
                        )
                    }
                }
            } else {
                items(projects, key = { it.id }) { project ->
                    val linkedSession = sessions.firstOrNull { it.projectId == project.id }
                    val status = linkedSession?.let { SessionStatus.fromName(it.status) } ?: SessionStatus.STOPPED
                    val presets = remember(project.id, project.runtime) { CommandPresets.forProject(project) }

                    CuyaPanel {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = project.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    project.port?.let { port ->
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = ":$port",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.tertiary
                                        )
                                    }
                                }
                                Text(
                                    text = "${RuntimeKind.fromName(project.runtime).label} • Restart: ${RestartPolicy.fromName(project.restartPolicy).label}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            StatusBadge(status)
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        MonoPathPill(project.workingDirectory, modifier = Modifier.fillMaxWidth())
                        if (project.startupCommand.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$ ${project.startupCommand}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.tertiary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (status.isActive) onStopProject(project) else onStartProject(project)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("project_toggle_${project.id}"),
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
                                onClick = { onRestartProject(project) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = "Restart", modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onToggleFavorite(project) }) {
                                Icon(
                                    if (project.isFavorite) Icons.Filled.Star else Icons.Filled.StarBorder,
                                    contentDescription = "Favorite",
                                    tint = if (project.isFavorite) MaterialTheme.colorScheme.tertiary else TextSecondary
                                )
                            }
                            IconButton(onClick = {
                                editingProject = project
                                showProjectDialog = true
                            }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit project", tint = TextSecondary)
                            }
                            IconButton(onClick = { projectToDelete = project }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove project", tint = TextTertiary)
                            }
                        }

                        // One-Click Command Center Presets
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PresetChip("Terminal", Icons.Filled.Terminal) {
                                onOpenInTerminal(project.name, "pwd && ls -la", project.workingDirectory)
                            }
                            PresetChip("Folder", Icons.Filled.FolderOpen) {
                                onOpenFolder(project.workingDirectory)
                            }
                            PresetChip("Logs", Icons.Filled.Bolt) {
                                onViewLogs(linkedSession)
                            }
                            presets.forEach { preset ->
                                PresetChip(preset.title, Icons.Filled.Bolt, destructive = preset.isDestructive) {
                                    if (preset.isDestructive) {
                                        pendingPreset = project to preset
                                    } else {
                                        onOpenInTerminal(preset.title, preset.command, project.workingDirectory)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PresetChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    destructive: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = SurfaceElevated2,
        border = BorderStroke(1.dp, if (destructive) StatusCrashed.copy(alpha = 0.4f) else OutlineSubtle)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (destructive) StatusCrashed else MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onBackground
            )
        }
    }
}

@Composable
private fun ProjectEditorDialog(
    existing: ProjectEntity?,
    initialPath: String,
    onDetect: (String) -> DetectedProjectConfig,
    onSave: (
        id: String?,
        name: String,
        path: String,
        runtime: RuntimeKind,
        startupCommand: String,
        workingDir: String,
        envVarsRaw: String,
        restartPolicy: RestartPolicy,
        maxRestarts: Int,
        port: Int?,
        manifestFile: String?,
        isFavorite: Boolean
    ) -> Unit,
    onDismiss: () -> Unit
) {
    var path by remember { mutableStateOf(existing?.path ?: initialPath) }
    var name by remember { mutableStateOf(existing?.name ?: path.substringAfterLast('/').ifBlank { "my-project" }) }
    var runtime by remember { mutableStateOf(existing?.let { RuntimeKind.fromName(it.runtime) } ?: RuntimeKind.SHELL) }
    var startupCommand by remember { mutableStateOf(existing?.startupCommand ?: "") }
    var workingDir by remember { mutableStateOf(existing?.workingDirectory ?: path) }
    var envVarsRaw by remember { mutableStateOf(existing?.envVarsRaw ?: "") }
    var restartPolicy by remember { mutableStateOf(existing?.let { RestartPolicy.fromName(it.restartPolicy) } ?: RestartPolicy.ON_FAILURE) }
    var maxRestartsText by remember { mutableStateOf((existing?.maxRestarts ?: 3).toString()) }
    var portText by remember { mutableStateOf(existing?.port?.toString() ?: "") }
    var detectionNote by remember { mutableStateOf<String?>(existing?.manifestFile?.let { "Manifest: $it" }) }
    var manifestFile by remember { mutableStateOf(existing?.manifestFile) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated1,
        title = {
            Text(
                if (existing == null) "Register Project" else "Edit Project",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = path,
                    onValueChange = {
                        path = it
                        if (existing == null) workingDir = it
                    },
                    label = { Text("Project Folder Path") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project_path_input")
                )
                OutlinedButton(
                    onClick = {
                        val detected = onDetect(path)
                        name = detected.name
                        runtime = detected.runtime
                        if (detected.startupCommand.isNotBlank()) startupCommand = detected.startupCommand
                        detected.port?.let { portText = it.toString() }
                        manifestFile = detected.manifestFile
                        detectionNote = detected.confidence
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto-Detect Runtime & Entry Point")
                }
                detectionNote?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Project Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project_name_input")
                )
                Text("Runtime", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RuntimeKind.entries.forEach { kind ->
                        FilterChip(
                            selected = runtime == kind,
                            onClick = { runtime = kind },
                            label = { Text(kind.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = startupCommand,
                    onValueChange = { startupCommand = it },
                    label = { Text("Startup Command") },
                    placeholder = { Text("e.g. npm start or python3 main.py") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("project_startup_input")
                )
                OutlinedTextField(
                    value = workingDir,
                    onValueChange = { workingDir = it },
                    label = { Text("Working Directory") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = portText,
                        onValueChange = { portText = it.filter(Char::isDigit) },
                        label = { Text("Port") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = maxRestartsText,
                        onValueChange = { maxRestartsText = it.filter(Char::isDigit) },
                        label = { Text("Max Restarts") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Text("Restart Policy", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    RestartPolicy.entries.forEach { p ->
                        FilterChip(
                            selected = restartPolicy == p,
                            onClick = { restartPolicy = p },
                            label = { Text(p.label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = envVarsRaw,
                    onValueChange = { envVarsRaw = it },
                    label = { Text("Env Vars (KEY=VALUE per line)") },
                    placeholder = { Text("NODE_ENV=production\nAPI_TOKEN=...") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        existing?.id,
                        name,
                        path,
                        runtime,
                        startupCommand,
                        workingDir,
                        envVarsRaw,
                        restartPolicy,
                        maxRestartsText.toIntOrNull() ?: 3,
                        portText.toIntOrNull(),
                        manifestFile,
                        existing?.isFavorite ?: false
                    )
                },
                modifier = Modifier.testTag("project_save_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun CustomCommandDialog(
    defaultWorkingDir: String,
    onSave: (String, String, String, String, Boolean) -> String?,
    onDismiss: () -> Unit
) {
    var label by remember { mutableStateOf("") }
    var command by remember { mutableStateOf("") }
    var cwd by remember { mutableStateOf(defaultWorkingDir) }
    var desc by remember { mutableStateOf("") }
    var destructive by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated1,
        title = { Text("Custom Command Button", style = MaterialTheme.typography.headlineSmall) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it; errorMsg = null },
                    label = { Text("Button Label") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = command,
                    onValueChange = { command = it; errorMsg = null },
                    label = { Text("Shell Command") },
                    placeholder = { Text("e.g. git status && ls -la") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = cwd,
                    onValueChange = { cwd = it },
                    label = { Text("Working Directory") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text("Description (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { destructive = !destructive }
                ) {
                    Checkbox(checked = destructive, onCheckedChange = { destructive = it })
                    Text("Require confirmation before running", style = MaterialTheme.typography.bodySmall)
                }
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = StatusCrashed)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                errorMsg = onSave(label, command, cwd, desc, destructive)
            }) {
                Text("Save Button")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}
