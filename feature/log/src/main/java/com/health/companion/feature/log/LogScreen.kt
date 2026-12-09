@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.health.companion.feature.log

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.companion.core.designsystem.theme.HealthCompanionTheme
import com.health.companion.core.model.HealthLog
import com.health.companion.core.model.HealthMetricType
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun LogScreen(
    viewModel: LogViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    LogContent(
        uiState = uiState,
        onSelectCategory = viewModel::selectCategory,
        onSystolic = viewModel::updateSystolic,
        onDiastolic = viewModel::updateDiastolic,
        onNumber = viewModel::updateNumberValue,
        onMood = viewModel::updateMood,
        onSymptoms = viewModel::updateSymptoms,
        onNote = viewModel::updateNote,
        onSave = viewModel::saveEntry,
    )
}

@Composable
private fun LogContent(
    uiState: LogUiState,
    onSelectCategory: (HealthMetricType) -> Unit,
    onSystolic: (String) -> Unit,
    onDiastolic: (String) -> Unit,
    onNumber: (String) -> Unit,
    onMood: (Int) -> Unit,
    onSymptoms: (String) -> Unit,
    onNote: (String) -> Unit,
    onSave: () -> Unit,
) {
    Scaffold(
        containerColor = Color(0xFF0D1117),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Log Entry",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    Text(
                        text = todayLabel(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 16.dp),
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0D1117))
                .padding(innerPadding),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item { CategorySelector(uiState.selectedCategory, onSelectCategory) }

                item {
                    ElevatedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
                        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            CategoryForm(
                                uiState = uiState,
                                onSystolic = onSystolic,
                                onDiastolic = onDiastolic,
                                onNumber = onNumber,
                                onMood = onMood,
                                onSymptoms = onSymptoms,
                            )
                            OutlinedTextField(
                                value = uiState.note,
                                onValueChange = onNote,
                                modifier = Modifier.fillMaxWidth(),
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                label = { Text("Notes (optional)") },
                            )
                            uiState.error?.let { error ->
                                Text(
                                    text = error,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                            Button(
                                onClick = onSave,
                                enabled = !uiState.isSaving,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Save Entry")
                            }
                        }
                    }
                }

                item {
                    Text(
                        "RECENT ENTRIES",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(uiState.recentLogs, key = { it.id }) { log ->
                    RecentLogRow(log)
                }
            }
        }
    }
}

@Composable
private fun CategorySelector(
    selected: HealthMetricType,
    onSelect: (HealthMetricType) -> Unit,
) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(HealthMetricType.entries) { category ->
            FilterChip(
                selected = category == selected,
                onClick = { onSelect(category) },
                label = { Text(category.label) },
            )
        }
    }
}

@Composable
private fun CategoryForm(
    uiState: LogUiState,
    onSystolic: (String) -> Unit,
    onDiastolic: (String) -> Unit,
    onNumber: (String) -> Unit,
    onMood: (Int) -> Unit,
    onSymptoms: (String) -> Unit,
) {
    when (uiState.selectedCategory) {
        HealthMetricType.BLOOD_PRESSURE -> {
            NumberField("Systolic", uiState.systolic, onSystolic, decimal = false)
            QuickHints(listOf("110", "120", "130", "140"), onSystolic)
            NumberField("Diastolic", uiState.diastolic, onDiastolic, decimal = false)
            QuickHints(listOf("70", "80", "90"), onDiastolic)
        }
        HealthMetricType.BLOOD_GLUCOSE -> {
            NumberField("Blood sugar (mg/dL)", uiState.numberValue, onNumber, decimal = false)
            QuickHints(listOf("80", "100", "120", "140"), onNumber)
        }
        HealthMetricType.WEIGHT -> {
            NumberField("Weight (kg)", uiState.numberValue, onNumber, decimal = true)
            QuickHints(listOf("60", "70", "80", "90", "100"), onNumber)
        }
        HealthMetricType.TEMPERATURE -> {
            NumberField("Temperature (°C)", uiState.numberValue, onNumber, decimal = true)
            QuickHints(listOf("36.0", "36.5", "37.0", "37.5"), onNumber)
        }
        HealthMetricType.MOOD -> MoodSlider(uiState.mood, onMood)
        HealthMetricType.SYMPTOMS -> OutlinedTextField(
            value = uiState.symptoms,
            onValueChange = onSymptoms,
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            shape = RoundedCornerShape(14.dp),
            label = { Text("Describe your symptoms") },
        )
    }
}

@Composable
private fun NumberField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    decimal: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        shape = RoundedCornerShape(14.dp),
        label = { Text(label) },
        keyboardOptions = KeyboardOptions(
            keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number,
        ),
    )
}

@Composable
private fun QuickHints(values: List<String>, onPick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        values.forEach { hint ->
            Surface(
                onClick = { onPick(hint) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }
        }
    }
}

@Composable
private fun MoodSlider(mood: Int, onMood: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(moodEmoji(mood), style = MaterialTheme.typography.headlineLarge)
            Spacer(Modifier.width(8.dp))
            Text(
                "$mood / 10",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Slider(
            value = mood.toFloat(),
            onValueChange = { onMood(it.roundToInt()) },
            valueRange = 1f..10f,
            steps = 8,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text("😔", style = MaterialTheme.typography.titleMedium)
            Text("😐", style = MaterialTheme.typography.titleMedium)
            Text("😊", style = MaterialTheme.typography.titleMedium)
        }
    }
}

@Composable
private fun RecentLogRow(log: HealthLog) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .clip(CircleShape)
                .background(categoryColor(log.category)),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                "${log.category.label} · ${log.value}",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (log.note.isNotBlank()) {
                Text(
                    log.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            formatTimestamp(log.recordedAtMillis),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val HealthMetricType.label: String
    get() = when (this) {
        HealthMetricType.BLOOD_PRESSURE -> "Blood Pressure"
        HealthMetricType.BLOOD_GLUCOSE -> "Blood Sugar"
        HealthMetricType.WEIGHT -> "Weight"
        HealthMetricType.MOOD -> "Mood"
        HealthMetricType.TEMPERATURE -> "Temperature"
        HealthMetricType.SYMPTOMS -> "Symptoms"
    }

// Mirrors the dashboard metric-card palette (teal / tertiary / green / orange / red family).
private fun categoryColor(category: HealthMetricType): Color = when (category) {
    HealthMetricType.BLOOD_PRESSURE -> Color(0xFFEF4444)
    HealthMetricType.BLOOD_GLUCOSE -> Color(0xFF8695FF)
    HealthMetricType.WEIGHT -> Color(0xFF4CAF50)
    HealthMetricType.MOOD -> Color(0xFFFF9800)
    HealthMetricType.TEMPERATURE -> Color(0xFF0C8FA6)
    HealthMetricType.SYMPTOMS -> Color(0xFF70B7B0)
}

private fun moodEmoji(mood: Int): String = when {
    mood <= 3 -> "😔"
    mood <= 6 -> "😐"
    else -> "😊"
}

private fun todayLabel(): String =
    SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())

private fun formatTimestamp(millis: Long): String =
    SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))

@Preview(showBackground = true)
@Composable
private fun LogContentPreview() {
    HealthCompanionTheme {
        LogContent(
            uiState = LogUiState(
                selectedCategory = HealthMetricType.BLOOD_PRESSURE,
                systolic = "120",
                diastolic = "80",
                recentLogs = listOf(
                    HealthLog("1", HealthMetricType.BLOOD_PRESSURE, "128/84 mmHg", "After lunch", System.currentTimeMillis()),
                    HealthLog("2", HealthMetricType.MOOD, "7/10", "", System.currentTimeMillis() - 3_600_000),
                    HealthLog("3", HealthMetricType.WEIGHT, "72.5 kg", "", System.currentTimeMillis() - 86_400_000),
                ),
            ),
            onSelectCategory = {},
            onSystolic = {},
            onDiastolic = {},
            onNumber = {},
            onMood = {},
            onSymptoms = {},
            onNote = {},
            onSave = {},
        )
    }
}
