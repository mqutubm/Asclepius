package com.health.companion.feature.assistant

import android.app.TimePickerDialog
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PsychologyAlt
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.companion.core.designsystem.component.AssistantBubble
import com.health.companion.core.designsystem.component.GlassPanel
import com.health.companion.core.designsystem.theme.HealthCompanionTheme
import com.health.companion.core.model.AiCareMode
import java.util.Calendar
import java.util.Locale

@Composable
fun AssistantRoute(
    onOpenMentalSupport: () -> Unit,
    initialMessage: String? = null,
    viewModel: AssistantViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Prefill the composer when arriving with a hint/insight (e.g. dashboard chat hint
    // or "Ask Asclepius" from Reports) — populate only, don't auto-send.
    LaunchedEffect(initialMessage) {
        if (!initialMessage.isNullOrBlank()) viewModel.setInputText(initialMessage)
    }
    AssistantScreen(
        uiState = uiState,
        onModeSelected = viewModel::setMode,
        onSendMessage = viewModel::sendMessage,
        onInputChange = viewModel::setInputText,
        onOpenMentalSupport = onOpenMentalSupport,
        onSaveMedication = viewModel::saveMedicationReminder,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AssistantScreen(
    uiState: AssistantUiState,
    onModeSelected: (AiCareMode) -> Unit,
    onSendMessage: (String) -> Unit,
    onInputChange: (String) -> Unit,
    onOpenMentalSupport: () -> Unit,
    onSaveMedication: (name: String, dosage: String, timeMillis: Long) -> Unit = { _, _, _ -> },
) {
    val draft = uiState.inputText
    var showMedicationSheet by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val assistantAccent = if (uiState.selectedMode == AiCareMode.ENDOCRINE) Color(0xFF0C8FA6) else Color(0xFF2E9E84)
    val assistantHighlight = if (uiState.selectedMode == AiCareMode.ENDOCRINE) Color(0xFFE8F7FA) else Color(0xFFEAF8F2)
    val signalCards = if (uiState.selectedMode == AiCareMode.ENDOCRINE) {
        listOf(
            Triple("Glucose drift", "Moderate", "Watch dinner timing"),
            Triple("Sleep context", "6.2h", "Likely impacting recovery"),
            Triple("Activity load", "Stable", "Keep post-meal walk"),
        )
    } else {
        listOf(
            Triple("Stress load", "Elevated", "Try a 4-minute reset"),
            Triple("Sleep context", "Fragmented", "Wind-down support suggested"),
            Triple("Mood trend", "Recovering", "Journal while energy is up"),
        )
    }

    val listState = rememberLazyListState()

    LaunchedEffect(uiState.messages.size, uiState.isTyping) {
        if (uiState.messages.isNotEmpty()) {
            listState.animateScrollToItem(
                index = listState.layoutInfo.totalItemsCount - 1,
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .imePadding()
            .background(Color(0xFF0D1117)),
    ) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0),
            bottomBar = {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp),
                        color = Color(0xFF131C29),
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            OutlinedTextField(
                                value = draft,
                                onValueChange = onInputChange,
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(20.dp),
                                placeholder = { Text("Ask about trends, routines, or emotional patterns") },
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = Color(0xFF1E2A3A),
                                    unfocusedContainerColor = Color(0xFF1E2A3A),
                                    disabledContainerColor = Color(0xFF1E2A3A),
                                    focusedTextColor = Color(0xFFE2E8F0),
                                    unfocusedTextColor = Color(0xFFE2E8F0),
                                    cursorColor = Color(0xFF0EA5E9),
                                    focusedPlaceholderColor = Color(0xFF5D6A7E),
                                    unfocusedPlaceholderColor = Color(0xFF5D6A7E),
                                    focusedBorderColor = Color(0xFF1E2A3A),
                                    unfocusedBorderColor = Color(0xFF1E2A3A),
                                ),
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                // Single (dimmed, non-functional) voice control — tapping
                                // surfaces a "coming soon" hint rather than capturing audio.
                                Surface(
                                    onClick = {
                                        Toast.makeText(
                                            context,
                                            "Voice input coming soon",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                    shape = RoundedCornerShape(18.dp),
                                    color = Color(0xFF131C29),
                                    border = BorderStroke(1.dp, Color(0xFF1E2A3A)),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(
                                            Icons.Default.Mic,
                                            contentDescription = "Voice input",
                                            tint = assistantAccent.copy(alpha = 0.4f),
                                        )
                                        Text("Voice input", style = MaterialTheme.typography.labelLarge, color = Color(0xFF5D6A7E))
                                    }
                                }
                                FilledTonalButton(
                                    onClick = { onSendMessage(draft) },
                                    enabled = draft.isNotBlank() && !uiState.isGenerating,
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                                    Spacer(Modifier.size(8.dp))
                                    Text("Send")
                                }
                            }
                        }
                    }
                }
            },
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                ModeSwitcherBar(
                    selectedMode = uiState.selectedMode,
                    onModeSelected = onModeSelected,
                    assistantAccent = assistantAccent,
                    assistantHighlight = assistantHighlight,
                )

                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                item {
                    GlassPanel(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("AI Care Assistant", style = MaterialTheme.typography.headlineLarge, color = Color(0xFF0E2740))
                                    Text(
                                        "Clinical reasoning for glucose and calmer support for stress, all grounded in your synced context.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF536C81),
                                    )
                                }
                                Surface(shape = CircleShape, color = assistantHighlight) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.padding(12.dp),
                                        tint = assistantAccent,
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(22.dp),
                                color = Color.White.copy(alpha = 0.76f),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .background(assistantAccent, CircleShape),
                                    )
                                    Text(
                                        if (uiState.selectedMode == AiCareMode.ENDOCRINE) {
                                            "Context engine is blending glucose, sleep, and activity signals."
                                        } else {
                                            "Context engine is blending sleep debt, mood, and stress signals."
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF4C657A),
                                    )
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(14.dp)) }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(vertical = 2.dp),
                    ) {
                        items(signalCards) { (title, value, detail) ->
                            SignalCard(
                                title = title,
                                value = value,
                                detail = detail,
                                accent = assistantAccent,
                            )
                        }
                    }
                }
                item { Spacer(Modifier.height(12.dp)) }
                item {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(vertical = 4.dp),
                    ) {
                        items(uiState.suggestions, key = { it.id }) { suggestion ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = Color(0xFF131C29),
                                border = BorderStroke(1.dp, Color(0xFF1E2A3A)),
                                modifier = Modifier
                                    .padding(bottom = 4.dp)
                                    .clickable { onInputChange(suggestion.prompt) },
                            ) {
                                Text(
                                    text = suggestion.label,
                                    modifier = Modifier
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFE2E8F0),
                                )
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(10.dp)) }
                if (uiState.selectedMode == AiCareMode.MENTAL_WELLNESS) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color(0xFFE9FAF7),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text("Need structured support?", style = MaterialTheme.typography.titleMedium, color = Color(0xFF0D3044))
                                Text(
                                    "Open the dedicated mood and journaling space for stress tracking.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color(0xFF5D7487),
                                )
                                FilledTonalButton(
                                    onClick = onOpenMentalSupport,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Icon(Icons.Default.AutoAwesome, contentDescription = null)
                                    Spacer(Modifier.size(8.dp))
                                    Text("Open mental support")
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(8.dp)) }
                }
                items(uiState.messages, key = { it.id }) { message ->
                    // Fade + slide-up each message in as it arrives.
                    val visibleState = remember(message.id) {
                        MutableTransitionState(false).apply { targetState = true }
                    }
                    AnimatedVisibility(
                        visibleState = visibleState,
                        enter = fadeIn(animationSpec = tween(300)) +
                            slideInVertically(animationSpec = tween(300)) { it / 4 },
                    ) {
                        AssistantBubble(role = message.role, text = message.text)
                    }
                }
                if (uiState.isTyping) {
                    item { TypingIndicatorBubble() }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
            }
        }
        FloatingActionButton(
            onClick = { showMedicationSheet = true },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 140.dp),
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
        ) {
            Icon(Icons.Default.LocalPharmacy, contentDescription = "Add medication reminder")
        }
        if (showMedicationSheet) {
            MedicationReminderSheet(
                onDismiss = { showMedicationSheet = false },
                onSave = { name, dosage, timeMillis ->
                    onSaveMedication(name, dosage, timeMillis)
                    showMedicationSheet = false
                },
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MedicationReminderSheet(
    onDismiss: () -> Unit,
    onSave: (name: String, dosage: String, timeMillis: Long) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var medName by remember { mutableStateOf("") }
    var dosage by remember { mutableStateOf("") }
    var selectedHour by remember { mutableIntStateOf(8) }
    var selectedMinute by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        MedicationReminderSheetContent(
            medName = medName,
            onMedNameChange = { medName = it },
            dosage = dosage,
            onDosageChange = { dosage = it },
            selectedHour = selectedHour,
            selectedMinute = selectedMinute,
            onTimeClick = {
                TimePickerDialog(
                    context,
                    { _, hour, minute ->
                        selectedHour = hour
                        selectedMinute = minute
                    },
                    selectedHour,
                    selectedMinute,
                    false,
                ).show()
            },
            onSave = {
                val calendar = Calendar.getInstance().apply {
                    set(Calendar.HOUR_OF_DAY, selectedHour)
                    set(Calendar.MINUTE, selectedMinute)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                onSave(medName, dosage, calendar.timeInMillis)
            },
            isSaveEnabled = medName.isNotBlank(),
        )
    }
}

@Composable
private fun MedicationReminderSheetContent(
    medName: String,
    onMedNameChange: (String) -> Unit,
    dosage: String,
    onDosageChange: (String) -> Unit,
    selectedHour: Int,
    selectedMinute: Int,
    onTimeClick: () -> Unit,
    onSave: () -> Unit,
    isSaveEnabled: Boolean,
) {
    val timeLabel = String.format(Locale.getDefault(), "%02d:%02d", selectedHour, selectedMinute)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp)
            .padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            "Add Medication Reminder",
            style = MaterialTheme.typography.headlineLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        OutlinedTextField(
            value = medName,
            onValueChange = onMedNameChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Medication name") },
            placeholder = { Text("e.g. Metformin") },
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
        )
        OutlinedTextField(
            value = dosage,
            onValueChange = onDosageChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Dosage") },
            placeholder = { Text("e.g. 500mg") },
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "Reminder time",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                onClick = onTimeClick,
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        timeLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onSave,
            modifier = Modifier.fillMaxWidth(),
            enabled = isSaveEnabled,
            shape = RoundedCornerShape(16.dp),
        ) {
            Icon(Icons.Default.LocalPharmacy, contentDescription = null)
            Spacer(Modifier.size(8.dp))
            Text("Save Reminder")
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationReminderSheetEmptyPreview() {
    HealthCompanionTheme {
        Surface {
            MedicationReminderSheetContent(
                medName = "",
                onMedNameChange = {},
                dosage = "",
                onDosageChange = {},
                selectedHour = 8,
                selectedMinute = 0,
                onTimeClick = {},
                onSave = {},
                isSaveEnabled = false,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun MedicationReminderSheetFilledPreview() {
    HealthCompanionTheme {
        Surface {
            MedicationReminderSheetContent(
                medName = "Metformin",
                onMedNameChange = {},
                dosage = "500mg",
                onDosageChange = {},
                selectedHour = 14,
                selectedMinute = 30,
                onTimeClick = {},
                onSave = {},
                isSaveEnabled = true,
            )
        }
    }
}

@Composable
private fun ModeSwitcherBar(
    selectedMode: AiCareMode,
    onModeSelected: (AiCareMode) -> Unit,
    assistantAccent: Color,
    assistantHighlight: Color,
) {
    val chipColors = FilterChipDefaults.filterChipColors(
        containerColor = Color(0xFF131C29),
        labelColor = Color(0xFF5D6A7E),
        iconColor = Color(0xFF5D6A7E),
        selectedContainerColor = Color(0xFF0C2233),
        selectedLabelColor = Color(0xFF38BDF8),
        selectedLeadingIconColor = Color(0xFF38BDF8),
    )
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = Color(0xFF0D1117),
        shadowElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            FilterChip(
                modifier = Modifier.weight(1f),
                selected = selectedMode == AiCareMode.ENDOCRINE,
                onClick = { onModeSelected(AiCareMode.ENDOCRINE) },
                label = {
                    Text(
                        "Endocrinology",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                },
                leadingIcon = { Icon(Icons.Default.PsychologyAlt, contentDescription = null) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedMode == AiCareMode.ENDOCRINE,
                    borderColor = Color(0xFF1E2A3A),
                    selectedBorderColor = Color(0xFF1A4A6E),
                ),
            )
            FilterChip(
                modifier = Modifier.weight(1f),
                selected = selectedMode == AiCareMode.MENTAL_WELLNESS,
                onClick = { onModeSelected(AiCareMode.MENTAL_WELLNESS) },
                label = {
                    Text(
                        "Mental health",
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    )
                },
                leadingIcon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
                colors = chipColors,
                border = FilterChipDefaults.filterChipBorder(
                    enabled = true,
                    selected = selectedMode == AiCareMode.MENTAL_WELLNESS,
                    borderColor = Color(0xFF1E2A3A),
                    selectedBorderColor = Color(0xFF1A4A6E),
                ),
            )
        }
    }
}

@Composable
private fun SignalCard(
    title: String,
    value: String,
    detail: String,
    accent: Color,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xFF131C29),
        border = BorderStroke(1.dp, Color(0xFF1E2A3A)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SignalDot(accent = accent)
                Text(title, style = MaterialTheme.typography.labelLarge, color = Color(0xFF5D6A7E))
            }
            Text(value, style = MaterialTheme.typography.titleLarge, color = Color(0xFFE2E8F0))
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = Color(0xFF5D6A7E))
        }
    }
}

@Composable
private fun TypingIndicatorBubble() {
    // Styled to match the AI's message bubbles (start-aligned, dark surface).
    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 8.dp, bottomEnd = 28.dp),
            color = Color(0xFF131C29),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val transition = rememberInfiniteTransition(label = "typing")
                repeat(3) { index ->
                    val alpha by transition.animateFloat(
                        initialValue = 0.3f,
                        targetValue = 1f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(durationMillis = 400),
                            repeatMode = RepeatMode.Reverse,
                            initialStartOffset = StartOffset(index * 200),
                        ),
                        label = "dot$index",
                    )
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .alpha(alpha)
                            .background(Color(0xFFE2E8F0), CircleShape),
                    )
                }
            }
        }
    }
}

@Composable
private fun SignalDot(
    accent: Color,
    icon: ImageVector = Icons.Default.AutoAwesome,
) {
    Surface(shape = CircleShape, color = accent.copy(alpha = 0.14f)) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier
                .padding(8.dp)
                .size(14.dp),
            tint = accent,
        )
    }
}