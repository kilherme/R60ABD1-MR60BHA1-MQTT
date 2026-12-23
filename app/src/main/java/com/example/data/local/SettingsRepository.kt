package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AlertAction
import com.example.data.model.MqttProtocol
import com.example.data.model.MqttSettings
import com.example.data.model.ThemePreference
import com.example.data.model.VitalAlertSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "radar_vital_prefs")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val PROTOCOL = stringPreferencesKey("mqtt_protocol")
        val HOST = stringPreferencesKey("mqtt_host")
        val PORT = intPreferencesKey("mqtt_port")
        val CLIENT_ID = stringPreferencesKey("mqtt_client_id")
        val USERNAME = stringPreferencesKey("mqtt_username")
        val PASSWORD = stringPreferencesKey("mqtt_password")
        val QOS = intPreferencesKey("mqtt_qos")
        val AUTO_RECONNECT = booleanPreferencesKey("mqtt_auto_reconnect")
        val KEEP_ALIVE = intPreferencesKey("mqtt_keep_alive")
        val SAVE_INTERVAL_SEC = intPreferencesKey("save_interval_seconds")
        val RETENTION_DAYS = intPreferencesKey("retention_days")
        val THEME = stringPreferencesKey("theme_preference")

        val ALERT_ENABLED = booleanPreferencesKey("alert_enabled")
        val ALERT_HR_MIN = floatPreferencesKey("alert_hr_min")
        val ALERT_HR_MAX = floatPreferencesKey("alert_hr_max")
        val ALERT_BR_MIN = floatPreferencesKey("alert_br_min")
        val ALERT_BR_MAX = floatPreferencesKey("alert_br_max")
        val ALERT_CONSECUTIVE = intPreferencesKey("alert_consecutive_readings")
        val ALERT_ACTION = stringPreferencesKey("alert_action")
    }

    val settingsFlow: Flow<MqttSettings> = context.dataStore.data.map { prefs ->
        val defaultClientId = "RadarVital-${UUID.randomUUID().toString().take(8)}"
        MqttSettings(
            protocol = MqttProtocol.fromScheme(prefs[Keys.PROTOCOL] ?: MqttProtocol.TCP.scheme),
            host = prefs[Keys.HOST] ?: "",
            port = prefs[Keys.PORT] ?: 1883,
            clientId = prefs[Keys.CLIENT_ID]?.takeIf { it.isNotBlank() } ?: defaultClientId,
            username = prefs[Keys.USERNAME] ?: "",
            password = prefs[Keys.PASSWORD] ?: "",
            qos = (prefs[Keys.QOS] ?: 0).coerceIn(0, 2),
            autoReconnect = prefs[Keys.AUTO_RECONNECT] ?: true,
            keepAliveSeconds = (prefs[Keys.KEEP_ALIVE] ?: 30).coerceIn(10, 300),
            saveIntervalSeconds = (prefs[Keys.SAVE_INTERVAL_SEC] ?: 0).coerceIn(0, 300),
            retentionDays = (prefs[Keys.RETENTION_DAYS] ?: 365).coerceIn(7, 730),
            themePreference = ThemePreference.fromKey(prefs[Keys.THEME] ?: ThemePreference.DARK.key),
            alertSettings = VitalAlertSettings(
                enabled = prefs[Keys.ALERT_ENABLED] ?: false,
                hrMin = prefs[Keys.ALERT_HR_MIN] ?: 50f,
                hrMax = prefs[Keys.ALERT_HR_MAX] ?: 120f,
                brMin = prefs[Keys.ALERT_BR_MIN] ?: 10f,
                brMax = prefs[Keys.ALERT_BR_MAX] ?: 24f,
                consecutiveThreshold = (prefs[Keys.ALERT_CONSECUTIVE] ?: 5).coerceIn(1, 200),
                action = AlertAction.fromKey(prefs[Keys.ALERT_ACTION] ?: AlertAction.BOTH.key),
            ),
        )
    }

    suspend fun saveSettings(settings: MqttSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.PROTOCOL] = settings.protocol.scheme
            prefs[Keys.HOST] = settings.host.trim()
            prefs[Keys.PORT] = settings.port.coerceIn(1, 65535)
            prefs[Keys.CLIENT_ID] = settings.clientId.trim()
            prefs[Keys.USERNAME] = settings.username.trim()
            prefs[Keys.PASSWORD] = settings.password
            prefs[Keys.QOS] = settings.qos.coerceIn(0, 2)
            prefs[Keys.AUTO_RECONNECT] = settings.autoReconnect
            prefs[Keys.KEEP_ALIVE] = settings.keepAliveSeconds.coerceIn(10, 300)
            prefs[Keys.SAVE_INTERVAL_SEC] = settings.saveIntervalSeconds.coerceIn(0, 300)
            prefs[Keys.RETENTION_DAYS] = settings.retentionDays.coerceIn(7, 730)
            prefs[Keys.THEME] = settings.themePreference.key
            prefs[Keys.ALERT_ENABLED] = settings.alertSettings.enabled
            prefs[Keys.ALERT_HR_MIN] = settings.alertSettings.hrMin
            prefs[Keys.ALERT_HR_MAX] = settings.alertSettings.hrMax
            prefs[Keys.ALERT_BR_MIN] = settings.alertSettings.brMin
            prefs[Keys.ALERT_BR_MAX] = settings.alertSettings.brMax
            prefs[Keys.ALERT_CONSECUTIVE] = settings.alertSettings.consecutiveThreshold.coerceIn(1, 200)
            prefs[Keys.ALERT_ACTION] = settings.alertSettings.action.key
        }
    }

    suspend fun saveAlertSettings(alertSettings: VitalAlertSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALERT_ENABLED] = alertSettings.enabled
            prefs[Keys.ALERT_HR_MIN] = alertSettings.hrMin
            prefs[Keys.ALERT_HR_MAX] = alertSettings.hrMax
            prefs[Keys.ALERT_BR_MIN] = alertSettings.brMin
            prefs[Keys.ALERT_BR_MAX] = alertSettings.brMax
            prefs[Keys.ALERT_CONSECUTIVE] = alertSettings.consecutiveThreshold.coerceIn(1, 200)
            prefs[Keys.ALERT_ACTION] = alertSettings.action.key
        }
    }

    suspend fun updateTheme(themePreference: ThemePreference) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME] = themePreference.key
        }
    }
}
