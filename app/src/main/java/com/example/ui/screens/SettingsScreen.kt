package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.TermuxCompatibilityReport
import com.example.data.model.SystemTelemetry
import com.example.data.prefs.UserSettings
import com.example.ui.components.CuyaPanel
import com.example.ui.components.SectionHeader
import com.example.ui.theme.AccentPreset
import com.example.ui.theme.AmoledVoid
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.SurfaceElevated2
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun SettingsScreen(
    settings: UserSettings,
    telemetry: SystemTelemetry,
    compatibilityReport: TermuxCompatibilityReport,
    onAccentChange: (String) -> Unit,
    onFontSizeChange: (Int) -> Unit,
    onExtraKeysToggle: (Boolean) -> Unit,
    onSplitToggle: (Boolean) -> Unit,
    onShowHiddenToggle: (Boolean) -> Unit,
    onAutoRecoveryToggle: (Boolean) -> Unit,
    onBootRecoveryToggle: (Boolean) -> Unit,
    onMaxRestartsChange: (Int) -> Unit,
    onNotificationToggle: (String, Boolean) -> Unit,
    onHapticToggle: (Boolean) -> Unit,
    onClearActivities: () -> Unit
) {
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledVoid),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionHeader(
                title = "Settings",
                subtitle = "AMOLED Cyber Minimalism • Supervisor • Compatibility"
            )
        }

        // Appearance & Accent
        item {
            CuyaPanel {
                Text("Appearance & Accent", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    "AMOLED Pitch Black (#030303 / #050505) is locked as default for OLED efficiency and developer focus.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AccentPreset.entries.forEach { preset ->
                        val selected = preset.id == settings.accentPresetId
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onAccentChange(preset.id) }
                                .testTag("accent_${preset.id}"),
                            shape = RoundedCornerShape(10.dp),
                            color = SurfaceElevated2,
                            border = BorderStroke(
                                if (selected) 1.5.dp else 1.dp,
                                if (selected) preset.primary else OutlineSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(preset.primary)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(preset.label.substringAfter(' '), style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        }

        // Terminal & Keyboard
        item {
            CuyaPanel {
                Text("Terminal & Keyboard", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Font Size: ${settings.terminalFontSizeSp} sp (JetBrains Mono)",
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
                Slider(
                    value = settings.terminalFontSizeSp.toFloat(),
                    onValueChange = { onFontSizeChange(it.toInt()) },
                    valueRange = 10f..22f,
                    steps = 11
                )
                ToggleRow("Custom Extra Keys Toolbar", "Show TAB, UP, DOWN, pipes & quick symbols", settings.showExtraKeysBar, onExtraKeysToggle)
                ToggleRow("Split Terminal Pane", "Show two tabs stacked when >= 2 tabs open", settings.splitTerminalEnabled, onSplitToggle)
                ToggleRow("Show Hidden Files (dotfiles)", "Display .bashrc, .env, .git in File Explorer", settings.showHiddenFiles, onShowHiddenToggle)
                ToggleRow("Haptic Feedback", "Subtle click feedback where supported", settings.hapticFeedbackEnabled, onHapticToggle)
            }
        }

        // Process Supervisor & Recovery
        item {
            CuyaPanel {
                Text("Process Supervisor & Recovery", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(6.dp))
                ToggleRow("Auto-Recovery with Backoff", "Restart crashed sessions up to limit (2s → 60s)", settings.autoRecoveryEnabled, onAutoRecoveryToggle)
                ToggleRow("Boot Recovery Notice", "Notify after reboot (Android 12+ restricts silent FGS launch)", settings.bootRecoveryEnabled, onBootRecoveryToggle)
                Spacer(modifier = Modifier.height(8.dp))
                Text("Default Max Restart Attempts: ${settings.defaultMaxRestarts}", style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                Slider(
                    value = settings.defaultMaxRestarts.toFloat(),
                    onValueChange = { onMaxRestartsChange(it.toInt()) },
                    valueRange = 0f..10f,
                    steps = 9
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        runCatching {
                            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        }
                    },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Icon(Icons.Filled.BatteryChargingFull, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open App Battery & Permission Settings")
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "OEM Background Tips:\n• Xiaomi/HyperOS: Enable Autostart + No Restrictions.\n• Samsung OneUI: Add Cuya to 'Never Sleeping Apps'.\n• Oppo/Vivo: Allow Background Activity.\n• Android 12+: Watch Phantom Process Killer (32 child cap).",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextTertiary
                )
            }
        }

        // Notifications
        item {
            CuyaPanel {
                Text("Notification Preferences", style = MaterialTheme.typography.titleSmall)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    "Secret values in env vars are automatically redacted before posting any notification.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.height(8.dp))
                ToggleRow("Project Started", null, settings.notifyStarted) { onNotificationToggle("started", it) }
                ToggleRow("Project Stopped", null, settings.notifyStopped) { onNotificationToggle("stopped", it) }
                ToggleRow("Project Crashed", null, settings.notifyCrashed) { onNotificationToggle("crashed", it) }
                ToggleRow("Recovery Successful", null, settings.notifyRecovered) { onNotificationToggle("recovered", it) }
                ToggleRow("Runtime Errors", null, settings.notifyRuntimeError) { onNotificationToggle("runtime_error", it) }
            }
        }

        // Security, Upstream Compatibility & About
        item {
            CuyaPanel {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Security, contentDescription = null, tint = MaterialTheme.colorScheme.tertiary, modifier = Modifier.size(18.dp))
                    Text("Security & Upstream Compatibility", style = MaterialTheme.typography.titleSmall)
                }
                Spacer(modifier = Modifier.height(8.dp))
                InfoRow("Package ID", context.packageName)
                InfoRow("Prefix Match", if (compatibilityReport.packageIdMatchesTermuxPrefix) "com.termux (OK)" else "Mismatch (IPC only)")
                InfoRow("Device", "${telemetry.deviceModel} (API ${telemetry.sdkInt})")
                InfoRow("Engine Mode", compatibilityReport.engineMode.shortLabel)
                InfoRow("Shell Engine", telemetry.activeShellPath)
                InfoRow("Embedded JNI PTY", if (compatibilityReport.embeddedJniPtyAvailable) "Present" else "Absent (fork needed)")
                InfoRow("Termux Bootstrap", if (compatibilityReport.embeddedBootstrapAvailable) "Detected" else "Absent")
                InfoRow("Termux App", if (compatibilityReport.termuxInstalled) "Installed" else "Not detected")
                InfoRow("RUN_COMMAND Perm", if (compatibilityReport.runCommandPermissionGranted) "Granted" else "Not granted")
                InfoRow("Termux:API", if (compatibilityReport.termuxApiInstalled) "Installed" else "Not detected")
                InfoRow("Termux:Boot", if (compatibilityReport.termuxBootInstalled) "Installed" else "Not detected")
                InfoRow("App targetSdk", "API ${compatibilityReport.appTargetSdk}")
                InfoRow("Upstream Ref", com.example.core.TermuxContracts.UPSTREAM_AUDITED_HEAD_SHA.take(8))
                if (compatibilityReport.execveTargetSdkWarning) {
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "W^X Warning: targetSdk ${compatibilityReport.appTargetSdk} (>=29) restricts execve() on app data binaries on Android 10+. Upstream commit targets API 28 for direct bootstrap execution.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Data Migration Safety: Always create & verify a tar.gz backup of existing Termux \$HOME and \$PREFIX before switching forks. Signing certificates & UIDs isolate private app directories.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onClearActivities,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                    Text("Clear Recent Activity Log")
                }
            }
        }

        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Cuya Terminal Mod v1.0", style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                Text(
                    "Android ${Build.VERSION.RELEASE} • Upstream-compatible Termux Mod architecture",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String?,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onBackground)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            }
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        Text(
            value,
            fontFamily = JetBrainsMonoFontFamily,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}
