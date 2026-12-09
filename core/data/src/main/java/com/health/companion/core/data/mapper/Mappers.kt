package com.health.companion.core.data.mapper

import com.health.companion.core.database.entity.BiometricReadingEntity
import com.health.companion.core.database.entity.ChatMessageEntity
import com.health.companion.core.database.entity.LogEntryEntity
import com.health.companion.core.database.entity.MoodLogEntity
import com.health.companion.core.database.entity.SleepSummaryEntity
import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.AssistantMessageRole
import com.health.companion.core.model.ConversationMessage
import com.health.companion.core.model.HealthLog
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.MetricPoint
import com.health.companion.core.model.MetricSnapshot
import com.health.companion.core.model.MoodLog
import com.health.companion.core.model.SleepSummary

fun List<BiometricReadingEntity>.toMetricSnapshots(): List<MetricSnapshot> =
    groupBy { it.type.toMetricType() }
        .map { (type, items) ->
            val sorted = items.sortedByDescending { it.recordedAt }
            val latest = sorted.first()
            MetricSnapshot(
                type = type,
                unit = latest.unit,
                value = latest.value,
                status = latest.status.toHealthStatus(),
                delta = latest.delta,
                history = sorted.take(14).sortedBy { it.recordedAt }.map {
                    MetricPoint(timestampMillis = it.recordedAt, value = it.value)
                },
                displayValue = formatSeedValue(type, latest.value),
            )
        }
        .sortedBy { it.type.ordinal }

fun BiometricReadingEntity.toMetricPoint(): MetricPoint = MetricPoint(
    timestampMillis = recordedAt,
    value = value,
)

fun MoodLogEntity.toExternalModel(): MoodLog = MoodLog(
    id = id,
    moodScore = moodScore,
    stressScore = stressScore,
    journal = journal,
    timestampMillis = timestampMillis,
)

fun SleepSummaryEntity.toExternalModel(): SleepSummary = SleepSummary(
    durationHours = durationHours,
    efficiencyPercent = efficiencyPercent,
    recoveryScore = recoveryScore,
    bedtimeMillis = bedtimeMillis,
)

fun ChatMessageEntity.toExternalModel(): ConversationMessage = ConversationMessage(
    id = id,
    role = role.toMessageRole(),
    text = text,
    timestampMillis = timestampMillis,
    mode = mode.toAiCareMode(),
    tags = tags.split('|').filter { it.isNotBlank() },
)

fun ConversationMessage.toEntity(): ChatMessageEntity = ChatMessageEntity(
    id = id,
    role = role.name,
    text = text,
    timestampMillis = timestampMillis,
    mode = mode.name,
    tags = tags.joinToString("|"),
)

fun LogEntryEntity.toExternalModel(): HealthLog = HealthLog(
    id = id,
    category = category.toMetricType(),
    value = value,
    note = note,
    recordedAtMillis = recordedAtMillis,
)

fun HealthLog.toEntity(): LogEntryEntity = LogEntryEntity(
    id = id,
    category = category.name,
    value = value,
    note = note,
    recordedAtMillis = recordedAtMillis,
)

private fun formatSeedValue(type: HealthMetricType, value: Float): String = when (type) {
    HealthMetricType.WEIGHT, HealthMetricType.TEMPERATURE -> String.format("%.1f", value)
    else -> value.toInt().toString()
}

private fun String.toMetricType(): HealthMetricType = HealthMetricType.valueOf(this)
private fun String.toHealthStatus(): HealthStatus = HealthStatus.valueOf(this)
private fun String.toMessageRole(): AssistantMessageRole = AssistantMessageRole.valueOf(this)
private fun String.toAiCareMode(): AiCareMode = AiCareMode.valueOf(this)