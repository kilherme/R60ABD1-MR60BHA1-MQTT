package com.example.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.RadarVitalApp
import com.example.data.model.LiveSensorSnapshot
import com.example.data.model.MqttConnectionState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class MqttMonitorService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var monitorJob: Job? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_DISMISS_ALERT) {
            val app = application as RadarVitalApp
            app.telemetryRepository.dismissAlert()
            if (!_isRunning.value) {
                stopSelf()
            }
            return START_NOT_STICKY
        }
        if (intent?.action == ACTION_STOP) {
            val app = application as RadarVitalApp
            app.telemetryRepository.dismissAlert()
            app.telemetryRepository.disconnect()
            stopMonitoringAndSelf()
            return START_NOT_STICKY
        }

        val initialNotification = buildNotification(
            title = "RadarVital · Monitoramento ativo",
            text = "Iniciando serviço em segundo plano…",
        )
        startInForegroundCompat(initialNotification)
        acquireWakeLock()
        _isRunning.value = true

        observeTelemetryUpdates()
        return START_STICKY
    }

    override fun onDestroy() {
        _isRunning.value = false
        monitorJob?.cancel()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startInForegroundCompat(notification: Notification) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun observeTelemetryUpdates() {
        if (monitorJob?.isActive == true) return
        val app = application as RadarVitalApp
        val repo = app.telemetryRepository
        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        monitorJob = serviceScope.launch {
            combine(repo.connectionState, repo.liveSnapshot) { conn, snap -> conn to snap }
                .collect { (conn, snap) ->
                    val (title, text) = formatNotificationText(conn, snap)
                    notificationManager.notify(NOTIFICATION_ID, buildNotification(title, text))
                }
        }
    }

    private fun formatNotificationText(
        state: MqttConnectionState,
        snapshot: LiveSensorSnapshot,
    ): Pair<String, String> {
        return when (state) {
            is MqttConnectionState.Connected -> {
                val hr = snapshot.heartRate?.toInt()?.let { "$it bpm" } ?: "—"
                val br = snapshot.breathingRate?.toInt()?.let { "$it rpm" } ?: "—"
                val pres = when (snapshot.presence) {
                    true -> "Presente"
                    false -> "Ausente"
                    null -> "Aguardando"
                }
                "RadarVital · Conectado" to "$pres · $hr · $br"
            }
            is MqttConnectionState.Connecting -> "RadarVital · Conectando" to "Estabelecendo conexão MQTT…"
            is MqttConnectionState.Reconnecting -> "RadarVital · Reconectando" to "Tentativa ${state.attempt}…"
            is MqttConnectionState.Error -> "RadarVital · Erro MQTT" to state.message
            MqttConnectionState.Disconnected -> "RadarVital · Desconectado" to "Aguardando conexão com o broker"
        }
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPendingIntent = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val stopIntent = Intent(this, MqttMonitorService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setContentIntent(contentPendingIntent)
            .addAction(0, "Parar", stopPendingIntent)
            .build()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Monitoramento MR60BHA1",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Mantém a conexão MQTT e o registro dos sensores ativos em segundo plano."
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return
        wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "RadarVital:MqttMonitorWakeLock",
        ).apply {
            setReferenceCounted(false)
            acquire()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            runCatching {
                if (wl.isHeld) wl.release()
            }
        }
        wakeLock = null
    }

    private fun stopMonitoringAndSelf() {
        _isRunning.value = false
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    companion object {
        private const val CHANNEL_ID = "radar_vital_monitor"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_STOP = "com.example.service.ACTION_STOP_MQTT_MONITOR"
        const val ACTION_DISMISS_ALERT = "com.example.service.ACTION_DISMISS_VITAL_ALERT"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val intent = Intent(context, MqttMonitorService::class.java)
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, MqttMonitorService::class.java))
            }
        }
    }
}
