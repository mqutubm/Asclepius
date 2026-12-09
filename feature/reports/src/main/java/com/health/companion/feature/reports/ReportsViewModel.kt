package com.health.companion.feature.reports

import android.content.ActivityNotFoundException
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.health.companion.core.ai.service.NvidiaHealthAiService
import com.health.companion.core.common.AppDispatchers
import com.health.companion.core.domain.repository.HealthRepository
import com.health.companion.core.domain.repository.ReportsRepository
import com.health.companion.core.model.GeneratedHealthReport
import com.health.companion.core.model.UploadedReport
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.inject.Inject

enum class ReportsTab { UPLOADED, GENERATED }

data class ReportsUiState(
    val uploadedReports: List<UploadedReport> = emptyList(),
    val generatedReports: List<GeneratedHealthReport> = emptyList(),
    val activeTab: ReportsTab = ReportsTab.UPLOADED,
    val isUploading: Boolean = false,
    val isGenerating: Boolean = false,
    val uploadError: String? = null,
    val generateError: String? = null,
)

@HiltViewModel
class ReportsViewModel @Inject constructor(
    private val reportsRepository: ReportsRepository,
    private val nvidiaService: NvidiaHealthAiService,
    private val healthRepository: HealthRepository,
    private val dispatchers: AppDispatchers,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReportsUiState())
    val uiState: StateFlow<ReportsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            reportsRepository.getUploadedReports().collect { uploaded ->
                _uiState.update { it.copy(uploadedReports = uploaded) }
            }
        }
        viewModelScope.launch {
            reportsRepository.getGeneratedReports().collect { generated ->
                _uiState.update { it.copy(generatedReports = generated) }
            }
        }
    }

    fun setActiveTab(tab: ReportsTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun clearErrors() {
        _uiState.update { it.copy(uploadError = null, generateError = null) }
    }

    fun uploadReport(uri: Uri, fileName: String, context: Context) {
        if (_uiState.value.isUploading) return
        viewModelScope.launch {
            _uiState.update { it.copy(isUploading = true, uploadError = null) }
            try {
                val extractedText = withContext(dispatchers.io) {
                    val mimeType = context.contentResolver.getType(uri) ?: ""
                    when {
                        // Plain text files (.txt) — read directly
                        mimeType.startsWith("text/") -> {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                stream.bufferedReader(Charsets.UTF_8).readText()
                            } ?: ""
                        }
                        // PDF files — extract text page by page using PdfBox
                        mimeType == "application/pdf" || fileName.endsWith(".pdf", ignoreCase = true) -> {
                            try {
                                com.tom_roush.pdfbox.android.PDFBoxResourceLoader.init(context)
                                context.contentResolver.openInputStream(uri)?.use { stream ->
                                    val doc = com.tom_roush.pdfbox.pdmodel.PDDocument.load(stream)
                                    val stripper = com.tom_roush.pdfbox.text.PDFTextStripper()
                                    val text = stripper.getText(doc)
                                    doc.close()
                                    text.trim()
                                } ?: ""
                            } catch (e: Exception) {
                                android.util.Log.e("ReportsVM", "PDF text extraction failed: ${e.message}")
                                ""
                            }
                        }
                        // Fallback for other types
                        else -> {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                stream.bufferedReader(Charsets.UTF_8).readText()
                            } ?: ""
                        }
                    }
                }
                if (extractedText.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isUploading = false,
                            uploadError = "Could not extract text from this file. " +
                                "Please try a plain text (.txt) file or a text-based PDF.",
                        )
                    }
                    return@launch
                }
                val insight = nvidiaService.analyseUploadedReport(
                    extractedText = extractedText,
                    fileName = fileName,
                )
                val report = UploadedReport(
                    id = UUID.randomUUID().toString(),
                    fileName = fileName,
                    uploadedAtMillis = System.currentTimeMillis(),
                    extractedText = extractedText,
                    geminiInsight = insight,
                    isAnalysed = true,
                )
                reportsRepository.saveUploadedReport(report)
                _uiState.update { it.copy(isUploading = false) }
            } catch (e: Throwable) {
                Log.e(TAG, "uploadReport failed: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isUploading = false,
                        uploadError = e.message ?: "Failed to upload report.",
                    )
                }
            }
        }
    }

    fun generateHealthReport(periodLabel: String) {
        if (_uiState.value.isGenerating) return
        viewModelScope.launch {
            _uiState.update { it.copy(isGenerating = true, generateError = null) }
            try {
                val metricLogs = healthRepository.getRecentLogsSummary(10)
                val insights = _uiState.value.uploadedReports.map { it.geminiInsight }
                val result = nvidiaService.generateHealthReport(
                    periodLabel = periodLabel,
                    metricLogs = metricLogs,
                    uploadedReportInsights = insights,
                )
                reportsRepository.saveGeneratedReport(result)
                _uiState.update { it.copy(isGenerating = false) }
            } catch (e: Throwable) {
                Log.e(TAG, "generateHealthReport failed: ${e.message}", e)
                _uiState.update {
                    it.copy(
                        isGenerating = false,
                        generateError = e.message ?: "Failed to generate report.",
                    )
                }
            }
        }
    }

    fun exportReportAsPdf(report: GeneratedHealthReport, context: Context) {
        viewModelScope.launch {
            try {
                val uri = withContext(dispatchers.io) { writeReportPdf(report, context) }
                if (uri == null) {
                    // Legacy (pre-Android 10) save: no shareable content URI to auto-open.
                    Toast.makeText(context, "Report saved to Downloads", Toast.LENGTH_SHORT).show()
                    return@launch
                }
                // Saved successfully — try to open it immediately in a PDF viewer.
                try {
                    val openIntent = Intent(Intent.ACTION_VIEW).apply {
                        setDataAndType(uri, "application/pdf")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
                    }
                    context.startActivity(openIntent)
                    Toast.makeText(context, "Report saved to Downloads — opening...", Toast.LENGTH_SHORT).show()
                } catch (e: ActivityNotFoundException) {
                    // No PDF viewer installed — just confirm the save.
                    Toast.makeText(context, "Report saved to Downloads", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Throwable) {
                Log.e(TAG, "exportReportAsPdf failed: ${e.message}", e)
                Toast.makeText(context, "Couldn't save the report.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun shareReport(report: GeneratedHealthReport, context: Context) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Asclepius Health Report — ${report.periodLabel}")
            putExtra(Intent.EXTRA_TEXT, report.toShareText())
        }
        context.startActivity(Intent.createChooser(intent, "Share report"))
    }

    /**
     * Renders [report] to a simple multi-page PDF in the public Downloads directory.
     *
     * On Android 10+ (API 29+) this uses MediaStore and returns the resulting content [Uri],
     * which can be handed to other apps (e.g. a PDF viewer). On older versions it falls back to a
     * legacy file write and returns `null` (no shareable content URI to auto-open).
     */
    private fun writeReportPdf(report: GeneratedHealthReport, context: Context): Uri? {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 40f
        val pdf = PdfDocument()
        val paint = Paint()
        var pageNumber = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
        var canvas = page.canvas
        var y = margin

        fun line(text: String, size: Float, bold: Boolean = false, indent: Float = 0f) {
            paint.textSize = size
            paint.isFakeBoldText = bold
            val lineHeight = size + 6f
            for (wrapped in wrapText(text, paint, pageWidth - margin * 2 - indent)) {
                if (y + lineHeight > pageHeight - margin) {
                    pdf.finishPage(page)
                    pageNumber++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create())
                    canvas = page.canvas
                    y = margin
                }
                canvas.drawText(wrapped, margin + indent, y, paint)
                y += lineHeight
            }
        }

        line("Asclepius Health Report — ${report.periodLabel}", 18f, bold = true)
        y += 6f
        val generated = SimpleDateFormat("MMM d, yyyy 'at' h:mm a", Locale.getDefault())
            .format(Date(report.generatedAtMillis))
        line("Generated: $generated", 11f)
        y += 10f
        line("Health Score: ${report.healthScore} (${report.scoreLabel})", 14f, bold = true)
        y += 10f

        line("Metrics", 13f, bold = true)
        report.metrics.forEach { line("• ${it.name}: ${it.value} [${it.status.name}]", 11f, indent = 10f) }
        y += 8f

        if (report.keyFindings.isNotEmpty()) {
            line("Key Findings", 13f, bold = true)
            report.keyFindings.forEach { line("• $it", 11f, indent = 10f) }
            y += 8f
        }
        if (report.recommendations.isNotEmpty()) {
            line("Recommendations", 13f, bold = true)
            report.recommendations.forEach { line("• $it", 11f, indent = 10f) }
        }

        pdf.finishPage(page)

        val fileName = "Asclepius_Report_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}.pdf"
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                // Android 10+: write into the public Downloads collection via MediaStore.
                val contentValues = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                    put(MediaStore.MediaColumns.MIME_TYPE, "application/pdf")
                    put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, contentValues)
                    ?: throw IOException("MediaStore insert returned a null URI")
                resolver.openOutputStream(uri)?.use { stream -> pdf.writeTo(stream) }
                    ?: throw IOException("Couldn't open an output stream for $uri")
                uri
            } else {
                // Pre-Android 10: write directly to the public Downloads directory.
                @Suppress("DEPRECATION")
                val downloads = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
                if (!downloads.exists()) downloads.mkdirs()
                val file = File(downloads, fileName)
                FileOutputStream(file).use { pdf.writeTo(it) }
                null
            }
        } finally {
            pdf.close()
        }
    }

    private fun GeneratedHealthReport.toShareText(): String = buildString {
        appendLine("Asclepius Health Report — $periodLabel")
        appendLine("Health Score: $healthScore ($scoreLabel)")
        if (metrics.isNotEmpty()) {
            appendLine()
            appendLine("Metrics:")
            metrics.forEach { appendLine("• ${it.name}: ${it.value} [${it.status.name}]") }
        }
        if (keyFindings.isNotEmpty()) {
            appendLine()
            appendLine("Key Findings:")
            keyFindings.forEach { appendLine("• $it") }
        }
        if (recommendations.isNotEmpty()) {
            appendLine()
            appendLine("Recommendations:")
            recommendations.forEach { appendLine("• $it") }
        }
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (text.isBlank()) return listOf("")
        val lines = mutableListOf<String>()
        var current = StringBuilder()
        for (word in text.split(" ")) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) lines.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) lines.add(current.toString())
        return lines
    }

    private companion object {
        const val TAG = "ReportsViewModel"
    }
}
