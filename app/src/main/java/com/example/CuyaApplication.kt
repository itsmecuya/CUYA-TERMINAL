package com.example

import android.app.Application
import com.example.core.LocalShellTermuxBridge
import com.example.core.SystemTelemetryProvider
import com.example.core.TermuxBridge
import com.example.data.db.CuyaDatabase
import com.example.data.prefs.CuyaPreferences
import com.example.data.repository.CuyaRepository
import com.example.supervisor.CuyaNotificationHelper
import com.example.supervisor.ProcessSupervisor

class AppContainer(application: Application) {
    val database: CuyaDatabase = CuyaDatabase.getInstance(application)
    val repository: CuyaRepository = CuyaRepository(database)
    val preferences: CuyaPreferences = CuyaPreferences(application)
    val termuxBridge: TermuxBridge = LocalShellTermuxBridge(application)
    val telemetryProvider: SystemTelemetryProvider = SystemTelemetryProvider(application, termuxBridge)
    val notifications: CuyaNotificationHelper = CuyaNotificationHelper(application)
    val supervisor: ProcessSupervisor = ProcessSupervisor(
        context = application,
        repository = repository,
        termuxBridge = termuxBridge,
        preferences = preferences,
        notificationHelper = notifications
    )
}

class CuyaApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.notifications.createChannels()
    }
}
