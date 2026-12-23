package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChartPoint
import com.example.data.model.MetricStats
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

private fun formatHourTick(ms: Long): String {
    val sdf = SimpleDateFormat("HH:mm", Locale("pt", "BR"))
    return sdf.format(Date(ms))
}

private fun formatDetailedTime(ms: Long): String {
    val sdf = SimpleDateFormat("HH:mm:ss", Locale("pt", "BR"))
    return sdf.format(Date(ms))
}

@Composable
fun InteractiveLineChartCard(
    title: String,
    topic: String,
    unit: String,
    icon: ImageVector,
    accent: Color,
    points: List<ChartPoint>,
    windowStartMs: Long,
    windowEndMs: Long,
    referenceBand: ClosedFloatingPointRange<Float>? = null,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh
    val textMeasurer = rememberTextMeasurer()

    val stats = remember(points) { MetricStats.from(points) }
    var scrubbedPoint by remember(points, windowStartMs, windowEndMs) { mutableStateOf<ChartPoint?>(null) }

    val axisStyle = remember(onSurfaceVariant) {
        TextStyle(
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = onSurfaceVariant,
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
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
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = topic,
                            style = MaterialTheme.typography.labelSmall,
                            color = onSurfaceVariant,
                        )
                    }
                }

                if (scrubbedPoint != null) {
                    val p = scrubbedPoint!!
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = accent.copy(alpha = 0.16f),
                    ) {
                        Column(
                            horizontalAlignment = Alignment.End,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        ) {
                            Text(
                                text = "${formatNumber(p.value)} $unit",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                                color = accent,
                            )
                            Text(
                                text = formatDetailedTime(p.timestampMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                } else if (stats != null) {
                    Text(
                        text = "${formatNumber(stats.avg)} $unit",
                        style = MaterialTheme.typography.titleLarge.copy(fontFamily = MonoFontFamily),
                        color = accent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (stats != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    StatBadge("MÍN", "${formatNumber(stats.min)} $unit", surfaceHigh, Modifier.weight(1f))
                    StatBadge("MÉD", "${formatNumber(stats.avg)} $unit", accent.copy(alpha = 0.12f), Modifier.weight(1f), accent)
                    StatBadge("MÁX", "${formatNumber(stats.max)} $unit", surfaceHigh, Modifier.weight(1f))
                    StatBadge("PTS", "${stats.count}", surfaceHigh, Modifier.weight(0.85f))
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            if (points.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(vitals.chartTrack),
                ) {
                    Text(
                        text = "Sem leituras neste intervalo",
                        style = MaterialTheme.typography.bodySmall,
                        color = onSurfaceVariant,
                    )
                }
            } else {
                val (yMin, yMax) = remember(points, referenceBand) {
                    val dataMin = points.minOf { it.value }
                    val dataMax = points.maxOf { it.value }
                    val baseMin = if (referenceBand != null) min(dataMin, referenceBand.start) else dataMin
                    val baseMax = if (referenceBand != null) max(dataMax, referenceBand.endInclusive) else dataMax
                    val margin = ((baseMax - baseMin) * 0.14f).coerceAtLeast(if (baseMax <= 5f) 0.5f else 4f)
                    (baseMin - margin).coerceAtLeast(0f) to (baseMax + margin)
                }
                val ySpan = (yMax - yMin).coerceAtLeast(0.1f)
                val xSpan = (windowEndMs - windowStartMs).coerceAtLeast(1L).toFloat()

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .pointerInput(points, windowStartMs, windowEndMs) {
                            detectTapGestures { offset ->
                                val target = findNearestPoint(offset.x, size.width.toFloat(), points, windowStartMs, xSpan)
                                scrubbedPoint = if (scrubbedPoint == target) null else target
                            }
                        }
                        .pointerInput(points, windowStartMs, windowEndMs) {
                            detectHorizontalDragGestures(
                                onDragEnd = { },
                                onHorizontalDrag = { change, _ ->
                                    scrubbedPoint = findNearestPoint(
                                        change.position.x,
                                        size.width.toFloat(),
                                        points,
                                        windowStartMs,
                                        xSpan,
                                    )
                                },
                            )
                        },
                ) {
                    val leftPad = 42.dp.toPx()
                    val rightPad = 10.dp.toPx()
                    val topPad = 10.dp.toPx()
                    val bottomPad = 24.dp.toPx()
                    val chartW = (size.width - leftPad - rightPad).coerceAtLeast(1f)
                    val chartH = (size.height - topPad - bottomPad).coerceAtLeast(1f)

                    // Reference band (e.g. normal resting HR 60-100 bpm)
                    if (referenceBand != null) {
                        val bandTopY = topPad + (1f - (referenceBand.endInclusive - yMin) / ySpan) * chartH
                        val bandBotY = topPad + (1f - (referenceBand.start - yMin) / ySpan) * chartH
                        val clampedTop = bandTopY.coerceIn(topPad, topPad + chartH)
                        val clampedBot = bandBotY.coerceIn(topPad, topPad + chartH)
                        if (clampedBot > clampedTop) {
                            drawRect(
                                color = accent.copy(alpha = 0.06f),
                                topLeft = Offset(leftPad, clampedTop),
                                size = Size(chartW, clampedBot - clampedTop),
                            )
                        }
                    }

                    // Horizontal gridlines & Y labels
                    val gridSteps = 3
                    val dash = PathEffect.dashPathEffect(floatArrayOf(5f, 6f), 0f)
                    for (i in 0..gridSteps) {
                        val frac = i.toFloat() / gridSteps
                        val y = topPad + frac * chartH
                        val v = yMax - frac * ySpan
                        drawLine(
                            color = vitals.gridLine,
                            start = Offset(leftPad, y),
                            end = Offset(leftPad + chartW, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (i == gridSteps) null else dash,
                        )
                        val label = textMeasurer.measure(formatNumber(v), axisStyle)
                        drawText(
                            textLayoutResult = label,
                            topLeft = Offset(leftPad - label.size.width - 6.dp.toPx(), y - label.size.height / 2f),
                        )
                    }

                    // Time X axis ticks (start, mid, end)
                    val tickFractions = listOf(0f, 0.25f, 0.5f, 0.75f, 1f)
                    tickFractions.forEachIndexed { idx, frac ->
                        val tMs = windowStartMs + (xSpan * frac).toLong()
                        val x = leftPad + chartW * frac
                        val txt = formatHourTick(tMs)
                        val measured = textMeasurer.measure(txt, axisStyle)
                        val tx = when (idx) {
                            0 -> x
                            tickFractions.lastIndex -> x - measured.size.width
                            else -> x - measured.size.width / 2f
                        }
                        drawText(
                            textLayoutResult = measured,
                            topLeft = Offset(tx, topPad + chartH + 6.dp.toPx()),
                        )
                    }

                    // Build line and fill path
                    val linePath = Path()
                    val fillPath = Path()
                    points.forEachIndexed { idx, p ->
                        val x = leftPad + ((p.timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * chartW
                        val y = topPad + (1f - ((p.value - yMin) / ySpan).coerceIn(0f, 1f)) * chartH
                        if (idx == 0) {
                            linePath.moveTo(x, y)
                            fillPath.moveTo(x, topPad + chartH)
                            fillPath.lineTo(x, y)
                        } else {
                            linePath.lineTo(x, y)
                            fillPath.lineTo(x, y)
                        }
                    }

                    if (points.size >= 2) {
                        val lastX = leftPad + ((points.last().timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * chartW
                        fillPath.lineTo(lastX, topPad + chartH)
                        fillPath.close()

                        drawPath(
                            path = fillPath,
                            brush = Brush.verticalGradient(
                                colors = listOf(accent.copy(alpha = 0.28f), Color.Transparent),
                                startY = topPad,
                                endY = topPad + chartH,
                            ),
                        )
                        drawPath(
                            path = linePath,
                            color = accent,
                            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                        )
                    } else {
                        val p = points.first()
                        val x = leftPad + ((p.timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * chartW
                        val y = topPad + (1f - ((p.value - yMin) / ySpan).coerceIn(0f, 1f)) * chartH
                        drawCircle(color = accent, radius = 5.dp.toPx(), center = Offset(x, y))
                    }

                    // Crosshair for scrubbed point
                    scrubbedPoint?.let { sp ->
                        val sx = leftPad + ((sp.timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * chartW
                        val sy = topPad + (1f - ((sp.value - yMin) / ySpan).coerceIn(0f, 1f)) * chartH
                        drawLine(
                            color = accent.copy(alpha = 0.7f),
                            start = Offset(sx, topPad),
                            end = Offset(sx, topPad + chartH),
                            strokeWidth = 1.4.dp.toPx(),
                            pathEffect = dash,
                        )
                        drawCircle(color = accent.copy(alpha = 0.28f), radius = 10.dp.toPx(), center = Offset(sx, sy))
                        drawCircle(color = accent, radius = 4.5.dp.toPx(), center = Offset(sx, sy))
                        drawCircle(color = Color.White, radius = 2.dp.toPx(), center = Offset(sx, sy))
                    }
                }
            }
        }
    }
}

@Composable
fun MovementBarChartCard(
    title: String,
    topic: String,
    icon: ImageVector,
    accent: Color,
    points: List<ChartPoint>,
    windowStartMs: Long,
    windowEndMs: Long,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = remember(onSurfaceVariant) {
        TextStyle(fontFamily = MonoFontFamily, fontSize = 10.sp, color = onSurfaceVariant)
    }

    val activeEvents = remember(points) { points.count { it.value >= 1.5f } }
    val staticEvents = remember(points) { points.count { it.value >= 0.5f && it.value < 1.5f } }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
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
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(topic, style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    }
                }
                if (points.isNotEmpty()) {
                    Text(
                        text = "$activeEvents mov.",
                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                        color = accent,
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (points.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(vitals.chartTrack),
                ) {
                    Text("Sem registros de movimentação", style = MaterialTheme.typography.bodySmall, color = onSurfaceVariant)
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    LegendDot("Parado", vitals.gridLine)
                    LegendDot("Leve ($staticEvents)", accent.copy(alpha = 0.55f))
                    LegendDot("Ativo ($activeEvents)", accent)
                }
                Spacer(modifier = Modifier.height(10.dp))

                val xSpan = (windowEndMs - windowStartMs).coerceAtLeast(1L).toFloat()
                val maxVal = (points.maxOfOrNull { it.value } ?: 2f).coerceAtLeast(2f)

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                ) {
                    val bottomPad = 22.dp.toPx()
                    val chartH = (size.height - bottomPad - 6.dp.toPx()).coerceAtLeast(1f)
                    val barW = (size.width / max(points.size, 30)).coerceIn(3.dp.toPx(), 10.dp.toPx())

                    // Base track line
                    drawLine(
                        color = vitals.gridLine,
                        start = Offset(0f, chartH + 4.dp.toPx()),
                        end = Offset(size.width, chartH + 4.dp.toPx()),
                        strokeWidth = 1.dp.toPx(),
                    )

                    points.forEach { p ->
                        val x = ((p.timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * (size.width - barW)
                        val norm = (p.value / maxVal).coerceIn(0.08f, 1f)
                        val barH = norm * chartH
                        val barColor = when {
                            p.value <= 0.1f -> vitals.gridLine.copy(alpha = 0.8f)
                            p.value < 1.5f -> accent.copy(alpha = 0.58f)
                            else -> accent
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(x, chartH + 4.dp.toPx() - barH),
                            size = Size(barW, barH),
                            cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                        )
                    }

                    listOf(0f, 0.5f, 1f).forEachIndexed { idx, frac ->
                        val tMs = windowStartMs + (xSpan * frac).toLong()
                        val measured = textMeasurer.measure(formatHourTick(tMs), axisStyle)
                        val tx = when (idx) {
                            0 -> 0f
                            2 -> size.width - measured.size.width
                            else -> size.width / 2f - measured.size.width / 2f
                        }
                        drawText(measured, topLeft = Offset(tx, chartH + 8.dp.toPx()))
                    }
                }
            }
        }
    }
}

@Composable
fun PresenceTimelineCard(
    title: String,
    topic: String,
    icon: ImageVector,
    accent: Color,
    points: List<ChartPoint>,
    presencePercent: Float?,
    absenceCount: Int?,
    windowStartMs: Long,
    windowEndMs: Long,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val axisStyle = remember(onSurfaceVariant) {
        TextStyle(fontFamily = MonoFontFamily, fontSize = 10.sp, color = onSurfaceVariant)
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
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
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(topic, style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    }
                }
                val lastPresence = points.lastOrNull()?.value
                val statusText = when {
                    lastPresence != null -> if (lastPresence > 0.5f) "Presente" else "Ausente"
                    presencePercent != null -> if (presencePercent >= 50f) "Presente" else "Ausente"
                    else -> "—"
                }
                val statusColor = when (statusText) {
                    "Presente" -> accent
                    else -> onSurfaceVariant
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = statusColor,
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            val exitsText = when (absenceCount) {
                null -> "—"
                1 -> "1 saída"
                else -> "$absenceCount saídas"
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(vitals.chartTrack)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "Saídas do cômodo (sem presença)",
                    style = MaterialTheme.typography.bodySmall,
                    color = onSurfaceVariant,
                )
                Text(
                    text = exitsText,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
                    color = if ((absenceCount ?: 0) > 0) vitals.warning else MaterialTheme.colorScheme.onSurface,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            val xSpan = (windowEndMs - windowStartMs).coerceAtLeast(1L).toFloat()
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
            ) {
                val barH = 26.dp.toPx()
                drawRoundRect(
                    color = vitals.chartTrack,
                    topLeft = Offset.Zero,
                    size = Size(size.width, barH),
                    cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
                )

                if (points.isNotEmpty()) {
                    for (i in points.indices) {
                        val p = points[i]
                        val startX = ((p.timestampMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * size.width
                        val nextMs = if (i + 1 < points.size) {
                            min(points[i + 1].timestampMs, p.timestampMs + 10 * 60_000L)
                        } else {
                            min(windowEndMs, p.timestampMs + 2 * 60_000L)
                        }
                        val endX = ((nextMs - windowStartMs).toFloat() / xSpan).coerceIn(0f, 1f) * size.width
                        val segW = max(endX - startX, 3.dp.toPx())
                        if (p.value > 0.5f) {
                            drawRoundRect(
                                color = accent,
                                topLeft = Offset(startX, 2.dp.toPx()),
                                size = Size(segW, barH - 4.dp.toPx()),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                            )
                        }
                    }
                }

                listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEachIndexed { idx, frac ->
                    val tMs = windowStartMs + (xSpan * frac).toLong()
                    val measured = textMeasurer.measure(formatHourTick(tMs), axisStyle)
                    val tx = when (idx) {
                        0 -> 0f
                        4 -> size.width - measured.size.width
                        else -> size.width * frac - measured.size.width / 2f
                    }
                    drawText(measured, topLeft = Offset(tx, barH + 8.dp.toPx()))
                }
            }
        }
    }
}

@Composable
fun PositionScatterCard(
    title: String,
    topic: String,
    icon: ImageVector,
    accent: Color,
    positions: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth(),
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
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(accent.copy(alpha = 0.16f)),
                    ) {
                        Icon(imageVector = icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
                    }
                    Column {
                        Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                        Text(topic, style = MaterialTheme.typography.labelSmall, color = onSurfaceVariant)
                    }
                }
                Text(
                    text = if (positions.isEmpty()) "—" else "${positions.size} pts",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = MonoFontFamily),
                    color = accent,
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (positions.isEmpty()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(vitals.chartTrack),
                ) {
                    Text("Sem coordenadas X/Y no período", style = MaterialTheme.typography.bodySmall, color = onSurfaceVariant)
                }
            } else {
                RadarLiveCanvas(
                    posX = positions.last().first,
                    posY = positions.last().second,
                    distanceMeters = null,
                    presence = true,
                    isConnected = false,
                    trail = positions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                )
            }
        }
    }
}

@Composable
private fun StatBadge(
    label: String,
    value: String,
    bgColor: Color,
    modifier: Modifier = Modifier,
    valueColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .padding(vertical = 6.dp, horizontal = 4.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily),
            color = valueColor,
            maxLines = 1,
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color),
        )
        Spacer(modifier = Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private fun findNearestPoint(
    touchX: Float,
    totalWidth: Float,
    points: List<ChartPoint>,
    windowStartMs: Long,
    xSpan: Float,
): ChartPoint? {
    if (points.isEmpty() || totalWidth <= 0f) return null
    val leftPad = 42f
    val usable = (totalWidth - leftPad).coerceAtLeast(1f)
    val frac = ((touchX - leftPad) / usable).coerceIn(0f, 1f)
    val targetMs = windowStartMs + (frac * xSpan).toLong()
    return points.minByOrNull { abs(it.timestampMs - targetMs) }
}

private fun formatNumber(value: Float): String {
    return if (value == value.toInt().toFloat() && abs(value) >= 10f) {
        value.toInt().toString()
    } else if (abs(value) >= 10f) {
        String.format(Locale("pt", "BR"), "%.1f", value)
    } else {
        String.format(Locale("pt", "BR"), "%.2f", value)
    }
}
