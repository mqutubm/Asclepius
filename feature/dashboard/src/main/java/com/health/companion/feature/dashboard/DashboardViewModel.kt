package com.health.companion.feature.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.companion.core.ai.service.NvidiaHealthAiService
import com.health.companion.core.domain.auth.AuthClient
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.domain.repository.ReportsRepository
import com.health.companion.core.domain.usecase.ObserveDashboardUseCase
import com.health.companion.core.domain.usecase.SeedDemoDataUseCase
import com.health.companion.core.model.DashboardSnapshot
import com.health.companion.core.model.UploadedReport
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

private const val DEFAULT_INSIGHT = "Tap to get your daily health insight"
private const val INSIGHT_COOLDOWN_MS = 30_000L

@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val observeDashboardUseCase: ObserveDashboardUseCase,
    private val seedDemoDataUseCase: SeedDemoDataUseCase,
    private val reportsRepository: ReportsRepository,
    private val healthRepository: HealthRepository,
    private val nvidiaService: NvidiaHealthAiService,
    private val authClient: AuthClient,
) : ViewModel() {
    private val _uiState = MutableStateFlow(DashboardUiState(isLoading = true))
    val uiState: StateFlow<DashboardUiState> = _uiState.asStateFlow()

    private val _dailyInsight = MutableStateFlow(DEFAULT_INSIGHT)
    val dailyInsight: StateFlow<String> = _dailyInsight.asStateFlow()

    private val _isInsightLoading = MutableStateFlow(false)
    val isInsightLoading: StateFlow<Boolean> = _isInsightLoading.asStateFlow()

    // Throttle insight refreshes to avoid hitting the NVIDIA API rate limit.
    // ignore taps that arrive within INSIGHT_COOLDOWN_MS of the last fetch.
    private var lastInsightFetchAt = 0L

    init {
        viewModelScope.launch {
            seedDemoDataUseCase()
            combine(
                observeDashboardUseCase(),
                reportsRepository.getUploadedReports(),
            ) { snapshot, reports ->
                DashboardUiState(
                    snapshot = snapshot,
                    isLoading = false,
                    userName = authClient.displayName?.substringBefore(" ")?.ifBlank { null } ?: "there",
                    recentReports = reports.take(2),
                )
            }.collect { _uiState.value = it }
        }
        fetchDailyInsight()
    }

    fun fetchDailyInsight() {
        if (_isInsightLoading.value) return
        val now = System.currentTimeMillis()
        if (now - lastInsightFetchAt < INSIGHT_COOLDOWN_MS) return
        lastInsightFetchAt = now
        viewModelScope.launch {
            _isInsightLoading.value = true
            try {
                val metrics = healthRepository.getRecentLogsSummary(5)
                _dailyInsight.value = nvidiaService.generateDailyInsight(metrics)
            } catch (e: Throwable) {
                _dailyInsight.value = DEFAULT_INSIGHT
            } finally {
                _isInsightLoading.value = false
            }
        }
    }
}

data class DashboardUiState(
    val snapshot: DashboardSnapshot? = null,
    val isLoading: Boolean = false,
    val userName: String = "there",
    val recentReports: List<UploadedReport> = emptyList(),
)
