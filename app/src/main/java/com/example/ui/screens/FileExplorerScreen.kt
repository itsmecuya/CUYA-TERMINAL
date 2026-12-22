package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.AddLink
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileMove
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.FileOperations
import com.example.core.StorageBoundary
import com.example.data.db.FolderBookmarkEntity
import com.example.data.model.FileItem
import com.example.data.prefs.UserSettings
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EmptyStateView
import com.example.ui.components.formatBytes
import com.example.ui.state.FileBrowserState
import com.example.ui.theme.AmoledVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.StatusCrashed
import com.example.ui.theme.SurfaceElevated1
import com.example.ui.theme.SurfaceElevated2
import com.example.ui.theme.SurfacePurpleTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun FileExplorerScreen(
    fileState: FileBrowserState,
    bookmarks: List<FolderBookmarkEntity>,
    settings: UserSettings,
    onNavigate: (String) -> Unit,
    onSearchChange: (String) -> Unit,
    onToggleGrid: (Boolean) -> Unit,
    onToggleSelect: (String) -> Unit,
    onClearSelection: () -> Unit,
    onStageCopy: () -> Unit,
    onStageMove: () -> Unit,
    onPaste: () -> Unit,
    onCreateFolder: (String) -> Unit,
    onCreateFile: (String) -> Unit,
    onRename: (FileItem, String) -> Unit,
    onDeletePaths: (List<String>) -> Unit,
    onPreview: (FileItem) -> Unit,
    onClosePreview: () -> Unit,
    onSavePreview: (String) -> Unit,
    onToggleFavorite: () -> Unit,
    onSaveSafUri: (String) -> Unit,
    onOpenInTerminal: (String) -> Unit,
    onRegisterAsProject: (String) -> Unit
) {
    val context = LocalContext.current
    var showCreateFolderDialog by remember { mutableStateOf(false) }
    var showCreateFileDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val safLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            onSaveSafUri(uri.toString())
        }
    }

    val filteredItems = remember(fileState.items, fileState.searchQuery) {
        if (fileState.searchQuery.isBlank()) fileState.items
        else fileState.items.filter { it.name.contains(fileState.searchQuery, ignoreCase = true) }
    }

    val crumbs = remember(fileState.currentPath, fileState.rootPath) {
        FileOperations.breadcrumbs(fileState.currentPath, fileState.rootPath)
    }

    val isCurrentFav = bookmarks.any { it.path == fileState.currentPath && it.isFavorite }

    if (showCreateFolderDialog) {
        NamePromptDialog("New Folder", "Folder name", "Create", {
            onCreateFolder(it)
            showCreateFolderDialog = false
        }, { showCreateFolderDialog = false })
    }

    if (showCreateFileDialog) {
        NamePromptDialog("New File", "example.js", "Create", {
            onCreateFile(it)
            showCreateFileDialog = false
        }, { showCreateFileDialog = false })
    }

    renameTarget?.let { item ->
        NamePromptDialog("Rename Item", "New name", "Rename", {
            onRename(item, it)
            renameTarget = null
        }, { renameTarget = null }, initial = item.name)
    }

    if (showDeleteConfirm) {
        ConfirmActionDialog(
            title = "Delete ${fileState.selectedPaths.size} item(s)?",
            message = "This permanently removes selected files/folders from disk.",
            confirmLabel = "Delete",
            onConfirm = {
                onDeletePaths(fileState.selectedPaths.toList())
                showDeleteConfirm = false
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }

    fileState.previewFile?.let { file ->
        FileEditorDialog(
            fileName = file.name,
            initialContent = fileState.previewContent,
            onSave = onSavePreview,
            onDismiss = onClosePreview
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledVoid)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Header Bar
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "File Explorer",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Row {
                IconButton(onClick = onToggleFavorite, modifier = Modifier.testTag("file_fav_btn")) {
                    Icon(
                        if (isCurrentFav) Icons.Filled.Star else Icons.Filled.StarBorder,
                        contentDescription = "Favorite folder",
                        tint = if (isCurrentFav) MaterialTheme.colorScheme.tertiary else TextSecondary
                    )
                }
                IconButton(onClick = { onToggleGrid(!settings.fileGridMode) }, modifier = Modifier.testTag("file_layout_toggle")) {
                    Icon(
                        if (settings.fileGridMode) Icons.AutoMirrored.Filled.ViewList else Icons.Filled.GridView,
                        contentDescription = "Switch layout",
                        tint = TextSecondary
                    )
                }
                IconButton(onClick = { showCreateFolderDialog = true }, modifier = Modifier.testTag("file_mkdir_btn")) {
                    Icon(Icons.Filled.CreateNewFolder, contentDescription = "Create folder", tint = TextSecondary)
                }
                IconButton(onClick = { showCreateFileDialog = true }, modifier = Modifier.testTag("file_mkfile_btn")) {
                    Icon(Icons.Filled.NoteAdd, contentDescription = "Create file", tint = TextSecondary)
                }
                IconButton(onClick = { safLauncher.launch(null) }, modifier = Modifier.testTag("file_saf_btn")) {
                    Icon(Icons.Filled.AddLink, contentDescription = "Grant external folder via SAF", tint = MaterialTheme.colorScheme.tertiary)
                }
            }
        }

        // Favorites & Quick Locations Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            bookmarks.filter { !it.isSafUri }.take(6).forEach { bm ->
                val active = bm.path == fileState.currentPath
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onNavigate(bm.path) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (active) SurfacePurpleTint else SurfaceElevated1,
                    border = BorderStroke(1.dp, if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else OutlineSubtle)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            if (bm.isFavorite) Icons.Filled.Star else Icons.Filled.Folder,
                            contentDescription = null,
                            tint = if (active) MaterialTheme.colorScheme.tertiary else TextSecondary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(bm.label, style = MaterialTheme.typography.labelSmall, color = TextPrimary)
                    }
                }
            }
        }

        // Breadcrumbs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            crumbs.forEachIndexed { idx, (label, path) ->
                Text(
                    text = label,
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == crumbs.lastIndex) MaterialTheme.colorScheme.tertiary else TextSecondary,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onNavigate(path) }
                        .padding(horizontal = 6.dp, vertical = 4.dp)
                )
                if (idx < crumbs.lastIndex) {
                    Text("/", color = TextTertiary, style = MaterialTheme.typography.labelSmall)
                }
            }
        }

        val boundaryKind = remember(fileState.currentPath, fileState.rootPath) {
            StorageBoundary.classify(fileState.currentPath, fileState.rootPath)
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 2.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "BOUNDARY: ${boundaryKind.label}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = if (boundaryKind.supportsDirectPosixExec) MaterialTheme.colorScheme.tertiary else StatusCrashed
            )
            Text(
                text = if (boundaryKind.supportsDirectPosixExec) "POSIX exec OK" else "Use SAF / copy to home",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }

        // Search + Current Folder Actions
        OutlinedTextField(
            value = fileState.searchQuery,
            onValueChange = onSearchChange,
            placeholder = { Text("Search current folder...") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onOpenInTerminal(fileState.currentPath) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
            ) {
                Icon(Icons.Filled.Terminal, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Terminal", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { onRegisterAsProject(fileState.currentPath) },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("file_register_project_btn")
            ) {
                Icon(Icons.Filled.Workspaces, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Use as Project", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }

        // Multi-selection / Clipboard action bar
        if (fileState.selectedPaths.isNotEmpty() || fileState.clipboardPaths.isNotEmpty()) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(SurfacePurpleTint)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (fileState.selectedPaths.isNotEmpty()) "${fileState.selectedPaths.size} selected"
                    else "${fileState.clipboardPaths.size} staged (${if (fileState.clipboardMove) "move" else "copy"})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Row {
                    if (fileState.selectedPaths.size == 1) {
                        val one = filteredItems.firstOrNull { it.path == fileState.selectedPaths.first() }
                        if (one != null) {
                            IconButton(onClick = { renameTarget = one }) {
                                Icon(Icons.Filled.DriveFileRenameOutline, contentDescription = "Rename", tint = TextPrimary)
                            }
                        }
                    }
                    if (fileState.selectedPaths.isNotEmpty()) {
                        IconButton(onClick = onStageCopy) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = TextPrimary)
                        }
                        IconButton(onClick = onStageMove) {
                            Icon(Icons.Filled.DriveFileMove, contentDescription = "Move", tint = TextPrimary)
                        }
                        IconButton(onClick = { showDeleteConfirm = true }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = StatusCrashed)
                        }
                        TextButton(onClick = onClearSelection) { Text("Clear", color = TextSecondary) }
                    } else if (fileState.clipboardPaths.isNotEmpty()) {
                        IconButton(onClick = onPaste) {
                            Icon(Icons.Filled.ContentPaste, contentDescription = "Paste here", tint = MaterialTheme.colorScheme.tertiary)
                        }
                    }
                }
            }
        }

        if (settings.safTreeUri.isNotBlank()) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "SAF External Tree Linked: ${Uri.parse(settings.safTreeUri).lastPathSegment ?: "granted"}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.tertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        fileState.errorMessage?.let { err ->
            Spacer(modifier = Modifier.height(8.dp))
            Text(err, style = MaterialTheme.typography.bodySmall, color = StatusCrashed)
        }

        Spacer(modifier = Modifier.height(8.dp))

        if (filteredItems.isEmpty()) {
            EmptyStateView(
                icon = Icons.Filled.Folder,
                title = "Folder is empty",
                description = "Create a file/folder or grant external storage access using the SAF link button above.",
                actionLabel = "New Folder",
                onAction = { showCreateFolderDialog = true }
            )
        } else if (settings.fileGridMode) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                contentPadding = PaddingValues(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredItems, key = { it.path }) { item ->
                    val selected = item.path in fileState.selectedPaths
                    FileGridCard(
                        item = item,
                        selected = selected,
                        onClick = { if (item.isDirectory) onNavigate(item.path) else onPreview(item) },
                        onToggleSelect = { onToggleSelect(item.path) }
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredItems, key = { it.path }) { item ->
                    val selected = item.path in fileState.selectedPaths
                    FileListRow(
                        item = item,
                        selected = selected,
                        onClick = { if (item.isDirectory) onNavigate(item.path) else onPreview(item) },
                        onToggleSelect = { onToggleSelect(item.path) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FileListRow(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SurfacePurpleTint else SurfaceElevated1,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else OutlineSubtle)
    ) {
        Row(
            modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onToggleSelect) {
                Icon(
                    if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                    contentDescription = "Select ${item.name}",
                    tint = if (selected) MaterialTheme.colorScheme.tertiary else TextTertiary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Icon(
                if (item.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                contentDescription = null,
                tint = if (item.isDirectory) MaterialTheme.colorScheme.tertiary else TextSecondary,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (item.isDirectory) "Directory" else formatBytes(item.sizeBytes),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun FileGridCard(
    item: FileItem,
    selected: Boolean,
    onClick: () -> Unit,
    onToggleSelect: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = if (selected) SurfacePurpleTint else SurfaceElevated1,
        border = BorderStroke(1.dp, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.5f) else OutlineSubtle)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    if (item.isDirectory) Icons.Filled.Folder else Icons.AutoMirrored.Filled.InsertDriveFile,
                    contentDescription = null,
                    tint = if (item.isDirectory) MaterialTheme.colorScheme.tertiary else TextSecondary,
                    modifier = Modifier.size(26.dp)
                )
                IconButton(onClick = onToggleSelect) {
                    Icon(
                        if (selected) Icons.Filled.CheckBox else Icons.Filled.CheckBoxOutlineBlank,
                        contentDescription = "Select ${item.name}",
                        tint = if (selected) MaterialTheme.colorScheme.tertiary else TextTertiary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                item.name,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                if (item.isDirectory) "Folder" else formatBytes(item.sizeBytes),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}

@Composable
private fun NamePromptDialog(
    title: String,
    placeholder: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit,
    initial: String = ""
) {
    var value by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated2,
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                placeholder = { Text(placeholder) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = { if (value.isNotBlank()) onConfirm(value) }) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Composable
private fun FileEditorDialog(
    fileName: String,
    initialContent: String,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var content by remember(fileName, initialContent) { mutableStateOf(initialContent) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceElevated1,
        title = {
            Text(
                fileName,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            OutlinedTextField(
                value = content,
                onValueChange = { content = it },
                minLines = 8,
                maxLines = 16,
                textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(onClick = {
                onSave(content)
                onDismiss()
            }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Close", color = TextSecondary) }
        }
    )
}
