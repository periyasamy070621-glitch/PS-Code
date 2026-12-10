package com.example.data

import android.util.Log
import com.example.model.AiChatMessage
import com.example.model.AiRole
import com.example.model.CodeLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val AI_TAG = "CodeStudioAiRepo"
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

class AiAssistantRepository {
    private val sharedSystemInstruction = content {
        text(
            "You are PS Code AI, a senior software engineer inside a mobile VS Code-inspired IDE. " +
                "Provide concise, accurate, beginner-friendly coding help. Whenever you write, fix, optimize, or convert code, " +
                "put the complete runnable code in a single fenced markdown code block (e.g. ```python ... ```) so the user can tap 'Apply to Editor'."
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sharedSystemInstruction
        )

    private val primaryModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel: GenerativeModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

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

    fun streamAssist(
        promptText: String,
        activeFileName: String?,
        activeLanguage: CodeLanguage?,
        activeCode: String?,
        lastError: String?,
        history: List<AiChatMessage>
    ): Flow<String> = flow {
        val contextPrompt = buildString {
            if (!activeFileName.isNullOrBlank()) {
                appendLine("Active file: $activeFileName (${activeLanguage?.displayName ?: "Text"})")
            }
            if (!activeCode.isNullOrBlank()) {
                appendLine("Current file content:")
                appendLine("```${activeLanguage?.sandboxName ?: ""}")
                appendLine(activeCode.take(12_000))
                appendLine("```")
            }
            if (!lastError.isNullOrBlank()) {
                appendLine("Recent console error:")
                appendLine(lastError.take(1_500))
            }
            appendLine()
            append("User request: ")
            append(promptText)
        }

        val validHistory = buildList {
            var expectedRole = AiRole.USER
            for (msg in history.filter { !it.isError && it.text.isNotBlank() }) {
                if (msg.role == expectedRole) {
                    add(msg)
                    expectedRole = if (expectedRole == AiRole.USER) AiRole.ASSISTANT else AiRole.USER
                }
            }
            if (isNotEmpty() && last().role == AiRole.USER) {
                removeAt(lastIndex)
            }
        }.takeLast(8)

        val chatHistory = validHistory.map { msg ->
            content(if (msg.role == AiRole.USER) "user" else "model") {
                text(msg.text)
            }
        }

        suspend fun streamFromModel(model: GenerativeModel, timeoutMs: Long) {
            withTimeout(timeoutMs) {
                val accumulated = StringBuilder()
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(contextPrompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Gemini returned an empty response.")
                }
            }
        }

        try {
            streamFromModel(primaryModel, PRIMARY_TIMEOUT_MS)
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(AI_TAG, "Primary model timed out; failing over to flash-lite", e)
            streamFromModel(fallbackModel, FALLBACK_TIMEOUT_MS)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(AI_TAG, "Primary model hit transient error; failing over to flash-lite", e)
            streamFromModel(fallbackModel, FALLBACK_TIMEOUT_MS)
        }
    }

    companion object {
        fun extractFirstCodeBlock(markdown: String): String? {
            val regex = Regex("```[a-zA-Z0-9_+\\-]*\\s*\\n([\\s\\S]*?)```")
            return regex.find(markdown)?.groupValues?.getOrNull(1)?.trimEnd()
        }
    }
}
