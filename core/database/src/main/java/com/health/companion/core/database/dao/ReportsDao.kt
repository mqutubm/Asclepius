package com.health.companion.core.database.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.health.companion.core.database.entity.GeneratedReportEntity
import com.health.companion.core.database.entity.UploadedReportEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ReportsDao {
    @Query("SELECT * FROM uploaded_reports ORDER BY uploadedAtMillis DESC")
    fun getAllUploadedReports(): Flow<List<UploadedReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUploadedReport(report: UploadedReportEntity)

    @Update
    suspend fun updateUploadedReport(report: UploadedReportEntity)

    @Delete
    suspend fun deleteUploadedReport(report: UploadedReportEntity)

    @Query("SELECT * FROM generated_reports ORDER BY generatedAtMillis DESC")
    fun getAllGeneratedReports(): Flow<List<GeneratedReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGeneratedReport(report: GeneratedReportEntity)

    @Delete
    suspend fun deleteGeneratedReport(report: GeneratedReportEntity)
}
