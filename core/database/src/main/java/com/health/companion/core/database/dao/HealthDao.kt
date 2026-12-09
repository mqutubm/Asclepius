package com.health.companion.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.health.companion.core.database.entity.BiometricReadingEntity
import com.health.companion.core.database.entity.MoodLogEntity
import com.health.companion.core.database.entity.SleepSummaryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface HealthDao {
    @Query("SELECT * FROM biometric_readings ORDER BY recordedAt DESC")
    fun observeMetrics(): Flow<List<BiometricReadingEntity>>

    @Query("SELECT * FROM mood_logs ORDER BY timestampMillis DESC")
    fun observeMoodLogs(): Flow<List<MoodLogEntity>>

    @Query("SELECT * FROM sleep_summaries ORDER BY bedtimeMillis DESC LIMIT 1")
    fun observeLatestSleep(): Flow<SleepSummaryEntity?>

    @Query("SELECT * FROM biometric_readings ORDER BY recordedAt DESC LIMIT :limit")
    suspend fun getRecentMetrics(limit: Int = 64): List<BiometricReadingEntity>

    @Query("SELECT * FROM mood_logs ORDER BY timestampMillis DESC LIMIT 1")
    suspend fun getLatestMoodLog(): MoodLogEntity?

    @Query("SELECT * FROM sleep_summaries ORDER BY bedtimeMillis DESC LIMIT 1")
    suspend fun getLatestSleepSummary(): SleepSummaryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBiometrics(items: List<BiometricReadingEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMoodLogs(items: List<MoodLogEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSleepSummary(item: SleepSummaryEntity)

    @Query("SELECT COUNT(*) FROM biometric_readings")
    suspend fun biometricCount(): Int

    @Query("SELECT COUNT(*) FROM mood_logs")
    suspend fun moodCount(): Int

    @Query("SELECT COUNT(*) FROM sleep_summaries")
    suspend fun sleepCount(): Int
}