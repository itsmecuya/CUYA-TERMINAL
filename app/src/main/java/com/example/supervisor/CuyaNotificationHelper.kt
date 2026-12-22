package com.example.supervisor

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.core.EnvRedactor
import com.example.data.prefs.UserSettings

enum class EventNotificationKind {
    STARTED,
    STOPPED,
    CRASHED,
    RECOVERED,
    RUNTIME_ERROR
}

class CuyaNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_SUPERVISOR = "cuya_supervisor"
        const val CHANNEL_EVENTS = "cuya_events"
        const val SUPERVISOR_NOTIFICATION_ID = 4100
        private var eventIdSeq = 4200
    }

    private val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    fun createChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val supervisorChannel = NotificationChannel(
                CHANNEL_SUPERVISOR,
                context.getString(R.string.supervisor_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = context.getString(R.string.supervisor_channel_desc)
                setShowBadge(false)
            }
            val eventsChannel = NotificationChannel(
                CHANNEL_EVENTS,
                context.getString(R.string.events_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.events_channel_desc)
            }
            manager.createNotificationChannel(supervisorChannel)
            manager.createNotificationChannel(eventsChannel)
        }
    }

    fun buildSupervisorNotification(runningCount: Int, totalCount: Int): Notification {
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopAllIntent = Intent(context, CuyaSupervisorService::class.java).apply {
            action = CuyaSupervisorService.ACTION_STOP_ALL
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            1,
            stopAllIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val text = if (runningCount > 0) {
            "$runningCount aktif dari $totalCount sesi terkelola."
        } else {
            context.getString(R.string.supervisor_notification_idle)
        }

        return NotificationCompat.Builder(context, CHANNEL_SUPERVISOR)
            .setSmallIcon(android.R.drawable.ic_menu_manage)
            .setContentTitle(context.getString(R.string.supervisor_notification_title))
            .setContentText(text)
            .setOngoing(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Stop All", stopPendingIntent)
            .build()
    }

    fun updateSupervisorNotification(runningCount: Int, totalCount: Int) {
        if (!canPostNotifications()) return
        manager.notify(SUPERVISOR_NOTIFICATION_ID, buildSupervisorNotification(runningCount, totalCount))
    }

    fun postEvent(
        kind: EventNotificationKind,
        title: String,
        body: String,
        settings: UserSettings
    ) {
        val allowed = when (kind) {
            EventNotificationKind.STARTED -> settings.notifyStarted
            EventNotificationKind.STOPPED -> settings.notifyStopped
            EventNotificationKind.CRASHED -> settings.notifyCrashed
            EventNotificationKind.RECOVERED -> settings.notifyRecovered
            EventNotificationKind.RUNTIME_ERROR -> settings.notifyRuntimeError
        }
        if (!allowed || !canPostNotifications()) return

        val safeTitle = EnvRedactor.redact(title)
        val safeBody = EnvRedactor.redact(body)

        val openIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            context,
            eventIdSeq,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_EVENTS)
            .setSmallIcon(
                if (kind == EventNotificationKind.CRASHED || kind == EventNotificationKind.RUNTIME_ERROR) {
                    android.R.drawable.stat_notify_error
                } else {
                    android.R.drawable.stat_notify_sync_noanim
                }
            )
            .setContentTitle(safeTitle)
            .setContentText(safeBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(safeBody))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        manager.notify(eventIdSeq++, notification)
    }

    private fun canPostNotifications(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }
}
