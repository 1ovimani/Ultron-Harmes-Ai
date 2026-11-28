package com.example.data

import android.util.Log
import com.example.model.AutomationItem
import com.example.model.AutomationTask
import com.example.model.MemoryEntry
import com.example.model.UltronCommandPlan
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val AI_TAG = "UltronAiBrain"

class UltronAiBrain {

    private val commandSchema = Schema.obj(
        properties = mapOf(
            "spokenReply" to Schema.string(
                description = "Concise, sharp, charismatic response from Ultron Harmes suitable to be spoken aloud (1-3 sentences). Match the user's language (English or Hinglish)."
            ),
            "actionType" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "ADD_TASK",
                    "COMPLETE_TASK",
                    "SAVE_MEMORY",
                    "SCHEDULE_YOUTUBE",
                    "DRAFT_SOCIAL",
                    "TOGGLE_HOME_DEVICE",
                    "CREATE_MEETING_NOTE",
                    "ANALYZE_STOCK",
                    "RUN_MORNING_BRIEFING",
                    "LAUNCH_APP_INTENT"
                ),
                description = "The concrete automation action Ultron should execute."
            ),
            "actionTitle" to Schema.string(
                description = "Title for created task, video, social post, meeting note, or target home device name. Empty string if actionType is NONE."
            ),
            "actionSubtitle" to Schema.string(
                description = "Short subtitle, hook, or summary for the action."
            ),
            "actionDetail" to Schema.string(
                description = "Full generated content: YouTube script outline, social caption with hashtags, meeting action items, or stock research analysis (clearly noting research only, not financial advice)."
            ),
            "actionCategory" to Schema.enumeration(
                values = listOf("YOUTUBE", "HOME", "SOCIAL", "MEETINGS", "TRADING", "PERSONAL"),
                description = "Category matching the task or domain."
            ),
            "actionSchedule" to Schema.string(
                description = "Human-readable schedule time if mentioned (e.g., 'Today 7:00 PM', 'Fri 6:00 PM'), otherwise empty string."
            ),
            "platform" to Schema.string(
                description = "Platform or room name (e.g., 'YouTube', 'Instagram', 'X', 'LinkedIn', 'Studio Room', 'Google Meet')."
            ),
            "targetApp" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "YOUTUBE",
                    "YOUTUBE_STUDIO",
                    "MEET",
                    "CALENDAR",
                    "GMAIL",
                    "DIALER",
                    "HOME",
                    "SHARE",
                    "FLASHLIGHT_ON",
                    "FLASHLIGHT_OFF",
                    "ALARM",
                    "TIMER"
                ),
                description = "Android app or hardware action to trigger if requested."
            ),
            "targetParam" to Schema.string(
                description = "Optional parameter for targetApp (e.g., search query, phone number, email address, timer seconds)."
            ),
            "memoryFactKey" to Schema.string(
                description = "If Long-Term Memory is ON and user shared a lasting personal preference/fact, short label (e.g., 'Upload Time'). Otherwise empty string."
            ),
            "memoryFactValue" to Schema.string(
                description = "The lasting personal fact to remember if memoryFactKey is non-empty. Otherwise empty string."
            )
        )
    )

    private val commandModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = commandSchema
                temperature = 0.5f
            }
        )
    }

    private val generatorModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                temperature = 0.7f
            }
        )
    }

    suspend fun processCommand(
        userPrompt: String,
        profile: UserProfile?,
        memories: List<MemoryEntry>,
        tasks: List<AutomationTask>,
        automations: List<AutomationItem>
    ): Result<UltronCommandPlan> {
        return try {
            val contextBlock = buildContextPrompt(profile, memories, tasks, automations)
            val fullPrompt = """
                You are ULTRON HARMES, an advanced, decisive, voice-first personal AI automation assistant running on the user's Android device.
                You manage local device controls, YouTube channel workflows, smart home scenes/devices, social media post queues, meetings/calls notes, morning briefings, and educational stock research.

                $contextBlock

                USER COMMAND:
                "$userPrompt"

                INSTRUCTIONS:
                1. Decide the best single actionType to actually fulfill the user's request right now.
                2. If the user asks to remember something (or reveals a lasting identity/channel/style preference while Long-Term Memory is ENABLED), populate memoryFactKey and memoryFactValue.
                3. If the user asks to turn on/off a home device or activate a scene, set actionType="TOGGLE_HOME_DEVICE" and put the device/scene name in actionTitle (and "ACTIVE" or "INACTIVE" in actionSubtitle).
                4. If the user asks to analyze a stock, set actionType="ANALYZE_STOCK", put the ticker/company in actionTitle, and write concise technical/fundamental research points in actionDetail (explicitly noting "Research only — not financial advice").
                5. If the user asks for a morning briefing, summarize their active tasks, scheduled YouTube/social items, and home status in spokenReply and actionDetail.
                6. Keep spokenReply crisp, energetic, and natural for Text-to-Speech (no markdown asterisks or raw symbols).
            """.trimIndent()

            val response = withTimeout(60_000L) {
                commandModel.generateContent(fullPrompt)
            }
            val rawJson = response.text
                ?: return Result.failure(IllegalStateException("Gemini returned an empty response."))

            val json = JSONObject(rawJson)
            val plan = UltronCommandPlan(
                spokenReply = json.optString("spokenReply", "Command processed."),
                actionType = json.optString("actionType", "NONE"),
                actionTitle = json.optString("actionTitle", ""),
                actionSubtitle = json.optString("actionSubtitle", ""),
                actionDetail = json.optString("actionDetail", ""),
                actionCategory = json.optString("actionCategory", "PERSONAL"),
                actionSchedule = json.optString("actionSchedule", ""),
                platform = json.optString("platform", ""),
                targetApp = json.optString("targetApp", "NONE"),
                targetParam = json.optString("targetParam", ""),
                memoryFactKey = json.optString("memoryFactKey", ""),
                memoryFactValue = json.optString("memoryFactValue", "")
            )
            Result.success(plan)
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Ultron AI processing timed out", e)
            Result.failure(Exception("Ultron brain timed out after 60 seconds. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Ultron AI processing failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateYouTubeContentBlueprint(
        topic: String,
        profile: UserProfile?,
        memories: List<MemoryEntry>
    ): Result<Triple<String, String, String>> {
        return try {
            val ytSchema = Schema.obj(
                properties = mapOf(
                    "title" to Schema.string(description = "High-CTR YouTube video title under 75 chars"),
                    "hook" to Schema.string(description = "Punchy 5-second opening hook & thumbnail visual concept"),
                    "scriptOutline" to Schema.string(description = "Structured script outline, pacing cues, and pinned comment CTA")
                )
            )
            val ytModel = Firebase.ai.generativeModel(
                modelName = "gemini-3.8-flash",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = ytSchema
                }
            )
            val channel = profile?.channelName?.ifBlank { "Creator Channel" } ?: "Creator Channel"
            val niche = profile?.niche?.ifBlank { "Tech & Insights" } ?: "Tech & Insights"
            val style = profile?.stylePreference?.ifBlank { "Short hooks, crisp pacing" } ?: "Short hooks, crisp pacing"
            val memoryHints = if (profile?.memoryEnabled == true && memories.isNotEmpty()) {
                memories.take(6).joinToString("; ") { "${it.label}: ${it.factValue}" }
            } else {
                "None"
            }

            val prompt = """
                Create a high-retention YouTube video production blueprint for channel "$channel" (Niche: $niche, Style: $style).
                Additional memories: $memoryHints.
                Video Topic: "$topic".
                Provide a compelling title, 5-second opening hook + thumbnail concept, and structured script outline.
            """.trimIndent()

            val response = withTimeout(60_000L) { ytModel.generateContent(prompt) }
            val raw = response.text ?: return Result.failure(IllegalStateException("Empty YouTube blueprint response"))
            val json = JSONObject(raw)
            Result.success(
                Triple(
                    json.optString("title", topic).take(160),
                    json.optString("hook", "Opening hook ready").take(240),
                    json.optString("scriptOutline", "").take(2000)
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "YouTube blueprint generation timed out", e)
            Result.failure(Exception("YouTube blueprint generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "YouTube blueprint generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateSocialPostDraft(
        topic: String,
        platform: String,
        profile: UserProfile?
    ): Result<Pair<String, String>> {
        return try {
            val style = profile?.stylePreference?.ifBlank { "Bold, concise, engaging" } ?: "Bold, concise, engaging"
            val prompt = """
                Write a ready-to-publish $platform post about: "$topic".
                Voice & style: $style.
                Include a strong opening hook, crisp body lines, a call-to-action, and 3-5 relevant hashtags.
                Return plain text only (no markdown code fences).
            """.trimIndent()
            val response = withTimeout(60_000L) { generatorModel.generateContent(prompt) }
            val text = response.text?.trim()
                ?: return Result.failure(IllegalStateException("Empty social post draft"))
            val headline = topic.trim().take(120).ifBlank { "$platform Post Draft" }
            Result.success(headline to text.take(1950))
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_TAG, "Social draft timed out", e)
            Result.failure(Exception("Social draft generation timed out."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_TAG, "Social draft failed", e)
            Result.failure(e)
        }
    }

    private fun buildContextPrompt(
        profile: UserProfile?,
        memories: List<MemoryEntry>,
        tasks: List<AutomationTask>,
        automations: List<AutomationItem>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("USER PROFILE:")
        sb.appendLine("- Name: ${profile?.displayName ?: "Commander"}")
        sb.appendLine("- Channel: ${profile?.channelName?.ifBlank { "Not configured" } ?: "Not configured"}")
        sb.appendLine("- Niche: ${profile?.niche?.ifBlank { "General" } ?: "General"}")
        sb.appendLine("- Upload Schedule: ${profile?.uploadSchedule?.ifBlank { "Flexible" } ?: "Flexible"}")
        sb.appendLine("- Style Preference: ${profile?.stylePreference?.ifBlank { "Direct & sharp" } ?: "Direct & sharp"}")
        sb.appendLine("- Long-Term Memory Enabled: ${profile?.memoryEnabled ?: true}")

        if (profile?.memoryEnabled == true && memories.isNotEmpty()) {
            sb.appendLine("\nLONG-TERM MEMORIES:")
            memories.take(15).forEach { m ->
                sb.appendLine("- [${m.category}] ${m.label}: ${m.factValue}")
            }
        }

        if (tasks.isNotEmpty()) {
            sb.appendLine("\nACTIVE DIRECTIVES / TASKS:")
            tasks.take(12).forEach { t ->
                val state = if (t.completed) "DONE" else "OPEN"
                sb.appendLine("- [$state][${t.category}] ${t.title}")
            }
        }

        if (automations.isNotEmpty()) {
            sb.appendLine("\nCURRENT AUTOMATION HUB ITEMS:")
            automations.take(15).forEach { a ->
                sb.appendLine("- [${a.domain}][${a.status}] ${a.title} (${a.platform}, ${a.scheduleLabel})")
            }
        }
        return sb.toString()
    }
}
