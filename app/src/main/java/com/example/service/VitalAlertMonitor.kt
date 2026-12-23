package com.example.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.ActiveVitalAlert
import com.example.data.model.AlertAction
import com.example.data.model.SensorMetric
import com.example.data.model.VitalAlertSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class VitalAlertMonitor(private val context: Context) {

    private val _activeAlert = MutableStateFlow<ActiveVitalAlert?>(null)
    val activeAlert: StateFlow<ActiveVitalAlert?> = _activeAlert.asStateFlow()

    private var hrOutOfRangeCount = 0
    private var brOutOfRangeCount = 0
    private var lastHrAlertNotifyMs = 0L
    private var lastBrAlertNotifyMs = 0L

    private var mediaPlayer: MediaPlayer? = null

    init {
        createAlertChannel()
    }

    @Synchronized
    fun onReading(
        metric: SensorMetric,
        value: Float,
        timestampMs: Long,
        settings: VitalAlertSettings,
    ) {
        if (!settings.enabled || value <= 0f) {
            if (!settings.enabled) {
                hrOutOfRangeCount = 0
                brOutOfRangeCount = 0
            }
            return
        }

        val (minLimit, maxLimit) = when (metric) {
            SensorMetric.HEART_RATE -> settings.hrMin to settings.hrMax
            SensorMetric.BREATHING -> settings.brMin to settings.brMax
            else -> return
        }

        if (minLimit >= maxLimit) return

        val outOfRange = value < minLimit || value > maxLimit
        val count: Int
        val lastNotifyMs: Long

        if (metric == SensorMetric.HEART_RATE) {
            if (outOfRange) hrOutOfRangeCount++ else hrOutOfRangeCount = 0
            count = hrOutOfRangeCount
            lastNotifyMs = lastHrAlertNotifyMs
        } else {
            if (outOfRange) brOutOfRangeCount++ else brOutOfRangeCount = 0
            count = brOutOfRangeCount
            lastNotifyMs = lastBrAlertNotifyMs
        }

        if (!outOfRange) {
            // If current active alert was for this metric and alarm is not looping, clear it
            val current = _activeAlert.value
            if (current != null && !current.isTest && current.metric == metric && !current.isAlarmPlaying) {
                _activeAlert.value = null
            }
            return
        }

        val threshold = settings.consecutiveThreshold.coerceAtLeast(1)
        if (count >= threshold) {
            val shouldPlayAlarm = settings.action == AlertAction.ALARM || settings.action == AlertAction.BOTH
            val shouldNotify = settings.action == AlertAction.NOTIFICATION || settings.action == AlertAction.BOTH
            val cooldownElapsed = (timestampMs - lastNotifyMs) >= ALERT_COOLDOWN_MS

            if (shouldPlayAlarm && mediaPlayer == null) {
                startAlarmSound()
            }

            val alert = ActiveVitalAlert(
                metric = metric,
                value = value,
                minLimit = minLimit,
                maxLimit = maxLimit,
                outOfRangeCount = count,
                timestampMs = timestampMs,
                isAlarmPlaying = mediaPlayer != null,
            )
            _activeAlert.value = alert

            if (shouldNotify && cooldownElapsed) {
                postAlertNotification(alert)
                if (metric == SensorMetric.HEART_RATE) {
                    lastHrAlertNotifyMs = timestampMs
                } else {
                    lastBrAlertNotifyMs = timestampMs
                }
            }
        }
    }

    @Synchronized
    fun triggerTestAlert(settings: VitalAlertSettings) {
        val sampleValue = settings.hrMax + 8f
        val shouldPlayAlarm = settings.action == AlertAction.ALARM || settings.action == AlertAction.BOTH
        val shouldNotify = settings.action == AlertAction.NOTIFICATION || settings.action == AlertAction.BOTH

        if (shouldPlayAlarm) {
            startAlarmSound()
        }

        val alert = ActiveVitalAlert(
            metric = SensorMetric.HEART_RATE,
            value = sampleValue,
            minLimit = settings.hrMin,
            maxLimit = settings.hrMax,
            outOfRangeCount = settings.consecutiveThreshold,
            timestampMs = System.currentTimeMillis(),
            isAlarmPlaying = mediaPlayer != null,
            isTest = true,
        )
        _activeAlert.value = alert

        if (shouldNotify) {
            postAlertNotification(alert)
        }
    }

    @Synchronized
    fun resetCounters() {
        hrOutOfRangeCount = 0
        brOutOfRangeCount = 0
    }

    @Synchronized
    fun dismissAlert() {
        stopAlarmSound()
        _activeAlert.value = null
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
        nm?.cancel(ALERT_NOTIFICATION_ID)
    }

    private fun startAlarmSound() {
        stopAlarmSound()
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ?: return

        runCatching {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                setDataSource(context, alarmUri)
                isLooping = true
                prepare()
                start()
            }
            mediaPlayer = mp
        }
    }

    private fun stopAlarmSound() {
        mediaPlayer?.let { mp ->
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
        mediaPlayer = null
    }

    private fun postAlertNotification(alert: ActiveVitalAlert) {
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPending = PendingIntent.getActivity(
            context,
            20,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val dismissIntent = Intent(context, MqttMonitorService::class.java).apply {
            action = MqttMonitorService.ACTION_DISMISS_ALERT
        }
        val dismissPending = PendingIntent.getService(
            context,
            21,
            dismissIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

        val notification = NotificationCompat.Builder(context, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(alert.titlePt)
            .setContentText(alert.messagePt)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.messagePt))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPending)
            .addAction(0, "Silenciar", dismissPending)
            .build()

        runCatching {
            nm.notify(ALERT_NOTIFICATION_ID, notification)
        }
    }

    private fun createAlertChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                ALERT_CHANNEL_ID,
                "Alertas de Sinais Vitais",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                description = "Notifica quando batimentos ou respiração saem do intervalo configurado."
                enableVibration(true)
            }
            val nm = context.getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    companion object {
        private const val ALERT_CHANNEL_ID = "radar_vital_alerts"
        private const val ALERT_NOTIFICATION_ID = 2001
        private const val ALERT_COOLDOWN_MS = 30_000L
    }
}
