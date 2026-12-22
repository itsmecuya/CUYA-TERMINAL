package com.example.supervisor

import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import com.example.CuyaApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground service keeping the ProcessSupervisor independent of Activity lifecycle.
 * Uses `specialUse` foregroundServiceType for Android 14+ compliance.
 */
class CuyaSupervisorService : Service() {

    companion object {
        const val ACTION_START_FOREGROUND = "com.example.supervisor.START_FOREGROUND"
        const val ACTION_STOP_ALL = "com.example.supervisor.STOP_ALL"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as CuyaApplication).container
        when (intent?.action) {
            ACTION_STOP_ALL -> {
                scope.launch {
                    container.supervisor.stopAll()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    container.supervisor.markServiceRunning(false)
                    stopSelf()
                }
                return START_NOT_STICKY
            }
            else -> {
                val notification = container.notifications.buildSupervisorNotification(0, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    startForeground(
                        CuyaNotificationHelper.SUPERVISOR_NOTIFICATION_ID,
                        notification,
                        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                    )
                } else {
                    startForeground(
                        CuyaNotificationHelper.SUPERVISOR_NOTIFICATION_ID,
                        notification
                    )
                }
                container.supervisor.markServiceRunning(true)
                scope.launch {
                    val sessions = container.repository.getAllSessions()
                    val running = sessions.count { it.status == "RUNNING" }
                    container.notifications.updateSupervisorNotification(running, sessions.size)
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        (application as? CuyaApplication)?.container?.supervisor?.markServiceRunning(false)
        scope.cancel()
        super.onDestroy()
    }
}
