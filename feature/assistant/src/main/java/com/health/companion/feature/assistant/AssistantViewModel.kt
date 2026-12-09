package com.health.companion.feature.assistant

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.companion.core.domain.event.AssistantInsightBus
import com.health.companion.core.domain.usecase.AddMedicationReminderUseCase
import com.health.companion.core.domain.usecase.ObserveAssistantSuggestionsUseCase
import com.health.companion.core.domain.usecase.ObserveConversationUseCase
import com.health.companion.core.domain.usecase.SeedConversationUseCase
import com.health.companion.core.domain.usecase.SendAssistantMessageUseCase
import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.AssistantSuggestion
import com.health.companion.core.model.ConversationMessage
import com.health.companion.core.model.MedicationReminder
import com.health.companion.core.reminder.MedicationReminderScheduler
import android.content.Context
import android.util.Log
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AssistantViewModel @Inject constructor(
    private val observeConversationUseCase: ObserveConversationUseCase,
    private val observeAssistantSuggestionsUseCase: ObserveAssistantSuggestionsUseCase,
    private val sendAssistantMessageUseCase: SendAssistantMessageUseCase,
    private val seedConversationUseCase: SeedConversationUseCase,
    private val addMedicationReminderUseCase: AddMedicationReminderUseCase,
    private val assistantInsightBus: AssistantInsightBus,
    @ApplicationContext private val appContext: Context,
) : ViewModel() {
    private val selectedMode = MutableStateFlow(AiCareMode.ENDOCRINE)
    private val _isGenerating = MutableStateFlow(false)
    private val _inputText = MutableStateFlow("")
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.e("AssistantViewModel", "Unhandled error: ${throwable.message}", throwable)
        _isGenerating.value = false
    }

    val uiState: StateFlow<AssistantUiState> = selectedMode.flatMapLatest { mode ->
        combine(
            observeConversationUseCase(mode),
            observeAssistantSuggestionsUseCase(mode),
            _isGenerating,
            _inputText,
        ) { messages, suggestions, generating, input ->
            AssistantUiState(
                selectedMode = mode,
                messages = messages,
                suggestions = suggestions,
                isGenerating = generating,
                isTyping = generating,
                inputText = input,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AssistantUiState(),
    )

    init {
        seedMode(AiCareMode.ENDOCRINE)
        // Pre-fill the composer when a chat hint is emitted, even if Navigation restored this
        // tab's saved state (in which case the "insight" nav argument isn't re-delivered).
        viewModelScope.launch {
            assistantInsightBus.insights.collect { consumePendingInsight(it) }
        }
    }

    /** Sets the composer text from a one-shot chat-hint event. */
    fun consumePendingInsight(text: String) {
        _inputText.value = text
    }

    fun setMode(mode: AiCareMode) {
        selectedMode.value = mode
        seedMode(mode)
    }

    /** Populates the composer input (e.g. from a dashboard chat hint) without sending. */
    fun setInputText(text: String) {
        _inputText.value = text
    }

    fun sendMessage(text: String) {
        if (text.isBlank() || _isGenerating.value) return
        _inputText.value = ""
        viewModelScope.launch(exceptionHandler) {
            _isGenerating.value = true
            try {
                sendAssistantMessageUseCase(selectedMode.value, text.trim())
            } catch (e: Throwable) {
                Log.e("AssistantViewModel", "sendMessage failed: ${e.message}", e)
            } finally {
                _isGenerating.value = false
            }
        }
    }

    fun saveMedicationReminder(name: String, dosage: String, timeMillis: Long) {
        if (name.isBlank()) return
        viewModelScope.launch(exceptionHandler) {
            val reminder = MedicationReminder(
                id = UUID.randomUUID().toString(),
                name = name.trim(),
                dosage = dosage.trim(),
                timeMillis = timeMillis,
                isActive = true,
                createdAt = System.currentTimeMillis(),
            )
            addMedicationReminderUseCase(reminder)
            // Only schedule the OS alarm once the reminder is persisted, so a save failure
            // doesn't leave a dangling alarm with no backing record.
            MedicationReminderScheduler.scheduleReminderAlarm(appContext, reminder)
        }
    }

    private fun seedMode(mode: AiCareMode) {
        viewModelScope.launch {
            seedConversationUseCase(mode)
        }
    }
}

data class AssistantUiState(
    val selectedMode: AiCareMode = AiCareMode.ENDOCRINE,
    val messages: List<ConversationMessage> = emptyList(),
    val suggestions: List<AssistantSuggestion> = emptyList(),
    val isGenerating: Boolean = false,
    val isTyping: Boolean = false,
    val inputText: String = "",
)