package com.health.companion.feature.log

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.model.HealthLog
import com.health.companion.core.model.HealthMetricType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID
import javax.inject.Inject

data class LogUiState(
    val selectedCategory: HealthMetricType = HealthMetricType.BLOOD_PRESSURE,
    val systolic: String = "",
    val diastolic: String = "",
    val numberValue: String = "",
    val mood: Int = 5,
    val symptoms: String = "",
    val note: String = "",
    val recentLogs: List<HealthLog> = emptyList(),
    val isSaving: Boolean = false,
    val error: String? = null,
)

@HiltViewModel
class LogViewModel @Inject constructor(
    private val healthRepository: HealthRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(LogUiState())
    val uiState: StateFlow<LogUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            healthRepository.observeRecentLogs(RECENT_LIMIT).collect { logs ->
                _uiState.update { it.copy(recentLogs = logs) }
            }
        }
    }

    fun selectCategory(category: HealthMetricType) {
        // Reset the per-category fields when switching so stale input isn't carried over.
        _uiState.update {
            it.copy(
                selectedCategory = category,
                systolic = "",
                diastolic = "",
                numberValue = "",
                mood = 5,
                symptoms = "",
                error = null,
            )
        }
    }

    fun updateSystolic(value: String) = _uiState.update { it.copy(systolic = value, error = null) }
    fun updateDiastolic(value: String) = _uiState.update { it.copy(diastolic = value, error = null) }
    fun updateNumberValue(value: String) = _uiState.update { it.copy(numberValue = value, error = null) }
    fun updateMood(value: Int) = _uiState.update { it.copy(mood = value) }
    fun updateSymptoms(value: String) = _uiState.update { it.copy(symptoms = value, error = null) }
    fun updateNote(value: String) = _uiState.update { it.copy(note = value) }

    fun clearError() = _uiState.update { it.copy(error = null) }

    fun saveEntry() {
        val state = _uiState.value
        val value = buildValue(state) ?: run {
            _uiState.update { it.copy(error = validationMessage(state.selectedCategory)) }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, error = null) }
            try {
                healthRepository.saveLog(
                    HealthLog(
                        id = UUID.randomUUID().toString(),
                        category = state.selectedCategory,
                        value = value,
                        note = state.note.trim(),
                        recordedAtMillis = System.currentTimeMillis(),
                    ),
                )
                // Clear the form on success, keeping the selected category.
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        systolic = "",
                        diastolic = "",
                        numberValue = "",
                        mood = 5,
                        symptoms = "",
                        note = "",
                    )
                }
            } catch (e: Throwable) {
                _uiState.update { it.copy(isSaving = false, error = e.message ?: "Couldn't save entry.") }
            }
        }
    }

    /** Validates inputs for the selected category and returns the display value, or null if invalid. */
    private fun buildValue(state: LogUiState): String? = when (state.selectedCategory) {
        HealthMetricType.BLOOD_PRESSURE -> {
            val sys = state.systolic.trim().toIntOrNull()
            val dia = state.diastolic.trim().toIntOrNull()
            if (sys != null && dia != null) "$sys/$dia mmHg" else null
        }
        HealthMetricType.BLOOD_GLUCOSE -> state.numberValue.trim().toFloatOrNull()?.let { "${it.toInt()} mg/dL" }
        HealthMetricType.WEIGHT -> state.numberValue.trim().toFloatOrNull()?.let { "$it kg" }
        HealthMetricType.TEMPERATURE -> state.numberValue.trim().toFloatOrNull()?.let { "$it °C" }
        HealthMetricType.MOOD -> "${state.mood}/10"
        HealthMetricType.SYMPTOMS -> state.symptoms.trim().ifBlank { null }
    }

    private fun validationMessage(category: HealthMetricType): String = when (category) {
        HealthMetricType.BLOOD_PRESSURE -> "Enter both systolic and diastolic numbers."
        HealthMetricType.BLOOD_GLUCOSE -> "Enter a valid blood sugar value."
        HealthMetricType.WEIGHT -> "Enter a valid weight."
        HealthMetricType.TEMPERATURE -> "Enter a valid temperature."
        HealthMetricType.MOOD -> "Select a mood value."
        HealthMetricType.SYMPTOMS -> "Describe your symptoms."
    }

    private companion object {
        const val RECENT_LIMIT = 5
    }
}
