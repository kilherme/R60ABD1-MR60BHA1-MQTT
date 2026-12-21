package com.example.data.mqtt

import com.example.data.model.SensorMetric
import org.json.JSONObject
import java.util.Locale

data class ParsedMqttReading(
    val metric: SensorMetric,
    val topic: String,
    val value: Float,
    val rawPayload: String,
    val presenceBool: Boolean? = null,
)

object PayloadParser {

    private val numberRegex = Regex("""-?\d+(?:[.,]\d+)?""")

    private val presenceTrueTokens = setOf(
        "1", "true", "on", "sim", "yes", "presente", "ocupado",
        "detectado", "detected", "human", "pessoa", "occupied", "ativo",
    )
    private val presenceFalseTokens = setOf(
        "0", "false", "off", "nao", "não", "no", "ausente",
        "vazio", "none", "nenhum", "clear", "unoccupied", "desocupado", "sem",
    )

    fun parse(topic: String, rawBytes: ByteArray, metric: SensorMetric): ParsedMqttReading? {
        val raw = rawBytes.toString(Charsets.UTF_8).trim()
        if (raw.isEmpty()) return null

        val unwrapped = extractJsonValue(raw, metric) ?: raw

        return when (metric) {
            SensorMetric.PRESENCE -> {
                val boolVal = parsePresence(unwrapped) ?: return null
                ParsedMqttReading(
                    metric = metric,
                    topic = topic,
                    value = if (boolVal) 1f else 0f,
                    rawPayload = raw,
                    presenceBool = boolVal,
                )
            }
            SensorMetric.MOVEMENT -> {
                val moveVal = parseMovement(unwrapped) ?: return null
                ParsedMqttReading(
                    metric = metric,
                    topic = topic,
                    value = moveVal,
                    rawPayload = raw,
                )
            }
            else -> {
                val num = parseNumeric(unwrapped) ?: return null
                if (!num.isFinite()) return null
                ParsedMqttReading(
                    metric = metric,
                    topic = topic,
                    value = num,
                    rawPayload = raw,
                )
            }
        }
    }

    private fun extractJsonValue(raw: String, metric: SensorMetric): String? {
        if (!raw.startsWith("{") || !raw.endsWith("}")) return null
        return runCatching {
            val json = JSONObject(raw)
            val candidateKeys = when (metric) {
                SensorMetric.HEART_RATE -> listOf("batimentos", "heart_rate", "bpm", "hr", "value", "state")
                SensorMetric.BREATHING -> listOf("respiracao", "respiração", "breathing", "rpm", "br", "value", "state")
                SensorMetric.DISTANCE -> listOf("distancia", "distância", "distance", "dist", "value", "state")
                SensorMetric.MOVEMENT -> listOf("movimento", "movement", "motion", "activity", "value", "state")
                SensorMetric.POS_X -> listOf("pos_x", "x", "value", "state")
                SensorMetric.POS_Y -> listOf("pos_y", "y", "value", "state")
                SensorMetric.PRESENCE -> listOf("presença", "presenca", "presence", "occupied", "value", "state")
            }
            candidateKeys.firstNotNullOfOrNull { key ->
                if (json.has(key) && !json.isNull(key)) json.get(key).toString() else null
            }
        }.getOrNull()
    }

    private fun parseNumeric(text: String): Float? {
        val cleaned = text.trim()
        cleaned.replace(',', '.').toFloatOrNull()?.let { return it }
        val match = numberRegex.find(cleaned) ?: return null
        return match.value.replace(',', '.').toFloatOrNull()
    }

    private fun parsePresence(text: String): Boolean? {
        val lower = text.trim().lowercase(Locale("pt", "BR"))
        if (lower in presenceTrueTokens) return true
        if (lower in presenceFalseTokens) return false
        val num = parseNumeric(lower)
        if (num != null) return num > 0f
        if (lower.contains("presente") || lower.contains("detect")) return true
        if (lower.contains("ausente") || lower.contains("sem ")) return false
        return null
    }

    private fun parseMovement(text: String): Float? {
        val lower = text.trim().lowercase(Locale("pt", "BR"))
        lower.replace(',', '.').toFloatOrNull()?.let { return it.coerceAtLeast(0f) }
        return when {
            lower.contains("none") || lower.contains("nenhum") || lower.contains("parado") ||
                lower.contains("sem mov") || lower.contains("imóvel") || lower.contains("imovel") -> 0f
            lower.contains("active") || lower.contains("ativo") || lower.contains("rápido") ||
                lower.contains("rapido") || lower.contains("high") || lower.contains("movimento") ||
                lower.contains("moving") || lower.contains("motion") -> 2f
            lower.contains("static") || lower.contains("estático") || lower.contains("estatico") ||
                lower.contains("still") || lower.contains("leve") || lower.contains("pequeno") ||
                lower.contains("low") -> 1f
            else -> parseNumeric(lower)?.coerceAtLeast(0f)
        }
    }

    fun formatMovementLabel(value: Float?, raw: String?): String {
        if (value == null && raw.isNullOrBlank()) return "—"
        if (!raw.isNullOrBlank() && raw.toFloatOrNull() == null) {
            return raw.replaceFirstChar { it.uppercase() }.take(18)
        }
        val v = value ?: return "—"
        return when {
            v <= 0.1f -> "Parado"
            v < 1.5f -> "Estático / Leve"
            v <= 2.5f -> "Em movimento"
            else -> String.format(Locale("pt", "BR"), "%.1f", v)
        }
    }
}
