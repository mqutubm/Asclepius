package com.health.companion.core.model

enum class AiCareMode {
    ENDOCRINE,
    MENTAL_WELLNESS,
}

enum class AssistantMessageRole {
    USER,
    ASSISTANT,
}

enum class HealthMetricType {
    BLOOD_PRESSURE,
    BLOOD_GLUCOSE,
    WEIGHT,
    MOOD,
    TEMPERATURE,
    SYMPTOMS,
}

enum class HealthStatus {
    OPTIMAL,
    STABLE,
    ELEVATED,
    ATTENTION,
}

enum class AlertSeverity {
    INFO,
    WARNING,
    CRITICAL,
}

enum class InsightTone {
    POSITIVE,
    NEUTRAL,
    ACTIONABLE,
}

data class MetricPoint(
    val timestampMillis: Long,
    val value: Float,
)

data class MetricSnapshot(
    val type: HealthMetricType,
    val unit: String,
    val value: Float,
    val status: HealthStatus,
    val delta: Float,
    val history: List<MetricPoint>,
    val displayValue: String = value.toString(),
)

data class HealthScore(
    val score: Int,
    val label: String,
    val summary: String,
)

data class DailyInsight(
    val id: String,
    val title: String,
    val description: String,
    val tone: InsightTone,
    val actionLabel: String,
)

data class HealthAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity,
)

data class SleepSummary(
    val durationHours: Float,
    val efficiencyPercent: Int,
    val recoveryScore: Int,
    val bedtimeMillis: Long,
)

data class MoodLog(
    val id: String,
    val moodScore: Int,
    val stressScore: Int,
    val journal: String,
    val timestampMillis: Long,
)

data class ConversationMessage(
    val id: String,
    val role: AssistantMessageRole,
    val text: String,
    val timestampMillis: Long,
    val mode: AiCareMode,
    val tags: List<String> = emptyList(),
)

data class AssistantSuggestion(
    val id: String,
    val label: String,
    val prompt: String,
    val mode: AiCareMode,
)

data class MedicationReminder(
    val id: String,
    val name: String,
    val dosage: String,
    val timeMillis: Long,
    val isActive: Boolean,
    val createdAt: Long,
)

data class DashboardSnapshot(
    val score: HealthScore,
    val metrics: List<MetricSnapshot>,
    val insights: List<DailyInsight>,
    val alerts: List<HealthAlert>,
    val sleepSummary: SleepSummary?,
    val generatedReports: List<GeneratedHealthReport>,
)

data class HealthReportMetric(
    val name: String,
    val value: String,
    val status: HealthStatus,
)

data class GeneratedHealthReport(
    val id: String,
    val periodLabel: String,
    val generatedAtMillis: Long,
    val healthScore: Int,
    val scoreLabel: String,
    val metrics: List<HealthReportMetric>,
    val keyFindings: List<String>,
    val recommendations: List<String>,
)

data class UploadedReport(
    val id: String,
    val fileName: String,
    val uploadedAtMillis: Long,
    val extractedText: String,
    val geminiInsight: String,
    val isAnalysed: Boolean,
)

data class HealthLog(
    val id: String,
    val category: HealthMetricType,
    val value: String,
    val note: String,
    val recordedAtMillis: Long,
)