package com.health.companion.feature.dashboard

import androidx.compose.animation.animateColor
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Bloodtype
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.Mood
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Sick
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.companion.core.model.DashboardSnapshot
import com.health.companion.core.model.HealthMetricType
import com.health.companion.core.model.HealthScore
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.MetricSnapshot
import com.health.companion.core.model.UploadedReport
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ── Dark theme palette (from the mockup) ────────────────────────────────────
private val BgDark = Color(0xFF0D1117)
private val CardBg = Color(0xFF131C29)
private val CardBorder = Color(0xFF1E2A3A)
private val Accent = Color(0xFF0EA5E9)
private val Accent2 = Color(0xFF38BDF8)
private val TextPrimary = Color(0xFFE2E8F0)
private val TextMuted = Color(0xFF5D6A7E)

private val chatSuggestions = listOf(
    "Is my BP trend okay?",
    "What does my glucose mean?",
    "How am I doing this week?",
)

private val gridTypes = listOf(
    HealthMetricType.BLOOD_PRESSURE,
    HealthMetricType.BLOOD_GLUCOSE,
    HealthMetricType.WEIGHT,
    HealthMetricType.MOOD,
    HealthMetricType.TEMPERATURE,
)

@Composable
fun DashboardRoute(
    onOpenAssistant: (suggestion: String) -> Unit,
    onSignOut: () -> Unit,
    viewModel: DashboardViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val dailyInsight by viewModel.dailyInsight.collectAsStateWithLifecycle()
    val insightLoading by viewModel.isInsightLoading.collectAsStateWithLifecycle()
    DashboardScreen(
        snapshot = uiState.snapshot,
        userName = uiState.userName,
        recentReports = uiState.recentReports,
        insight = dailyInsight,
        insightLoading = insightLoading,
        onRefreshInsight = viewModel::fetchDailyInsight,
        onOpenAssistant = onOpenAssistant,
        onSignOut = onSignOut,
    )
}

@Composable
fun DashboardScreen(
    snapshot: DashboardSnapshot?,
    userName: String,
    recentReports: List<UploadedReport>,
    insight: String,
    insightLoading: Boolean,
    onRefreshInsight: () -> Unit,
    onOpenAssistant: (suggestion: String) -> Unit,
    onSignOut: () -> Unit = {},
) {
    // Always render a card for every grid type; fall back to a "--" placeholder when there's no
    // logged data yet so the 2x2(+1) grid stays complete and evenly sized.
    val gridMetrics = gridTypes.map { type ->
        snapshot?.metrics?.firstOrNull { it.type == type }
            ?: MetricSnapshot(
                type = type,
                unit = "",
                value = 0f,
                status = HealthStatus.STABLE,
                delta = 0f,
                history = emptyList(),
                displayValue = "--",
            )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BgDark),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item { TopBar(userName = userName, onAvatarClick = onSignOut) }
            item { HakeemInsightCard(insight = insight, isLoading = insightLoading, onClick = onRefreshInsight) }
            gridMetrics.chunked(2).forEach { pair ->
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { metric ->
                            MetricCard(metric = metric, modifier = Modifier.weight(1f))
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            item { ChatHintBar(onClick = onOpenAssistant) }
            item {
                Text(
                    "RECENT REPORTS",
                    style = androidx.compose.material3.MaterialTheme.typography.labelLarge,
                    color = TextMuted,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            if (recentReports.isEmpty()) {
                item {
                    Text(
                        "No reports yet — upload one in Reports",
                        color = TextMuted,
                        style = androidx.compose.material3.MaterialTheme.typography.bodyMedium,
                    )
                }
            } else {
                items(recentReports, key = { it.id }) { report ->
                    ReportRow(report)
                }
            }
        }
    }
}

@Composable
private fun TopBar(userName: String, onAvatarClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(greeting(), color = TextMuted, fontSize = 14.sp)
            Text(userName, color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(listOf(Color(0xFF1A5F7A), Accent)),
                )
                .clickable(onClick = onAvatarClick),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                userName.firstOrNull()?.uppercase() ?: "?",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun HakeemInsightCard(insight: String, isLoading: Boolean, onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "insight")
    val shimmer by transition.animateColor(
        initialValue = Color(0xFF1E2A3A),
        targetValue = Color(0xFF2A3A4A),
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "shimmer",
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Brush.linearGradient(listOf(Color(0xFF0C2A40), Color(0xFF0F3D5C))))
            .border(1.dp, Color(0xFF1A4A6E), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            "✦ Asclepius insight",
            color = Accent2,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Text(
            text = if (isLoading) "Asclepius is thinking…" else insight,
            color = if (isLoading) shimmer else TextPrimary,
            fontSize = 15.sp,
        )
    }
}

@Composable
private fun MetricCard(metric: MetricSnapshot, modifier: Modifier = Modifier) {
    val iconColor = metricIconColor(metric.type)
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardBg)
            .border(1.dp, CardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.18f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = metricIcon(metric.type),
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(20.dp),
            )
        }
        Text(metric.displayValue, color = TextPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(metricTitle(metric.type), color = TextMuted, fontSize = 13.sp)
        StatusBadge(metric.status)
    }
}

@Composable
private fun StatusBadge(status: HealthStatus) {
    val color = statusColor(status)
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(color.copy(alpha = 0.16f))
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Text(
            status.name.lowercase().replaceFirstChar { it.uppercase() },
            color = color,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun ChatHintBar(onClick: (suggestion: String) -> Unit) {
    var index by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(3000)
            index = (index + 1) % chatSuggestions.size
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF0F1F2E))
            .border(1.dp, Color(0xFF1A3A52), RoundedCornerShape(12.dp))
            .clickable { onClick(chatSuggestions[index]) }
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.Chat, contentDescription = null, tint = Accent, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        Row(modifier = Modifier.weight(1f)) {
            Text("Ask Asclepius — ", color = TextMuted, fontSize = 14.sp)
            Text(chatSuggestions[index], color = Accent2, fontSize = 14.sp, fontWeight = FontWeight.Medium)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = TextMuted, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ReportRow(report: UploadedReport) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(CardBg)
            .border(1.dp, CardBorder, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(Accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Default.Description, contentDescription = null, tint = Accent, modifier = Modifier.size(18.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(report.fileName, color = TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(formatDate(report.uploadedAtMillis), color = TextMuted, fontSize = 12.sp)
        }
        if (report.isAnalysed) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xFF22C55E).copy(alpha = 0.16f))
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            ) {
                Text("Analysed", color = Color(0xFF22C55E), fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private fun greeting(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when {
        hour < 12 -> "Good morning,"
        hour < 18 -> "Good afternoon,"
        else -> "Good evening,"
    }
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))

private fun metricTitle(type: HealthMetricType): String = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> "Blood Pressure"
    HealthMetricType.BLOOD_GLUCOSE -> "Blood Sugar"
    HealthMetricType.WEIGHT -> "Weight"
    HealthMetricType.MOOD -> "Mood"
    HealthMetricType.TEMPERATURE -> "Temperature"
    HealthMetricType.SYMPTOMS -> "Symptoms"
}

private fun metricIcon(type: HealthMetricType): ImageVector = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> Icons.Default.Favorite
    HealthMetricType.BLOOD_GLUCOSE -> Icons.Default.Bloodtype
    HealthMetricType.WEIGHT -> Icons.Default.MonitorWeight
    HealthMetricType.MOOD -> Icons.Default.Mood
    HealthMetricType.TEMPERATURE -> Icons.Default.Thermostat
    HealthMetricType.SYMPTOMS -> Icons.Default.Sick
}

private fun metricIconColor(type: HealthMetricType): Color = when (type) {
    HealthMetricType.BLOOD_PRESSURE -> Color(0xFFEF4444) // red
    HealthMetricType.BLOOD_GLUCOSE -> Color(0xFFF59E0B) // yellow
    HealthMetricType.WEIGHT -> Color(0xFF22C55E) // green
    HealthMetricType.MOOD -> Color(0xFF8B5CF6) // purple
    HealthMetricType.TEMPERATURE -> Accent
    HealthMetricType.SYMPTOMS -> Accent2
}

private fun statusColor(status: HealthStatus): Color = when (status) {
    HealthStatus.OPTIMAL -> Color(0xFF22C55E)
    HealthStatus.STABLE -> Accent2
    HealthStatus.ELEVATED -> Color(0xFFF59E0B)
    HealthStatus.ATTENTION -> Color(0xFFEF4444)
}

@Preview(showBackground = true, backgroundColor = 0xFF0D1117)
@Composable
private fun DashboardScreenPreview() {
    val snapshot = DashboardSnapshot(
        score = HealthScore(score = 78, label = "Good", summary = "Metrics are stable today"),
        metrics = listOf(
            MetricSnapshot(HealthMetricType.BLOOD_PRESSURE, "mmHg", 128f, HealthStatus.ELEVATED, -2f, emptyList(), "128/84"),
            MetricSnapshot(HealthMetricType.BLOOD_GLUCOSE, "mg/dL", 104f, HealthStatus.STABLE, 3f, emptyList(), "104"),
            MetricSnapshot(HealthMetricType.WEIGHT, "kg", 72f, HealthStatus.OPTIMAL, 0f, emptyList(), "72.0"),
            MetricSnapshot(HealthMetricType.MOOD, "/10", 7f, HealthStatus.OPTIMAL, 0f, emptyList(), "7"),
        ),
        insights = emptyList(),
        alerts = emptyList(),
        sleepSummary = null,
        generatedReports = emptyList(),
    )
    DashboardScreen(
        snapshot = snapshot,
        userName = "Alex",
        recentReports = listOf(
            UploadedReport("1", "Lipid Panel.pdf", System.currentTimeMillis(), "", "", true),
        ),
        insight = "Your glucose has been steady this week — keep up the post-dinner walks.",
        insightLoading = false,
        onRefreshInsight = {},
        onOpenAssistant = {},
        onSignOut = {},
    )
}
