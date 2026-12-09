package com.health.companion.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.health.companion.core.database.entity.LogEntryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface LogDao {
    @Query("SELECT * FROM log_entries ORDER BY recordedAtMillis DESC LIMIT :limit")
    fun observeRecentLogs(limit: Int): Flow<List<LogEntryEntity>>

    @Query("SELECT * FROM log_entries ORDER BY recordedAtMillis DESC LIMIT :limit")
    suspend fun getRecentLogs(limit: Int): List<LogEntryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(entry: LogEntryEntity)
}
