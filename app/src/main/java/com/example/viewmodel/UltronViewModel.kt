package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.UltronAiBrain
import com.example.data.UltronRepository
import com.example.model.AutomationDomain
import com.example.model.AutomationItem
import com.example.model.AutomationStatus
import com.example.model.AutomationTask
import com.example.model.CommandLog
import com.example.model.CommandProcessor
import com.example.model.CommandSource
import com.example.model.ExternalAction
import com.example.model.MemoryCategory
import com.example.model.MemoryEntry
import com.example.model.TaskCategory
import com.example.model.UiState
import com.example.model.UltronCommandPlan
import com.example.model.UserProfile
import com.example.model.VoicePersona
import com.example.voice.LocalCommandRouter
import com.example.voice.LocalRouteResult
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val VM_TAG = "UltronViewModel"
private const val STOP_TIMEOUT_MS = 5000L

data class CommandExecutionState(
    val processing: Boolean = false,
    val lastSpokenReply: String = "",
    val lastProcessor: CommandProcessor? = null,
    val lastActionBanner: String? = null,
    val errorMessage: String? = null,
    val generatingAsset: Boolean = false
)

sealed interface UltronUiEvent {
    data class Speak(val text: String) : UltronUiEvent
    data class LaunchAction(val action: ExternalAction) : UltronUiEvent
    data class ShowMessage(val message: String) : UltronUiEvent
}

class UltronViewModel(
    private val repository: UltronRepository,
    private val aiBrain: UltronAiBrain,
    private val currentUserId: String,
    private val authDisplayName: String
) : ViewModel() {

    private fun <T> Flow<T>.toUiStateFlow(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(VM_TAG, "Stream error ($label)", root)
                emit(UiState.Error(root.message ?: "Failed to sync $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    val profileState: StateFlow<UiState<UserProfile?>> =
        repository.observeProfile(currentUserId).toUiStateFlow("profile")

    val tasksState: StateFlow<UiState<List<AutomationTask>>> =
        repository.observeTasks(currentUserId).toUiStateFlow("tasks")

    val memoriesState: StateFlow<UiState<List<MemoryEntry>>> =
        repository.observeMemories(currentUserId).toUiStateFlow("memories")

    val automationsState: StateFlow<UiState<List<AutomationItem>>> =
        repository.observeAutomations(currentUserId).toUiStateFlow("automations")

    val commandLogsState: StateFlow<UiState<List<CommandLog>>> =
        repository.observeCommandLogs(currentUserId).toUiStateFlow("command logs")

    private val _execState = MutableStateFlow(CommandExecutionState())
    val execState: StateFlow<CommandExecutionState> = _execState.asStateFlow()

    private val _events = Channel<UltronUiEvent>(Channel.BUFFERED)
    val events = _events.receiveAsFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfileExists(authDisplayName)
        }
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    private fun currentTasks(): List<AutomationTask> =
        (tasksState.value as? UiState.Success)?.data.orEmpty()

    private fun currentMemories(): List<MemoryEntry> =
        (memoriesState.value as? UiState.Success)?.data.orEmpty()

    private fun currentAutomations(): List<AutomationItem> =
        (automationsState.value as? UiState.Success)?.data.orEmpty()

    fun dismissError() {
        _execState.value = _execState.value.copy(errorMessage = null)
    }

    fun submitCommand(rawInput: String, source: CommandSource) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return

        viewModelScope.launch {
            _execState.value = _execState.value.copy(
                processing = true,
                errorMessage = null,
                lastActionBanner = null
            )

            // Phase 1: Try instant local on-device voice command processing first
            val localResult = LocalCommandRouter.tryHandleLocally(trimmed, currentAutomations())
            if (localResult is LocalRouteResult.Handled) {
                localResult.toggleHomeItem?.let { (itemId, nextStatus) ->
                    repository.updateAutomationStatus(itemId, nextStatus)
                }
                localResult.externalAction?.let { action ->
                    _events.send(UltronUiEvent.LaunchAction(action))
                }
                repository.logCommand(
                    prompt = trimmed,
                    reply = localResult.reply,
                    source = source,
                    processor = CommandProcessor.LOCAL,
                    actionTaken = localResult.actionTaken,
                    targetApp = localResult.targetApp
                )
                _execState.value = _execState.value.copy(
                    processing = false,
                    lastSpokenReply = localResult.reply,
                    lastProcessor = CommandProcessor.LOCAL,
                    lastActionBanner = "LOCAL • ${localResult.actionTaken}"
                )
                if (currentProfile()?.voiceReplyEnabled != false) {
                    _events.send(UltronUiEvent.Speak(localResult.reply))
                }
                return@launch
            }

            // Phase 2: Route to Ultron Gemini Brain (Firebase AI Logic) with full Memory & Hub context
            val aiResult = aiBrain.processCommand(
                userPrompt = trimmed,
                profile = currentProfile(),
                memories = currentMemories(),
                tasks = currentTasks(),
                automations = currentAutomations()
            )

            aiResult.fold(
                onSuccess = { plan ->
                    val actionSummary = executeAiPlan(plan)
                    repository.logCommand(
                        prompt = trimmed,
                        reply = plan.spokenReply,
                        source = source,
                        processor = CommandProcessor.GEMINI,
                        actionTaken = actionSummary,
                        targetApp = plan.targetApp.takeIf { it != "NONE" }.orEmpty()
                    )
                    _execState.value = _execState.value.copy(
                        processing = false,
                        lastSpokenReply = plan.spokenReply,
                        lastProcessor = CommandProcessor.GEMINI,
                        lastActionBanner = actionSummary.ifBlank { "GEMINI • Responded" }
                    )
                    if (currentProfile()?.voiceReplyEnabled != false) {
                        _events.send(UltronUiEvent.Speak(plan.spokenReply))
                    }
                },
                onFailure = { error ->
                    val msg = error.localizedMessage ?: "Ultron brain encountered an error."
                    _execState.value = _execState.value.copy(
                        processing = false,
                        errorMessage = msg
                    )
                }
            )
        }
    }

    private suspend fun executeAiPlan(plan: UltronCommandPlan): String {
        val actions = mutableListOf<String>()

        // Auto-learn long-term memory if enabled and Gemini extracted a lasting fact
        if (currentProfile()?.memoryEnabled == true &&
            plan.memoryFactKey.isNotBlank() &&
            plan.memoryFactValue.isNotBlank()
        ) {
            val cat = when (plan.actionCategory) {
                "YOUTUBE" -> MemoryCategory.CHANNEL
                "HOME" -> MemoryCategory.ROUTINE
                else -> MemoryCategory.PREFERENCE
            }
            repository.addMemory(plan.memoryFactKey, plan.memoryFactValue, cat)
            actions.add("Saved memory: ${plan.memoryFactKey}")
        }

        when (plan.actionType) {
            "ADD_TASK" -> {
                val title = plan.actionTitle.ifBlank { plan.actionSubtitle }
                if (title.isNotBlank()) {
                    repository.addTask(
                        title = title,
                        category = TaskCategory.fromRaw(plan.actionCategory),
                        autoTrigger = plan.actionSchedule
                    )
                    actions.add("Added task: ${title.take(36)}")
                }
            }
            "COMPLETE_TASK" -> {
                val match = currentTasks().firstOrNull { !it.completed && it.title.contains(plan.actionTitle, ignoreCase = true) }
                if (match != null) {
                    repository.toggleTaskCompleted(match.id, true)
                    actions.add("Completed task: ${match.title.take(36)}")
                }
            }
            "SAVE_MEMORY" -> {
                val key = plan.memoryFactKey.ifBlank { plan.actionTitle.ifBlank { "Note" } }
                val value = plan.memoryFactValue.ifBlank { plan.actionDetail.ifBlank { plan.actionSubtitle } }
                if (value.isNotBlank()) {
                    repository.addMemory(key, value, MemoryCategory.PREFERENCE)
                    actions.add("Memory stored: $key")
                }
            }
            "SCHEDULE_YOUTUBE" -> {
                val title = plan.actionTitle.ifBlank { "Scheduled Video" }
                repository.addAutomation(
                    domain = AutomationDomain.YOUTUBE,
                    title = title,
                    subtitle = plan.actionSubtitle.ifBlank { "AI planned upload" },
                    body = plan.actionDetail,
                    status = AutomationStatus.SCHEDULED,
                    scheduleLabel = plan.actionSchedule.ifBlank { "Next Slot" },
                    platform = "YouTube"
                )
                actions.add("YouTube queued: ${title.take(32)}")
            }
            "DRAFT_SOCIAL" -> {
                val title = plan.actionTitle.ifBlank { "Social Post Draft" }
                repository.addAutomation(
                    domain = AutomationDomain.SOCIAL,
                    title = title,
                    subtitle = plan.actionSubtitle.ifBlank { "Ready to share" },
                    body = plan.actionDetail.ifBlank { plan.spokenReply },
                    status = AutomationStatus.DRAFT,
                    scheduleLabel = plan.actionSchedule.ifBlank { "Ready Now" },
                    platform = plan.platform.ifBlank { "Instagram" }
                )
                actions.add("Social draft created (${plan.platform.ifBlank { "Social" }})")
            }
            "TOGGLE_HOME_DEVICE" -> {
                val targetName = plan.actionTitle.trim()
                val desiredStatus = if (plan.actionSubtitle.contains("INACTIVE", ignoreCase = true) ||
                    plan.actionSubtitle.contains("OFF", ignoreCase = true)
                ) {
                    AutomationStatus.INACTIVE
                } else {
                    AutomationStatus.ACTIVE
                }
                val existing = currentAutomations().firstOrNull {
                    it.domain == AutomationDomain.HOME.id &&
                        it.title.contains(targetName, ignoreCase = true)
                }
                if (existing != null) {
                    repository.updateAutomationStatus(existing.id, desiredStatus)
                    actions.add("Home: ${existing.title} -> ${desiredStatus.label}")
                } else if (targetName.isNotBlank()) {
                    repository.addAutomation(
                        domain = AutomationDomain.HOME,
                        title = targetName,
                        subtitle = plan.actionSubtitle.ifBlank { "Voice controlled scene" },
                        body = plan.actionDetail,
                        status = desiredStatus,
                        scheduleLabel = "Voice Trigger",
                        platform = plan.platform.ifBlank { "Smart Home" }
                    )
                    actions.add("Home device added: $targetName")
                }
            }
            "CREATE_MEETING_NOTE" -> {
                val title = plan.actionTitle.ifBlank { "Meeting Notes" }
                repository.addAutomation(
                    domain = AutomationDomain.MEETING,
                    title = title,
                    subtitle = plan.actionSubtitle.ifBlank { "Ultron live brief" },
                    body = plan.actionDetail.ifBlank { plan.spokenReply },
                    status = AutomationStatus.ACTIVE,
                    scheduleLabel = plan.actionSchedule.ifBlank { "Today" },
                    platform = plan.platform.ifBlank { "Google Meet" }
                )
                actions.add("Meeting note saved")
            }
            "ANALYZE_STOCK" -> {
                val title = plan.actionTitle.ifBlank { "Market Research" }
                actions.add("Stock brief: $title")
            }
            "RUN_MORNING_BRIEFING" -> {
                actions.add("Morning briefing delivered")
            }
        }

        // Launch Android system/app intent if requested by the AI plan
        if (plan.targetApp.isNotBlank() && plan.targetApp != "NONE") {
            val external = LocalCommandRouter.targetAppToAction(
                targetApp = plan.targetApp,
                param = plan.targetParam,
                title = plan.actionTitle,
                body = plan.actionDetail
            )
            if (external != null) {
                _events.send(UltronUiEvent.LaunchAction(external))
                actions.add("Launched ${plan.targetApp}")
            }
        }

        return actions.joinToString(" • ").take(160)
    }

    // --- DIRECT UI ACTIONS ---

    fun generateYouTubeBlueprint(topic: String, scheduleLabel: String) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return
        viewModelScope.launch {
            _execState.value = _execState.value.copy(generatingAsset = true, errorMessage = null)
            val result = aiBrain.generateYouTubeContentBlueprint(
                topic = cleanTopic,
                profile = currentProfile(),
                memories = currentMemories()
            )
            result.fold(
                onSuccess = { (title, hook, script) ->
                    val saveResult = repository.addAutomation(
                        domain = AutomationDomain.YOUTUBE,
                        title = title,
                        subtitle = hook,
                        body = script,
                        status = AutomationStatus.SCHEDULED,
                        scheduleLabel = scheduleLabel.ifBlank { "Next Upload Slot" },
                        platform = "YouTube"
                    )
                    _execState.value = _execState.value.copy(generatingAsset = false)
                    saveResult.onSuccess {
                        _events.send(UltronUiEvent.ShowMessage("YouTube blueprint queued: $title"))
                    }.onFailure { err ->
                        _execState.value = _execState.value.copy(errorMessage = err.localizedMessage)
                    }
                },
                onFailure = { err ->
                    _execState.value = _execState.value.copy(
                        generatingAsset = false,
                        errorMessage = err.localizedMessage ?: "Failed to generate YouTube blueprint"
                    )
                }
            )
        }
    }

    fun generateSocialDraft(topic: String, platform: String) {
        val cleanTopic = topic.trim()
        if (cleanTopic.isEmpty()) return
        viewModelScope.launch {
            _execState.value = _execState.value.copy(generatingAsset = true, errorMessage = null)
            val result = aiBrain.generateSocialPostDraft(cleanTopic, platform, currentProfile())
            result.fold(
                onSuccess = { (title, postBody) ->
                    val saveResult = repository.addAutomation(
                        domain = AutomationDomain.SOCIAL,
                        title = title,
                        subtitle = "$platform AI Draft",
                        body = postBody,
                        status = AutomationStatus.DRAFT,
                        scheduleLabel = "Ready to Publish",
                        platform = platform
                    )
                    _execState.value = _execState.value.copy(generatingAsset = false)
                    saveResult.onSuccess {
                        _events.send(UltronUiEvent.ShowMessage("$platform post drafted!"))
                    }.onFailure { err ->
                        _execState.value = _execState.value.copy(errorMessage = err.localizedMessage)
                    }
                },
                onFailure = { err ->
                    _execState.value = _execState.value.copy(
                        generatingAsset = false,
                        errorMessage = err.localizedMessage ?: "Failed to draft social post"
                    )
                }
            )
        }
    }

    fun addManualAutomation(
        domain: AutomationDomain,
        title: String,
        subtitle: String,
        body: String,
        status: AutomationStatus,
        scheduleLabel: String,
        platform: String
    ) {
        viewModelScope.launch {
            val res = repository.addAutomation(domain, title, subtitle, body, status, scheduleLabel, platform)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun updateAutomationStatus(itemId: String, status: AutomationStatus) {
        viewModelScope.launch {
            val res = repository.updateAutomationStatus(itemId, status)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun deleteAutomation(itemId: String) {
        viewModelScope.launch {
            val res = repository.deleteAutomation(itemId)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun addTask(title: String, category: TaskCategory, trigger: String) {
        viewModelScope.launch {
            val res = repository.addTask(title, category, trigger)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun toggleTask(taskId: String, completed: Boolean) {
        viewModelScope.launch {
            val res = repository.toggleTaskCompleted(taskId, completed)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = repository.deleteTask(taskId)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun addMemory(label: String, factValue: String, category: MemoryCategory) {
        viewModelScope.launch {
            val res = repository.addMemory(label, factValue, category)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            val res = repository.deleteMemory(memoryId)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun saveProfileIdentity(
        displayName: String,
        channelName: String,
        niche: String,
        uploadSchedule: String,
        stylePreference: String
    ) {
        viewModelScope.launch {
            val res = repository.updateProfileIdentity(
                displayName, channelName, niche, uploadSchedule, stylePreference
            )
            res.onSuccess {
                _events.send(UltronUiEvent.ShowMessage("Long-term identity saved"))
            }.onFailure {
                _execState.value = _execState.value.copy(errorMessage = it.localizedMessage)
            }
        }
    }

    fun saveVoiceSettings(persona: VoicePersona, pitch: Float, rate: Float, voiceReplyEnabled: Boolean) {
        viewModelScope.launch {
            val res = repository.updateVoiceSettings(persona, pitch, rate, voiceReplyEnabled)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun toggleMemoryEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.setMemoryEnabled(enabled)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun toggleVoiceReplyEnabled(enabled: Boolean) {
        viewModelScope.launch {
            val res = repository.setVoiceReplyEnabled(enabled)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun deleteCommandLog(logId: String) {
        viewModelScope.launch {
            val res = repository.deleteCommandLog(logId)
            res.onFailure { _execState.value = _execState.value.copy(errorMessage = it.localizedMessage) }
        }
    }

    fun installStarterKit() {
        viewModelScope.launch {
            val res = repository.installUltronStarterKit()
            res.onSuccess {
                _events.send(UltronUiEvent.ShowMessage("Ultron Starter Kit calibrated!"))
            }.onFailure {
                _execState.value = _execState.value.copy(errorMessage = it.localizedMessage)
            }
        }
    }

    fun triggerExternalAction(action: ExternalAction) {
        viewModelScope.launch {
            _events.send(UltronUiEvent.LaunchAction(action))
        }
    }
}
