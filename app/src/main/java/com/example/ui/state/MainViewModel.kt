package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.SensorReadingEntity
import com.example.data.model.ActiveVitalAlert
import com.example.data.model.ChartPoint
import com.example.data.model.ChartWindowDuration
import com.example.data.model.ChartsUiState
import com.example.data.model.DayHistorySummary
import com.example.data.model.DayOfYearKey
import com.example.data.model.LiveSensorSnapshot
import com.example.data.model.MqttConnectionState
import com.example.data.model.MqttSettings
import com.example.data.model.SensorMetric
import com.example.data.model.ThemePreference
import com.example.data.model.VitalAlertSettings
import com.example.data.repository.TelemetryRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar

enum class AppDestination {
    LIVE,
    CHARTS,
    HISTORY,
    SETTINGS,
}

private data class ChartQueryParams(
    val day: DayOfYearKey = DayOfYearKey.today(),
    val startHour: Int = (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1 - 12).coerceIn(0, 12),
    val endHour: Int = (Calendar.getInstance().get(Calendar.HOUR_OF_DAY) + 1 - 12).coerceIn(0, 12) + 12,
)

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    private val repository: TelemetryRepository,
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppDestination.LIVE)
    val selectedTab: StateFlow<AppDestination> = _selectedTab.asStateFlow()

    val connectionState: StateFlow<MqttConnectionState> = repository.connectionState
    val liveSnapshot: StateFlow<LiveSensorSnapshot> = repository.liveSnapshot
    val activeAlert: StateFlow<ActiveVitalAlert?> = repository.activeAlert

    val settings: StateFlow<MqttSettings> = repository.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MqttSettings(),
        )

    val totalReadingsCount: StateFlow<Int> = repository.totalReadingsCount
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = 0,
        )

    val daySummaries: StateFlow<List<DayHistorySummary>> = repository.observeDaySummaries()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val recordedDaysFlow: StateFlow<List<DayOfYearKey>> = repository.observeRecordedDays()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val chartParams = MutableStateFlow(ChartQueryParams())

    val chartsUiState: StateFlow<ChartsUiState> = combine(
        chartParams,
        recordedDaysFlow,
        chartParams.flatMapLatest { params ->
            val startMs = params.day.startOfDayMs() + params.startHour * 3_600_000L
            val endMs = params.day.startOfDayMs() + params.endHour * 3_600_000L
            repository.observeReadingsInRange(startMs, endMs)
        },
    ) { params, availableDays, readings ->
        buildChartsUiState(params, availableDays, readings)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = ChartsUiState(),
    )

    private val _logTopicFilter = MutableStateFlow<String?>(null)
    val logTopicFilter: StateFlow<String?> = _logTopicFilter.asStateFlow()

    val recentLogs: StateFlow<List<SensorReadingEntity>> = _logTopicFilter
        .flatMapLatest { topic -> repository.observeRecentLogs(topic, limit = 160) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList(),
        )

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _csvToShare = MutableSharedFlow<Pair<String, String>>(extraBufferCapacity = 2)
    val csvToShare: SharedFlow<Pair<String, String>> = _csvToShare.asSharedFlow()

    fun selectTab(destination: AppDestination) {
        _selectedTab.value = destination
    }

    fun openChartsFor(day: DayOfYearKey, startHour: Int? = null, endHour: Int? = null) {
        chartParams.update { current ->
            val newStart = (startHour ?: current.startHour).coerceIn(0, 23)
            val defaultEnd = if (endHour != null) endHour else newStart + (current.endHour - current.startHour).coerceIn(1, 12)
            val clampedEnd = defaultEnd.coerceIn(newStart + 1, minOf(24, newStart + 12))
            current.copy(
                day = day,
                startHour = newStart,
                endHour = clampedEnd,
            )
        }
        _selectedTab.value = AppDestination.CHARTS
    }

    fun shiftChartDay(delta: Int) {
        chartParams.update { current ->
            current.copy(day = current.day.plusDays(delta))
        }
    }

    fun selectChartDay(day: DayOfYearKey) {
        chartParams.update { it.copy(day = day) }
    }

    fun setStartHour(hour: Int) {
        chartParams.update { current ->
            val newStart = hour.coerceIn(0, 23)
            val currentSpan = (current.endHour - current.startHour).coerceIn(1, 12)
            val newEnd = (newStart + currentSpan).coerceIn(newStart + 1, 24)
            current.copy(
                startHour = newStart,
                endHour = newEnd,
            )
        }
    }

    fun setEndHour(hour: Int) {
        chartParams.update { current ->
            val newEnd = hour.coerceIn(1, 24)
            val newStart = when {
                newEnd <= current.startHour -> (newEnd - 1).coerceAtLeast(0)
                newEnd - current.startHour > 12 -> newEnd - 12
                else -> current.startHour
            }
            current.copy(
                startHour = newStart,
                endHour = newEnd,
            )
        }
    }

    fun setHourRange(startHour: Int, endHour: Int) {
        chartParams.update { current ->
            val prevStart = current.startHour
            val prevEnd = current.endHour
            var s = startHour.coerceIn(0, 23)
            var e = endHour.coerceIn(1, 24)
            if (e <= s) {
                if (s != prevStart) {
                    e = (s + 1).coerceAtMost(24)
                } else {
                    s = (e - 1).coerceAtLeast(0)
                }
            }
            if (e - s > 12) {
                if (s != prevStart) {
                    e = (s + 12).coerceAtMost(24)
                } else {
                    s = (e - 12).coerceAtLeast(0)
                }
            }
            current.copy(startHour = s, endHour = e)
        }
    }

    fun selectWindowDuration(duration: ChartWindowDuration) {
        chartParams.update { current ->
            val desiredEnd = current.startHour + duration.hours
            val (newStart, newEnd) = if (desiredEnd <= 24) {
                current.startHour to desiredEnd
            } else {
                (24 - duration.hours).coerceAtLeast(0) to 24
            }
            current.copy(
                startHour = newStart,
                endHour = newEnd,
            )
        }
    }

    fun setLogTopicFilter(topic: String?) {
        _logTopicFilter.value = topic
    }

    fun connectCurrent() {
        val current = settings.value
        if (!current.isConfigured) {
            _selectedTab.value = AppDestination.SETTINGS
            _messages.tryEmit("Configure o host e a porta do broker MQTT.")
            return
        }
        repository.connect(current)
    }

    fun disconnect() {
        repository.disconnect()
        _messages.tryEmit("Desconectado do broker MQTT.")
    }

    fun saveSettings(updated: MqttSettings) {
        viewModelScope.launch {
            repository.saveSettings(updated)
            _messages.tryEmit("Configurações salvas.")
        }
    }

    fun saveAlertSettings(alertSettings: VitalAlertSettings) {
        if (alertSettings.hrMin >= alertSettings.hrMax) {
            _messages.tryEmit("Batimentos: o valor mínimo deve ser menor que o máximo.")
            return
        }
        if (alertSettings.brMin >= alertSettings.brMax) {
            _messages.tryEmit("Respiração: o valor mínimo deve ser menor que o máximo.")
            return
        }
        viewModelScope.launch {
            repository.saveAlertSettings(alertSettings)
            _messages.tryEmit("Limites e alertas salvos.")
        }
    }

    fun triggerTestAlert(alertSettings: VitalAlertSettings) {
        repository.triggerTestAlert(alertSettings)
    }

    fun dismissAlert() {
        repository.dismissAlert()
    }

    fun saveAndConnect(updated: MqttSettings) {
        if (!updated.isConfigured) {
            _messages.tryEmit("Informe um endereço de broker e porta válidos.")
            return
        }
        viewModelScope.launch {
            repository.saveAndConnect(updated)
            _messages.tryEmit("Conectando a ${updated.serverUri}…")
        }
    }

    fun updateTheme(themePreference: ThemePreference) {
        viewModelScope.launch {
            repository.updateTheme(themePreference)
        }
    }

    fun exportCsv(day: DayOfYearKey) {
        viewModelScope.launch {
            val csv = repository.buildCsvForDay(day)
            if (csv.lines().count { it.isNotBlank() } <= 1) {
                _messages.tryEmit("Sem registros para exportar no Dia ${day.dayOfYear}.")
            } else {
                val fileName = "RadarVital_${day.year}_Dia${day.dayOfYear}.csv"
                _csvToShare.tryEmit(fileName to csv)
            }
        }
    }

    fun deleteDay(day: DayOfYearKey) {
        viewModelScope.launch {
            repository.deleteDay(day)
            _messages.tryEmit("Registros do Dia ${day.dayOfYear} removidos.")
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            repository.deleteAllData()
            _messages.tryEmit("Histórico local apagado.")
        }
    }

    private fun buildChartsUiState(
        params: ChartQueryParams,
        availableDays: List<DayOfYearKey>,
        readings: List<SensorReadingEntity>,
    ): ChartsUiState {
        val heart = mutableListOf<ChartPoint>()
        val breath = mutableListOf<ChartPoint>()
        val dist = mutableListOf<ChartPoint>()
        val move = mutableListOf<ChartPoint>()
        val presence = mutableListOf<ChartPoint>()
        val posXs = mutableListOf<ChartPoint>()
        val posYs = mutableListOf<ChartPoint>()

        for (r in readings) {
            val pt = ChartPoint(r.timestampMs, r.value, r.rawPayload)
            when (r.metricType) {
                SensorMetric.HEART_RATE.storageKey -> heart.add(pt)
                SensorMetric.BREATHING.storageKey -> breath.add(pt)
                SensorMetric.DISTANCE.storageKey -> dist.add(pt)
                SensorMetric.MOVEMENT.storageKey -> move.add(pt)
                SensorMetric.PRESENCE.storageKey -> presence.add(pt)
                SensorMetric.POS_X.storageKey -> posXs.add(pt)
                SensorMetric.POS_Y.storageKey -> posYs.add(pt)
            }
        }

        // Pair X and Y samples sequentially / by closest timestamp
        val trail = pairPositionSamples(posXs, posYs)

        val presencePct = if (presence.isNotEmpty()) {
            (presence.count { it.value > 0.5f }.toFloat() / presence.size) * 100f
        } else {
            null
        }

        val absenceCount = if (presence.isNotEmpty()) {
            var count = 0
            var inAbsence = false
            for (p in presence) {
                val isPresent = p.value > 0.5f
                if (!isPresent && !inAbsence) {
                    count++
                    inAbsence = true
                } else if (isPresent) {
                    inAbsence = false
                }
            }
            count
        } else {
            null
        }

        return ChartsUiState(
            selectedDay = params.day,
            startHour = params.startHour,
            endHour = params.endHour,
            availableDays = availableDays,
            heartRatePoints = downsample(heart, 180),
            breathingPoints = downsample(breath, 180),
            distancePoints = downsample(dist, 180),
            movementPoints = downsample(move, 160),
            presencePoints = downsample(presence, 240),
            positionTrail = trail.takeLast(120),
            totalWindowReadings = readings.size,
            presencePercent = presencePct,
            absenceCount = absenceCount,
            isLoading = false,
        )
    }

    private fun pairPositionSamples(
        xs: List<ChartPoint>,
        ys: List<ChartPoint>,
    ): List<Pair<Float, Float>> {
        if (xs.isEmpty() || ys.isEmpty()) return emptyList()
        val result = ArrayList<Pair<Float, Float>>(minOf(xs.size, ys.size))
        var j = 0
        for (x in xs) {
            while (j + 1 < ys.size && kotlin.math.abs(ys[j + 1].timestampMs - x.timestampMs) <=
                kotlin.math.abs(ys[j].timestampMs - x.timestampMs)
            ) {
                j++
            }
            if (kotlin.math.abs(ys[j].timestampMs - x.timestampMs) <= 60_000L) {
                result.add(x.value to ys[j].value)
            }
        }
        return result
    }

    private fun downsample(points: List<ChartPoint>, maxPoints: Int): List<ChartPoint> {
        if (points.size <= maxPoints) return points
        val step = points.size.toFloat() / maxPoints
        val sampled = ArrayList<ChartPoint>(maxPoints)
        var i = 0f
        while (i.toInt() < points.size && sampled.size < maxPoints - 1) {
            sampled.add(points[i.toInt()])
            i += step
        }
        sampled.add(points.last())
        return sampled
    }

    class Factory(private val repository: TelemetryRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
