package com.health.companion.core.domain.usecase

import com.health.companion.core.domain.repository.ChatRepository
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.domain.repository.MedicationRepository
import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.MedicationReminder
import javax.inject.Inject

class ObserveDashboardUseCase @Inject constructor(
    private val repository: HealthRepository,
) {
    operator fun invoke() = repository.observeDashboard()
}

class ObserveMetricHistoryUseCase @Inject constructor(
    private val repository: HealthRepository,
) {
    operator fun invoke(type: HealthMetricType) = repository.observeMetricHistory(type)
}

class ObserveMoodLogsUseCase @Inject constructor(
    private val repository: HealthRepository,
) {
    operator fun invoke() = repository.observeMoodLogs()
}

class SeedDemoDataUseCase @Inject constructor(
    private val repository: HealthRepository,
) {
    suspend operator fun invoke() = repository.seedDemoDataIfNeeded()
}

class ObserveConversationUseCase @Inject constructor(
    private val repository: ChatRepository,
) {
    operator fun invoke(mode: AiCareMode) = repository.observeConversation(mode)
}

class ObserveAssistantSuggestionsUseCase @Inject constructor(
    private val repository: ChatRepository,
) {
    operator fun invoke(mode: AiCareMode) = repository.observeSuggestions(mode)
}

class SendAssistantMessageUseCase @Inject constructor(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(mode: AiCareMode, userMessage: String) =
        repository.sendMessage(mode = mode, userMessage = userMessage)
}

class SeedConversationUseCase @Inject constructor(
    private val repository: ChatRepository,
) {
    suspend operator fun invoke(mode: AiCareMode) = repository.seedConversationIfNeeded(mode)
}

class AddMedicationReminderUseCase @Inject constructor(
    private val repository: MedicationRepository,
) {
    suspend operator fun invoke(reminder: MedicationReminder) = repository.addReminder(reminder)
}

class ObserveMedicationRemindersUseCase @Inject constructor(
    private val repository: MedicationRepository,
) {
    operator fun invoke() = repository.observeActiveReminders()
}