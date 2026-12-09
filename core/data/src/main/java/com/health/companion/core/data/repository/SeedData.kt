package com.health.companion.core.data.repository

import com.health.companion.core.database.entity.BiometricReadingEntity
import com.health.companion.core.database.entity.ChatMessageEntity
import com.health.companion.core.database.entity.MoodLogEntity
import com.health.companion.core.database.entity.SleepSummaryEntity
import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.AssistantMessageRole
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.HealthStatus

internal object SeedData {
    fun biometricReadings(now: Long = System.currentTimeMillis()): List<BiometricReadingEntity> {
        val intervals = (0..13)
        return buildList {
            intervals.forEach { index ->
                val time = now - ((13 - index) * 60 * 60 * 1000L)
                add(reading("bp-$index", HealthMetricType.BLOOD_PRESSURE, 118f + index % 5, "mmHg", HealthStatus.STABLE, -1.2f, time))
                add(reading("glucose-$index", HealthMetricType.BLOOD_GLUCOSE, 118f + (index % 5) * 4, "mg/dL", if (index > 10) HealthStatus.ELEVATED else HealthStatus.STABLE, 3.1f, time))
                add(reading("glucose-fasting-$index", HealthMetricType.BLOOD_GLUCOSE, 95f + (index % 3) * 3, "mg/dL", HealthStatus.OPTIMAL, 0.3f, time))
                add(reading("mood-$index", HealthMetricType.MOOD, 62f + index % 6, "score", if (index > 9) HealthStatus.ATTENTION else HealthStatus.ELEVATED, 5.4f, time))
                add(reading("temperature-$index", HealthMetricType.TEMPERATURE, 36.4f + (index % 3) * 0.2f, "°C", if (index > 9) HealthStatus.ELEVATED else HealthStatus.STABLE, -0.4f, time))
                add(reading("symptoms-$index", HealthMetricType.SYMPTOMS, 2f + index % 4, "level", if (index > 9) HealthStatus.STABLE else HealthStatus.ELEVATED, 1.0f, time))
                add(reading("symptoms-load-$index", HealthMetricType.SYMPTOMS, 1f + index % 3, "flags", if (index > 8) HealthStatus.STABLE else HealthStatus.ELEVATED, 0.5f, time))
            }
        }
    }

    fun moodLogs(now: Long = System.currentTimeMillis()): List<MoodLogEntity> = listOf(
        MoodLogEntity(
            id = "mood-1",
            moodScore = 68,
            stressScore = 72,
            journal = "Felt wired after a short night of sleep, but a lunchtime walk helped.",
            timestampMillis = now - 2 * 60 * 60 * 1000L,
        ),
        MoodLogEntity(
            id = "mood-2",
            moodScore = 74,
            stressScore = 61,
            journal = "Energy improved after breakfast and hydration.",
            timestampMillis = now - 26 * 60 * 60 * 1000L,
        ),
    )

    fun sleepSummary(now: Long = System.currentTimeMillis()): SleepSummaryEntity = SleepSummaryEntity(
        id = "sleep-latest",
        durationHours = 6.4f,
        efficiencyPercent = 79,
        recoveryScore = 71,
        bedtimeMillis = now - 8 * 60 * 60 * 1000L,
    )

    fun welcomeMessage(mode: AiCareMode, now: Long = System.currentTimeMillis()): ChatMessageEntity = ChatMessageEntity(
        id = "welcome-${mode.name.lowercase()}",
        role = AssistantMessageRole.ASSISTANT.name,
        text = when (mode) {
            AiCareMode.ENDOCRINE -> "I'm ready to help you make sense of glucose patterns, lifestyle inputs, and abnormal readings with a calm clinical lens."
            AiCareMode.MENTAL_WELLNESS -> "I'm here for supportive check-ins, stress reflection, and gentle CBT-style prompts grounded in your recent recovery data."
        },
        timestampMillis = now,
        mode = mode.name,
        tags = "welcome|${mode.name.lowercase()}",
    )

    private fun reading(
        id: String,
        type: HealthMetricType,
        value: Float,
        unit: String,
        status: HealthStatus,
        delta: Float,
        recordedAt: Long,
    ) = BiometricReadingEntity(
        id = id,
        type = type.name,
        value = value,
        unit = unit,
        status = status.name,
        delta = delta,
        recordedAt = recordedAt,
    )
}