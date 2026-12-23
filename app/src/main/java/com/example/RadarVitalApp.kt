package com.example

import android.app.Application
import com.example.data.local.AppDatabase
import com.example.data.local.SettingsRepository
import com.example.data.mqtt.MqttClientManager
import com.example.data.repository.TelemetryRepository
import com.example.service.VitalAlertMonitor

class RadarVitalApp : Application() {

    lateinit var telemetryRepository: TelemetryRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val settingsRepository = SettingsRepository(this)
        val mqttClientManager = MqttClientManager()
        val alertMonitor = VitalAlertMonitor(this)
        telemetryRepository = TelemetryRepository(
            dao = database.sensorReadingDao(),
            settingsRepository = settingsRepository,
            mqttClientManager = mqttClientManager,
            alertMonitor = alertMonitor,
        )
    }
}
