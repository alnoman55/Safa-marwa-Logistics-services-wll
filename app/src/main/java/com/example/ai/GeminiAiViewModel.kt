package com.example.ai

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.util.UUID

private const val TAG = "GeminiAiViewModel"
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

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val isStreaming: Boolean = false,
)

sealed interface AiResponseState {
    data object Idle : AiResponseState
    data object Loading : AiResponseState
    data class Streaming(val text: String) : AiResponseState
    data class Success(val text: String) : AiResponseState
    data class Error(val message: String) : AiResponseState
}

class GeminiAiViewModel : ViewModel() {

    private val sharedSystemInstruction: Content by lazy {
        content {
            text(
                "You are the built-in logistics and payroll assistant for Safa Marwa Logistics Services W.L.L. " +
                    "Help admins and couriers understand daily orders, gross salary, salary advances, and net salary " +
                    "(Net Salary = Salary - Salary Advance). " +
                    "Be concise, clear, accurate, and friendly. Use the provided live snapshot data when answering " +
                    "numeric questions, and never invent records that are not in the snapshot. " +
                    "Respond in the same language the user writes in (English, Bengali, Arabic, or others)."
            )
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                maxOutputTokens = 2048
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen defaults to HIGH thinking and rejects MINIMAL with HTTP 400; LOW keeps latency low.
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val conversationHistory = mutableListOf<Content>()

    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _responseState = MutableStateFlow<AiResponseState>(AiResponseState.Idle)
    val responseState: StateFlow<AiResponseState> = _responseState.asStateFlow()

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
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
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
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    fun sendMessage(userText: String, liveContextSnapshot: String) {
        val trimmed = userText.trim()
        if (trimmed.isEmpty()) return
        if (_responseState.value is AiResponseState.Loading || _responseState.value is AiResponseState.Streaming) {
            return
        }

        val userMsg = AiChatMessage(isUser = true, text = trimmed)
        val assistantMsgId = UUID.randomUUID().toString()
        _messages.update { it + userMsg }
        _responseState.value = AiResponseState.Loading

        val promptWithContext = buildString {
            if (liveContextSnapshot.isNotBlank()) {
                appendLine("Live App Data Snapshot (use this for accurate answers):")
                appendLine(liveContextSnapshot)
                appendLine()
            }
            append("User question: ")
            append(trimmed)
        }

        viewModelScope.launch {
            try {
                val replyText = runWithFallback { model ->
                    _responseState.value = AiResponseState.Loading
                    val accumulated = StringBuilder()
                    var placeholderAdded = false

                    val chat = model.startChat(history = conversationHistory.toList())
                    chat.sendMessageStream(promptWithContext).collect { chunk ->
                        val delta = chunk.text
                        if (!delta.isNullOrEmpty()) {
                            accumulated.append(delta)
                            val partial = accumulated.toString()
                            _responseState.value = AiResponseState.Streaming(partial)
                            if (!placeholderAdded) {
                                placeholderAdded = true
                                _messages.update {
                                    it + AiChatMessage(
                                        id = assistantMsgId,
                                        isUser = false,
                                        text = partial,
                                        isStreaming = true
                                    )
                                }
                            } else {
                                _messages.update { list ->
                                    list.map { msg ->
                                        if (msg.id == assistantMsgId) {
                                            msg.copy(text = partial, isStreaming = true)
                                        } else {
                                            msg
                                        }
                                    }
                                }
                            }
                        }
                    }
                    accumulated.toString()
                }

                if (replyText.isNotBlank()) {
                    conversationHistory.add(content("user") { text(trimmed) })
                    conversationHistory.add(content("model") { text(replyText) })
                    _messages.update { list ->
                        val exists = list.any { it.id == assistantMsgId }
                        if (exists) {
                            list.map { msg ->
                                if (msg.id == assistantMsgId) {
                                    msg.copy(text = replyText, isStreaming = false)
                                } else {
                                    msg
                                }
                            }
                        } else {
                            list + AiChatMessage(
                                id = assistantMsgId,
                                isUser = false,
                                text = replyText,
                                isStreaming = false
                            )
                        }
                    }
                    _responseState.value = AiResponseState.Success(replyText)
                } else {
                    _responseState.value = AiResponseState.Error("Gemini returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI generation timed out after fallback attempt", e)
                _messages.update { list -> list.filterNot { it.id == assistantMsgId } }
                _responseState.value = AiResponseState.Error("Request timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Firebase AI generation failed", e)
                _messages.update { list -> list.filterNot { it.id == assistantMsgId } }
                _responseState.value = AiResponseState.Error(
                    e.localizedMessage ?: "Unable to reach Gemini right now. Please try again."
                )
            }
        }
    }

    fun clearConversation() {
        conversationHistory.clear()
        _messages.value = emptyList()
        _responseState.value = AiResponseState.Idle
    }

    fun dismissError() {
        if (_responseState.value is AiResponseState.Error) {
            _responseState.value = AiResponseState.Idle
        }
    }
}
