package com.health.companion.core.ai.service

import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.MetricSnapshot
import com.health.companion.core.model.MoodLog
import com.health.companion.core.model.SleepSummary
import kotlinx.coroutines.CancellationException
import javax.inject.Inject

data class HealthAssistantContext(
    val metrics: List<MetricSnapshot>,
    val sleepSummary: SleepSummary?,
    val latestMoodLog: MoodLog?,
    val connectedDeviceCount: Int,
    /**
     * Plain-language summaries of the user's most recent logged entries, e.g.
     * "Blood Pressure: 140/90 on Jun 14 at 08:00". Sourced from
     * HealthRepository.getRecentLogsSummary(10) — the same real logged data the
     * Reports feature uses — so the chat reflects entries the moment they're logged.
     */
    val recentLogSummaries: List<String> = emptyList(),
)

data class AssistantReply(
    val text: String,
    val tags: List<String> = emptyList(),
)

interface HealthAiService {
    suspend fun generateReply(
        mode: AiCareMode,
        userMessage: String,
        context: HealthAssistantContext,
    ): AssistantReply
}

class CompositeHealthAiService @Inject constructor(
    private val nvidiaService: NvidiaHealthAiService,
    private val openAiGateway: DemoOpenAiGateway,
    private val localSupportModel: LocalSupportModel,
    private val medicalKnowledgeBase: MedicalKnowledgeBase,
) : HealthAiService {
    override suspend fun generateReply(
        mode: AiCareMode,
        userMessage: String,
        context: HealthAssistantContext,
    ): AssistantReply {
        return try {
            nvidiaService.generateReply(mode, userMessage, context)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            System.err.println("E/CompositeAI: AI service failed: ${e::class.java.name}: ${e.message}")
            AssistantReply(
                text = "DEBUG \u2014 AI failed: ${e::class.java.name}: ${e.message}",
                tags = listOf("error", "debug"),
            )
        }
    }

    private fun generateDemoReply(
        mode: AiCareMode,
        userMessage: String,
        context: HealthAssistantContext,
    ): AssistantReply {
        val evidence = medicalKnowledgeBase.buildEvidence(mode = mode, context = context)
        val draft = when (mode) {
            AiCareMode.ENDOCRINE -> openAiGateway.composeEndocrineResponse(userMessage, evidence)
            AiCareMode.MENTAL_WELLNESS -> localSupportModel.composeMentalWellnessResponse(userMessage, evidence)
        }
        return AssistantReply(
            text = draft,
            tags = evidence.tags,
        )
    }
}

class DemoOpenAiGateway @Inject constructor() {
    fun composeEndocrineResponse(
        userMessage: String,
        evidence: EvidenceBundle,
    ): String {
        val glucose = evidence.glucoseSummary
        val sleep = evidence.sleepSummary
        val activity = evidence.activitySummary
        val alertLine = if (evidence.requiresClinicalEscalation) {
            "Your recent readings suggest this deserves prompt review from a clinician, especially if symptoms are present."
        } else {
            "Nothing here looks like an emergency, but we should stay proactive and keep a close eye on the trend."
        }

        return buildString {
            appendLine("Here's the endocrine take on that:")
            appendLine()
            appendLine("- Glucose pattern: $glucose")
            appendLine("- Sleep recovery: $sleep")
            appendLine("- Activity signal: $activity")
            appendLine()
            appendLine(alertLine)
            append("A helpful next step would be to pair this trend with meals, hydration, and medication timing so the care team gets a cleaner picture.")
            if (userMessage.contains("diet", ignoreCase = true)) {
                append(" For food choices today, prioritize protein + fiber combinations and reduce fast carbs late in the evening.")
            }
        }
    }
}

class LocalSupportModel @Inject constructor() {
    fun composeMentalWellnessResponse(
        userMessage: String,
        evidence: EvidenceBundle,
    ): String {
        val stressTone = evidence.stressSummary
        val sleep = evidence.sleepSummary
        val prompt = if (evidence.requiresGroundingExercise) {
            "Try the 3-minute grounding reset: name 5 things you see, 4 you feel, 3 you hear, 2 you smell, and 1 you appreciate."
        } else {
            "A short reflection prompt for tonight: what helped you feel 5% steadier today, even briefly?"
        }

        return buildString {
            appendLine("I'm with you. Based on your recent patterns, here's a supportive check-in:")
            appendLine()
            appendLine("- Stress load: $stressTone")
            appendLine("- Sleep effect: $sleep")
            appendLine("- Message context: ${userMessage.trim().ifBlank { "You asked for emotional support." }}")
            appendLine()
            appendLine("$prompt")
            append("If the anxiety feels sharp or persistent, we can slow this down together with a breathing sequence or a CBT-style thought check.")
        }
    }
}

class MedicalKnowledgeBase @Inject constructor() {
    fun buildEvidence(
        mode: AiCareMode,
        context: HealthAssistantContext,
    ): EvidenceBundle {
        val glucose = context.metrics.firstOrNull { it.type == HealthMetricType.BLOOD_GLUCOSE }
        val stress = context.metrics.firstOrNull { it.type == HealthMetricType.SYMPTOMS }
        val activity = context.metrics.firstOrNull { it.type == HealthMetricType.WEIGHT }
        val sleepSummary = context.sleepSummary

        val glucoseSummary = when {
            glucose == null -> "No glucose signal is available yet."
            glucose.status == HealthStatus.ATTENTION -> "Glucose is running outside the preferred band and trending upward."
            glucose.status == HealthStatus.ELEVATED -> "Glucose is a little elevated, so timing meals and movement matters today."
            else -> "Glucose is relatively steady right now."
        }

        val stressSummary = when {
            stress == null -> "Stress data is limited today."
            stress.status == HealthStatus.ATTENTION -> "Stress has stayed high for long enough to justify a recovery break."
            stress.status == HealthStatus.ELEVATED -> "Stress is above baseline, so gentler pacing would help."
            else -> "Stress markers look manageable at the moment."
        }

        val sleepLine = when {
            sleepSummary == null -> "Sleep data has not synced yet."
            sleepSummary.durationHours < 6.5f -> "Sleep debt is likely amplifying symptoms and emotional reactivity."
            sleepSummary.efficiencyPercent < 80 -> "Sleep quality was fragmented, so recovery may feel incomplete."
            else -> "Sleep recovery looks supportive today."
        }

        val activityLine = when {
            activity == null -> "Activity context is missing."
            activity.value < 40f -> "Movement has been fairly light, so even a short walk could help."
            else -> "Activity levels are giving you some metabolic support already."
        }

        val tags = buildList {
            add(if (mode == AiCareMode.ENDOCRINE) "endocrine" else "mental-wellness")
            if (sleepSummary != null && sleepSummary.durationHours < 6.5f) add("poor-sleep")
            if (stress != null && stress.status != HealthStatus.STABLE && stress.status != HealthStatus.OPTIMAL) add("stress-elevated")
            if (glucose != null && glucose.status == HealthStatus.ATTENTION) add("glucose-alert")
        }

        return EvidenceBundle(
            glucoseSummary = glucoseSummary,
            stressSummary = stressSummary,
            sleepSummary = sleepLine,
            activitySummary = activityLine,
            requiresClinicalEscalation = glucose?.status == HealthStatus.ATTENTION,
            requiresGroundingExercise = stress?.status == HealthStatus.ATTENTION && (sleepSummary?.durationHours ?: 0f) < 6.5f,
            tags = tags,
        )
    }
}

data class EvidenceBundle(
    val glucoseSummary: String,
    val stressSummary: String,
    val sleepSummary: String,
    val activitySummary: String,
    val requiresClinicalEscalation: Boolean,
    val requiresGroundingExercise: Boolean,
    val tags: List<String>,
)
