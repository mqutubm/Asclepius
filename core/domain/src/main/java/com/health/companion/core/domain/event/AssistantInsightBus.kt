package com.health.companion.core.domain.event

import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * App-scoped, one-shot event bus that delivers a chat-hint suggestion to the Assistant
 * input field.
 *
 * Navigation arguments alone can't guarantee delivery: when the Assistant tab's state is
 * restored (popUpTo + restoreState), the freshly-encoded "insight" argument is not re-applied
 * to the restored back-stack entry. Emitting the suggestion here lets [AssistantViewModel]
 * (which collects this in its init) set the input regardless of whether Navigation restored
 * saved state or created a fresh instance.
 *
 * Uses replay = 0 so the suggestion is treated as an event (not replayed to unrelated future
 * Assistant instances); the existing `LaunchedEffect(initialMessage)` covers the fresh-nav
 * case where the ViewModel doesn't yet exist at emit time.
 */
@Singleton
class AssistantInsightBus @Inject constructor() {
    private val _insights = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 1)
    val insights: SharedFlow<String> = _insights.asSharedFlow()

    /** Emits a suggestion to be pre-filled into the Assistant composer. */
    fun emit(text: String) {
        if (text.isNotBlank()) _insights.tryEmit(text)
    }
}
