package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ChartWindowDuration
import com.example.data.model.ChartsUiState
import com.example.data.model.DayOfYearKey
import com.example.data.model.MqttTopics
import com.example.data.model.VitalAlertSettings
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.InteractiveLineChartCard
import com.example.ui.components.MovementBarChartCard
import com.example.ui.components.PositionScatterCard
import com.example.ui.components.PresenceTimelineCard
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChartsScreen(
    state: ChartsUiState,
    alertSettings: VitalAlertSettings,
    onShiftDay: (Int) -> Unit,
    onSelectDay: (DayOfYearKey) -> Unit,
    onSetStartHour: (Int) -> Unit,
    onSetEndHour: (Int) -> Unit,
    onSetHourRange: (Int, Int) -> Unit,
    onSelectWindowDuration: (ChartWindowDuration) -> Unit,
    onExportCsv: (DayOfYearKey) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    var showDatePicker by remember { mutableStateOf(false) }

    if (showDatePicker) {
        val utcCal = remember(state.selectedDay) {
            Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                clear()
                set(Calendar.YEAR, state.selectedDay.year)
                set(Calendar.DAY_OF_YEAR, state.selectedDay.dayOfYear)
            }
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = utcCal.timeInMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                                timeInMillis = millis
                            }
                            onSelectDay(
                                DayOfYearKey(
                                    year = picked.get(Calendar.YEAR),
                                    dayOfYear = picked.get(Calendar.DAY_OF_YEAR),
                                )
                            )
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Selecionar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Header with export action
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gráficos até 12h",
                        style = MaterialTheme.typography.headlineLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Escolha início e fim (1h, 2h, 4h, 8h ou 12h)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(
                    onClick = { onExportCsv(state.selectedDay) },
                    modifier = Modifier.testTag("charts_export_csv_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_csv),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }

        // Day of Year + Flexible Start/End Hour Selector Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    // Day-of-Year Row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = { onShiftDay(-1) },
                            modifier = Modifier.testTag("charts_prev_day"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_previous_day),
                            )
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { showDatePicker = true }
                                .padding(vertical = 6.dp, horizontal = 8.dp)
                                .testTag("charts_date_picker_trigger"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CalendarMonth,
                                    contentDescription = stringResource(R.string.cd_pick_date),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(
                                        R.string.day_of_year_full_fmt,
                                        state.selectedDay.dayOfYear,
                                        state.selectedDay.daysInYear(),
                                    ),
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            Text(
                                text = state.selectedDay.formatFullDatePt() +
                                    if (state.selectedDay.isToday()) " · Hoje" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        IconButton(
                            onClick = { onShiftDay(1) },
                            modifier = Modifier.testTag("charts_next_day"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_next_day),
                            )
                        }
                    }

                    // Quick chips for days with recorded data
                    if (state.availableDays.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(state.availableDays.take(20), key = { "${it.year}_${it.dayOfYear}" }) { day ->
                                val selected = day == state.selectedDay
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectDay(day) },
                                    label = {
                                        Text(
                                            text = "D${day.dayOfYear} · ${day.formatShortDatePt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                                    ),
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Range header badge
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Intervalo selecionado",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = "${state.windowLabel} (${state.spanHours}h)",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Start / End Hour Pickers (with Dropdown + -/+ steppers)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        HourSelectorBox(
                            label = "Início",
                            hour = state.startHour,
                            minHour = 0,
                            maxHour = 23,
                            onSelectHour = onSetStartHour,
                            minusTestTag = "charts_start_minus",
                            plusTestTag = "charts_start_plus",
                            dropdownTestTag = "charts_start_dropdown",
                            modifier = Modifier.weight(1f),
                        )
                        HourSelectorBox(
                            label = "Fim",
                            hour = state.endHour,
                            minHour = 1,
                            maxHour = 24,
                            onSelectHour = onSetEndHour,
                            minusTestTag = "charts_end_minus",
                            plusTestTag = "charts_end_plus",
                            dropdownTestTag = "charts_end_dropdown",
                            modifier = Modifier.weight(1f),
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Visual RangeSlider (0h to 24h, clamped to max 12h span)
                    RangeSlider(
                        value = state.startHour.toFloat()..state.endHour.toFloat(),
                        onValueChange = { range ->
                            val newStart = range.start.roundToInt()
                            val newEnd = range.endInclusive.roundToInt()
                            if (newStart != state.startHour || newEnd != state.endHour) {
                                onSetHourRange(newStart, newEnd)
                            }
                        },
                        valueRange = 0f..24f,
                        steps = 23,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("charts_hour_range_slider"),
                    )

                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp),
                    ) {
                        listOf("00h", "06h", "12h", "18h", "24h").forEach { tick ->
                            Text(
                                text = tick,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Quick Duration Pills: 1h, 2h, 4h, 8h, 12h
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        ChartWindowDuration.entries.forEach { dur ->
                            val isSelected = state.matchingDuration == dur
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerHigh,
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
                                    else MaterialTheme.colorScheme.outlineVariant,
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectWindowDuration(dur) }
                                    .testTag("window_${dur.hours}h_chip"),
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = dur.label,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Empty state or full chart suite
        if (state.totalWindowReadings == 0) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.ShowChart,
                    title = stringResource(R.string.empty_charts_title),
                    description = stringResource(R.string.empty_charts_desc),
                    actionLabel = stringResource(R.string.configure_mqtt),
                    actionTestTag = "charts_empty_cta",
                    onAction = onOpenSettings,
                )
            }
        } else {
            item {
                PresenceTimelineCard(
                    title = stringResource(R.string.metric_presence),
                    topic = MqttTopics.PRESENCE,
                    icon = Icons.Rounded.Person,
                    accent = vitals.presence,
                    points = state.presencePoints,
                    presencePercent = state.presencePercent,
                    absenceCount = state.absenceCount,
                    windowStartMs = state.windowStartMs,
                    windowEndMs = state.windowEndMs,
                )
            }

            item {
                val hrBand = if (alertSettings.enabled && alertSettings.hrMin < alertSettings.hrMax) {
                    alertSettings.hrMin..alertSettings.hrMax
                } else {
                    60f..100f
                }
                InteractiveLineChartCard(
                    title = stringResource(R.string.metric_heart_rate),
                    topic = MqttTopics.HEART_RATE,
                    unit = stringResource(R.string.unit_bpm),
                    icon = Icons.Rounded.Favorite,
                    accent = vitals.heart,
                    points = state.heartRatePoints,
                    windowStartMs = state.windowStartMs,
                    windowEndMs = state.windowEndMs,
                    referenceBand = hrBand,
                )
            }

            item {
                val brBand = if (alertSettings.enabled && alertSettings.brMin < alertSettings.brMax) {
                    alertSettings.brMin..alertSettings.brMax
                } else {
                    12f..20f
                }
                InteractiveLineChartCard(
                    title = stringResource(R.string.metric_breathing),
                    topic = MqttTopics.BREATHING,
                    unit = stringResource(R.string.unit_rpm),
                    icon = Icons.Rounded.Air,
                    accent = vitals.breath,
                    points = state.breathingPoints,
                    windowStartMs = state.windowStartMs,
                    windowEndMs = state.windowEndMs,
                    referenceBand = brBand,
                )
            }

            item {
                MovementBarChartCard(
                    title = stringResource(R.string.metric_movement),
                    topic = MqttTopics.MOVEMENT,
                    icon = Icons.Rounded.DirectionsWalk,
                    accent = vitals.move,
                    points = state.movementPoints,
                    windowStartMs = state.windowStartMs,
                    windowEndMs = state.windowEndMs,
                )
            }

            item {
                InteractiveLineChartCard(
                    title = stringResource(R.string.metric_distance),
                    topic = MqttTopics.DISTANCE,
                    unit = stringResource(R.string.unit_meters),
                    icon = Icons.Rounded.Straighten,
                    accent = vitals.distance,
                    points = state.distancePoints,
                    windowStartMs = state.windowStartMs,
                    windowEndMs = state.windowEndMs,
                )
            }

            item {
                PositionScatterCard(
                    title = stringResource(R.string.metric_position),
                    topic = "${MqttTopics.POS_X} · ${MqttTopics.POS_Y}",
                    icon = Icons.Rounded.MyLocation,
                    accent = vitals.position,
                    positions = state.positionTrail,
                )
            }
        }
    }
}

@Composable
private fun HourSelectorBox(
    label: String,
    hour: Int,
    minHour: Int,
    maxHour: Int,
    onSelectHour: (Int) -> Unit,
    minusTestTag: String,
    plusTestTag: String,
    dropdownTestTag: String,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val formatted = String.format(Locale("pt", "BR"), "%02d:00", hour)

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
        ) {
            Text(
                text = label.uppercase(Locale("pt", "BR")),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconButton(
                    onClick = { onSelectHour((hour - 1).coerceAtLeast(minHour)) },
                    enabled = hour > minHour,
                    modifier = Modifier.testTag(minusTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Remove,
                        contentDescription = "Diminuir hora de $label",
                        modifier = Modifier.size(18.dp),
                    )
                }

                Box {
                    Text(
                        text = formatted,
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { expanded = true }
                            .padding(horizontal = 4.dp, vertical = 12.dp)
                            .testTag(dropdownTestTag),
                    )
                    DropdownMenu(
                        expanded = expanded,
                        onDismissRequest = { expanded = false },
                        modifier = Modifier.heightIn(max = 280.dp),
                    ) {
                        for (h in minHour..maxHour) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = String.format(Locale("pt", "BR"), "%02d:00", h),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                                    )
                                },
                                onClick = {
                                    onSelectHour(h)
                                    expanded = false
                                },
                            )
                        }
                    }
                }

                IconButton(
                    onClick = { onSelectHour((hour + 1).coerceAtMost(maxHour)) },
                    enabled = hour < maxHour,
                    modifier = Modifier.testTag(plusTestTag),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Aumentar hora de $label",
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
