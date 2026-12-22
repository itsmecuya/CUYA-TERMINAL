package com.example.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Workspaces
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Workspaces
import androidx.compose.ui.graphics.vector.ImageVector

enum class CuyaRoute(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val showInBottomNav: Boolean
) {
    DASHBOARD("dashboard", "Home", Icons.Filled.Dashboard, Icons.Outlined.Dashboard, true),
    TERMINAL("terminal", "Terminal", Icons.Filled.Terminal, Icons.Outlined.Terminal, true),
    PROJECTS("projects", "Projects", Icons.Filled.Workspaces, Icons.Outlined.Workspaces, true),
    FILES("files", "Files", Icons.Filled.Folder, Icons.Outlined.Folder, true),
    SESSIONS("sessions", "Sessions", Icons.Filled.Layers, Icons.Outlined.Layers, true),
    RUNTIMES("runtimes", "Runtimes", Icons.Filled.Memory, Icons.Outlined.Memory, false),
    SETTINGS("settings", "Settings", Icons.Filled.Settings, Icons.Outlined.Settings, false)
}
