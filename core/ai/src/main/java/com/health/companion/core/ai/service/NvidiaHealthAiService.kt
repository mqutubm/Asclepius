package com.health.companion.core.ai.service

import com.health.companion.core.model.AiCareMode
import com.health.companion.core.model.GeneratedHealthReport
import com.health.companion.core.model.HealthReportMetric
import com.health.companion.core.model.HealthStatus
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import javax.inject.Inject
import javax.inject.Named

/** Generates assistant replies, daily insights, and reports through NVIDIA NIM. */
class NvidiaHealthAiService @Inject constructor(
    @Named("nvidiaApiKey") private val nvidiaApiKey: String,
    private val okHttpClient: OkHttpClient,
) : HealthAiService {

    // ── Conversational features → NVIDIA ─────────────────────────────────

    override suspend fun generateReply(
        mode: AiCareMode,
        userMessage: String,
        context: HealthAssistantContext,
    ): AssistantReply = withContext(Dispatchers.IO) {
        val healthRelated = isHealthRelatedQuery(userMessage)
        val recentMetrics = if (healthRelated) {
            // Prefer the user's real logged entries (same source as the Reports feature);
            // fall back to the metric snapshots when nothing has been logged yet.
            context.recentLogSummaries.ifEmpty {
                context.metrics.map { "${it.type.name}: ${it.value} ${it.unit} [${it.status.name}]" }
            }
        } else {
            emptyList()
        }
        // Prepend the personalised health context ahead of the mode-specific persona,
        // mirroring the existing single system-instruction pattern. Report insights are
        // not carried on HealthAssistantContext yet, so none are supplied here for now.
        val systemContext = buildSystemContext(
            recentMetrics = recentMetrics,
            recentReportInsights = emptyList(),
        )
        val systemInstruction = systemContext + "\n\n" + buildSystemPrompt(
            mode = mode,
            context = if (healthRelated) context else null,
        )

        try {
            val text = callNvidia(systemInstruction, userMessage, maxTokens = 512)

            val tags = buildReplyTags(mode, context, text)
            AssistantReply(text = text, tags = tags)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("NvidiaService", "NVIDIA FAILED: ${e::class.java.name}: ${e.message}", e)
            AssistantReply(
                text = "⚠️ AI service error: ${e.message ?: "Unknown error"}. " +
                    "Please check your API key and network connection.",
                tags = listOf("error", mode.name.lowercase()),
            )
        }
    }

    /**
     * Analyses an uploaded medical document by sending its extracted text to NVIDIA NIM
     * and returning a plain-language summary for the patient.
     */
    suspend fun analyseUploadedReport(
        extractedText: String,
        fileName: String,
    ): String = withContext(Dispatchers.IO) {
        val prompt = """
            You are Asclepius, a personal AI health assistant.

            The user has uploaded a medical document titled "$fileName".
            Below is the extracted text content from that document:

            ---
            $extractedText
            ---

            Your task:
            1. Identify the type of report (e.g. blood test, lipid panel, thyroid, etc.)
            2. Extract all key values and state whether each is normal, borderline, or abnormal
            3. Give a 2-3 sentence plain-language summary the user can actually understand
            4. Flag anything that needs attention — but do NOT diagnose or prescribe
            5. Keep the tone calm, clear, and supportive

            Respond in 4-6 sentences maximum. No bullet points. No markdown headers.
            Write as if speaking directly to the patient.
        """.trimIndent()

        callNvidia(
            systemPrompt = "You are Asclepius, a calm and supportive personal AI health assistant.",
            userMessage = prompt,
            maxTokens = 1024,
        )
    }

    /**
     * Generates a single short, actionable daily insight from recent logged readings.
     * Returns a friendly fallback string on any failure (never throws).
     */
    suspend fun generateDailyInsight(recentMetrics: List<String>): String = withContext(Dispatchers.IO) {
        val metrics = recentMetrics.joinToString("\n").ifBlank { "No readings logged yet." }
        val prompt = """
            You are Asclepius, a personal health assistant. Based on these recent health readings:
            $metrics
            give ONE short, specific, actionable insight. Respond in exactly 1-2 complete sentences. Do not leave any sentence unfinished. Be direct and personal. No disclaimers.
        """.trimIndent()

        try {
            val raw = callNvidia(
                systemPrompt = "You are Asclepius, a concise and supportive personal health assistant.",
                userMessage = prompt,
                maxTokens = 512,
            ).trim()
            trimToCompleteSentences(raw)?.takeIf { it.isNotBlank() } ?: "Tap to refresh your health insight"
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("NvidiaService", "generateDailyInsight failed: ${e.message}", e)
            "Tap to get your daily health insight"
        }
    }

    /**
     * Guards against truncated model output. Returns the longest prefix of [text] that ends on a
     * complete sentence, or `null` if there is no complete sentence at all — i.e. the whole string
     * has no terminal punctuation (".", "!", "?") and no internal sentence boundary (". ", "! ",
     * "? "), so it was likely cut off mid-generation.
     */
    private fun trimToCompleteSentences(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        // Already ends cleanly — the whole response is complete.
        if (trimmed.last() in charArrayOf('.', '!', '?')) return trimmed

        // Otherwise salvage everything up to the last completed sentence boundary.
        val lastBoundary = maxOf(
            trimmed.lastIndexOf(". "),
            trimmed.lastIndexOf("! "),
            trimmed.lastIndexOf("? "),
        )
        // No boundary anywhere → zero complete sentences.
        if (lastBoundary == -1) return null
        return trimmed.substring(0, lastBoundary + 1)
    }

    /**
     * Generates a structured health summary report for [periodLabel] from the supplied
     * logged metrics and uploaded-report insights.
     */
    suspend fun generateHealthReport(
        periodLabel: String,
        metricLogs: List<String>,
        uploadedReportInsights: List<String>,
    ): GeneratedHealthReport = withContext(Dispatchers.IO) {
        val metricsSection = metricLogs.joinToString("\n")
        val reportsSection = uploadedReportInsights.joinToString("\n")

        val prompt = """
            You are Asclepius, a personal AI health assistant.
            Generate a structured health summary report for the period: $periodLabel.

            LOGGED METRICS:
            $metricsSection

            INSIGHTS FROM UPLOADED REPORTS:
            $reportsSection

            Return ONLY a valid JSON object with this exact structure, no extra text:
            {
              "healthScore": <integer 0-100>,
              "scoreLabel": "<Poor | Fair | Good | Excellent>",
              "metrics": [
                {
                  "name": "<metric name>",
                  "value": "<value with unit>",
                  "status": "<OPTIMAL | STABLE | ELEVATED | ATTENTION>"
                }
              ],
              "keyFindings": [
                "<finding 1>",
                "<finding 2>",
                "<finding 3>"
              ],
              "recommendations": [
                "<recommendation 1>",
                "<recommendation 2>",
                "<recommendation 3>"
              ]
            }

            Rules:
            - healthScore: weighted average based on how many metrics are optimal vs attention
            - keyFindings: max 4 items, flag the most important things first
            - recommendations: max 4 items, actionable and specific, no medical prescriptions
            - All values must be based strictly on the data provided above
            - Do not invent or assume any values not present in the data
        """.trimIndent()

        // Larger token budget than the chat path: the structured JSON response can be long.
        val responseText = callNvidia(
            systemPrompt = "You are Asclepius, a calm and supportive personal AI health assistant.",
            userMessage = prompt,
            maxTokens = 2048,
            jsonResponse = true,
        )
            .let { stripJsonFences(it) }

        try {
            val json = JSONObject(responseText)

            val metrics = json.getJSONArray("metrics").let { arr ->
                List(arr.length()) { i ->
                    val obj = arr.getJSONObject(i)
                    HealthReportMetric(
                        name = obj.getString("name"),
                        value = obj.getString("value"),
                        status = HealthStatus.valueOf(obj.getString("status")),
                    )
                }
            }

            val findings = json.getJSONArray("keyFindings").let { arr ->
                List(arr.length()) { i -> arr.getString(i) }
            }

            val recommendations = json.getJSONArray("recommendations").let { arr ->
                List(arr.length()) { i -> arr.getString(i) }
            }

            GeneratedHealthReport(
                id = UUID.randomUUID().toString(),
                periodLabel = periodLabel,
                generatedAtMillis = System.currentTimeMillis(),
                healthScore = json.getInt("healthScore"),
                scoreLabel = json.getString("scoreLabel"),
                metrics = metrics,
                keyFindings = findings,
                recommendations = recommendations,
            )
        } catch (e: Exception) {
            Log.e("NvidiaService", "generateHealthReport could not parse the JSON response")
            throw IllegalStateException(
                "Asclepius couldn't format the report this time. Please try generating it again.",
            )
        }
    }

    // ── Private backend helpers ──────────────────────────────────────────

    /**
     * Performs a single NVIDIA NIM chat/completions call and returns the assistant message text.
     *
     * The model may return <think>...</think> reasoning blocks before the actual content; these are
     * stripped before returning so downstream parsers receive clean text. Must be called from an IO
     * context. Throws on any non-2xx response or empty body.
     */
    private suspend fun callNvidia(
        systemPrompt: String,
        userMessage: String,
        maxTokens: Int,
        jsonResponse: Boolean = false,
    ): String = withContext(Dispatchers.IO) {
        check(nvidiaApiKey.isNotBlank()) { "Set nvidia.api.key in local.properties and rebuild the app." }
        val body = JSONObject().apply {
            put("model", NVIDIA_MODEL)
            put("messages", JSONArray().apply {
                put(JSONObject().apply {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", userMessage)
                })
            })
            put("max_tokens", maxTokens)
            put("temperature", if (jsonResponse) 0.2 else 0.7)
            put("top_p", 0.95)
            put("chat_template_kwargs", JSONObject().put("enable_thinking", false))
            if (jsonResponse) {
                put("response_format", JSONObject().put("type", "json_object"))
            }
        }.toString()

        val request = Request.Builder()
            .url(NVIDIA_BASE_URL)
            .addHeader("Content-Type", "application/json")
            .addHeader("Authorization", "Bearer $nvidiaApiKey")
            .post(body.toRequestBody(JSON_MEDIA_TYPE))
            .build()

        okHttpClient.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                error("NVIDIA API returned HTTP ${response.code}.")
            }
            val responseBody = response.body?.string() ?: error("NVIDIA API returned an empty response.")

            // Strip any <think>...</think> reasoning blocks before returning clean text.
            val raw = JSONObject(responseBody)
                .getJSONArray("choices")
                .getJSONObject(0)
                .getJSONObject("message")
                .getString("content")

            raw.replace(Regex("<think>[\\s\\S]*?</think>"), "").trim()
                .ifBlank { error("NVIDIA API returned an empty reply.") }
        }
    }

    /** Strips ```json fences the model sometimes wraps structured output in. */
    private fun stripJsonFences(text: String): String = text.trim()
        .removePrefix("```json")
        .removePrefix("```")
        .removeSuffix("```")
        .trim()

    private fun isHealthRelatedQuery(userMessage: String): Boolean {
        val healthKeywords = listOf(
            "glucose", "blood", "sugar", "insulin", "heart", "rate", "bpm",
            "sleep", "stress", "mood", "anxiety", "depression", "tired",
            "fatigue", "diet", "exercise", "medication", "medicine", "pain",
            "symptom", "health", "reading", "level", "score", "metric",
            "wearable", "steps", "activity", "oxygen", "spo2", "weight",
            "diabetes", "hypertension", "pressure", "cholesterol", "calories"
        )
        return healthKeywords.any { userMessage.lowercase().contains(it) }
    }

    /**
     * Builds a personalised system prompt from recent metric logs and uploaded-report
     * insights. Prepended ahead of the mode-specific persona in [generateReply].
     */
    fun buildSystemContext(
        recentMetrics: List<String>,
        recentReportInsights: List<String>,
        userName: String = "the user",
    ): String {
        val metricsSection = if (recentMetrics.isEmpty())
            "No metrics logged yet."
        else
            recentMetrics.takeLast(10).joinToString("\n")

        val reportsSection = if (recentReportInsights.isEmpty())
            "No reports uploaded yet."
        else
            recentReportInsights.takeLast(5).joinToString("\n")

        return """
            You are Asclepius, a personal AI health companion for $userName.
            You are knowledgeable, calm, and supportive — never alarmist.
            You do not diagnose or prescribe medication.
            Always recommend consulting a doctor for clinical decisions.

            RECENT HEALTH METRICS (most recent first):
            $metricsSection

            INSIGHTS FROM UPLOADED REPORTS:
            $reportsSection

            Use this context to answer questions accurately and personally.
            If the user asks about something not in the data, say so honestly.
            Keep responses concise — 3 to 5 sentences unless detail is requested.
        """.trimIndent()
    }

    private fun buildSystemPrompt(mode: AiCareMode, context: HealthAssistantContext?): String {
        val contextBlock = if (context != null) {
            buildString {
                appendLine("=== PATIENT CONTEXT ===")
                context.metrics.forEach { metric ->
                    appendLine("- ${metric.type.name}: ${metric.value} ${metric.unit} [${metric.status.name}]")
                }
                context.sleepSummary?.let {
                    appendLine("- Sleep: ${it.durationHours}h, efficiency ${it.efficiencyPercent}%")
                }
                context.latestMoodLog?.let {
                    appendLine("- Mood: ${it.moodScore}/100, stress ${it.stressScore}/100")
                    if (it.journal.isNotBlank()) appendLine("  Journal: \"${it.journal}\"")
                }
                appendLine("- Connected devices: ${context.connectedDeviceCount}")
            }
        } else {
            ""
        }

        return when (mode) {
            AiCareMode.ENDOCRINE -> """
                |You are an expert endocrinology health assistant in a personal health app called Asclepius.
                |Your role:
                |• For health questions: analyse the patient's data and give evidence-informed guidance.
                |• For casual conversation: respond naturally and warmly like a friendly assistant.
                |• Never diagnose. For clinical decisions always recommend professional consultation.
                |• Keep responses concise — 2-3 paragraphs max for health topics, 1-2 sentences for casual chat.
                |$contextBlock
            """.trimMargin()

            AiCareMode.MENTAL_WELLNESS -> """
                |You are a supportive mental-wellness companion in a health app called Asclepius.
                |Your role:
                |• For emotional or mental health topics: offer empathetic CBT and mindfulness support.
                |• For casual conversation: respond warmly and naturally — no clinical language needed.
                |• If distress seems acute, gently suggest professional support.
                |• Keep responses concise — warm and human, not clinical.
                |$contextBlock
            """.trimMargin()
        }
    }

    private fun buildReplyTags(
        mode: AiCareMode,
        context: HealthAssistantContext,
        responseText: String,
    ): List<String> = buildList {
        add(if (mode == AiCareMode.ENDOCRINE) "endocrine" else "mental-wellness")
        add("nvidia")

        context.sleepSummary?.let {
            if (it.durationHours < 6.5f) add("poor-sleep")
        }
        context.metrics.firstOrNull {
            it.type == com.health.companion.core.model.HealthMetricType.SYMPTOMS &&
                it.status != com.health.companion.core.model.HealthStatus.STABLE &&
                it.status != com.health.companion.core.model.HealthStatus.OPTIMAL
        }?.let { add("stress-elevated") }

        context.metrics.firstOrNull {
            it.type == com.health.companion.core.model.HealthMetricType.BLOOD_GLUCOSE &&
                it.status == com.health.companion.core.model.HealthStatus.ATTENTION
        }?.let { add("glucose-alert") }

        if (responseText.contains("professional", ignoreCase = true) ||
            responseText.contains("clinician", ignoreCase = true)
        ) {
            add("escalation-suggested")
        }
    }

    companion object {
        private const val NVIDIA_BASE_URL = "https://integrate.api.nvidia.com/v1/chat/completions"
        private const val NVIDIA_MODEL = "nvidia/nemotron-3.5-lightning-30b-a3b"
        private val JSON_MEDIA_TYPE = "application/json".toMediaType()
    }
}

private object Log {
    fun e(tag: String, msg: String) { System.err.println("E/$tag: $msg") }
    fun e(tag: String, msg: String, t: Throwable) { System.err.println("E/$tag: $msg"); t.printStackTrace() }
}
