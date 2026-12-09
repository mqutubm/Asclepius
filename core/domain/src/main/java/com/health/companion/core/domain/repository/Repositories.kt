package com.health.companion.core.domain.repository

import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.MedicationReminder
import com.health.companion.core.model.AssistantSuggestion
import com.health.companion.core.model.ConversationMessage
import com.health.companion.core.model.DashboardSnapshot
import com.health.companion.core.model.GeneratedHealthReport
import com.health.companion.core.model.HealthLog
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.MetricPoint
import com.health.companion.core.model.MoodLog
import com.health.companion.core.model.UploadedReport
import kotlinx.coroutines.flow.Flow

interface HealthRepository {
    fun observeDashboard(): Flow<DashboardSnapshot>
    fun observeMetricHistory(type: HealthMetricType): Flow<List<MetricPoint>>
    fun observeMoodLogs(): Flow<List<MoodLog>>
    fun observeRecentLogs(limit: Int = 5): Flow<List<HealthLog>>
    suspend fun saveLog(log: HealthLog)
    suspend fun getRecentLogsSummary(limit: Int = 10): List<String>
    suspend fun seedDemoDataIfNeeded()
}

interface ChatRepository {
    fun observeConversation(mode: AiCareMode): Flow<List<ConversationMessage>>
    fun observeSuggestions(mode: AiCareMode): Flow<List<AssistantSuggestion>>
    suspend fun sendMessage(mode: AiCareMode, userMessage: String)
    suspend fun seedConversationIfNeeded(mode: AiCareMode)
}

interface MedicationRepository {
    fun observeActiveReminders(): Flow<List<MedicationReminder>>
    suspend fun addReminder(reminder: MedicationReminder)
    suspend fun deactivateReminder(id: String)
}

interface ReportsRepository {
    fun getUploadedReports(): Flow<List<UploadedReport>>
    suspend fun saveUploadedReport(report: UploadedReport)
    suspend fun updateUploadedReport(report: UploadedReport)
    suspend fun deleteUploadedReport(report: UploadedReport)
    fun getGeneratedReports(): Flow<List<GeneratedHealthReport>>
    suspend fun saveGeneratedReport(report: GeneratedHealthReport)
    suspend fun deleteGeneratedReport(report: GeneratedHealthReport)
}