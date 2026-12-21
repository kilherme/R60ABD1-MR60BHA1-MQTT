package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "sensor_readings",
    indices = [
        Index(value = ["year", "dayOfYear", "periodBlock", "metricType", "timestampMs"]),
        Index(value = ["timestampMs"]),
    ],
)
data class SensorReadingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timestampMs: Long,
    val year: Int,
    val dayOfYear: Int,
    val hourOfDay: Int,
    val periodBlock: Int, // 0 = 00h-12h, 1 = 12h-24h
    val metricType: String,
    val value: Float,
    val rawPayload: String,
    val topic: String,
)

data class DayBlockMetricRow(
    val year: Int,
    val dayOfYear: Int,
    val periodBlock: Int,
    val metricType: String,
    val count: Int,
    val avgValue: Float,
    val minValue: Float,
    val maxValue: Float,
)

data class RecordedDayRow(
    val year: Int,
    val dayOfYear: Int,
)
