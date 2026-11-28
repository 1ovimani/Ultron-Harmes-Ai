package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class VoicePersona(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val defaultPitch: Float,
    val defaultRate: Float
) {
    JATIN("JATIN", "Jatin", "Vibrant Storyteller • Energetic", 1.02f, 1.08f),
    ARJUN("ARJUN", "Arjun", "Calm Narrator • Deep Documentary", 0.86f, 0.96f),
    MEERA("MEERA", "Meera", "Warm & Clear • Conversational", 1.18f, 1.02f),
    ULTRON("ULTRON", "Ultron Core", "Tactical HUD • Precision", 0.78f, 1.04f);

    companion object {
        fun fromRaw(raw: String): VoicePersona =
            entries.firstOrNull { it.id == raw } ?: JATIN
    }
}

enum class TaskCategory(val id: String, val label: String) {
    YOUTUBE("YOUTUBE", "YouTube"),
    HOME("HOME", "Home"),
    SOCIAL("SOCIAL", "Social"),
    MEETINGS("MEETINGS", "Meetings"),
    TRADING("TRADING", "Stocks"),
    PERSONAL("PERSONAL", "Personal");

    companion object {
        fun fromRaw(raw: String): TaskCategory =
            entries.firstOrNull { it.id == raw } ?: PERSONAL
    }
}

enum class MemoryCategory(val id: String, val label: String) {
    IDENTITY("IDENTITY", "Identity"),
    CHANNEL("CHANNEL", "Channel"),
    PREFERENCE("PREFERENCE", "Preference"),
    ROUTINE("ROUTINE", "Routine"),
    ACCOUNT("ACCOUNT", "Account");

    companion object {
        fun fromRaw(raw: String): MemoryCategory =
            entries.firstOrNull { it.id == raw } ?: PREFERENCE
    }
}

enum class AutomationDomain(val id: String, val label: String) {
    YOUTUBE("YOUTUBE", "YouTube"),
    HOME("HOME", "Home"),
    SOCIAL("SOCIAL", "Social"),
    MEETING("MEETING", "Meetings");

    companion object {
        fun fromRaw(raw: String): AutomationDomain =
            entries.firstOrNull { it.id == raw } ?: YOUTUBE
    }
}

enum class AutomationStatus(val id: String, val label: String) {
    ACTIVE("ACTIVE", "Active"),
    INACTIVE("INACTIVE", "Off"),
    DRAFT("DRAFT", "Draft"),
    SCHEDULED("SCHEDULED", "Scheduled"),
    PUBLISHED("PUBLISHED", "Published"),
    COMPLETED("COMPLETED", "Done");

    companion object {
        fun fromRaw(raw: String): AutomationStatus =
            entries.firstOrNull { it.id == raw } ?: DRAFT
    }
}

enum class CommandSource(val id: String) {
    VOICE("VOICE"),
    TEXT("TEXT"),
    QUICK_ACTION("QUICK_ACTION");

    companion object {
        fun fromRaw(raw: String): CommandSource =
            entries.firstOrNull { it.id == raw } ?: TEXT
    }
}

enum class CommandProcessor(val id: String) {
    LOCAL("LOCAL"),
    GEMINI("GEMINI");

    companion object {
        fun fromRaw(raw: String): CommandProcessor =
            entries.firstOrNull { it.id == raw } ?: GEMINI
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Commander",
    val channelName: String = "",
    val niche: String = "",
    val uploadSchedule: String = "",
    val stylePreference: String = "",
    val voicePersona: String = VoicePersona.JATIN.id,
    val voicePitch: Double = 1.02,
    val voiceRate: Double = 1.08,
    val memoryEnabled: Boolean = true,
    val voiceReplyEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = TaskCategory.PERSONAL.id,
    val completed: Boolean = false,
    val autoTrigger: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryEntry(
    @DocumentId val id: String = "",
    val label: String = "",
    val factValue: String = "",
    val category: String = MemoryCategory.PREFERENCE.id,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationItem(
    @DocumentId val id: String = "",
    val domain: String = AutomationDomain.YOUTUBE.id,
    val title: String = "",
    val subtitle: String = "",
    val body: String = "",
    val status: String = AutomationStatus.DRAFT.id,
    val scheduleLabel: String = "",
    val platform: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommandLog(
    @DocumentId val id: String = "",
    val prompt: String = "",
    val reply: String = "",
    val source: String = CommandSource.TEXT.id,
    val processor: String = CommandProcessor.GEMINI.id,
    val actionTaken: String = "",
    val targetApp: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

/**
 * Structured execution plan returned by Gemini (Firebase AI Logic).
 */
data class UltronCommandPlan(
    val spokenReply: String,
    val actionType: String,
    val actionTitle: String,
    val actionSubtitle: String,
    val actionDetail: String,
    val actionCategory: String,
    val actionSchedule: String,
    val platform: String,
    val targetApp: String,
    val targetParam: String,
    val memoryFactKey: String,
    val memoryFactValue: String
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface ExternalAction {
    data class OpenUrl(val url: String, val label: String) : ExternalAction
    data class ShareText(val text: String, val title: String) : ExternalAction
    data class DialNumber(val phoneNumber: String) : ExternalAction
    data class ComposeEmail(val to: String, val subject: String, val body: String) : ExternalAction
    data class CreateCalendarEvent(val title: String, val description: String) : ExternalAction
    data class SetTimer(val seconds: Int, val message: String) : ExternalAction
    data class SetAlarm(val hour: Int, val minute: Int, val message: String) : ExternalAction
    data class ToggleFlashlight(val enabled: Boolean) : ExternalAction
    data class AdjustVolume(val delta: Int) : ExternalAction
    data class OpenSettings(val settingsAction: String, val label: String) : ExternalAction
    data class LaunchPackageOrUrl(val packageName: String, val fallbackUrl: String, val label: String) : ExternalAction
}
