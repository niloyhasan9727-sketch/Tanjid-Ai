package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SoulConfig(
    @DocumentId val id: String = "",
    val userId: String = "",
    val assistantName: String = "Tanjid AI",
    val voiceName: String = "Fenrir",
    val languageMode: String = "AUTO",
    val personaDirective: String = "Tactical, bilingual (Bengali & English), proactive, and concise.",
    val customInstructions: String = "",
    val videoFps: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fact: String = "",
    val category: String = "PREFERENCE",
    val source: String = "MANUAL",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "USER",
    val content: String = "",
    val inputMode: String = "TEXT",
    val actionName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String? = null,
    val completed: Boolean = false,
    val priority: String = "NORMAL",
    val dueLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class HeadlineItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val summary: String = "",
    val category: String = "AI",
    val dateKey: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class OrbPhase {
    STANDBY,
    CONNECTING,
    LISTENING,
    THINKING,
    SPEAKING,
    ERROR,
}

data class LiveSessionStatus(
    val phase: OrbPhase = OrbPhase.STANDBY,
    val audioAmplitude: Float = 0f,
    val cameraActive: Boolean = false,
    val screenShareActive: Boolean = false,
    val liveInputTranscript: String = "",
    val liveOutputTranscript: String = "",
    val lastActionBanner: String? = null,
    val errorMessage: String? = null,
)

data class AppFunctionInfo(
    val id: String,
    val name: String,
    val description: String,
    val sampleCommand: String,
)

object SoulOptions {
    val availableVoices = listOf(
        "Fenrir" to "Excitable · Male",
        "Puck" to "Upbeat · Male",
        "Kore" to "Firm · Female",
        "Aoede" to "Breezy · Female",
        "Zephyr" to "Bright · Female",
        "Charon" to "Informative · Male",
        "Orus" to "Firm · Male",
        "Sulafat" to "Warm · Female",
    )

    val languageModes = listOf(
        "AUTO" to "Auto (বাংলা + English)",
        "BN" to "বাংলা (Bengali Priority)",
        "EN" to "English Priority",
    )

    val memoryCategories = listOf("PREFERENCE", "PERSONAL", "WORK", "CONTEXT")
    val taskPriorities = listOf("HIGH", "NORMAL", "LOW")
}
