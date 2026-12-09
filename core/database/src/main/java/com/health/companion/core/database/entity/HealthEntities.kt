package com.health.companion.core.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "biometric_readings")
data class BiometricReadingEntity(
    @PrimaryKey val id: String,
    val type: String,
    val value: Float,
    val unit: String,
    val status: String,
    val delta: Float,
    val recordedAt: Long,
)

@Entity(tableName = "sleep_summaries")
data class SleepSummaryEntity(
    @PrimaryKey val id: String,
    val durationHours: Float,
    val efficiencyPercent: Int,
    val recoveryScore: Int,
    val bedtimeMillis: Long,
)

@Entity(tableName = "mood_logs")
data class MoodLogEntity(
    @PrimaryKey val id: String,
    val moodScore: Int,
    val stressScore: Int,
    val journal: String,
    val timestampMillis: Long,
)

@Entity(tableName = "medication_reminders")
data class MedicationReminderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val dosage: String,
    val timeMillis: Long,
    val isActive: Boolean,
    val createdAt: Long,
)

@Entity(tableName = "chat_messages")
data class ChatMessageEntity(
    @PrimaryKey val id: String,
    val role: String,
    val text: String,
    val timestampMillis: Long,
    val mode: String,
    val tags: String,
)

@Entity(tableName = "uploaded_reports")
data class UploadedReportEntity(
    @PrimaryKey val id: String,
    val fileName: String,
    val uploadedAtMillis: Long,
    val extractedText: String,
    val geminiInsight: String,
    val isAnalysed: Boolean,
)

@Entity(tableName = "generated_reports")
data class GeneratedReportEntity(
    @PrimaryKey val id: String,
    val periodLabel: String,
    val generatedAtMillis: Long,
    val healthScore: Int,
    val scoreLabel: String,
    val metricsJson: String,
    val keyFindingsJson: String,
    val recommendationsJson: String,
)

@Entity(tableName = "log_entries")
data class LogEntryEntity(
    @PrimaryKey val id: String,
    val category: String,
    val value: String,
    val note: String,
    val recordedAtMillis: Long,
)