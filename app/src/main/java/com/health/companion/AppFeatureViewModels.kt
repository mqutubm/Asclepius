package com.health.companion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.companion.core.domain.auth.AuthClient
import com.health.companion.core.domain.event.AssistantInsightBus
import com.health.companion.core.domain.usecase.ObserveMoodLogsUseCase
import com.health.companion.core.model.MoodLog
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class AppViewModel @Inject constructor(
    private val authClient: AuthClient,
    private val assistantInsightBus: AssistantInsightBus,
) : ViewModel() {
    /** Snapshot of auth state used to pick the start destination. */
    val isSignedIn: Boolean get() = authClient.isSignedIn

    fun signOut() = authClient.signOut()

    /** Pushes a chat-hint suggestion to the Assistant composer, surviving tab state restore. */
    fun postChatHint(suggestion: String) = assistantInsightBus.emit(suggestion)
}

@HiltViewModel
class MentalSupportViewModel @Inject constructor(
    observeMoodLogsUseCase: ObserveMoodLogsUseCase,
) : ViewModel() {
    val uiState: StateFlow<MentalSupportUiState> = observeMoodLogsUseCase().map { moods ->
        MentalSupportUiState(
            journalEntries = moods,
            reflection = moods.firstOrNull()?.journal
                ?: "Once data syncs, this space will transform mood and stress logs into daily reflections.",
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MentalSupportUiState(),
    )
}

data class MentalSupportUiState(
    val journalEntries: List<MoodLog> = emptyList(),
    val reflection: String = "Grounding reflections will appear here.",
)