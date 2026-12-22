package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerticalSplit
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.RuntimeEngineMode
import com.example.core.TermuxCompatibilityReport
import com.example.data.model.TerminalTab
import com.example.data.prefs.UserSettings
import com.example.ui.theme.AmoledVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.StatusCrashed
import com.example.ui.theme.StatusRunning
import com.example.ui.theme.SurfaceElevated1
import com.example.ui.theme.SurfaceElevated2
import com.example.ui.theme.SurfacePurpleTint
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun TerminalScreen(
    tabs: List<TerminalTab>,
    activeTabId: String,
    secondaryTabId: String?,
    settings: UserSettings,
    activeShellPath: String,
    compatibilityReport: TermuxCompatibilityReport,
    onSelectTab: (String) -> Unit,
    onNewTab: () -> Unit,
    onCloseTab: (String) -> Unit,
    onClearTab: (String) -> Unit,
    onToggleSplit: (Boolean) -> Unit,
    onRunCommand: (String, String) -> Unit,
    onSendToTermux: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val activeTab = tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    var inputText by remember(activeTab.id) { mutableStateOf("") }
    var showSearch by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    val commandHistory = remember { mutableStateListOf<String>() }
    var historyIdx by remember { mutableStateOf(-1) }

    val quickShortcuts = remember {
        listOf("ls -la", "pwd", "uname -a", "df -h", "ps", "env", "whoami", "free -m")
    }
    val extraKeys = remember {
        listOf("TAB", "UP", "DOWN", "/", "-", "|", "~", "&&", "clear")
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledVoid)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        // Tab bar + actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                tabs.forEach { tab ->
                    val selected = tab.id == activeTab.id
                    Surface(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectTab(tab.id) }
                            .testTag("terminal_tab_${tab.id}"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) SurfacePurpleTint else SurfaceElevated1,
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f) else OutlineSubtle
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = tab.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) MaterialTheme.colorScheme.tertiary else TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            IconButton(
                                onClick = { onCloseTab(tab.id) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close tab ${tab.title}",
                                    tint = TextTertiary,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            IconButton(onClick = onNewTab, modifier = Modifier.testTag("terminal_new_tab")) {
                Icon(Icons.Filled.Add, contentDescription = "New terminal tab", tint = MaterialTheme.colorScheme.tertiary)
            }
            IconButton(onClick = { showSearch = !showSearch }, modifier = Modifier.testTag("terminal_search_toggle")) {
                Icon(Icons.Filled.Search, contentDescription = "Search output", tint = TextSecondary)
            }
            IconButton(
                onClick = { onToggleSplit(!settings.splitTerminalEnabled) },
                modifier = Modifier.testTag("terminal_split_toggle")
            ) {
                Icon(
                    Icons.Filled.VerticalSplit,
                    contentDescription = "Toggle split terminal",
                    tint = if (settings.splitTerminalEnabled) MaterialTheme.colorScheme.tertiary else TextSecondary
                )
            }
        }

        // Honest Upstream Engine Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(SurfaceElevated1)
                .border(
                    1.dp,
                    if (compatibilityReport.engineMode.isEmbeddedNative) StatusRunning.copy(alpha = 0.35f)
                    else OutlineSubtle,
                    RoundedCornerShape(10.dp)
                )
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = compatibilityReport.engineMode.shortLabel,
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                color = if (compatibilityReport.engineMode.isEmbeddedNative) StatusRunning else MaterialTheme.colorScheme.tertiary
            )
            Text(
                text = "• $activeShellPath",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (compatibilityReport.engineMode == RuntimeEngineMode.ANDROID_POSIX_FALLBACK) {
                Text(
                    text = "NO PTY",
                    style = MaterialTheme.typography.labelSmall,
                    fontFamily = JetBrainsMonoFontFamily,
                    color = StatusCrashed
                )
            }
            Text(
                text = activeTab.lastExitCode?.let { "exit:$it" } ?: "ready",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily,
                color = when (activeTab.lastExitCode) {
                    null, 0 -> StatusRunning
                    else -> StatusCrashed
                }
            )
        }
        if (compatibilityReport.termuxInstalled && inputText.isNotBlank()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = "Run in Termux IPC →",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            onSendToTermux(inputText, activeTab.workingDir)
                            inputText = ""
                        }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("terminal_send_termux_ipc")
                )
            }
        }

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search scrollback output...") },
                singleLine = true,
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Filled.Close, contentDescription = "Clear search")
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp)
                    .testTag("terminal_search_input"),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = OutlineSubtle,
                    focusedContainerColor = SurfaceElevated1,
                    unfocusedContainerColor = SurfaceElevated1
                )
            )
        }

        // Terminal Output Pane (single or split)
        val splitActive = settings.splitTerminalEnabled && tabs.size >= 2
        val secondaryTab = tabs.firstOrNull { it.id == secondaryTabId && it.id != activeTab.id }
            ?: tabs.firstOrNull { it.id != activeTab.id }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            TerminalOutputPane(
                tab = activeTab,
                fontSizeSp = settings.terminalFontSizeSp,
                searchQuery = searchQuery,
                onCopy = {
                    val text = activeTab.lines.joinToString("\n") { it.text }
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cb.setPrimaryClip(ClipData.newPlainText("Cuya Terminal Output", text))
                    onNotify("Output copied to clipboard.")
                },
                onClear = { onClearTab(activeTab.id) },
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            )
            if (splitActive && secondaryTab != null) {
                TerminalOutputPane(
                    tab = secondaryTab,
                    fontSizeSp = (settings.terminalFontSizeSp - 1).coerceAtLeast(10),
                    searchQuery = searchQuery,
                    onCopy = {
                        val text = secondaryTab.lines.joinToString("\n") { it.text }
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cb.setPrimaryClip(ClipData.newPlainText("Cuya Terminal Output", text))
                        onNotify("Secondary output copied.")
                    },
                    onClear = { onClearTab(secondaryTab.id) },
                    modifier = Modifier
                        .weight(0.75f)
                        .fillMaxWidth()
                        .clickable { onSelectTab(secondaryTab.id) }
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Quick Command Shortcuts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickShortcuts.forEach { cmd ->
                Surface(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .heightIn(min = 36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .clickable {
                            commandHistory.add(0, cmd)
                            historyIdx = -1
                            onRunCommand(activeTab.id, cmd)
                        },
                    shape = RoundedCornerShape(8.dp),
                    color = SurfaceElevated1,
                    border = BorderStroke(1.dp, OutlineSubtle)
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = cmd,
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }

        // Custom Extra Keyboard Toolbar
        if (settings.showExtraKeysBar) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                extraKeys.forEach { key ->
                    Surface(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                when (key) {
                                    "UP" -> if (commandHistory.isNotEmpty()) {
                                        historyIdx = (historyIdx + 1).coerceAtMost(commandHistory.lastIndex)
                                        inputText = commandHistory[historyIdx]
                                    }
                                    "DOWN" -> {
                                        if (historyIdx > 0) {
                                            historyIdx--
                                            inputText = commandHistory[historyIdx]
                                        } else {
                                            historyIdx = -1
                                            inputText = ""
                                        }
                                    }
                                    "TAB" -> inputText += "  "
                                    "clear" -> onClearTab(activeTab.id)
                                    else -> inputText += key
                                }
                            },
                        shape = RoundedCornerShape(8.dp),
                        color = SurfaceElevated2,
                        border = BorderStroke(1.dp, OutlineSubtle)
                    ) {
                        Box(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = key,
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Command Input Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier
                    .weight(1f)
                    .testTag("terminal_command_input"),
                placeholder = {
                    Text(
                        "Enter shell command...",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.bodySmall
                    )
                },
                leadingIcon = {
                    Text(
                        text = ">_",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                },
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    color = TextPrimary
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank()) {
                            commandHistory.add(0, inputText)
                            historyIdx = -1
                            onRunCommand(activeTab.id, inputText)
                            inputText = ""
                        }
                    }
                ),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = OutlineSubtle,
                    focusedContainerColor = SurfaceElevated1,
                    unfocusedContainerColor = SurfaceElevated1
                )
            )
            Surface(
                modifier = Modifier
                    .size(52.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        if (inputText.isNotBlank()) {
                            commandHistory.add(0, inputText)
                            historyIdx = -1
                            onRunCommand(activeTab.id, inputText)
                            inputText = ""
                        }
                    }
                    .testTag("terminal_send_button"),
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Run command",
                        tint = AmoledVoid,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TerminalOutputPane(
    tab: TerminalTab,
    fontSizeSp: Int,
    searchQuery: String,
    onCopy: () -> Unit,
    onClear: () -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState()
    val filteredLines = remember(tab.lines, searchQuery) {
        if (searchQuery.isBlank()) tab.lines
        else tab.lines.filter { it.text.contains(searchQuery, ignoreCase = true) }
    }

    LaunchedEffect(filteredLines.size) {
        if (filteredLines.isNotEmpty()) {
            listState.animateScrollToItem(filteredLines.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(SurfaceElevated1)
            .border(1.dp, OutlineSubtle, RoundedCornerShape(14.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceElevated2)
                .padding(start = 12.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "${tab.title}  •  ${tab.workingDir}",
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Row {
                IconButton(onClick = onCopy) {
                    Icon(
                        Icons.Filled.ContentCopy,
                        contentDescription = "Copy output",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(onClick = onClear) {
                    Icon(
                        Icons.Filled.DeleteSweep,
                        contentDescription = "Clear terminal",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        SelectionContainer(modifier = Modifier.weight(1f)) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(filteredLines, key = { it.id }) { line ->
                    Text(
                        text = line.text,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp + 5).sp,
                        color = when {
                            line.isError -> StatusCrashed
                            line.isCommand -> MaterialTheme.colorScheme.tertiary
                            else -> TextPrimary
                        }
                    )
                }
                if (tab.isRunningCommand) {
                    item {
                        Text(
                            text = "Executing...",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = fontSizeSp.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
