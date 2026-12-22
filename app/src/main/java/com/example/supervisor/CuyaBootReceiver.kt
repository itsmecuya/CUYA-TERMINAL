package com.example.supervisor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.CuyaApplication
import com.example.data.model.ActivityType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Boot recovery receiver compliant with modern Android restrictions.
 * NOTE: On Android 12-15+, launching a Foreground Service directly from BOOT_COMPLETED
 * may be restricted by OEM battery policy or ForegroundServiceStartNotAllowedException.
 * Therefore we log the boot event safely and notify the user if auto-start is blocked.
 */
class CuyaBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_MY_PACKAGE_REPLACED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? CuyaApplication ?: return@launch
                val container = app.container
                val settings = container.preferences.settings.first()
                container.repository.logActivity(
                    type = ActivityType.RECOVERY,
                    title = if (action == Intent.ACTION_BOOT_COMPLETED) "Device reboot detected" else "App package updated",
                    detail = if (settings.bootRecoveryEnabled) {
                        "Boot recovery enabled. Tap Cuya Terminal Mod if OS restricts background launch."
                    } else {
                        "Boot recovery disabled in Settings."
                    }
                )
                if (settings.bootRecoveryEnabled) {
                    container.notifications.postEvent(
                        kind = EventNotificationKind.RECOVERED,
                        title = "Cuya Boot Recovery",
                        body = "Open app to verify & resume configured sessions (Android 12+ background rule).",
                        settings = settings
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
