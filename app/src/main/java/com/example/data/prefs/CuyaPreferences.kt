package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.cuyaDataStore: DataStore<Preferences> by preferencesDataStore(name = "cuya_settings")

data class UserSettings(
    val accentPresetId: String = "purple",
    val terminalFontSizeSp: Int = 13,
    val showExtraKeysBar: Boolean = true,
    val splitTerminalEnabled: Boolean = false,
    val autoRecoveryEnabled: Boolean = true,
    val bootRecoveryEnabled: Boolean = false,
    val defaultMaxRestarts: Int = 3,
    val notifyStarted: Boolean = true,
    val notifyStopped: Boolean = false,
    val notifyCrashed: Boolean = true,
    val notifyRecovered: Boolean = true,
    val notifyRuntimeError: Boolean = true,
    val fileGridMode: Boolean = false,
    val showHiddenFiles: Boolean = false,
    val safTreeUri: String = "",
    val hapticFeedbackEnabled: Boolean = true
)

class CuyaPreferences(private val context: Context) {

    private object Keys {
        val ACCENT_PRESET = stringPreferencesKey("accent_preset")
        val TERMINAL_FONT_SIZE = intPreferencesKey("terminal_font_size")
        val SHOW_EXTRA_KEYS = booleanPreferencesKey("show_extra_keys")
        val SPLIT_TERMINAL = booleanPreferencesKey("split_terminal")
        val AUTO_RECOVERY = booleanPreferencesKey("auto_recovery")
        val BOOT_RECOVERY = booleanPreferencesKey("boot_recovery")
        val MAX_RESTARTS = intPreferencesKey("max_restarts")
        val NOTIFY_STARTED = booleanPreferencesKey("notify_started")
        val NOTIFY_STOPPED = booleanPreferencesKey("notify_stopped")
        val NOTIFY_CRASHED = booleanPreferencesKey("notify_crashed")
        val NOTIFY_RECOVERED = booleanPreferencesKey("notify_recovered")
        val NOTIFY_RUNTIME_ERROR = booleanPreferencesKey("notify_runtime_error")
        val FILE_GRID_MODE = booleanPreferencesKey("file_grid_mode")
        val SHOW_HIDDEN_FILES = booleanPreferencesKey("show_hidden_files")
        val SAF_TREE_URI = stringPreferencesKey("saf_tree_uri")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    }

    val settings: Flow<UserSettings> = context.cuyaDataStore.data.map { prefs ->
        UserSettings(
            accentPresetId = prefs[Keys.ACCENT_PRESET] ?: "purple",
            terminalFontSizeSp = (prefs[Keys.TERMINAL_FONT_SIZE] ?: 13).coerceIn(10, 22),
            showExtraKeysBar = prefs[Keys.SHOW_EXTRA_KEYS] ?: true,
            splitTerminalEnabled = prefs[Keys.SPLIT_TERMINAL] ?: false,
            autoRecoveryEnabled = prefs[Keys.AUTO_RECOVERY] ?: true,
            bootRecoveryEnabled = prefs[Keys.BOOT_RECOVERY] ?: false,
            defaultMaxRestarts = (prefs[Keys.MAX_RESTARTS] ?: 3).coerceIn(0, 10),
            notifyStarted = prefs[Keys.NOTIFY_STARTED] ?: true,
            notifyStopped = prefs[Keys.NOTIFY_STOPPED] ?: false,
            notifyCrashed = prefs[Keys.NOTIFY_CRASHED] ?: true,
            notifyRecovered = prefs[Keys.NOTIFY_RECOVERED] ?: true,
            notifyRuntimeError = prefs[Keys.NOTIFY_RUNTIME_ERROR] ?: true,
            fileGridMode = prefs[Keys.FILE_GRID_MODE] ?: false,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN_FILES] ?: false,
            safTreeUri = prefs[Keys.SAF_TREE_URI] ?: "",
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true
        )
    }

    suspend fun setAccentPreset(id: String) {
        context.cuyaDataStore.edit { it[Keys.ACCENT_PRESET] = id }
    }

    suspend fun setTerminalFontSize(sizeSp: Int) {
        context.cuyaDataStore.edit { it[Keys.TERMINAL_FONT_SIZE] = sizeSp.coerceIn(10, 22) }
    }

    suspend fun setShowExtraKeys(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.SHOW_EXTRA_KEYS] = enabled }
    }

    suspend fun setSplitTerminal(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.SPLIT_TERMINAL] = enabled }
    }

    suspend fun setAutoRecovery(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.AUTO_RECOVERY] = enabled }
    }

    suspend fun setBootRecovery(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.BOOT_RECOVERY] = enabled }
    }

    suspend fun setMaxRestarts(count: Int) {
        context.cuyaDataStore.edit { it[Keys.MAX_RESTARTS] = count.coerceIn(0, 10) }
    }

    suspend fun setNotificationToggle(keyName: String, enabled: Boolean) {
        context.cuyaDataStore.edit {
            when (keyName) {
                "started" -> it[Keys.NOTIFY_STARTED] = enabled
                "stopped" -> it[Keys.NOTIFY_STOPPED] = enabled
                "crashed" -> it[Keys.NOTIFY_CRASHED] = enabled
                "recovered" -> it[Keys.NOTIFY_RECOVERED] = enabled
                "runtime_error" -> it[Keys.NOTIFY_RUNTIME_ERROR] = enabled
            }
        }
    }

    suspend fun setFileGridMode(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.FILE_GRID_MODE] = enabled }
    }

    suspend fun setShowHiddenFiles(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.SHOW_HIDDEN_FILES] = enabled }
    }

    suspend fun setSafTreeUri(uri: String) {
        context.cuyaDataStore.edit { it[Keys.SAF_TREE_URI] = uri }
    }

    suspend fun setHapticFeedback(enabled: Boolean) {
        context.cuyaDataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    }
}
