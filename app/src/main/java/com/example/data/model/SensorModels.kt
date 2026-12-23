package com.example.data.model

import java.util.Calendar
import java.util.Locale

object MqttTopics {
    const val HEART_RATE = "MR60BHA1/batimentos"
    const val BREATHING = "MR60BHA1/respiracao"
    const val DISTANCE = "MR60BHA1/distancia"
    const val MOVEMENT = "MR60BHA1/movimento"
    const val POS_X = "MR60BHA1/pos_x"
    const val POS_Y = "MR60BHA1/pos_y"
    const val PRESENCE = "MR60BHA1/presenca"

    val ALL: List<String> = listOf(
        HEART_RATE,
        BREATHING,
        DISTANCE,
        MOVEMENT,
        POS_X,
        POS_Y,
        PRESENCE,
    )

    fun metricForTopic(topic: String): SensorMetric? = when (topic.trim()) {
        HEART_RATE -> SensorMetric.HEART_RATE
        BREATHING -> SensorMetric.BREATHING
        DISTANCE -> SensorMetric.DISTANCE
        MOVEMENT -> SensorMetric.MOVEMENT
        POS_X -> SensorMetric.POS_X
        POS_Y -> SensorMetric.POS_Y
        PRESENCE -> SensorMetric.PRESENCE
        else -> null
    }
}

enum class SensorMetric(
    val storageKey: String,
    val topic: String,
    val labelPt: String,
    val unit: String,
) {
    HEART_RATE("HEART_RATE", MqttTopics.HEART_RATE, "Batimentos", "bpm"),
    BREATHING("BREATHING", MqttTopics.BREATHING, "Respiração", "rpm"),
    DISTANCE("DISTANCE", MqttTopics.DISTANCE, "Distância do Sensor", "m"),
    MOVEMENT("MOVEMENT", MqttTopics.MOVEMENT, "Movimentação", ""),
    POS_X("POS_X", MqttTopics.POS_X, "Posição X", "m"),
    POS_Y("POS_Y", MqttTopics.POS_Y, "Posição Y", "m"),
    PRESENCE("PRESENCE", MqttTopics.PRESENCE, "Presença", "");

    companion object {
        fun fromKey(key: String): SensorMetric? = entries.firstOrNull { it.storageKey == key }
    }
}

enum class MqttProtocol(val scheme: String, val label: String, val defaultPort: Int) {
    TCP("tcp://", "TCP", 1883),
    SSL("ssl://", "TLS/SSL", 8883),
    WS("ws://", "WebSocket", 8083),
    WSS("wss://", "WSS", 8084);

    companion object {
        fun fromScheme(scheme: String): MqttProtocol =
            entries.firstOrNull { it.scheme.equals(scheme, ignoreCase = true) } ?: TCP
    }
}

enum class ThemePreference(val key: String, val labelPt: String) {
    DARK("dark", "Escuro"),
    LIGHT("light", "Claro"),
    SYSTEM("system", "Sistema");

    companion object {
        fun fromKey(key: String): ThemePreference =
            entries.firstOrNull { it.key == key } ?: DARK
    }
}

enum class AlertAction(val key: String, val labelPt: String) {
    NOTIFICATION("notification", "Notificação"),
    ALARM("alarm", "Alarme"),
    BOTH("both", "Ambos");

    companion object {
        fun fromKey(key: String): AlertAction =
            entries.firstOrNull { it.key == key } ?: BOTH
    }
}

data class VitalAlertSettings(
    val enabled: Boolean = false,
    val hrMin: Float = 50f,
    val hrMax: Float = 120f,
    val brMin: Float = 10f,
    val brMax: Float = 24f,
    val consecutiveThreshold: Int = 5,
    val action: AlertAction = AlertAction.BOTH,
)

data class ActiveVitalAlert(
    val metric: SensorMetric,
    val value: Float,
    val minLimit: Float,
    val maxLimit: Float,
    val outOfRangeCount: Int,
    val timestampMs: Long,
    val isAlarmPlaying: Boolean,
    val isTest: Boolean = false,
) {
    val titlePt: String
        get() = if (isTest) {
            "Teste de alerta · ${metric.labelPt}"
        } else {
            "Alerta: ${metric.labelPt} fora do limite"
        }

    val messagePt: String
        get() = if (isTest) {
            "Simulação de ${outOfRangeCount} leituras fora de ${formatLimit(minLimit)}–${formatLimit(maxLimit)} ${metric.unit}."
        } else {
            "${metric.labelPt} em ${formatLimit(value)} ${metric.unit} " +
                "(limite ${formatLimit(minLimit)}–${formatLimit(maxLimit)} ${metric.unit}) · " +
                "$outOfRangeCount leituras seguidas."
        }

    private fun formatLimit(v: Float): String =
        if (v == v.toInt().toFloat()) v.toInt().toString()
        else String.format(Locale("pt", "BR"), "%.1f", v)
}

data class MqttSettings(
    val protocol: MqttProtocol = MqttProtocol.TCP,
    val host: String = "",
    val port: Int = 1883,
    val clientId: String = "",
    val username: String = "",
    val password: String = "",
    val qos: Int = 0,
    val autoReconnect: Boolean = true,
    val keepAliveSeconds: Int = 30,
    val saveIntervalSeconds: Int = 0,
    val retentionDays: Int = 365,
    val themePreference: ThemePreference = ThemePreference.DARK,
    val alertSettings: VitalAlertSettings = VitalAlertSettings(),
) {
    val serverUri: String
        get() {
            val cleanHost = host.trim()
                .removePrefix("tcp://")
                .removePrefix("ssl://")
                .removePrefix("ws://")
                .removePrefix("wss://")
                .trimEnd('/')
            return "${protocol.scheme}$cleanHost:$port"
        }

    val isConfigured: Boolean
        get() = host.trim().isNotEmpty() && port in 1..65535
}

sealed interface MqttConnectionState {
    data object Disconnected : MqttConnectionState
    data class Connecting(val brokerUri: String) : MqttConnectionState
    data class Connected(val brokerUri: String, val connectedAtMs: Long) : MqttConnectionState
    data class Reconnecting(val brokerUri: String, val attempt: Int) : MqttConnectionState
    data class Error(val message: String, val detail: String? = null) : MqttConnectionState
}

data class TopicStatus(
    val topic: String,
    val metric: SensorMetric,
    val lastPayload: String? = null,
    val lastTimestampMs: Long? = null,
    val messageCount: Long = 0,
)

data class LiveSensorSnapshot(
    val heartRate: Float? = null,
    val breathingRate: Float? = null,
    val distanceMeters: Float? = null,
    val movementLevel: Float? = null,
    val movementRaw: String? = null,
    val posX: Float? = null,
    val posY: Float? = null,
    val presence: Boolean? = null,
    val presenceRaw: String? = null,
    val lastUpdateMs: Long? = null,
    val recentHeartRates: List<Float> = emptyList(),
    val recentBreathingRates: List<Float> = emptyList(),
    val recentDistances: List<Float> = emptyList(),
    val recentMovements: List<Float> = emptyList(),
    val recentPositions: List<Pair<Float, Float>> = emptyList(),
    val totalSessionMessages: Long = 0,
    val topicStatuses: Map<String, TopicStatus> = MqttTopics.ALL.associateWith { topic ->
        TopicStatus(topic = topic, metric = MqttTopics.metricForTopic(topic)!!)
    },
)

data class DayOfYearKey(
    val year: Int,
    val dayOfYear: Int,
) : Comparable<DayOfYearKey> {

    override fun compareTo(other: DayOfYearKey): Int {
        val y = year.compareTo(other.year)
        return if (y != 0) y else dayOfYear.compareTo(other.dayOfYear)
    }

    fun startOfDayMs(): Long {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    fun daysInYear(): Int {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        return cal.getActualMaximum(Calendar.DAY_OF_YEAR)
    }

    fun plusDays(delta: Int): DayOfYearKey {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear)
        cal.add(Calendar.DAY_OF_YEAR, delta)
        return DayOfYearKey(
            year = cal.get(Calendar.YEAR),
            dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
        )
    }

    fun formatShortDatePt(): String {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val months = arrayOf("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
        val month = months[cal.get(Calendar.MONTH)]
        return String.format(Locale("pt", "BR"), "%02d %s", day, month)
    }

    fun formatFullDatePt(): String {
        val cal = Calendar.getInstance()
        cal.clear()
        cal.set(Calendar.YEAR, year)
        cal.set(Calendar.DAY_OF_YEAR, dayOfYear)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val months = arrayOf(
            "janeiro", "fevereiro", "março", "abril", "maio", "junho",
            "julho", "agosto", "setembro", "outubro", "novembro", "dezembro"
        )
        val month = months[cal.get(Calendar.MONTH)]
        return "$day de $month de $year"
    }

    fun isToday(): Boolean = this == today()

    companion object {
        fun today(): DayOfYearKey {
            val cal = Calendar.getInstance()
            return DayOfYearKey(
                year = cal.get(Calendar.YEAR),
                dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
            )
        }

        fun fromEpochMs(epochMs: Long): DayOfYearKey {
            val cal = Calendar.getInstance().apply { timeInMillis = epochMs }
            return DayOfYearKey(
                year = cal.get(Calendar.YEAR),
                dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
            )
        }
    }
}

enum class ChartWindowDuration(val hours: Int, val label: String) {
    H1(1, "1h"),
    H2(2, "2h"),
    H4(4, "4h"),
    H8(8, "8h"),
    H12(12, "12h");

    companion object {
        fun fromHours(hours: Int): ChartWindowDuration? =
            entries.firstOrNull { it.hours == hours }
    }
}

data class PeriodBlockSummary(
    val periodBlock: Int, // 0 = 00h-12h, 1 = 12h-24h
    val readingCount: Int,
    val avgHeartRate: Float?,
    val avgBreathing: Float?,
    val avgDistance: Float?,
    val presenceRatio: Float?,
)

data class DayHistorySummary(
    val key: DayOfYearKey,
    val totalReadings: Int,
    val avgHeartRate: Float?,
    val minHeartRate: Float?,
    val maxHeartRate: Float?,
    val avgBreathing: Float?,
    val avgDistance: Float?,
    val maxMovement: Float?,
    val presenceRatio: Float?,
    val morningSummary: PeriodBlockSummary?,
    val afternoonSummary: PeriodBlockSummary?,
)

data class ChartPoint(
    val timestampMs: Long,
    val value: Float,
    val rawPayload: String = "",
)

data class MetricStats(
    val min: Float,
    val avg: Float,
    val max: Float,
    val last: Float,
    val count: Int,
) {
    companion object {
        fun from(points: List<ChartPoint>): MetricStats? {
            if (points.isEmpty()) return null
            var min = Float.MAX_VALUE
            var max = -Float.MAX_VALUE
            var sum = 0.0
            for (p in points) {
                if (p.value < min) min = p.value
                if (p.value > max) max = p.value
                sum += p.value
            }
            return MetricStats(
                min = min,
                avg = (sum / points.size).toFloat(),
                max = max,
                last = points.last().value,
                count = points.size,
            )
        }
    }
}

data class ChartsUiState(
    val selectedDay: DayOfYearKey = DayOfYearKey.today(),
    val startHour: Int = (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1 - 12).coerceIn(0, 12),
    val endHour: Int = ((Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1 - 12).coerceIn(0, 12) + 12),
    val availableDays: List<DayOfYearKey> = emptyList(),
    val heartRatePoints: List<ChartPoint> = emptyList(),
    val breathingPoints: List<ChartPoint> = emptyList(),
    val distancePoints: List<ChartPoint> = emptyList(),
    val movementPoints: List<ChartPoint> = emptyList(),
    val presencePoints: List<ChartPoint> = emptyList(),
    val positionTrail: List<Pair<Float, Float>> = emptyList(),
    val totalWindowReadings: Int = 0,
    val presencePercent: Float? = null,
    val absenceCount: Int? = null,
    val isLoading: Boolean = false,
) {
    val spanHours: Int
        get() = (endHour - startHour).coerceIn(1, 12)

    val matchingDuration: ChartWindowDuration?
        get() = ChartWindowDuration.fromHours(spanHours)

    val windowStartMs: Long
        get() = selectedDay.startOfDayMs() + startHour * 3_600_000L

    val windowEndMs: Long
        get() = selectedDay.startOfDayMs() + endHour * 3_600_000L

    val windowLabel: String
        get() = String.format(Locale("pt", "BR"), "%02d:00 – %02d:00", startHour, endHour)
}
