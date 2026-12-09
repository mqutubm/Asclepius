package com.health.companion.core.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.health.companion.core.database.entity.MedicationReminderEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface MedicationDao {
    @Query("SELECT * FROM medication_reminders WHERE isActive = 1 ORDER BY timeMillis ASC")
    fun observeActive(): Flow<List<MedicationReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(reminder: MedicationReminderEntity)

    @Query("UPDATE medication_reminders SET isActive = 0 WHERE id = :id")
    suspend fun deactivate(id: String)
}
