package com.example.data

import android.content.Context
import com.example.R
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.example.model.AutomationDomain
import com.example.model.AutomationItem
import com.example.model.AutomationStatus
import com.example.model.AutomationTask
import com.example.model.CommandLog
import com.example.model.CommandProcessor
import com.example.model.CommandSource
import com.example.model.MemoryCategory
import com.example.model.MemoryEntry
import com.example.model.TaskCategory
import com.example.model.UserProfile
import com.example.model.VoicePersona
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class UltronRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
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

    // --- REALTIME OBSERVATION FLOWS ---

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId"
        emitAll(
            userDoc(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeTasks(userId: String): Flow<List<AutomationTask>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/tasks"
        emitAll(
            userDoc(userId).collection("tasks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AutomationTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeMemories(userId: String): Flow<List<MemoryEntry>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/memories"
        emitAll(
            userDoc(userId).collection("memories")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MemoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeAutomations(userId: String): Flow<List<AutomationItem>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/automations"
        emitAll(
            userDoc(userId).collection("automations")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AutomationItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCommandLogs(userId: String): Flow<List<CommandLog>> = flow {
        require(userId.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$userId/commandLogs"
        emitAll(
            userDoc(userId).collection("commandLogs")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CommandLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        op: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }

    // --- USER PROFILE MUTATIONS ---

    suspend fun ensureUserProfileExists(displayName: String): Result<Unit> {
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val docRef = userDoc(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Commander" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "channelName" to "",
                    "niche" to "",
                    "uploadSchedule" to "",
                    "stylePreference" to "",
                    "voicePersona" to VoicePersona.JATIN.id,
                    "voicePitch" to VoicePersona.JATIN.defaultPitch.toDouble(),
                    "voiceRate" to VoicePersona.JATIN.defaultRate.toDouble(),
                    "memoryEnabled" to true,
                    "voiceReplyEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfileIdentity(
        displayName: String,
        channelName: String,
        niche: String,
        uploadSchedule: String,
        stylePreference: String
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val safeName = displayName.trim().ifBlank { "Commander" }.take(80)
            userDoc(uid).update(
                mapOf(
                    "displayName" to safeName,
                    "channelName" to channelName.trim().take(80),
                    "niche" to niche.trim().take(120),
                    "uploadSchedule" to uploadSchedule.trim().take(100),
                    "stylePreference" to stylePreference.trim().take(160),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateVoiceSettings(
        persona: VoicePersona,
        pitch: Float,
        rate: Float,
        voiceReplyEnabled: Boolean
    ): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            val clampedPitch = pitch.coerceIn(0.5f, 2.0f).toDouble()
            val clampedRate = rate.coerceIn(0.5f, 2.0f).toDouble()
            userDoc(uid).update(
                mapOf(
                    "voicePersona" to persona.id,
                    "voicePitch" to clampedPitch,
                    "voiceRate" to clampedRate,
                    "voiceReplyEnabled" to voiceReplyEnabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setMemoryEnabled(enabled: Boolean): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            userDoc(uid).update(
                mapOf(
                    "memoryEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun setVoiceReplyEnabled(enabled: Boolean): Result<Unit> {
        var path = "users/unknown"
        return try {
            val uid = requireUserId()
            path = "users/$uid"
            userDoc(uid).update(
                mapOf(
                    "voiceReplyEnabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- TASKS MUTATIONS ---

    suspend fun addTask(
        title: String,
        category: TaskCategory,
        autoTrigger: String = ""
    ): Result<Unit> {
        var path = "users/unknown/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Task title cannot be empty." }
            val docRef = userDoc(uid).collection("tasks").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "title" to cleanTitle,
                    "category" to category.id,
                    "completed" to false,
                    "autoTrigger" to autoTrigger.trim().take(100),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTaskCompleted(taskId: String, completed: Boolean): Result<Unit> {
        var path = "users/unknown/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID required" }
            val docRef = userDoc(uid).collection("tasks").document(taskId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/unknown/tasks/$taskId"
        return try {
            val uid = requireUserId()
            require(taskId.isNotBlank()) { "Task ID required" }
            val docRef = userDoc(uid).collection("tasks").document(taskId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- LONG-TERM MEMORY MUTATIONS ---

    suspend fun addMemory(
        label: String,
        factValue: String,
        category: MemoryCategory
    ): Result<Unit> {
        var path = "users/unknown/memories"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().take(60)
            val cleanVal = factValue.trim().take(300)
            require(cleanLabel.isNotEmpty() && cleanVal.isNotEmpty()) {
                "Memory label and value are required."
            }
            val docRef = userDoc(uid).collection("memories").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "label" to cleanLabel,
                    "factValue" to cleanVal,
                    "category" to category.id,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var path = "users/unknown/memories/$memoryId"
        return try {
            val uid = requireUserId()
            require(memoryId.isNotBlank()) { "Memory ID required" }
            val docRef = userDoc(uid).collection("memories").document(memoryId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AUTOMATIONS MUTATIONS (YOUTUBE / HOME / SOCIAL / MEETING) ---

    suspend fun addAutomation(
        domain: AutomationDomain,
        title: String,
        subtitle: String,
        body: String,
        status: AutomationStatus,
        scheduleLabel: String,
        platform: String
    ): Result<Unit> {
        var path = "users/unknown/automations"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(160)
            require(cleanTitle.isNotEmpty()) { "Title cannot be empty." }
            val docRef = userDoc(uid).collection("automations").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "domain" to domain.id,
                    "title" to cleanTitle,
                    "subtitle" to subtitle.trim().take(240),
                    "body" to body.trim().take(2000),
                    "status" to status.id,
                    "scheduleLabel" to scheduleLabel.trim().take(80),
                    "platform" to platform.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAutomationStatus(
        itemId: String,
        status: AutomationStatus
    ): Result<Unit> {
        var path = "users/unknown/automations/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID required" }
            val docRef = userDoc(uid).collection("automations").document(itemId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteAutomation(itemId: String): Result<Unit> {
        var path = "users/unknown/automations/$itemId"
        return try {
            val uid = requireUserId()
            require(itemId.isNotBlank()) { "Item ID required" }
            val docRef = userDoc(uid).collection("automations").document(itemId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- COMMAND LOGS (APPEND-ONLY) ---

    suspend fun logCommand(
        prompt: String,
        reply: String,
        source: CommandSource,
        processor: CommandProcessor,
        actionTaken: String = "",
        targetApp: String = ""
    ): Result<Unit> {
        var path = "users/unknown/commandLogs"
        return try {
            val uid = requireUserId()
            val cleanPrompt = prompt.trim().take(500).ifBlank { "Voice Command" }
            val cleanReply = reply.trim().take(2000).ifBlank { "Executed." }
            val docRef = userDoc(uid).collection("commandLogs").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "prompt" to cleanPrompt,
                    "reply" to cleanReply,
                    "source" to source.id,
                    "processor" to processor.id,
                    "actionTaken" to actionTaken.trim().take(160),
                    "targetApp" to targetApp.trim().take(40),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCommandLog(logId: String): Result<Unit> {
        var path = "users/unknown/commandLogs/$logId"
        return try {
            val uid = requireUserId()
            require(logId.isNotBlank()) { "Log ID required" }
            val docRef = userDoc(uid).collection("commandLogs").document(logId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Explicit opt-in "Ultron Starter Kit" action triggered by the user to quickly configure
     * the canonical Ultron directives & home/YouTube/social workflows shown in the reference guide.
     */
    suspend fun installUltronStarterKit(): Result<Unit> {
        return try {
            requireUserId()
            addTask("Manage YouTube channel uploads, hooks & comment drafts", TaskCategory.YOUTUBE, "Tue & Fri • 7:00 PM")
            addTask("Attend meetings & capture live action notes", TaskCategory.MEETINGS, "On calendar invite")
            addTask("Screen incoming calls & log follow-up details", TaskCategory.MEETINGS, "Voice command")
            addTask("Run pre-market stock analysis & sentiment summary", TaskCategory.TRADING, "Weekdays • 8:30 AM")
            addTask("Deliver daily morning voice briefing", TaskCategory.PERSONAL, "Daily • 7:30 AM")
            addTask("Control Studio Lights & Recording Mode scene", TaskCategory.HOME, "Say: Studio Mode")

            addAutomation(
                domain = AutomationDomain.HOME,
                title = "Studio Key Light",
                subtitle = "Main recording desk illumination",
                body = "Voice phrase: Turn on Studio Key Light",
                status = AutomationStatus.ACTIVE,
                scheduleLabel = "Manual / Voice",
                platform = "Studio Room"
            )
            addAutomation(
                domain = AutomationDomain.HOME,
                title = "Recording Mode Scene",
                subtitle = "Studio lights ON + DND alert + mic ready",
                body = "Activates recording lighting and silences interruptions.",
                status = AutomationStatus.INACTIVE,
                scheduleLabel = "Scene Trigger",
                platform = "Smart Home"
            )
            addAutomation(
                domain = AutomationDomain.HOME,
                title = "Night Shutdown Routine",
                subtitle = "Dim lights, set 7:00 AM alarm, prep morning brief",
                body = "Voice phrase: Run Night Shutdown",
                status = AutomationStatus.INACTIVE,
                scheduleLabel = "11:00 PM",
                platform = "Whole Home"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
