package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.model.DashboardMetrics
import com.example.model.EmployeePerformanceSummary
import com.example.model.FieldTask
import com.example.model.SalesTransaction
import com.example.util.ReportExporter
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiInsightsVM"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiBriefingResult(
    val headline: String,
    val summary: String,
    val topRisks: List<String>,
    val recommendedActions: List<String>
)

sealed interface AiBriefingState {
    data object Idle : AiBriefingState
    data object Loading : AiBriefingState
    data class Success(val briefing: AiBriefingResult) : AiBriefingState
    data class Error(val message: String) : AiBriefingState
}

data class AiChatMessage(
    val id: Long,
    val isFromUser: Boolean,
    val text: String
)

sealed interface AiChatState {
    data object Idle : AiChatState
    data object Loading : AiChatState
    data class Streaming(val partialText: String) : AiChatState
    data class Error(val message: String) : AiChatState
}

class AiInsightsViewModel : ViewModel() {

    private val systemPrompt = content {
        text(
            "You are an operations intelligence assistant for RP BOY ADMIN, an Airtel Distributor Office management app. " +
                "Analyze field employee attendance, sales vs. recharge revenue, retailer coverage, and task completion accurately based strictly on the live metrics provided. " +
                "Keep answers concise, executive, and actionable in plain language with INR currency formatting."
        )
    }

    private val briefingSchema = Schema.obj(
        properties = mapOf(
            "headline" to Schema.string(description = "One-line executive summary headline"),
            "summary" to Schema.string(description = "2-3 sentence overview of distributor performance today"),
            "topRisks" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 operational risks or gaps (e.g., inactive staff, pending tasks, low recharge)"
            ),
            "recommendedActions" to Schema.array(
                items = Schema.string(),
                description = "Up to 3 concrete actions for the distributor admin today"
            )
        )
    )

    private fun createChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private fun createBriefingModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = briefingSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryChatModel by lazy {
        createChatModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackChatModel by lazy {
        createChatModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val primaryBriefingModel by lazy {
        createBriefingModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackBriefingModel by lazy {
        createBriefingModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val chatHistory = mutableListOf<Content>()

    private val _briefingState = MutableStateFlow<AiBriefingState>(AiBriefingState.Idle)
    val briefingState: StateFlow<AiBriefingState> = _briefingState.asStateFlow()

    private val _chatMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val chatMessages: StateFlow<List<AiChatMessage>> = _chatMessages.asStateFlow()

    private val _chatState = MutableStateFlow<AiChatState>(AiChatState.Idle)
    val chatState: StateFlow<AiChatState> = _chatState.asStateFlow()

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    fun generateExecutiveBriefing(
        metrics: DashboardMetrics,
        summaries: List<EmployeePerformanceSummary>,
        pendingTasks: List<FieldTask>,
        recentTransactions: List<SalesTransaction>
    ) {
        viewModelScope.launch {
            _briefingState.value = AiBriefingState.Loading
            val contextPrompt = buildString {
                appendLine("Generate an executive distributor operations briefing from these live numbers:")
                appendLine(buildSnapshotContext(metrics, summaries, pendingTasks, recentTransactions))
            }
            try {
                val jsonString = runWithFallback(
                    primary = primaryBriefingModel,
                    fallback = fallbackBriefingModel
                ) { model ->
                    val buffer = StringBuilder()
                    model.generateContentStream(contextPrompt).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                        }
                    }
                    buffer.toString()
                }

                if (jsonString.isBlank()) {
                    _briefingState.value = AiBriefingState.Error("Gemini returned an empty briefing.")
                    return@launch
                }

                val json = JSONObject(jsonString)
                val headline = json.optString("headline", "Operations Briefing")
                val summary = json.optString("summary", "")
                val risksArr = json.optJSONArray("topRisks")
                val risks = buildList {
                    if (risksArr != null) {
                        for (i in 0 until risksArr.length()) {
                            add(risksArr.optString(i))
                        }
                    }
                }.filter { it.isNotBlank() }
                val actionsArr = json.optJSONArray("recommendedActions")
                val actions = buildList {
                    if (actionsArr != null) {
                        for (i in 0 until actionsArr.length()) {
                            add(actionsArr.optString(i))
                        }
                    }
                }.filter { it.isNotBlank() }

                _briefingState.value = AiBriefingState.Success(
                    AiBriefingResult(
                        headline = headline,
                        summary = summary,
                        topRisks = risks,
                        recommendedActions = actions
                    )
                )
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Briefing generation timed out after fallback", e)
                _briefingState.value = AiBriefingState.Error("Briefing request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to generate executive briefing", e)
                _briefingState.value = AiBriefingState.Error(
                    e.localizedMessage ?: "Failed to generate AI briefing."
                )
            }
        }
    }

    fun sendChatMessage(
        userPrompt: String,
        metrics: DashboardMetrics,
        summaries: List<EmployeePerformanceSummary>,
        pendingTasks: List<FieldTask>,
        recentTransactions: List<SalesTransaction>
    ) {
        val cleanPrompt = userPrompt.trim()
        if (cleanPrompt.isBlank()) return

        viewModelScope.launch {
            val userMsg = AiChatMessage(
                id = System.nanoTime(),
                isFromUser = true,
                text = cleanPrompt
            )
            _chatMessages.value = _chatMessages.value + userMsg
            _chatState.value = AiChatState.Loading

            val promptWithContext = if (chatHistory.isEmpty()) {
                "Live RP BOY ADMIN Operations Snapshot:\n" +
                    buildSnapshotContext(metrics, summaries, pendingTasks, recentTransactions) +
                    "\nAdmin Question: $cleanPrompt"
            } else {
                cleanPrompt
            }

            try {
                val replyText = runWithFallback(
                    primary = primaryChatModel,
                    fallback = fallbackChatModel
                ) { model ->
                    val chat = model.startChat(history = chatHistory.toList())
                    val buffer = StringBuilder()
                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            buffer.append(delta)
                            _chatState.value = AiChatState.Streaming(buffer.toString())
                        }
                    }
                    buffer.toString()
                }

                if (replyText.isNotBlank()) {
                    chatHistory.add(content("user") { text(promptWithContext) })
                    chatHistory.add(content("model") { text(replyText) })
                    _chatMessages.value = _chatMessages.value + AiChatMessage(
                        id = System.nanoTime(),
                        isFromUser = false,
                        text = replyText
                    )
                    _chatState.value = AiChatState.Idle
                } else {
                    _chatState.value = AiChatState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out after fallback", e)
                _chatState.value = AiChatState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.value = AiChatState.Error(e.localizedMessage ?: "AI request failed.")
            }
        }
    }

    fun clearChat() {
        chatHistory.clear()
        _chatMessages.value = emptyList()
        _chatState.value = AiChatState.Idle
    }

    private fun buildSnapshotContext(
        metrics: DashboardMetrics,
        summaries: List<EmployeePerformanceSummary>,
        pendingTasks: List<FieldTask>,
        recentTransactions: List<SalesTransaction>
    ): String {
        val topPerformers = summaries.take(5).joinToString("; ") {
            "${it.employee.name} (${it.employee.employeeCode}, ${it.employee.territory}): " +
                "Sales ${ReportExporter.formatCurrency(it.totalSales)}, " +
                "Recharge ${ReportExporter.formatCurrency(it.totalRecharge)}, " +
                "Present ${it.presentDays}d, Target ${it.targetAchievementPercent}%"
        }.ifBlank { "No employee performance records yet" }

        val openTasksSummary = pendingTasks.take(5).joinToString("; ") {
            "${it.title} -> ${it.assignedEmployeeName} (${it.priorityEnum.label}, due ${it.dueDateKey})"
        }.ifBlank { "No pending tasks" }

        val recentTxnSummary = recentTransactions.take(5).joinToString("; ") {
            "${it.typeEnum.label} ${ReportExporter.formatCurrency(it.amount)} at ${it.retailerName} by ${it.employeeName} (${it.dateKey})"
        }.ifBlank { "No transactions logged yet" }

        return """
            - Total Employees: ${metrics.totalEmployees} (Active: ${metrics.activeEmployees}, Inactive: ${metrics.inactiveEmployees})
            - Today's Present Count: ${metrics.todayPresentCount}
            - Total Retailers: ${metrics.totalRetailers}
            - Today's Sales: ${ReportExporter.formatCurrency(metrics.todaySales)}
            - Today's Recharge: ${ReportExporter.formatCurrency(metrics.todayRecharge)}
            - Pending Tasks: ${metrics.pendingTasks}
            - Top Employee Summaries: $topPerformers
            - Open Tasks: $openTasksSummary
            - Recent Transactions: $recentTxnSummary
        """.trimIndent()
    }
}
