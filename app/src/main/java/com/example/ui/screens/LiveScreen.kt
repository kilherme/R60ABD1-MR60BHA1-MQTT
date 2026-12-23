package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PersonOff
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DayOfYearKey
import com.example.data.model.LiveSensorSnapshot
import com.example.data.model.MqttConnectionState
import com.example.data.model.MqttSettings
import com.example.data.model.MqttTopics
import com.example.data.mqtt.PayloadParser
import com.example.ui.components.ConnectionStatusPill
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.RadarLiveCanvas
import com.example.ui.components.VitalMetricCard
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveScreen(
    snapshot: LiveSensorSnapshot,
    connectionState: MqttConnectionState,
    settings: MqttSettings,
    totalSavedReadings: Int,
    onOpenSettings: () -> Unit,
    onOpenChartsToday: () -> Unit,
    onToggleConnection: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val today = remember { DayOfYearKey.today() }
    val isConnected = connectionState is MqttConnectionState.Connected

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize(),
    ) {
        // Header row
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                        ) {
                            Text(
                                text = "DIA ${today.dayOfYear}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                    }
                    Text(
                        text = "${stringResource(R.string.sensor_model)} · ${today.formatFullDatePt()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                ConnectionStatusPill(
                    state = connectionState,
                    onClick = onOpenSettings,
                )
            }
        }

        // Connection Error Banner if present
        if (connectionState is MqttConnectionState.Error) {
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = connectionState.message,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                        connectionState.detail?.let { detail ->
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // Hero Radar Card
        item {
            val presenceLabel = when (snapshot.presence) {
                true -> stringResource(R.string.presence_yes)
                false -> stringResource(R.string.presence_no)
                null -> stringResource(R.string.presence_unknown)
            }
            val presenceColor = when (snapshot.presence) {
                true -> vitals.presence
                false -> MaterialTheme.colorScheme.onSurfaceVariant
                null -> MaterialTheme.colorScheme.primary
            }

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.radialGradient(
                                colors = listOf(
                                    presenceColor.copy(alpha = if (snapshot.presence == true) 0.14f else 0.06f),
                                    Color.Transparent,
                                ),
                                radius = 750f,
                            )
                        )
                        .padding(16.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(presenceColor.copy(alpha = 0.16f)),
                            ) {
                                Icon(
                                    imageVector = if (snapshot.presence == false) Icons.Rounded.PersonOff else Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = presenceColor,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = presenceLabel,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = MqttTopics.PRESENCE,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        // Last updated badge
                        val lastTime = snapshot.lastUpdateMs?.let {
                            SimpleDateFormat("HH:mm:ss", Locale("pt", "BR")).format(Date(it))
                        } ?: "—"
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "ÚLTIMA LEITURA",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = lastTime,
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                                color = presenceColor,
                            )
                        }
                    }

                    RadarLiveCanvas(
                        posX = snapshot.posX,
                        posY = snapshot.posY,
                        distanceMeters = snapshot.distanceMeters,
                        presence = snapshot.presence,
                        isConnected = isConnected,
                        trail = snapshot.recentPositions,
                    )

                    Spacer(modifier = Modifier.height(6.dp))

                    // Coordinates bar
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        CoordChip(
                            label = "POS X",
                            value = snapshot.posX?.let { String.format(Locale("pt", "BR"), "%.2f m", it) } ?: "—",
                            accent = vitals.position,
                            modifier = Modifier.weight(1f),
                        )
                        CoordChip(
                            label = "POS Y",
                            value = snapshot.posY?.let { String.format(Locale("pt", "BR"), "%.2f m", it) } ?: "—",
                            accent = vitals.position,
                            modifier = Modifier.weight(1f),
                        )
                        CoordChip(
                            label = "SALVOS",
                            value = "$totalSavedReadings",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        // Empty guidance card when not yet configured or no readings
        if (!settings.isConfigured || (!isConnected && snapshot.totalSessionMessages == 0L)) {
            item {
                EmptyStateCard(
                    icon = Icons.Rounded.Sensors,
                    title = stringResource(R.string.empty_live_title),
                    description = if (settings.isConfigured) {
                        "Broker configurado: ${settings.serverUri}. Toque abaixo para iniciar a coleta dos 7 tópicos MR60BHA1."
                    } else {
                        stringResource(R.string.empty_live_desc)
                    },
                    actionLabel = if (settings.isConfigured) {
                        stringResource(R.string.connect_now)
                    } else {
                        stringResource(R.string.configure_mqtt)
                    },
                    actionTestTag = "live_empty_cta",
                    onAction = if (settings.isConfigured) onToggleConnection else onOpenSettings,
                )
            }
        } else {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isConnected) {
                        OutlinedButton(
                            onClick = onToggleConnection,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_disconnect_button"),
                        ) {
                            Text(stringResource(R.string.disconnect_now))
                        }
                    } else {
                        Button(
                            onClick = onToggleConnection,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("live_connect_button"),
                        ) {
                            Text(stringResource(R.string.connect_now))
                        }
                    }
                    OutlinedButton(
                        onClick = onOpenChartsToday,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("live_open_charts_button"),
                    ) {
                        Text("Gráficos")
                    }
                }
            }
        }

        // 2x2 Vitals Grid
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                val hrSubtitle = if (settings.alertSettings.enabled) {
                    "Limite ${settings.alertSettings.hrMin.toInt()}–${settings.alertSettings.hrMax.toInt()} bpm"
                } else {
                    MqttTopics.HEART_RATE
                }
                val brSubtitle = if (settings.alertSettings.enabled) {
                    "Limite ${settings.alertSettings.brMin.toInt()}–${settings.alertSettings.brMax.toInt()} rpm"
                } else {
                    MqttTopics.BREATHING
                }
                VitalMetricCard(
                    title = stringResource(R.string.metric_heart_rate),
                    valueText = snapshot.heartRate?.toInt()?.toString() ?: "—",
                    unit = stringResource(R.string.unit_bpm),
                    subtitle = hrSubtitle,
                    accent = vitals.heart,
                    icon = Icons.Rounded.Favorite,
                    sparklineValues = snapshot.recentHeartRates,
                    onClick = onOpenChartsToday,
                    modifier = Modifier.weight(1f),
                )
                VitalMetricCard(
                    title = stringResource(R.string.metric_breathing),
                    valueText = snapshot.breathingRate?.let { String.format(Locale("pt", "BR"), "%.0f", it) } ?: "—",
                    unit = stringResource(R.string.unit_rpm),
                    subtitle = brSubtitle,
                    accent = vitals.breath,
                    icon = Icons.Rounded.Air,
                    sparklineValues = snapshot.recentBreathingRates,
                    onClick = onOpenChartsToday,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                VitalMetricCard(
                    title = stringResource(R.string.metric_distance),
                    valueText = snapshot.distanceMeters?.let { String.format(Locale("pt", "BR"), "%.2f", it) } ?: "—",
                    unit = stringResource(R.string.unit_meters),
                    subtitle = MqttTopics.DISTANCE,
                    accent = vitals.distance,
                    icon = Icons.Rounded.Straighten,
                    sparklineValues = snapshot.recentDistances,
                    onClick = onOpenChartsToday,
                    modifier = Modifier.weight(1f),
                )
                VitalMetricCard(
                    title = stringResource(R.string.metric_movement),
                    valueText = PayloadParser.formatMovementLabel(snapshot.movementLevel, snapshot.movementRaw),
                    unit = "",
                    subtitle = MqttTopics.MOVEMENT,
                    accent = vitals.move,
                    icon = Icons.Rounded.DirectionsWalk,
                    sparklineValues = snapshot.recentMovements,
                    onClick = onOpenChartsToday,
                    modifier = Modifier.weight(1f),
                )
            }
        }

        // Active topics quick monitor
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "Tópicos MR60BHA1 assinados",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    MqttTopics.ALL.forEachIndexed { idx, topic ->
                        val st = snapshot.topicStatuses[topic]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if ((st?.messageCount ?: 0L) > 0L) vitals.presence
                                            else vitals.gridLine
                                        ),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = topic,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Text(
                                text = st?.lastPayload ?: "aguardando",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (st?.lastPayload != null) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        if (idx < MqttTopics.ALL.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.dp)
                                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordChip(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
            .padding(vertical = 8.dp, horizontal = 6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
            color = accent,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
