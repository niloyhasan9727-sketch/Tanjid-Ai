package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.HeadlineItem
import com.example.data.model.MemoryItem
import com.example.data.model.SoulConfig
import com.example.data.model.SoulOptions
import com.example.data.model.TaskItem
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TanjidRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    suspend fun ensureUserProfileAndSoul(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        val profilePath = "users/$uid"
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid) { "Signed-in user mismatch." }

            val profileSnap = userDoc(uid).get().await()
            val displayName = user.displayName?.takeIf { it.isNotBlank() }?.take(120) ?: "Tanjid Operator"
            val email = user.email?.take(254) ?: ""
            val photoUrl = user.photoUrl?.toString()?.take(1000)

            if (!profileSnap.exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", displayName)
                    put("email", email)
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userDoc(uid).set(payload).await()
            } else {
                val updatePayload = buildMap<String, Any> {
                    put("displayName", displayName)
                    put("email", email)
                    if (!photoUrl.isNullOrBlank()) put("photoUrl", photoUrl)
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userDoc(uid).update(updatePayload).await()
            }

            val soulRef = userDoc(uid).collection("settings").document(SOUL_DOC_ID)
            val soulSnap = soulRef.get().await()
            if (!soulSnap.exists()) {
                val defaultSoul = mapOf(
                    "userId" to uid,
                    "assistantName" to "Tanjid AI",
                    "voiceName" to "Fenrir",
                    "languageMode" to "AUTO",
                    "personaDirective" to "Tactical, bilingual (Bengali & English), proactive, and concise.",
                    "customInstructions" to "",
                    "videoFps" to 1L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                soulRef.set(defaultSoul).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, profilePath)
            Result.failure(e)
        }
    }

    fun observeSoul(userId: String): Flow<SoulConfig> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/settings/$SOUL_DOC_ID"
        emitAll(
            userDoc(uid).collection("settings").document(SOUL_DOC_ID)
                .snapshots()
                .map { snap ->
                    snap.toObject(
                        SoulConfig::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    ) ?: SoulConfig(id = SOUL_DOC_ID, userId = uid)
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun updateSoul(
        userId: String,
        assistantName: String,
        voiceName: String,
        languageMode: String,
        personaDirective: String,
        customInstructions: String,
        videoFps: Long,
    ): Result<Unit> {
        val path = "users/$userId/settings/$SOUL_DOC_ID"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user changed; refusing cross-user write." }
            val cleanName = assistantName.trim().ifBlank { "Tanjid AI" }.take(60)
            val cleanVoice = if (SoulOptions.availableVoices.any { it.first == voiceName }) voiceName else "Fenrir"
            val cleanLang = if (SoulOptions.languageModes.any { it.first == languageMode }) languageMode else "AUTO"
            val cleanDirective = personaDirective.trim().ifBlank { "Helpful bilingual AI." }.take(500)
            val cleanCustom = customInstructions.trim().take(1500)
            val cleanFps = videoFps.coerceIn(1L, 2L)

            val docRef = userDoc(uid).collection("settings").document(SOUL_DOC_ID)
            val exists = docRef.get().await().exists()
            if (exists) {
                docRef.update(
                    mapOf(
                        "assistantName" to cleanName,
                        "voiceName" to cleanVoice,
                        "languageMode" to cleanLang,
                        "personaDirective" to cleanDirective,
                        "customInstructions" to cleanCustom,
                        "videoFps" to cleanFps,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "assistantName" to cleanName,
                        "voiceName" to cleanVoice,
                        "languageMode" to cleanLang,
                        "personaDirective" to cleanDirective,
                        "customInstructions" to cleanCustom,
                        "videoFps" to cleanFps,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeMemories(userId: String): Flow<List<MemoryItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        MemoryItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addMemory(
        userId: String,
        fact: String,
        category: String = "PREFERENCE",
        source: String = "MANUAL",
    ): Result<Unit> {
        var docPath = "users/$userId/memories"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanFact = fact.trim().take(500)
            require(cleanFact.isNotEmpty()) { "Memory fact cannot be empty." }
            val cleanCategory = if (category in SoulOptions.memoryCategories) category else "PREFERENCE"
            val cleanSource = if (source in listOf("MANUAL", "VOICE", "CHAT")) source else "MANUAL"

            val docRef = userDoc(uid).collection("memories").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "fact" to cleanFact,
                    "category" to cleanCategory,
                    "source" to cleanSource,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMemory(
        userId: String,
        memoryId: String,
        fact: String,
        category: String,
    ): Result<Unit> {
        val docPath = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(memoryId.isNotBlank()) { "Memory ID must not be blank." }
            val cleanFact = fact.trim().take(500)
            require(cleanFact.isNotEmpty()) { "Memory fact cannot be empty." }
            val cleanCategory = if (category in SoulOptions.memoryCategories) category else "PREFERENCE"

            userDoc(uid).collection("memories").document(memoryId).update(
                mapOf(
                    "fact" to cleanFact,
                    "category" to cleanCategory,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val docPath = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(memoryId.isNotBlank()) { "Memory ID must not be blank." }
            userDoc(uid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/messages"
        emitAll(
            userDoc(uid).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .limitToLast(150)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addMessage(
        userId: String,
        role: String,
        content: String,
        inputMode: String,
        actionName: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanContent = content.trim().take(8000)
            require(cleanContent.isNotEmpty()) { "Message content cannot be empty." }
            val cleanRole = if (role in listOf("USER", "ASSISTANT", "ACTION")) role else "USER"
            val cleanMode = if (inputMode in listOf("TEXT", "VOICE", "VISION", "SYSTEM")) inputMode else "TEXT"
            val cleanAction = actionName?.trim()?.take(120)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("messages").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("role", cleanRole)
                put("content", cleanContent)
                put("inputMode", cleanMode)
                if (cleanAction != null) put("actionName", cleanAction)
                put("createdAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearMessages(userId: String): Result<Unit> {
        val path = "users/$userId/messages"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val docs = userDoc(uid).collection("messages").get().await()
            val batch = db.batch()
            docs.documents.forEach { batch.delete(it.reference) }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeTasks(userId: String): Flow<List<TaskItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        TaskItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun addTask(
        userId: String,
        title: String,
        priority: String = "NORMAL",
        dueLabel: String? = null,
        notes: String? = null,
    ): Result<Unit> {
        var docPath = "users/$userId/tasks"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val cleanTitle = title.trim().take(200)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
            val cleanPriority = if (priority in SoulOptions.taskPriorities) priority else "NORMAL"
            val cleanDue = dueLabel?.trim()?.take(80)?.takeIf { it.isNotEmpty() }
            val cleanNotes = notes?.trim()?.take(1000)?.takeIf { it.isNotEmpty() }

            val docRef = userDoc(uid).collection("tasks").document()
            docPath = docRef.path
            val payload = buildMap<String, Any> {
                put("userId", uid)
                put("title", cleanTitle)
                if (cleanNotes != null) put("notes", cleanNotes)
                put("completed", false)
                put("priority", cleanPriority)
                if (cleanDue != null) put("dueLabel", cleanDue)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(
        userId: String,
        taskId: String,
        completed: Boolean,
    ): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            userDoc(uid).collection("tasks").document(taskId).update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val docPath = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            require(taskId.isNotBlank()) { "Task ID must not be blank." }
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeHeadlines(userId: String): Flow<List<HeadlineItem>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch." }
        val path = "users/$uid/headlines"
        emitAll(
            userDoc(uid).collection("headlines")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .snapshots()
                .map { snap ->
                    snap.toObjects(
                        HeadlineItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .catch { error ->
                    unwrapAndLog(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun replaceHeadlines(
        userId: String,
        items: List<HeadlineItem>,
    ): Result<Unit> {
        val path = "users/$userId/headlines"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Signed-in user mismatch." }
            val existing = userDoc(uid).collection("headlines").get().await()
            val batch = db.batch()
            existing.documents.forEach { batch.delete(it.reference) }
            items.take(5).forEach { item ->
                val ref = userDoc(uid).collection("headlines").document()
                batch.set(
                    ref,
                    mapOf(
                        "userId" to uid,
                        "title" to item.title.trim().ifBlank { "Briefing" }.take(200),
                        "summary" to item.summary.trim().ifBlank { "Ready" }.take(600),
                        "category" to item.category.trim().ifBlank { "AI" }.take(40),
                        "dateKey" to item.dateKey.trim().ifBlank { "today" }.take(20),
                        "createdAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun getSnapshotMemories(userId: String): List<MemoryItem> {
        return try {
            val uid = requireUserId()
            if (uid != userId) return emptyList()
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .limit(20)
                .get()
                .await()
                .toObjects(MemoryItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users/$userId/memories")
            emptyList()
        }
    }

    private fun unwrapAndLog(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String,
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }

    companion object {
        const val SOUL_DOC_ID = "soul"
    }
}
