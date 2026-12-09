@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package com.health.companion.feature.reports

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.health.companion.core.designsystem.theme.HealthCompanionTheme
import com.health.companion.core.designsystem.theme.HealthGradients
import com.health.companion.core.model.GeneratedHealthReport
import com.health.companion.core.model.HealthReportMetric
import com.health.companion.core.model.HealthStatus
import com.health.companion.core.model.UploadedReport
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ReportsScreen(
    viewModel: ReportsViewModel = hiltViewModel(),
    onAskHakeem: (reportInsight: String) -> Unit,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val pickFile = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri: Uri? ->
        uri?.let { viewModel.uploadReport(it, queryDisplayName(context, it), context) }
    }
    val launchPicker = { pickFile.launch("application/pdf,image/*") }

    ReportsContent(
        uiState = uiState,
        onUploadClick = { launchPicker() },
        onSetTab = viewModel::setActiveTab,
        onGenerate = viewModel::generateHealthReport,
        onAskHakeem = onAskHakeem,
        onClearErrors = viewModel::clearErrors,
        onExportReport = { report -> viewModel.exportReportAsPdf(report, context) },
        onShareReport = { report -> viewModel.shareReport(report, context) },
    )
}

@Composable
private fun ReportsContent(
    uiState: ReportsUiState,
    onUploadClick: () -> Unit,
    onSetTab: (ReportsTab) -> Unit,
    onGenerate: (String) -> Unit,
    onAskHakeem: (String) -> Unit,
    onClearErrors: () -> Unit,
    onExportReport: (GeneratedHealthReport) -> Unit,
    onShareReport: (GeneratedHealthReport) -> Unit,
) {
    Scaffold(
        containerColor = Color(0xFF0D1117),
        contentWindowInsets = WindowInsets(0),
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        "Reports",
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                    )
                },
                actions = {
                    IconButton(onClick = onUploadClick) {
                        Icon(
                            imageVector = Icons.Default.UploadFile,
                            contentDescription = "Upload report",
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    }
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
            Column(modifier = Modifier.fillMaxSize()) {
                if (uiState.isUploading) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }

                TabRow(
                    selectedTabIndex = uiState.activeTab.ordinal,
                    containerColor = Color.Transparent,
                ) {
                    ReportsTab.entries.forEach { tab ->
                        Tab(
                            selected = uiState.activeTab == tab,
                            onClick = { onSetTab(tab) },
                            text = { Text(tab.label, style = MaterialTheme.typography.labelLarge) },
                        )
                    }
                }

                val errorMessage = uiState.uploadError ?: uiState.generateError
                if (errorMessage != null) {
                    ErrorBanner(message = errorMessage, onDismiss = onClearErrors)
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(20.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    when (uiState.activeTab) {
                        ReportsTab.UPLOADED -> {
                            item { UploadZone(onClick = onUploadClick) }
                            item { SectionLabel("analysed reports") }
                            items(uiState.uploadedReports, key = { it.id }) { report ->
                                ReportCard(
                                    report = report,
                                    onAskHakeem = { onAskHakeem(report.geminiInsight) },
                                    onViewPdf = { /* placeholder */ },
                                )
                            }
                        }

                        ReportsTab.GENERATED -> {
                            item {
                                GenerateCard(
                                    isGenerating = uiState.isGenerating,
                                    onGenerate = onGenerate,
                                )
                            }
                            item { SectionLabel("previous reports") }
                            items(uiState.generatedReports, key = { it.id }) { report ->
                                GeneratedReportCard(
                                    report = report,
                                    onDiscuss = { onAskHakeem(report.toDiscussionSummary()) },
                                    onExport = { onExportReport(report) },
                                    onShare = { onShareReport(report) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ErrorBanner(message: String, onDismiss: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 8.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) { Text("Dismiss") }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(top = 4.dp),
    )
}

@Composable
private fun UploadZone(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = Color(0xFF0A1520),
        modifier = Modifier
            .fillMaxWidth()
            .dashedBorder(color = Color(0xFF1A3346), cornerRadius = 20.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                Icon(
                    imageVector = Icons.Default.CloudUpload,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .padding(14.dp)
                        .size(28.dp),
                )
            }
            Text(
                "Drop a PDF or image — or tap to upload",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                "Lab reports, prescriptions, scans",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ReportCard(
    report: UploadedReport,
    onAskHakeem: () -> Unit,
    onViewPdf: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primaryContainer) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(8.dp)
                            .size(20.dp),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        report.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        formatDate(report.uploadedAtMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    label = if (report.isAnalysed) "Done" else "Pending",
                    color = if (report.isAnalysed) Color(0xFF4CAF50) else Color(0xFFFF9800),
                )
            }

            InsightBox(text = report.geminiInsight)

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                FilledTonalButton(onClick = onAskHakeem, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Ask Asclepius")
                }
                OutlinedButton(onClick = onViewPdf, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("View PDF")
                }
            }
        }
    }
}

@Composable
private fun InsightBox(text: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.06f)),
    ) {
        Box(
            modifier = Modifier
                .width(3.dp)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(12.dp),
        )
    }
}

@Composable
private fun GenerateCard(
    isGenerating: Boolean,
    onGenerate: (String) -> Unit,
) {
    val periods = listOf("Last 7 days", "Last 30 days", "Custom")
    var selectedPeriod by remember { mutableStateOf(periods.first()) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                "Generate Health Report",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                periods.forEach { period ->
                    FilterChip(
                        selected = selectedPeriod == period,
                        onClick = { selectedPeriod = period },
                        label = { Text(period) },
                        colors = FilterChipDefaults.filterChipColors(),
                    )
                }
            }
            Button(
                onClick = { onGenerate(selectedPeriod) },
                enabled = !isGenerating,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate with Asclepius")
            }
            if (isGenerating) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        "Asclepius is analysing...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratedReportCard(
    report: GeneratedHealthReport,
    onDiscuss: () -> Unit,
    onExport: () -> Unit,
    onShare: () -> Unit,
) {
    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 2.dp),
        colors = CardDefaults.elevatedCardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScoreCircle(score = report.healthScore)
                Spacer(Modifier.width(16.dp))
                Column {
                    Text(
                        report.scoreLabel,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        report.periodLabel,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        formatDate(report.generatedAtMillis),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (report.metrics.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    report.metrics.forEach { metric -> MetricStatusChip(metric) }
                }
            }

            if (report.keyFindings.isNotEmpty()) {
                BulletSection(title = "Key findings", items = report.keyFindings)
            }
            if (report.recommendations.isNotEmpty()) {
                BulletSection(title = "Recommendations", items = report.recommendations)
            }

            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onExport) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Export")
                }
                TextButton(onClick = onShare) {
                    Icon(Icons.Default.IosShare, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Share")
                }
                TextButton(onClick = onDiscuss) {
                    Icon(Icons.Default.Forum, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Discuss")
                }
            }
        }
    }
}

@Composable
private fun ScoreCircle(score: Int) {
    Box(
        modifier = Modifier
            .size(84.dp)
            .clip(CircleShape)
            .background(HealthGradients.hero),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "$score",
            style = MaterialTheme.typography.displayLarge.copy(fontWeight = FontWeight.Bold),
            color = Color.White,
        )
    }
}

@Composable
private fun MetricStatusChip(metric: HealthReportMetric) {
    val color = reportStatusColor(metric.status)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = color.copy(alpha = 0.12f),
    ) {
        Text(
            text = "${metric.name}: ${metric.value}",
            style = MaterialTheme.typography.labelLarge,
            color = color,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun StatusBadge(label: String, color: Color) {
    Surface(shape = RoundedCornerShape(8.dp), color = color.copy(alpha = 0.12f)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun BulletSection(title: String, items: List<String>) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        items.forEach { item ->
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    "•  ",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    item,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

private fun Modifier.dashedBorder(color: Color, cornerRadius: Dp, strokeWidth: Dp = 1.5.dp): Modifier =
    drawBehind {
        drawRoundRect(
            color = color,
            cornerRadius = CornerRadius(cornerRadius.toPx()),
            style = Stroke(
                width = strokeWidth.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(22f, 16f), 0f),
            ),
        )
    }

private fun reportStatusColor(status: HealthStatus): Color = when (status) {
    HealthStatus.OPTIMAL -> Color(0xFF4CAF50)
    HealthStatus.STABLE -> Color(0xFF0C8FA6)
    HealthStatus.ELEVATED -> Color(0xFFFF9800)
    HealthStatus.ATTENTION -> Color(0xFFEF4444)
}

private fun formatDate(millis: Long): String =
    SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))

private fun GeneratedHealthReport.toDiscussionSummary(): String = buildString {
    append("My $periodLabel health report scored $healthScore ($scoreLabel). ")
    if (keyFindings.isNotEmpty()) append("Key findings: ${keyFindings.joinToString("; ")}. ")
    if (recommendations.isNotEmpty()) append("Recommendations: ${recommendations.joinToString("; ")}.")
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    var name = "report"
    runCatching {
        context.contentResolver
            .query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (index >= 0) name = cursor.getString(index) ?: name
                }
            }
    }
    return name
}

private val ReportsTab.label: String
    get() = when (this) {
        ReportsTab.UPLOADED -> "Uploaded"
        ReportsTab.GENERATED -> "My Health Reports"
    }

@Preview(showBackground = true)
@Composable
private fun ReportsContentUploadedPreview() {
    HealthCompanionTheme {
        ReportsContent(
            uiState = ReportsUiState(
                uploadedReports = listOf(
                    UploadedReport(
                        id = "1",
                        fileName = "Lipid Panel.pdf",
                        uploadedAtMillis = System.currentTimeMillis(),
                        extractedText = "",
                        geminiInsight = "Your cholesterol is mildly elevated, but nothing alarming. " +
                            "Consider discussing diet adjustments at your next visit.",
                        isAnalysed = true,
                    ),
                ),
                activeTab = ReportsTab.UPLOADED,
            ),
            onUploadClick = {},
            onSetTab = {},
            onGenerate = {},
            onAskHakeem = {},
            onClearErrors = {},
            onExportReport = {},
            onShareReport = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ReportsContentGeneratedPreview() {
    HealthCompanionTheme {
        ReportsContent(
            uiState = ReportsUiState(
                generatedReports = listOf(
                    GeneratedHealthReport(
                        id = "1",
                        periodLabel = "Last 30 days",
                        generatedAtMillis = System.currentTimeMillis(),
                        healthScore = 82,
                        scoreLabel = "Good",
                        metrics = listOf(
                            HealthReportMetric("Blood pressure", "128/84", HealthStatus.ELEVATED),
                            HealthReportMetric("Glucose", "98 mg/dL", HealthStatus.STABLE),
                            HealthReportMetric("Weight", "72 kg", HealthStatus.OPTIMAL),
                        ),
                        keyFindings = listOf(
                            "Blood pressure trended slightly high midweek.",
                            "Glucose stayed within a healthy range.",
                        ),
                        recommendations = listOf(
                            "Aim for a 20-minute walk after dinner.",
                            "Reduce added salt where you can.",
                        ),
                    ),
                ),
                activeTab = ReportsTab.GENERATED,
            ),
            onUploadClick = {},
            onSetTab = {},
            onGenerate = {},
            onAskHakeem = {},
            onClearErrors = {},
            onExportReport = {},
            onShareReport = {},
        )
    }
}
