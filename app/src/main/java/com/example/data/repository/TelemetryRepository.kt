package com.example.data.repository

import com.example.data.local.DayBlockMetricRow
import com.example.data.local.SensorReadingDao
import com.example.data.local.SensorReadingEntity
import com.example.data.local.SettingsRepository
import com.example.data.model.ActiveVitalAlert
import com.example.data.model.DayHistorySummary
import com.example.data.model.DayOfYearKey
import com.example.data.model.LiveSensorSnapshot
import com.example.data.model.MqttConnectionState
import com.example.data.model.MqttSettings
import com.example.data.model.MqttTopics
import com.example.data.model.PeriodBlockSummary
import com.example.data.model.SensorMetric
import com.example.data.model.ThemePreference
import com.example.data.model.TopicStatus
import com.example.data.model.VitalAlertSettings
import com.example.data.mqtt.MqttClientManager
import com.example.data.mqtt.PayloadParser
import com.example.service.VitalAlertMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

class TelemetryRepository(
    private val dao: SensorReadingDao,
    private val settingsRepository: SettingsRepository,
    private val mqttClientManager: MqttClientManager,
    private val alertMonitor: VitalAlertMonitor,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _liveSnapshot = MutableStateFlow(LiveSensorSnapshot())
    val liveSnapshot: StateFlow<LiveSensorSnapshot> = _liveSnapshot.asStateFlow()

    val connectionState: StateFlow<MqttConnectionState> = mqttClientManager.connectionState
    val activeAlert: StateFlow<ActiveVitalAlert?> = alertMonitor.activeAlert
    val settingsFlow: Flow<MqttSettings> = settingsRepository.settingsFlow
    val totalReadingsCount: Flow<Int> = dao.observeTotalCount()

    private val lastSavedPerMetric = ConcurrentHashMap<SensorMetric, Long>()
    @Volatile
    private var latestSettings: MqttSettings = MqttSettings()

    init {
        scope.launch {
            settingsRepository.settingsFlow.collect { s ->
                latestSettings = s
            }
        }
        scope.launch {
            mqttClientManager.incomingMessages.collect { msg ->
                processIncoming(msg.topic, msg.payload, msg.timestampMs)
            }
        }
        scope.launch {
            val s = settingsRepository.settingsFlow.first()
            latestSettings = s
            pruneOldData(s.retentionDays)
            if (s.isConfigured && s.autoReconnect) {
                mqttClientManager.connect(s)
            }
        }
    }

    private suspend fun processIncoming(topic: String, payload: ByteArray, timestampMs: Long) {
        val metric = MqttTopics.metricForTopic(topic) ?: return
        val parsed = PayloadParser.parse(topic, payload, metric) ?: return

        _liveSnapshot.update { current ->
            val prevStatus = current.topicStatuses[topic] ?: TopicStatus(topic, metric)
            val updatedStatuses = current.topicStatuses.toMutableMap().apply {
                put(
                    topic,
                    prevStatus.copy(
                        lastPayload = parsed.rawPayload,
                        lastTimestampMs = timestampMs,
                        messageCount = prevStatus.messageCount + 1,
                    ),
                )
            }

            val newPosX = if (metric == SensorMetric.POS_X) parsed.value else current.posX
            val newPosY = if (metric == SensorMetric.POS_Y) parsed.value else current.posY
            val updatedPositions = if ((metric == SensorMetric.POS_X || metric == SensorMetric.POS_Y) &&
                newPosX != null && newPosY != null
            ) {
                (current.recentPositions + (newPosX to newPosY)).takeLast(40)
            } else {
                current.recentPositions
            }

            current.copy(
                heartRate = if (metric == SensorMetric.HEART_RATE) parsed.value else current.heartRate,
                breathingRate = if (metric == SensorMetric.BREATHING) parsed.value else current.breathingRate,
                distanceMeters = if (metric == SensorMetric.DISTANCE) parsed.value else current.distanceMeters,
                movementLevel = if (metric == SensorMetric.MOVEMENT) parsed.value else current.movementLevel,
                movementRaw = if (metric == SensorMetric.MOVEMENT) parsed.rawPayload else current.movementRaw,
                posX = newPosX,
                posY = newPosY,
                presence = if (metric == SensorMetric.PRESENCE) parsed.presenceBool else current.presence,
                presenceRaw = if (metric == SensorMetric.PRESENCE) parsed.rawPayload else current.presenceRaw,
                lastUpdateMs = timestampMs,
                recentHeartRates = if (metric == SensorMetric.HEART_RATE) {
                    (current.recentHeartRates + parsed.value).takeLast(32)
                } else current.recentHeartRates,
                recentBreathingRates = if (metric == SensorMetric.BREATHING) {
                    (current.recentBreathingRates + parsed.value).takeLast(32)
                } else current.recentBreathingRates,
                recentDistances = if (metric == SensorMetric.DISTANCE) {
                    (current.recentDistances + parsed.value).takeLast(32)
                } else current.recentDistances,
                recentMovements = if (metric == SensorMetric.MOVEMENT) {
                    (current.recentMovements + parsed.value).takeLast(32)
                } else current.recentMovements,
                recentPositions = updatedPositions,
                totalSessionMessages = current.totalSessionMessages + 1,
                topicStatuses = updatedStatuses,
            )
        }

        if (metric == SensorMetric.HEART_RATE || metric == SensorMetric.BREATHING) {
            alertMonitor.onReading(
                metric = metric,
                value = parsed.value,
                timestampMs = timestampMs,
                settings = latestSettings.alertSettings,
            )
        }

        val intervalMs = latestSettings.saveIntervalSeconds * 1000L
        val lastSaved = lastSavedPerMetric[metric] ?: 0L
        val shouldPersist = intervalMs <= 0L || (timestampMs - lastSaved) >= intervalMs

        if (shouldPersist) {
            lastSavedPerMetric[metric] = timestampMs
            val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
            val hour = cal.get(Calendar.HOUR_OF_DAY)
            val entity = SensorReadingEntity(
                timestampMs = timestampMs,
                year = cal.get(Calendar.YEAR),
                dayOfYear = cal.get(Calendar.DAY_OF_YEAR),
                hourOfDay = hour,
                periodBlock = if (hour < 12) 0 else 1,
                metricType = metric.storageKey,
                value = parsed.value,
                rawPayload = parsed.rawPayload,
                topic = topic,
            )
            dao.insertReading(entity)
        }
    }

    fun observeReadingsInRange(startMs: Long, endMs: Long): Flow<List<SensorReadingEntity>> =
        dao.observeReadingsInRange(startMs, endMs)

    fun observeRecordedDays(): Flow<List<DayOfYearKey>> =
        dao.observeRecordedDays().map { rows ->
            rows.map { DayOfYearKey(it.year, it.dayOfYear) }
        }

    fun observeDaySummaries(): Flow<List<DayHistorySummary>> =
        dao.observeDayBlockAggregates().map { rows ->
            groupDaySummaries(rows)
        }

    fun observeRecentLogs(topicFilter: String?, limit: Int = 150): Flow<List<SensorReadingEntity>> =
        if (topicFilter.isNullOrBlank()) {
            dao.observeRecentReadings(limit)
        } else {
            dao.observeRecentReadingsForTopic(topicFilter, limit)
        }

    fun connect(settings: MqttSettings) {
        mqttClientManager.connect(settings)
    }

    fun disconnect() {
        mqttClientManager.disconnect()
    }

    suspend fun saveSettings(settings: MqttSettings) {
        settingsRepository.saveSettings(settings)
        latestSettings = settings
        pruneOldData(settings.retentionDays)
    }

    suspend fun saveAlertSettings(alertSettings: VitalAlertSettings) {
        settingsRepository.saveAlertSettings(alertSettings)
        latestSettings = latestSettings.copy(alertSettings = alertSettings)
        alertMonitor.resetCounters()
    }

    fun triggerTestAlert(alertSettings: VitalAlertSettings) {
        alertMonitor.triggerTestAlert(alertSettings)
    }

    fun dismissAlert() {
        alertMonitor.dismissAlert()
    }

    suspend fun saveAndConnect(settings: MqttSettings) {
        saveSettings(settings)
        mqttClientManager.connect(settings)
    }

    suspend fun updateTheme(themePreference: ThemePreference) {
        settingsRepository.updateTheme(themePreference)
    }

    suspend fun deleteDay(day: DayOfYearKey) {
        dao.deleteDay(day.year, day.dayOfYear)
    }

    suspend fun deleteAllData() {
        dao.deleteAll()
    }

    suspend fun pruneOldData(retentionDays: Int) {
        if (retentionDays <= 0) return
        val cutoffMs = System.currentTimeMillis() - retentionDays * 86_400_000L
        dao.deleteOlderThan(cutoffMs)
    }

    suspend fun buildCsvForDay(day: DayOfYearKey): String {
        val rows = dao.getReadingsForDay(day.year, day.dayOfYear)
        val df = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale("pt", "BR"))
        val sb = StringBuilder()
        sb.appendLine("data_hora,ano,dia_do_ano,periodo_12h,topico,metrica,valor,payload_bruto")
        for (r in rows) {
            val periodLabel = if (r.periodBlock == 0) "00h-12h" else "12h-24h"
            val escapedPayload = r.rawPayload.replace("\"", "\"\"")
            sb.appendLine(
                "${df.format(Date(r.timestampMs))},${r.year},${r.dayOfYear},$periodLabel," +
                    "${r.topic},${r.metricType},${r.value},\"$escapedPayload\""
            )
        }
        return sb.toString()
    }

    private fun groupDaySummaries(rows: List<DayBlockMetricRow>): List<DayHistorySummary> {
        val byDay = rows.groupBy { DayOfYearKey(it.year, it.dayOfYear) }
        return byDay.entries
            .sortedByDescending { it.key }
            .map { (dayKey, dayRows) ->
                val morningRows = dayRows.filter { it.periodBlock == 0 }
                val afternoonRows = dayRows.filter { it.periodBlock == 1 }

                fun buildBlock(block: Int, list: List<DayBlockMetricRow>): PeriodBlockSummary? {
                    if (list.isEmpty()) return null
                    val totalCount = list.sumOf { it.count }
                    val hr = list.firstOrNull { it.metricType == SensorMetric.HEART_RATE.storageKey }?.avgValue
                    val br = list.firstOrNull { it.metricType == SensorMetric.BREATHING.storageKey }?.avgValue
                    val dist = list.firstOrNull { it.metricType == SensorMetric.DISTANCE.storageKey }?.avgValue
                    val pres = list.firstOrNull { it.metricType == SensorMetric.PRESENCE.storageKey }?.avgValue
                    return PeriodBlockSummary(
                        periodBlock = block,
                        readingCount = totalCount,
                        avgHeartRate = hr,
                        avgBreathing = br,
                        avgDistance = dist,
                        presenceRatio = pres,
                    )
                }

                fun weightedAvg(metric: SensorMetric): Float? {
                    val mRows = dayRows.filter { it.metricType == metric.storageKey }
                    val totalCount = mRows.sumOf { it.count }
                    if (totalCount == 0) return null
                    val weightedSum = mRows.sumOf { (it.avgValue * it.count).toDouble() }
                    return (weightedSum / totalCount).toFloat()
                }

                val hrRows = dayRows.filter { it.metricType == SensorMetric.HEART_RATE.storageKey }
                val moveRows = dayRows.filter { it.metricType == SensorMetric.MOVEMENT.storageKey }

                DayHistorySummary(
                    key = dayKey,
                    totalReadings = dayRows.sumOf { it.count },
                    avgHeartRate = weightedAvg(SensorMetric.HEART_RATE),
                    minHeartRate = hrRows.minOfOrNull { it.minValue },
                    maxHeartRate = hrRows.maxOfOrNull { it.maxValue },
                    avgBreathing = weightedAvg(SensorMetric.BREATHING),
                    avgDistance = weightedAvg(SensorMetric.DISTANCE),
                    maxMovement = moveRows.maxOfOrNull { it.maxValue },
                    presenceRatio = weightedAvg(SensorMetric.PRESENCE),
                    morningSummary = buildBlock(0, morningRows),
                    afternoonSummary = buildBlock(1, afternoonRows),
                )
            }
    }
}
