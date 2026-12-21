package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.LocalVitalColors
import com.example.ui.theme.MonoFontFamily
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.sin

@Composable
fun RadarLiveCanvas(
    posX: Float?,
    posY: Float?,
    distanceMeters: Float?,
    presence: Boolean?,
    isConnected: Boolean,
    trail: List<Pair<Float, Float>>,
    modifier: Modifier = Modifier,
) {
    val vitals = LocalVitalColors.current
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val textMeasurer = rememberTextMeasurer()
    val cdText = stringResource(R.string.cd_radar_view)

    val labelStyle = remember(onSurfaceVariant) {
        TextStyle(
            fontFamily = MonoFontFamily,
            fontSize = 10.sp,
            color = onSurfaceVariant.copy(alpha = 0.85f),
        )
    }

    val maxRange = remember(posX, posY, distanceMeters, trail) {
        val currentDist = if (posX != null && posY != null) hypot(posX, posY) else 0f
        val maxTrail = trail.maxOfOrNull { hypot(it.first, it.second) } ?: 0f
        val rawMax = max(max(currentDist, distanceMeters ?: 0f), maxTrail)
        when {
            rawMax <= 2.5f -> 3.0f
            rawMax <= 4.0f -> 4.5f
            rawMax <= 6.0f -> 6.5f
            else -> rawMax * 1.15f
        }
    }

    val transition = rememberInfiniteTransition(label = "radarSweep")
    val sweepAngle by transition.animateFloat(
        initialValue = -150f,
        targetValue = -30f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "sweepAngle",
    )
    val pingScale by transition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.9f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pingScale",
    )

    val activeColor = when (presence) {
        true -> vitals.presence
        false -> onSurfaceVariant
        null -> vitals.breath
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(210.dp)
            .semantics { contentDescription = cdText },
    ) {
        val padHorizontal = 24.dp.toPx()
        val padTop = 18.dp.toPx()
        val padBottom = 26.dp.toPx()

        val origin = Offset(size.width / 2f, size.height - padBottom)
        val radiusX = (size.width - padHorizontal * 2) / 2f
        val radiusY = size.height - padTop - padBottom
        val maxRadius = minOf(radiusX, radiusY).coerceAtLeast(10f)

        // Ambient cone fill
        drawArc(
            brush = Brush.radialGradient(
                colors = listOf(
                    activeColor.copy(alpha = if (presence == true) 0.22f else 0.10f),
                    Color.Transparent,
                ),
                center = origin,
                radius = maxRadius,
            ),
            startAngle = -155f,
            sweepAngle = 130f,
            useCenter = true,
            topLeft = Offset(origin.x - maxRadius, origin.y - maxRadius),
            size = Size(maxRadius * 2f, maxRadius * 2f),
        )

        // Concentric range arcs (4 rings)
        val rings = 4
        val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
        for (i in 1..rings) {
            val r = maxRadius * (i.toFloat() / rings)
            drawArc(
                color = if (i == rings) activeColor.copy(alpha = 0.45f) else vitals.gridLine,
                startAngle = -155f,
                sweepAngle = 130f,
                useCenter = false,
                topLeft = Offset(origin.x - r, origin.y - r),
                size = Size(r * 2f, r * 2f),
                style = Stroke(
                    width = if (i == rings) 1.5.dp.toPx() else 1.dp.toPx(),
                    pathEffect = if (i == rings) null else dashEffect,
                ),
            )
            if (i == 2 || i == rings) {
                val distLabel = String.format("%.1fm", maxRange * i / rings)
                val measured = textMeasurer.measure(distLabel, labelStyle)
                drawText(
                    textLayoutResult = measured,
                    topLeft = Offset(origin.x + 6.dp.toPx(), origin.y - r - measured.size.height / 2f),
                )
            }
        }

        // Radial angle lines (-155, -122.5, -90, -57.5, -25)
        listOf(-155f, -122.5f, -90f, -57.5f, -25f).forEach { deg ->
            val rad = Math.toRadians(deg.toDouble())
            val end = Offset(
                origin.x + (maxRadius * cos(rad)).toFloat(),
                origin.y + (maxRadius * sin(rad)).toFloat(),
            )
            drawLine(
                color = if (deg == -90f) vitals.gridLine.copy(alpha = 0.9f) else vitals.gridLine.copy(alpha = 0.55f),
                start = origin,
                end = end,
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Active sweep beam when connected
        if (isConnected) {
            val rad = Math.toRadians(sweepAngle.toDouble())
            val beamEnd = Offset(
                origin.x + (maxRadius * cos(rad)).toFloat(),
                origin.y + (maxRadius * sin(rad)).toFloat(),
            )
            drawArc(
                brush = Brush.radialGradient(
                    colors = listOf(vitals.radarSweep.copy(alpha = 0.30f), Color.Transparent),
                    center = origin,
                    radius = maxRadius,
                ),
                startAngle = sweepAngle - 14f,
                sweepAngle = 28f,
                useCenter = true,
                topLeft = Offset(origin.x - maxRadius, origin.y - maxRadius),
                size = Size(maxRadius * 2f, maxRadius * 2f),
            )
            drawLine(
                color = vitals.radarSweep.copy(alpha = 0.85f),
                start = origin,
                end = beamEnd,
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Helper converting radar (x, y) meters into canvas Offset
        fun toCanvas(rx: Float, ry: Float): Offset {
            val normX = (rx / maxRange).coerceIn(-0.95f, 0.95f)
            val normY = (ry / maxRange).coerceIn(0f, 0.98f)
            return Offset(
                x = origin.x + normX * maxRadius,
                y = origin.y - normY * maxRadius,
            )
        }

        // Trail points
        if (trail.size >= 2) {
            trail.forEachIndexed { idx, (tx, ty) ->
                val alpha = ((idx + 1).toFloat() / trail.size) * 0.55f
                val pt = toCanvas(tx, kotlin.math.abs(ty))
                drawCircle(
                    color = vitals.position.copy(alpha = alpha),
                    radius = (2.2f + (idx.toFloat() / trail.size) * 2.5f).dp.toPx(),
                    center = pt,
                )
            }
        }

        // Active target position or distance marker along Y axis
        val targetOffset: Offset? = when {
            posX != null && posY != null -> toCanvas(posX, kotlin.math.abs(posY))
            distanceMeters != null && distanceMeters > 0f && presence != false -> toCanvas(0f, distanceMeters)
            else -> null
        }

        if (targetOffset != null) {
            if (presence == true || isConnected) {
                val pingAlpha = (1f - (pingScale - 0.5f) / 1.4f).coerceIn(0f, 0.55f)
                drawCircle(
                    color = activeColor.copy(alpha = pingAlpha),
                    radius = 12.dp.toPx() * pingScale,
                    center = targetOffset,
                    style = Stroke(width = 1.8.dp.toPx()),
                )
            }
            drawCircle(
                color = activeColor.copy(alpha = 0.28f),
                radius = 12.dp.toPx(),
                center = targetOffset,
            )
            drawCircle(
                color = activeColor,
                radius = 6.dp.toPx(),
                center = targetOffset,
            )
            drawCircle(
                color = Color.White,
                radius = 2.2.dp.toPx(),
                center = targetOffset,
            )
        }

        // Sensor origin node at bottom center
        drawCircle(
            color = vitals.breath.copy(alpha = 0.25f),
            radius = 9.dp.toPx(),
            center = origin,
        )
        drawCircle(
            color = vitals.breath,
            radius = 4.5.dp.toPx(),
            center = origin,
        )
        val sensorLabel = textMeasurer.measure("MR60BHA1", labelStyle)
        drawText(
            textLayoutResult = sensorLabel,
            topLeft = Offset(origin.x - sensorLabel.size.width / 2f, origin.y + 8.dp.toPx()),
        )
    }
}
