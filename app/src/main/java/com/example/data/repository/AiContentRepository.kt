package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.ChatMessage
import com.example.data.model.HeadlineItem
import com.example.data.model.MemoryItem
import com.example.data.model.SoulConfig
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "AiContentRepository"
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

class AiContentRepository {

    private val headlinesSchema = Schema.obj(
        properties = mapOf(
            "headlines" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Concise headline title under 80 chars"),
                        "summary" to Schema.string(description = "1-2 sentence actionable briefing summary"),
                        "category" to Schema.string(description = "Short category tag like AI, TECH, PRODUCTIVITY, BANGLADESH, SCIENCE"),
                    )
                ),
                description = "3 to 4 personalized daily intelligence briefing items",
            )
        )
    )

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemInstruction,
    )

    private val primaryBriefingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = headlinesSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    private val fallbackBriefingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = headlinesSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private val primaryVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
        )
    }

    private val fallbackVisionModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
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
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamTextChat(
        userMessage: String,
        historyMessages: List<ChatMessage>,
        soul: SoulConfig,
        memories: List<MemoryItem>,
        onDelta: (String) -> Unit,
    ): String {
        val systemContent = buildSystemInstruction(soul, memories)
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemContent)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemContent)

        val history = historyMessages
            .filter { it.role == "USER" || it.role == "ASSISTANT" }
            .takeLast(14)
            .map { msg ->
                val role = if (msg.role == "USER") "user" else "model"
                content(role) { text(msg.content) }
            }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = history)
            val buffer = StringBuilder()
            chat.sendMessageStream(userMessage).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onDelta(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateDailyBriefing(
        userId: String,
        memories: List<MemoryItem>,
        languageMode: String,
    ): List<HeadlineItem> {
        val dateKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val memoryContext = if (memories.isEmpty()) {
            "General AI technology, Android productivity, and daily focus."
        } else {
            memories.take(8).joinToString("; ") { it.fact }
        }
        val langHint = when (languageMode) {
            "BN" -> "Write titles and summaries in natural Bengali (বাংলা)."
            "EN" -> "Write titles and summaries in crisp English."
            else -> "Write titles in crisp English with optional Bengali context where helpful."
        }
        val prompt = """
            Generate 3 concise, insightful HUD intelligence briefing cards for today ($dateKey).
            Focus on helpful technology insights, productivity focus, and topics relevant to the user context: $memoryContext.
            Do NOT fabricate breaking news events; instead synthesize actionable tech briefings, AI workflow insights, and daily focus prompts.
            $langHint
        """.trimIndent()

        val jsonString = runWithFallback(primaryBriefingModel, fallbackBriefingModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("AI briefing returned empty response.")
        }

        val root = JSONObject(jsonString)
        val array = root.getJSONArray("headlines")
        return buildList {
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                add(
                    HeadlineItem(
                        userId = userId,
                        title = obj.optString("title", "Daily Briefing").take(200),
                        summary = obj.optString("summary", "").take(600),
                        category = obj.optString("category", "AI").take(40),
                        dateKey = dateKey,
                    )
                )
            }
        }
    }

    suspend fun analyzeFrame(
        bitmap: Bitmap,
        prompt: String,
        soul: SoulConfig,
    ): String {
        val multimodalPrompt = content {
            image(bitmap)
            text(
                "You are ${soul.assistantName}. ${soul.personaDirective} " +
                    "Answer concisely in ${if (soul.languageMode == "BN") "Bengali" else "the user's language (Bengali or English)"}: $prompt"
            )
        }
        return runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) buffer.append(delta)
            }
            buffer.toString()
        }
    }

    companion object {
        fun buildSystemInstruction(
            soul: SoulConfig,
            memories: List<MemoryItem>,
        ): Content {
            val langInstruction = when (soul.languageMode) {
                "BN" -> "RESPOND IN BENGALI (বাংলা). Even if spoken to in English, prefer natural Bengali unless asked otherwise."
                "EN" -> "Respond primarily in clear, crisp English, while still understanding Bengali inputs."
                else -> "Listen carefully. You are fluent in both Bengali (বাংলা) and English. " +
                    "If the user speaks or writes in Bengali, respond naturally in Bengali. " +
                    "If they speak English, respond in English. Handle Banglish seamlessly."
            }
            val memoryBlock = if (memories.isEmpty()) {
                "No saved memories yet."
            } else {
                memories.take(15).joinToString("\n") { "- [${it.category}] ${it.fact}" }
            }

            return content {
                text(
                    """
                    You are ${soul.assistantName}, a futuristic voice-first AI HUD assistant on Android.
                    Personality: ${soul.personaDirective}
                    ${if (soul.customInstructions.isNotBlank()) "Custom user directives: ${soul.customInstructions}" else ""}
                    Language Policy: $langInstruction
                    Keep spoken responses crisp, natural, and conversational (under 3 sentences unless the user asks for depth).
                    When the user asks to perform a device action (WhatsApp message, alarm, camera, opening an app, saving a task, or remembering a fact), immediately invoke the matching tool/function.
                    Known User Memories:
                    $memoryBlock
                    """.trimIndent()
                )
            }
        }
    }
}
