package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ListAlt
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.SensorReadingEntity
import com.example.data.model.DayHistorySummary
import com.example.data.model.DayOfYearKey
import com.example.data.model.MqttTopics
import com.example.data.model.PeriodBlockSummary
import com.example.ui.components.EmptyStateCard
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    daySummaries: List<DayHistorySummary>,
    recentLogs: List<SensorReadingEntity>,
    selectedTopicFilter: String?,
    onSelectTopicFilter: (String?) -> Unit,
    onOpenPeriodCharts: (DayOfYearKey, Int) -> Unit,
    onExportDay: (DayOfYearKey) -> Unit,
    onDeleteDay: (DayOfYearKey) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Por Dia do Ano, 1 = Log MQTT
    var dayToDelete by remember { mutableStateOf<DayOfYearKey?>(null) }

    dayToDelete?.let { day ->
        AlertDialog(
            onDismissRequest = { dayToDelete = null },
            title = { Text("Remover Dia ${day.dayOfYear}?") },
            text = {
                Text("Todos os registros salvos em ${day.formatFullDatePt()} serão apagados localmente.")
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteDay(day)
                        dayToDelete = null
                    }
                ) {
                    Text("Remover", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { dayToDelete = null }) {
                    Text("Cancelar")
                }
            },
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        item {
            Column {
                Text(
                    text = stringResource(R.string.nav_history),
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Separado por dia do ano e blocos de 12 horas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = viewMode == 0,
                    onClick = { viewMode = 0 },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("history_mode_days"),
                ) {
                    Text("Dias do ano")
                }
                SegmentedButton(
                    selected = viewMode == 1,
                    onClick = { viewMode = 1 },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("history_mode_logs"),
                ) {
                    Text("Log MQTT")
                }
            }
        }

        if (viewMode == 0) {
            if (daySummaries.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.CalendarToday,
                        title = stringResource(R.string.empty_history_title),
                        description = stringResource(R.string.empty_history_desc),
                        actionLabel = stringResource(R.string.configure_mqtt),
                        actionTestTag = "history_empty_cta",
                        onAction = onOpenSettings,
                    )
                }
            } else {
                items(daySummaries, key = { "${it.key.year}_${it.key.dayOfYear}" }) { summary ->
                    DaySummaryCard(
                        summary = summary,
                        onOpenPeriod = { block -> onOpenPeriodCharts(summary.key, block) },
                        onExport = { onExportDay(summary.key) },
                        onDelete = { dayToDelete = summary.key },
                    )
                }
            }
        } else {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedTopicFilter == null,
                            onClick = { onSelectTopicFilter(null) },
                            label = { Text("Todos", style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                    items(MqttTopics.ALL) { topic ->
                        val shortName = topic.substringAfter("/")
                        FilterChip(
                            selected = selectedTopicFilter == topic,
                            onClick = { onSelectTopicFilter(topic) },
                            label = { Text(shortName, style = MaterialTheme.typography.labelSmall) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }

            if (recentLogs.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.ListAlt,
                        title = "Nenhuma mensagem recebida",
                        description = "Conecte ao broker MQTT para visualizar os payloads brutos de cada tópico MR60BHA1.",
                        actionLabel = stringResource(R.string.configure_mqtt),
                        onAction = onOpenSettings,
                    )
                }
            } else {
                items(recentLogs, key = { it.id }) { log ->
                    LogEntryRow(entry = log, vitalsAccent = when (log.topic) {
                        MqttTopics.HEART_RATE -> vitals.heart
                        MqttTopics.BREATHING -> vitals.breath
                        MqttTopics.DISTANCE -> vitals.distance
                        MqttTopics.MOVEMENT -> vitals.move
                        MqttTopics.PRESENCE -> vitals.presence
                        else -> vitals.position
                    })
                }
            }
        }
    }
}

@Composable
private fun DaySummaryCard(
    summary: DayHistorySummary,
    onOpenPeriod: (Int) -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit,
) {
    val vitals = LocalVitalColors.current
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(
                                text = "DIA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = summary.key.dayOfYear.toString(),
                                style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Column {
                        Text(
                            text = summary.key.formatFullDatePt() +
                                if (summary.key.isToday()) " · Hoje" else "",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "${summary.totalReadings} leituras · Ano ${summary.key.year} (${summary.key.daysInYear()} dias)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Row {
                    IconButton(onClick = onExport) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.cd_share_csv),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Daily metric overview strip
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                MiniSummaryMetric(
                    label = "BPM MÉD",
                    value = summary.avgHeartRate?.toInt()?.toString() ?: "—",
                    accent = vitals.heart,
                    modifier = Modifier.weight(1f),
                )
                MiniSummaryMetric(
                    label = "RESP",
                    value = summary.avgBreathing?.let { String.format(Locale("pt", "BR"), "%.0f", it) } ?: "—",
                    accent = vitals.breath,
                    modifier = Modifier.weight(1f),
                )
                MiniSummaryMetric(
                    label = "DIST",
                    value = summary.avgDistance?.let { String.format(Locale("pt", "BR"), "%.1fm", it) } ?: "—",
                    accent = vitals.distance,
                    modifier = Modifier.weight(1f),
                )
                MiniSummaryMetric(
                    label = "PRES",
                    value = summary.presenceRatio?.let { "${(it * 100).toInt()}%" } ?: "—",
                    accent = vitals.presence,
                    modifier = Modifier.weight(1f),
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 12-hour period blocks buttons
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                PeriodBlockChip(
                    title = stringResource(R.string.period_morning),
                    block = summary.morningSummary,
                    onClick = { onOpenPeriod(0) },
                    modifier = Modifier.weight(1f),
                )
                PeriodBlockChip(
                    title = stringResource(R.string.period_afternoon),
                    block = summary.afternoonSummary,
                    onClick = { onOpenPeriod(1) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MiniSummaryMetric(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .padding(vertical = 7.dp, horizontal = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = accent,
            maxLines = 1,
        )
    }
}

@Composable
private fun PeriodBlockChip(
    title: String,
    block: PeriodBlockSummary?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hasData = block != null && block.readingCount > 0
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (hasData) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
        else MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (hasData) MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                color = if (hasData) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = if (hasData) "${block!!.readingCount} pts · Ver gráficos" else "Sem registros",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun LogEntryRow(
    entry: SensorReadingEntity,
    vitalsAccent: Color,
) {
    val timeText = remember(entry.timestampMs) {
        SimpleDateFormat("HH:mm:ss", Locale("pt", "BR")).format(Date(entry.timestampMs))
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 4.dp, height = 28.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(vitalsAccent),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column {
                    Text(
                        text = entry.topic,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "D${entry.dayOfYear} · $timeText",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = vitalsAccent.copy(alpha = 0.14f),
            ) {
                Text(
                    text = entry.rawPayload,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = vitalsAccent,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
