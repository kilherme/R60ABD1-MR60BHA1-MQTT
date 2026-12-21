package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SensorReadingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReading(reading: SensorReadingEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReadings(readings: List<SensorReadingEntity>)

    @Query(
        """
        SELECT * FROM sensor_readings
        WHERE timestampMs >= :startMs AND timestampMs <= :endMs
        ORDER BY timestampMs ASC
        """
    )
    fun observeReadingsInRange(startMs: Long, endMs: Long): Flow<List<SensorReadingEntity>>

    @Query(
        """
        SELECT * FROM sensor_readings
        WHERE year = :year AND dayOfYear = :dayOfYear
        ORDER BY timestampMs ASC
        """
    )
    suspend fun getReadingsForDay(year: Int, dayOfYear: Int): List<SensorReadingEntity>

    @Query(
        """
        SELECT DISTINCT year, dayOfYear FROM sensor_readings
        ORDER BY year DESC, dayOfYear DESC
        """
    )
    fun observeRecordedDays(): Flow<List<RecordedDayRow>>

    @Query(
        """
        SELECT year, dayOfYear, periodBlock, metricType,
               COUNT(*) AS count,
               AVG(value) AS avgValue,
               MIN(value) AS minValue,
               MAX(value) AS maxValue
        FROM sensor_readings
        GROUP BY year, dayOfYear, periodBlock, metricType
        ORDER BY year DESC, dayOfYear DESC, periodBlock ASC
        """
    )
    fun observeDayBlockAggregates(): Flow<List<DayBlockMetricRow>>

    @Query(
        """
        SELECT * FROM sensor_readings
        ORDER BY timestampMs DESC
        LIMIT :limit
        """
    )
    fun observeRecentReadings(limit: Int): Flow<List<SensorReadingEntity>>

    @Query(
        """
        SELECT * FROM sensor_readings
        WHERE topic = :topic
        ORDER BY timestampMs DESC
        LIMIT :limit
        """
    )
    fun observeRecentReadingsForTopic(topic: String, limit: Int): Flow<List<SensorReadingEntity>>

    @Query("SELECT COUNT(*) FROM sensor_readings")
    fun observeTotalCount(): Flow<Int>

    @Query("DELETE FROM sensor_readings WHERE year = :year AND dayOfYear = :dayOfYear")
    suspend fun deleteDay(year: Int, dayOfYear: Int)

    @Query("DELETE FROM sensor_readings WHERE timestampMs < :cutoffMs")
    suspend fun deleteOlderThan(cutoffMs: Long)

    @Query("DELETE FROM sensor_readings")
    suspend fun deleteAll()
}
