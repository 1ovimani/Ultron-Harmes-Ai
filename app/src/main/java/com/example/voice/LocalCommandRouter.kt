package com.example.voice

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import android.util.Log
import com.example.model.AutomationDomain
import com.example.model.AutomationItem
import com.example.model.AutomationStatus
import com.example.model.ExternalAction

private const val ROUTER_TAG = "LocalCommandRouter"

sealed interface LocalRouteResult {
    data class Handled(
        val reply: String,
        val actionTaken: String,
        val targetApp: String = "",
        val externalAction: ExternalAction? = null,
        val toggleHomeItem: Pair<String, AutomationStatus>? = null
    ) : LocalRouteResult

    data object DelegateToGemini : LocalRouteResult
}

object LocalCommandRouter {

    /**
     * Fast on-device deterministic command parser for instant local voice control of
     * device hardware, smart-home toggles, YouTube/Social/Account app launches, timers, and calls.
     */
    fun tryHandleLocally(
        rawCommand: String,
        homeItems: List<AutomationItem>
    ): LocalRouteResult {
        val cleaned = rawCommand.trim()
            .replace(Regex("^(hey\\s+)?ultron(\\s+harmes)?[,:\\s]*", RegexOption.IGNORE_CASE), "")
            .trim()
        val lower = cleaned.lowercase()

        if (lower.isEmpty()) {
            return LocalRouteResult.Handled(
                reply = "Ultron Harmes online and listening. Give me a command.",
                actionTaken = "Wake check"
            )
        }

        // 1. Flashlight / Torch control
        if (lower.contains("flashlight") || lower.contains("torch")) {
            val turnOn = !lower.contains("off") && !lower.contains("band") && !lower.contains("disable")
            return LocalRouteResult.Handled(
                reply = if (turnOn) "Flashlight activated." else "Flashlight turned off.",
                actionTaken = if (turnOn) "Local Torch ON" else "Local Torch OFF",
                targetApp = if (turnOn) "FLASHLIGHT_ON" else "FLASHLIGHT_OFF",
                externalAction = ExternalAction.ToggleFlashlight(turnOn)
            )
        }

        // 2. Volume control
        if (lower.contains("volume up") || lower.contains("increase volume") || lower.contains("louder")) {
            return LocalRouteResult.Handled(
                reply = "Raising media volume.",
                actionTaken = "Local Media Volume +",
                externalAction = ExternalAction.AdjustVolume(+1)
            )
        }
        if (lower.contains("volume down") || lower.contains("decrease volume") || lower.contains("quieter")) {
            return LocalRouteResult.Handled(
                reply = "Lowering media volume.",
                actionTaken = "Local Media Volume -",
                externalAction = ExternalAction.AdjustVolume(-1)
            )
        }

        // 3. Direct Timer command (e.g., "set a timer for 5 minutes")
        val timerRegex = Regex("(?:set\\s+)?(?:a\\s+)?timer\\s+(?:for\\s+)?(\\d+)\\s*(second|sec|minute|min|hour|hr)s?")
        val timerMatch = timerRegex.find(lower)
        if (timerMatch != null) {
            val qty = timerMatch.groupValues[1].toIntOrNull() ?: 60
            val unit = timerMatch.groupValues[2]
            val seconds = when {
                unit.startsWith("hr") || unit.startsWith("hour") -> qty * 3600
                unit.startsWith("min") -> qty * 60
                else -> qty
            }.coerceIn(1, 86400)
            return LocalRouteResult.Handled(
                reply = "Setting a local timer for $qty $unit.",
                actionTaken = "Timer set: $qty $unit",
                targetApp = "TIMER",
                externalAction = ExternalAction.SetTimer(seconds, "Ultron Harmes Timer")
            )
        }

        // 4. Direct Call / Dialer command with phone digits
        if (lower.startsWith("call ") || lower.startsWith("dial ")) {
            val digits = cleaned.filter { it.isDigit() || it == '+' }
            if (digits.length >= 3) {
                return LocalRouteResult.Handled(
                    reply = "Opening the dialer for $digits.",
                    actionTaken = "Opened Dialer ($digits)",
                    targetApp = "DIALER",
                    externalAction = ExternalAction.DialNumber(digits)
                )
            }
        }

        // 5. Direct Open App commands (YouTube Studio, YouTube, Google Meet, Calendar, Gmail, Home, Wi-Fi, Bluetooth)
        if (lower == "open youtube studio" || lower == "launch youtube studio") {
            return LocalRouteResult.Handled(
                reply = "Launching YouTube Studio.",
                actionTaken = "Opened YouTube Studio",
                targetApp = "YOUTUBE_STUDIO",
                externalAction = ExternalAction.LaunchPackageOrUrl(
                    packageName = "com.google.android.apps.youtube.creator",
                    fallbackUrl = "https://studio.youtube.com",
                    label = "YouTube Studio"
                )
            )
        }
        if (lower == "open youtube" || lower == "launch youtube" || lower.startsWith("search youtube for ")) {
            val query = if (lower.startsWith("search youtube for ")) {
                cleaned.substring("search youtube for ".length).trim()
            } else {
                ""
            }
            val url = if (query.isNotEmpty()) {
                "https://www.youtube.com/results?search_query=${Uri.encode(query)}"
            } else {
                "https://www.youtube.com"
            }
            return LocalRouteResult.Handled(
                reply = if (query.isNotEmpty()) "Searching YouTube for $query." else "Opening YouTube.",
                actionTaken = if (query.isNotEmpty()) "YouTube search: $query" else "Opened YouTube",
                targetApp = "YOUTUBE",
                externalAction = ExternalAction.OpenUrl(url, "YouTube")
            )
        }
        if (lower == "open google meet" || lower == "open meet" || lower == "start meeting") {
            return LocalRouteResult.Handled(
                reply = "Launching Google Meet.",
                actionTaken = "Opened Google Meet",
                targetApp = "MEET",
                externalAction = ExternalAction.LaunchPackageOrUrl(
                    packageName = "com.google.android.apps.tachyon",
                    fallbackUrl = "https://meet.google.com/new",
                    label = "Google Meet"
                )
            )
        }
        if (lower == "open calendar" || lower == "schedule calendar event") {
            return LocalRouteResult.Handled(
                reply = "Opening Calendar to schedule your event.",
                actionTaken = "Opened Calendar Event",
                targetApp = "CALENDAR",
                externalAction = ExternalAction.CreateCalendarEvent("Ultron Scheduled Sync", "Scheduled via Ultron Harmes")
            )
        }
        if (lower == "open gmail" || lower == "open email" || lower == "send email") {
            return LocalRouteResult.Handled(
                reply = "Opening your email composer.",
                actionTaken = "Opened Email Composer",
                targetApp = "GMAIL",
                externalAction = ExternalAction.ComposeEmail("", "Update from Ultron Harmes", "")
            )
        }
        if (lower == "open google home" || lower == "open smart home") {
            return LocalRouteResult.Handled(
                reply = "Launching Google Home controls.",
                actionTaken = "Opened Google Home",
                targetApp = "HOME",
                externalAction = ExternalAction.LaunchPackageOrUrl(
                    packageName = "com.google.android.apps.chromecast.app",
                    fallbackUrl = "https://home.google.com",
                    label = "Google Home"
                )
            )
        }
        if (lower.contains("wi-fi settings") || lower.contains("wifi settings") || lower == "open wifi") {
            return LocalRouteResult.Handled(
                reply = "Opening Wi-Fi controls.",
                actionTaken = "Opened Wi-Fi Settings",
                targetApp = "SETTINGS",
                externalAction = ExternalAction.OpenSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi Settings")
            )
        }
        if (lower.contains("bluetooth settings") || lower == "open bluetooth") {
            return LocalRouteResult.Handled(
                reply = "Opening Bluetooth settings.",
                actionTaken = "Opened Bluetooth Settings",
                targetApp = "SETTINGS",
                externalAction = ExternalAction.OpenSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth Settings")
            )
        }

        // 6. Local matching against user's registered Smart Home devices/scenes
        val homeDevices = homeItems.filter { it.domain == AutomationDomain.HOME.id }
        val wantsOn = lower.contains("turn on") || lower.contains("activate") || lower.contains("enable") || lower.contains("start") || lower.contains("run")
        val wantsOff = lower.contains("turn off") || lower.contains("deactivate") || lower.contains("disable") || lower.contains("stop")
        if (wantsOn || wantsOff) {
            val matched = homeDevices.firstOrNull { device ->
                val devName = device.title.lowercase()
                devName.isNotBlank() && lower.contains(devName)
            }
            if (matched != null) {
                val nextStatus = if (wantsOff) AutomationStatus.INACTIVE else AutomationStatus.ACTIVE
                val verb = if (nextStatus == AutomationStatus.ACTIVE) "activated" else "turned off"
                return LocalRouteResult.Handled(
                    reply = "${matched.title} $verb locally.",
                    actionTaken = "Home: ${matched.title} -> ${nextStatus.label}",
                    targetApp = "HOME",
                    toggleHomeItem = matched.id to nextStatus
                )
            }
        }

        return LocalRouteResult.DelegateToGemini
    }

    /**
     * Executes real Android hardware or Intent actions safely without crashing if an app isn't installed.
     */
    fun executeExternalAction(context: Context, action: ExternalAction): String {
        return try {
            when (action) {
                is ExternalAction.ToggleFlashlight -> {
                    val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
                    val backCameraId = cameraManager?.cameraIdList?.firstOrNull { id ->
                        val chars = cameraManager.getCameraCharacteristics(id)
                        val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                        val lensFacing = chars.get(CameraCharacteristics.LENS_FACING)
                        hasFlash && lensFacing == CameraCharacteristics.LENS_FACING_BACK
                    }
                    if (backCameraId != null) {
                        cameraManager.setTorchMode(backCameraId, action.enabled)
                        if (action.enabled) "Flashlight ON" else "Flashlight OFF"
                    } else {
                        "No camera flash available on this device"
                    }
                }
                is ExternalAction.AdjustVolume -> {
                    val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    val direction = if (action.delta >= 0) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    audioManager?.adjustStreamVolume(
                        AudioManager.STREAM_MUSIC,
                        direction,
                        AudioManager.FLAG_SHOW_UI
                    )
                    if (action.delta >= 0) "Media volume raised" else "Media volume lowered"
                }
                is ExternalAction.SetTimer -> {
                    val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
                        putExtra(AlarmClock.EXTRA_LENGTH, action.seconds)
                        putExtra(AlarmClock.EXTRA_MESSAGE, action.message)
                        putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Timer launched"
                }
                is ExternalAction.SetAlarm -> {
                    val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                        putExtra(AlarmClock.EXTRA_HOUR, action.hour)
                        putExtra(AlarmClock.EXTRA_MINUTES, action.minute)
                        putExtra(AlarmClock.EXTRA_MESSAGE, action.message)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Alarm launched"
                }
                is ExternalAction.DialNumber -> {
                    val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${action.phoneNumber}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Dialer opened"
                }
                is ExternalAction.ComposeEmail -> {
                    val intent = Intent(Intent.ACTION_SENDTO).apply {
                        data = Uri.parse("mailto:${Uri.encode(action.to)}")
                        putExtra(Intent.EXTRA_SUBJECT, action.subject)
                        putExtra(Intent.EXTRA_TEXT, action.body)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Email composer opened"
                }
                is ExternalAction.CreateCalendarEvent -> {
                    val intent = Intent(Intent.ACTION_INSERT).apply {
                        data = CalendarContract.Events.CONTENT_URI
                        putExtra(CalendarContract.Events.TITLE, action.title)
                        putExtra(CalendarContract.Events.DESCRIPTION, action.description)
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Calendar event opened"
                }
                is ExternalAction.ShareText -> {
                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_SUBJECT, action.title)
                        putExtra(Intent.EXTRA_TEXT, action.text)
                    }
                    val chooser = Intent.createChooser(sendIntent, "Publish via Social App").apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(chooser)
                    "Share sheet opened"
                }
                is ExternalAction.OpenUrl -> {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(action.url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opened ${action.label}"
                }
                is ExternalAction.OpenSettings -> {
                    val intent = Intent(action.settingsAction).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    "Opened ${action.label}"
                }
                is ExternalAction.LaunchPackageOrUrl -> {
                    val launchIntent = context.packageManager.getLaunchIntentForPackage(action.packageName)
                    if (launchIntent != null) {
                        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(launchIntent)
                    } else {
                        val fallback = Intent(Intent.ACTION_VIEW, Uri.parse(action.fallbackUrl)).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(fallback)
                    }
                    "Launched ${action.label}"
                }
            }
        } catch (e: Exception) {
            Log.w(ROUTER_TAG, "Unable to launch external action $action: ${e.message}")
            "Could not open app on this device: ${e.localizedMessage ?: "Not available"}"
        }
    }

    fun targetAppToAction(targetApp: String, param: String = "", title: String = "", body: String = ""): ExternalAction? {
        return when (targetApp.uppercase()) {
            "YOUTUBE" -> ExternalAction.OpenUrl(
                if (param.isNotBlank()) "https://www.youtube.com/results?search_query=${Uri.encode(param)}"
                else "https://www.youtube.com",
                "YouTube"
            )
            "YOUTUBE_STUDIO" -> ExternalAction.LaunchPackageOrUrl(
                "com.google.android.apps.youtube.creator",
                "https://studio.youtube.com",
                "YouTube Studio"
            )
            "MEET" -> ExternalAction.LaunchPackageOrUrl(
                "com.google.android.apps.tachyon",
                "https://meet.google.com/new",
                "Google Meet"
            )
            "CALENDAR" -> ExternalAction.CreateCalendarEvent(
                title.ifBlank { "Ultron Meeting" },
                body.ifBlank { param }
            )
            "GMAIL" -> ExternalAction.ComposeEmail(
                to = param,
                subject = title.ifBlank { "Update from Ultron Harmes" },
                body = body
            )
            "DIALER" -> ExternalAction.DialNumber(param)
            "HOME" -> ExternalAction.LaunchPackageOrUrl(
                "com.google.android.apps.chromecast.app",
                "https://home.google.com",
                "Google Home"
            )
            "SHARE" -> ExternalAction.ShareText(
                text = body.ifBlank { title },
                title = title.ifBlank { "Ultron Social Post" }
            )
            "FLASHLIGHT_ON" -> ExternalAction.ToggleFlashlight(true)
            "FLASHLIGHT_OFF" -> ExternalAction.ToggleFlashlight(false)
            "TIMER" -> ExternalAction.SetTimer(param.toIntOrNull()?.coerceIn(5, 86400) ?: 300, title.ifBlank { "Ultron Timer" })
            "ALARM" -> ExternalAction.SetAlarm(7, 30, title.ifBlank { "Ultron Morning Briefing" })
            else -> null
        }
    }
}
