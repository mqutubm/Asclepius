package com.health.companion.core.data.repository

import android.util.Log
import com.health.companion.core.ai.service.AssistantReply
import com.health.companion.core.ai.service.HealthAiService
import com.health.companion.core.ai.service.HealthAssistantContext
import com.health.companion.core.common.AppDispatchers
import com.health.companion.core.data.mapper.toEntity
import com.health.companion.core.data.mapper.toExternalModel
import com.health.companion.core.data.mapper.toMetricPoint
import com.health.companion.core.data.mapper.toMetricSnapshots
import com.health.companion.core.database.dao.ChatDao
import com.health.companion.core.database.dao.HealthDao
import com.health.companion.core.database.dao.LogDao
import com.health.companion.core.database.dao.MedicationDao
import com.health.companion.core.database.dao.ReportsDao
import com.health.companion.core.database.entity.GeneratedReportEntity
import com.health.companion.core.database.entity.LogEntryEntity
import com.health.companion.core.database.entity.MedicationReminderEntity
import com.health.companion.core.database.entity.UploadedReportEntity
import com.health.companion.core.domain.repository.ChatRepository
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.domain.repository.MedicationRepository
import com.health.companion.core.domain.repository.ReportsRepository
import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.AlertSeverity
import com.health.companion.core.model.AssistantMessageRole
import com.health.companion.core.model.AssistantSuggestion
import com.health.companion.core.model.ConversationMessage
import com.health.companion.core.model.DailyInsight
import com.health.companion.core.model.DashboardSnapshot
import com.health.companion.core.model.GeneratedHealthReport
import com.health.companion.core.model.HealthAlert
import com.health.companion.core.model.HealthLog
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.HealthReportMetric
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.MedicationReminder
import com.health.companion.core.model.HealthScore
import com.health.companion.core.model.InsightTone
import com.health.companion.core.model.MetricPoint
import com.health.companion.core.model.MetricSnapshot
import com.health.companion.core.model.MoodLog
import com.health.companion.core.model.UploadedReport
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DefaultHealthRepository @Inject constructor(
    private val healthDao: HealthDao,
    private val reportsDao: ReportsDao,
    private val logDao: LogDao,
    private val dispatchers: AppDispatchers,
) : HealthRepository {
    override fun observeDashboard(): Flow<DashboardSnapshot> = combine(
        healthDao.observeMetrics(),
        healthDao.observeMoodLogs(),
        healthDao.observeLatestSleep(),
        reportsDao.getAllGeneratedReports(),
        logDao.observeRecentLogs(LOG_HISTORY_LIMIT),
    ) { metrics, moodLogs, sleep, generatedReports, logs ->
        val seededMetrics = metrics.ifEmpty { SeedData.biometricReadings() }
        val seededMoods = moodLogs.ifEmpty { SeedData.moodLogs() }
        val latestSleep = sleep ?: SeedData.sleepSummary()
        val seededSnapshots = seededMetrics.toMetricSnapshots()
        // Prefer real logged values: override the seeded snapshot for any metric type
        // that has recent entries in log_entries.
        val byType = seededSnapshots.associateBy { it.type }.toMutableMap()
        logsToMetricSnapshots(logs).forEach { byType[it.type] = it }
        val metricSnapshots = byType.values.sortedBy { it.type.ordinal }
        val moodModels = seededMoods.map { it.toExternalModel() }
        val sleepModel = latestSleep.toExternalModel()

        DashboardSnapshot(
            score = healthScore(metricSnapshots, sleepModel, moodModels.firstOrNull()),
            metrics = metricSnapshots,
            insights = insights(metricSnapshots, sleepModel, moodModels.firstOrNull()),
            alerts = alerts(metricSnapshots),
            sleepSummary = sleepModel,
            generatedReports = generatedReports.map { it.toExternalModel() },
        )
    }

    override fun observeMetricHistory(type: HealthMetricType): Flow<List<MetricPoint>> =
        healthDao.observeMetrics().map { items ->
            val seeded = items.ifEmpty { SeedData.biometricReadings() }
            seeded.filter { it.type == type.name }
                .sortedBy { it.recordedAt }
                .map { it.toMetricPoint() }
        }

    override fun observeMoodLogs(): Flow<List<MoodLog>> = healthDao.observeMoodLogs().map { items ->
        items.ifEmpty { SeedData.moodLogs() }.map { it.toExternalModel() }
    }

    override fun observeRecentLogs(limit: Int): Flow<List<HealthLog>> =
        logDao.observeRecentLogs(limit).map { entities -> entities.map { it.toExternalModel() } }

    override suspend fun saveLog(log: HealthLog) = withContext(dispatchers.io) {
        logDao.insertLog(log.toEntity())
    }

    override suspend fun getRecentLogsSummary(limit: Int): List<String> = withContext(dispatchers.io) {
        val rawLogs = logDao.getRecentLogs(limit)
        Log.d(
            "ChatContext",
            "getRecentLogsSummary(limit=$limit) -> logDao.getRecentLogs($limit) " +
                "[SQL: SELECT * FROM log_entries ORDER BY recordedAtMillis DESC LIMIT $limit] " +
                "returned ${rawLogs.size} rows: " +
                rawLogs.joinToString(prefix = "[", postfix = "]") {
                    "{category=${it.category}, value=${it.value}, recordedAtMillis=${it.recordedAtMillis}}"
                },
        )
        rawLogs.map { entity ->
            val category = runCatching { HealthMetricType.valueOf(entity.category) }.getOrNull()
            val label = category?.let { logLabel(it) } ?: entity.category
            val date = Date(entity.recordedAtMillis)
            // Match the example formats: date-only for weight/symptoms, date + time otherwise.
            val includeTime = category != HealthMetricType.WEIGHT && category != HealthMetricType.SYMPTOMS
            val whenStr = if (includeTime) {
                "${LOG_DATE_FORMAT.format(date)} at ${LOG_TIME_FORMAT.format(date)}"
            } else {
                LOG_DATE_FORMAT.format(date)
            }
            "$label: ${entity.value} on $whenStr"
        }
    }

    override suspend fun seedDemoDataIfNeeded() = withContext(dispatchers.io) {
        if (healthDao.biometricCount() == 0) {
            healthDao.insertBiometrics(SeedData.biometricReadings())
        }
        if (healthDao.moodCount() == 0) {
            healthDao.insertMoodLogs(SeedData.moodLogs())
        }
        if (healthDao.sleepCount() == 0) {
            healthDao.insertSleepSummary(SeedData.sleepSummary())
        }
    }
}

@Singleton
class DefaultChatRepository @Inject constructor(
    private val chatDao: ChatDao,
    private val healthDao: HealthDao,
    private val healthRepository: HealthRepository,
    private val aiService: HealthAiService,
    private val dispatchers: AppDispatchers,
) : ChatRepository {
    override fun observeConversation(mode: AiCareMode): Flow<List<ConversationMessage>> =
        chatDao.observeConversation(mode.name).map { items ->
            items.ifEmpty { listOf(SeedData.welcomeMessage(mode)) }.map { it.toExternalModel() }
        }

    override fun observeSuggestions(mode: AiCareMode): Flow<List<AssistantSuggestion>> = flowOf(
        when (mode) {
            AiCareMode.ENDOCRINE -> listOf(
                AssistantSuggestion("endo-1", "Review glucose", "Review my glucose trend after dinner.", mode),
                AssistantSuggestion("endo-2", "Meal guidance", "Suggest a lower-spike lunch for today.", mode),
                AssistantSuggestion("endo-3", "Summarize risks", "Tell me what stands out in my readings.", mode),
            )
            AiCareMode.MENTAL_WELLNESS -> listOf(
                AssistantSuggestion("mental-1", "Stress reset", "Help me regulate when stress feels high.", mode),
                AssistantSuggestion("mental-2", "CBT prompt", "Give me a thought-check prompt for anxiety.", mode),
                AssistantSuggestion("mental-3", "Journal reflection", "Turn today's mood log into a reflection.", mode),
            )
        },
    )

    override suspend fun sendMessage(mode: AiCareMode, userMessage: String) = withContext(dispatchers.io) {
        val now = System.currentTimeMillis()
        chatDao.insertMessage(
            ConversationMessage(
                id = UUID.randomUUID().toString(),
                role = AssistantMessageRole.USER,
                text = userMessage,
                timestampMillis = now,
                mode = mode,
            ).toEntity(),
        )

        // Rebuilt fresh on every send so newly logged entries are reflected immediately.
        // recentLogSummaries uses the same getRecentLogsSummary(10) source as the Reports feature.
        val recentLogSummaries = healthRepository.getRecentLogsSummary(10)
        Log.d("ChatContext", "recentLogSummaries (${recentLogSummaries.size}): $recentLogSummaries")
        val context = HealthAssistantContext(
            metrics = healthDao.getRecentMetrics().ifEmpty { SeedData.biometricReadings() }.toMetricSnapshots(),
            sleepSummary = (healthDao.getLatestSleepSummary() ?: SeedData.sleepSummary()).toExternalModel(),
            latestMoodLog = (healthDao.getLatestMoodLog() ?: SeedData.moodLogs().first()).toExternalModel(),
            connectedDeviceCount = 0,
            recentLogSummaries = recentLogSummaries,
        )
        val reply = try {
            aiService.generateReply(mode = mode, userMessage = userMessage, context = context)
        } catch (e: Throwable) {
            AssistantReply(
                text = "Sorry, I couldn't reach the AI service right now. " +
                    "Please check your internet connection and try again.",
                tags = listOf("error"),
            )
        }
        chatDao.insertMessage(
            ConversationMessage(
                id = UUID.randomUUID().toString(),
                role = AssistantMessageRole.ASSISTANT,
                text = reply.text,
                timestampMillis = System.currentTimeMillis(),
                mode = mode,
                tags = reply.tags,
            ).toEntity(),
        )
    }

    override suspend fun seedConversationIfNeeded(mode: AiCareMode) = withContext(dispatchers.io) {
        if (chatDao.conversationCount(mode.name) == 0) {
            chatDao.insertMessage(SeedData.welcomeMessage(mode))
        }
    }
}

@Singleton
class DefaultMedicationRepository @Inject constructor(
    private val medicationDao: MedicationDao,
    private val dispatchers: AppDispatchers,
) : MedicationRepository {
    override fun observeActiveReminders(): Flow<List<MedicationReminder>> =
        medicationDao.observeActive().map { entities ->
            entities.map { entity ->
                MedicationReminder(
                    id = entity.id,
                    name = entity.name,
                    dosage = entity.dosage,
                    timeMillis = entity.timeMillis,
                    isActive = entity.isActive,
                    createdAt = entity.createdAt,
                )
            }
        }

    override suspend fun addReminder(reminder: MedicationReminder) = withContext(dispatchers.io) {
        medicationDao.insert(
            MedicationReminderEntity(
                id = reminder.id,
                name = reminder.name,
                dosage = reminder.dosage,
                timeMillis = reminder.timeMillis,
                isActive = reminder.isActive,
                createdAt = reminder.createdAt,
            ),
        )
    }

    override suspend fun deactivateReminder(id: String) = withContext(dispatchers.io) {
        medicationDao.deactivate(id)
    }
}

@Singleton
class ReportsRepositoryImpl @Inject constructor(
    private val reportsDao: ReportsDao,
    private val dispatchers: AppDispatchers,
) : ReportsRepository {
    override fun getUploadedReports(): Flow<List<UploadedReport>> =
        reportsDao.getAllUploadedReports().map { items -> items.map { it.toExternalModel() } }

    override suspend fun saveUploadedReport(report: UploadedReport) = withContext(dispatchers.io) {
        reportsDao.insertUploadedReport(report.toEntity())
    }

    override suspend fun updateUploadedReport(report: UploadedReport) = withContext(dispatchers.io) {
        reportsDao.updateUploadedReport(report.toEntity())
    }

    override suspend fun deleteUploadedReport(report: UploadedReport) = withContext(dispatchers.io) {
        reportsDao.deleteUploadedReport(report.toEntity())
    }

    override fun getGeneratedReports(): Flow<List<GeneratedHealthReport>> =
        reportsDao.getAllGeneratedReports().map { items -> items.map { it.toExternalModel() } }

    override suspend fun saveGeneratedReport(report: GeneratedHealthReport) = withContext(dispatchers.io) {
        reportsDao.insertGeneratedReport(report.toEntity())
    }

    override suspend fun deleteGeneratedReport(report: GeneratedHealthReport) = withContext(dispatchers.io) {
        reportsDao.deleteGeneratedReport(report.toEntity())
    }
}

private fun UploadedReportEntity.toExternalModel(): UploadedReport = UploadedReport(
    id = id,
    fileName = fileName,
    uploadedAtMillis = uploadedAtMillis,
    extractedText = extractedText,
    geminiInsight = geminiInsight,
    isAnalysed = isAnalysed,
)

private fun UploadedReport.toEntity(): UploadedReportEntity = UploadedReportEntity(
    id = id,
    fileName = fileName,
    uploadedAtMillis = uploadedAtMillis,
    extractedText = extractedText,
    geminiInsight = geminiInsight,
    isAnalysed = isAnalysed,
)

private fun GeneratedReportEntity.toExternalModel(): GeneratedHealthReport = GeneratedHealthReport(
    id = id,
    periodLabel = periodLabel,
    generatedAtMillis = generatedAtMillis,
    healthScore = healthScore,
    scoreLabel = scoreLabel,
    metrics = JSONArray(metricsJson).let { array ->
        (0 until array.length()).map { index ->
            val obj = array.getJSONObject(index)
            HealthReportMetric(
                name = obj.getString("name"),
                value = obj.getString("value"),
                status = HealthStatus.valueOf(obj.getString("status")),
            )
        }
    },
    keyFindings = JSONArray(keyFindingsJson).toStringList(),
    recommendations = JSONArray(recommendationsJson).toStringList(),
)

private fun GeneratedHealthReport.toEntity(): GeneratedReportEntity = GeneratedReportEntity(
    id = id,
    periodLabel = periodLabel,
    generatedAtMillis = generatedAtMillis,
    healthScore = healthScore,
    scoreLabel = scoreLabel,
    metricsJson = JSONArray().apply {
        metrics.forEach { metric ->
            put(
                JSONObject().apply {
                    put("name", metric.name)
                    put("value", metric.value)
                    put("status", metric.status.name)
                },
            )
        }
    }.toString(),
    keyFindingsJson = JSONArray(keyFindings).toString(),
    recommendationsJson = JSONArray(recommendations).toString(),
)

private fun JSONArray.toStringList(): List<String> = (0 until length()).map { getString(it) }

private const val LOG_HISTORY_LIMIT = 60
private val LOG_DATE_FORMAT get() = SimpleDateFormat("MMM d", Locale.getDefault())
private val LOG_TIME_FORMAT get() = SimpleDateFormat("h:mm a", Locale.getDefault())
private val LEADING_NUMBER = Regex("[-+]?\\d*\\.?\\d+")

private val DASHBOARD_LOG_TYPES = listOf(
    HealthMetricType.BLOOD_PRESSURE,
    HealthMetricType.BLOOD_GLUCOSE,
    HealthMetricType.WEIGHT,
    HealthMetricType.MOOD,
    HealthMetricType.TEMPERATURE,
)

/** Builds a metric-card snapshot per dashboard type from its most recent log entries. */
private fun logsToMetricSnapshots(logs: List<LogEntryEntity>): List<MetricSnapshot> =
    DASHBOARD_LOG_TYPES.mapNotNull { type ->
        val typeLogs = logs.filter { it.category == type.name }.sortedBy { it.recordedAtMillis }
        if (typeLogs.isEmpty()) return@mapNotNull null
        val points = typeLogs.mapNotNull { entity ->
            parseLeadingFloat(entity.value)?.let { MetricPoint(entity.recordedAtMillis, it) }
        }
        if (points.isEmpty()) return@mapNotNull null
        val latestEntity = typeLogs.last()
        val latest = points.last().value
        val previous = points.getOrNull(points.size - 2)?.value
        MetricSnapshot(
            type = type,
            unit = logUnit(type),
            value = latest,
            status = statusForLog(type, latest),
            delta = if (previous != null) latest - previous else 0f,
            history = points.takeLast(14),
            // Full logged value (e.g. "128/84"), unit trimmed since the card shows it separately.
            displayValue = latestEntity.value.removeSuffix(logUnit(type)).trim(),
        )
    }

/** Maps a logged metric value to a clinical status band per metric type. */
private fun statusForLog(type: HealthMetricType, value: Float): HealthStatus = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> when {
        value < 120f -> HealthStatus.OPTIMAL
        value < 130f -> HealthStatus.STABLE
        value < 140f -> HealthStatus.ELEVATED
        else -> HealthStatus.ATTENTION
    }
    HealthMetricType.BLOOD_GLUCOSE -> when {
        value < 100f -> HealthStatus.OPTIMAL
        value <= 125f -> HealthStatus.STABLE
        value <= 180f -> HealthStatus.ELEVATED
        else -> HealthStatus.ATTENTION
    }
    HealthMetricType.WEIGHT -> HealthStatus.STABLE
    HealthMetricType.MOOD -> when {
        value >= 7f -> HealthStatus.OPTIMAL
        value >= 4f -> HealthStatus.STABLE
        else -> HealthStatus.ATTENTION
    }
    HealthMetricType.TEMPERATURE -> when {
        value >= 38f || value < 36f -> HealthStatus.ATTENTION
        value <= 37.2f -> HealthStatus.OPTIMAL
        value <= 37.9f -> HealthStatus.STABLE
        else -> HealthStatus.STABLE
    }
    HealthMetricType.SYMPTOMS -> HealthStatus.STABLE
}

private fun parseLeadingFloat(value: String): Float? =
    LEADING_NUMBER.find(value)?.value?.toFloatOrNull()

private fun logUnit(type: HealthMetricType): String = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> "mmHg"
    HealthMetricType.BLOOD_GLUCOSE -> "mg/dL"
    HealthMetricType.WEIGHT -> "kg"
    HealthMetricType.MOOD -> "/10"
    HealthMetricType.TEMPERATURE -> "°C"
    HealthMetricType.SYMPTOMS -> ""
}

private fun logLabel(type: HealthMetricType): String = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> "Blood Pressure"
    HealthMetricType.BLOOD_GLUCOSE -> "Blood Sugar"
    HealthMetricType.WEIGHT -> "Weight"
    HealthMetricType.MOOD -> "Mood"
    HealthMetricType.TEMPERATURE -> "Temperature"
    HealthMetricType.SYMPTOMS -> "Symptoms"
}

private fun healthScore(
    metrics: List<com.health.companion.core.model.MetricSnapshot>,
    sleepSummary: com.health.companion.core.model.SleepSummary,
    latestMood: MoodLog?,
): HealthScore {
    val baseline = 84
    val sleepPenalty = if (sleepSummary.durationHours < 6.5f) 8 else 0
    val moodPenalty = latestMood?.let { if (it.stressScore > 70) 4 else 0 } ?: 0
    val total = (baseline - sleepPenalty - moodPenalty).coerceIn(48, 96)
    return HealthScore(
        score = total,
        label = if (total >= 80) "Balanced" else "Needs recovery",
        summary = if (total >= 80) "Your physiology looks fairly resilient today." else "Recovery is lagging behind your current load.",
    )
}

private fun insights(
    metrics: List<com.health.companion.core.model.MetricSnapshot>,
    sleepSummary: com.health.companion.core.model.SleepSummary,
    latestMood: MoodLog?,
): List<DailyInsight> {
    val glucose = metrics.firstOrNull { it.type == HealthMetricType.BLOOD_GLUCOSE }
    return listOf(
        DailyInsight(
            id = "insight-1",
            title = "Recovery window",
            description = if (sleepSummary.durationHours < 6.5f) {
                "Your short sleep is likely amplifying both stress sensitivity and glucose variability today."
            } else {
                "Sleep recovery is giving you a steadier baseline this morning."
            },
            tone = InsightTone.ACTIONABLE,
            actionLabel = "Protect evening routine",
        ),
        DailyInsight(
            id = "insight-2",
            title = "Stress pattern",
            description = if ((latestMood?.stressScore ?: 0) > 70) {
                "Stress markers have stayed elevated, so a lighter afternoon load would pay off."
            } else {
                "Stress signals are holding near baseline with good recovery capacity."
            },
            tone = InsightTone.NEUTRAL,
            actionLabel = "Start reset",
        ),
        DailyInsight(
            id = "insight-3",
            title = "Glucose stability",
            description = if ((glucose?.value ?: 0f) > 130f) {
                "Glucose is drifting higher than ideal. Meals with more fiber and movement after eating can help."
            } else {
                "Glucose is staying relatively contained across the last several readings."
            },
            tone = InsightTone.POSITIVE,
            actionLabel = "Review meals",
        ),
    )
}

private fun alerts(metrics: List<com.health.companion.core.model.MetricSnapshot>): List<HealthAlert> {
    val alerts = mutableListOf<HealthAlert>()
    metrics.firstOrNull { it.type == HealthMetricType.BLOOD_GLUCOSE && it.status == com.health.companion.core.model.HealthStatus.ATTENTION }?.let {
        alerts += HealthAlert(
            id = "alert-glucose",
            title = "Glucose alert",
            message = "Glucose readings are above your preferred band. Recheck soon and follow your care plan.",
            severity = AlertSeverity.WARNING,
        )
    }
    return alerts
}