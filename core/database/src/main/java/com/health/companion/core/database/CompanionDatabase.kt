package com.health.companion.core.database

import androidx.room.Database
import androidx.room.RoomDatabase
import com.health.companion.core.database.dao.ChatDao
import com.health.companion.core.database.dao.HealthDao
import com.health.companion.core.database.dao.LogDao
import com.health.companion.core.database.dao.MedicationDao
import com.health.companion.core.database.dao.ReportsDao
import com.health.companion.core.database.entity.BiometricReadingEntity
import com.health.companion.core.database.entity.ChatMessageEntity
import com.health.companion.core.database.entity.GeneratedReportEntity
import com.health.companion.core.database.entity.LogEntryEntity
import com.health.companion.core.database.entity.MedicationReminderEntity
import com.health.companion.core.database.entity.MoodLogEntity
import com.health.companion.core.database.entity.SleepSummaryEntity
import com.health.companion.core.database.entity.UploadedReportEntity

@Database(
    entities = [
        BiometricReadingEntity::class,
        SleepSummaryEntity::class,
        MoodLogEntity::class,
        ChatMessageEntity::class,
        MedicationReminderEntity::class,
        UploadedReportEntity::class,
        GeneratedReportEntity::class,
        LogEntryEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class CompanionDatabase : RoomDatabase() {
    abstract fun healthDao(): HealthDao
    abstract fun chatDao(): ChatDao
    abstract fun medicationDao(): MedicationDao
    abstract fun reportsDao(): ReportsDao
    abstract fun logDao(): LogDao
}