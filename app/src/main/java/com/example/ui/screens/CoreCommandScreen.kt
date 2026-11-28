package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AutomationDomain
import com.example.model.AutomationItem
import com.example.model.AutomationStatus
import com.example.model.AutomationTask
import com.example.model.CommandLog
import com.example.model.CommandProcessor
import com.example.model.CommandSource
import com.example.model.ExternalAction
import com.example.model.MemoryEntry
import com.example.model.UserProfile
import com.example.ui.components.UltronOrbCore
import com.example.ui.components.VoiceWaveformBars
import com.example.ui.theme.CyanContainer
import com.example.ui.theme.HudBorderSubtle
import com.example.ui.theme.HudCardElevated
import com.example.ui.theme.HudCardSurface
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.ReactorContainer
import com.example.ui.theme.ReactorOrange
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.SignalEmeraldContainer
import com.example.viewmodel.CommandExecutionState
import com.example.voice.LocalCommandRouter
import com.example.voice.VoiceEngineState
import java.util.Calendar

private data class QuickVoiceCommand(
    val label: String,
    val command: String
)

private val QUICK_COMMANDS = listOf(
    QuickVoiceCommand("Morning Briefing", "Give me my morning briefing across tasks, YouTube, and home"),
    QuickVoiceCommand("Flashlight On", "Turn on flashlight"),
    QuickVoiceCommand("Schedule Video", "Schedule a YouTube video for Friday 7 PM about AI Automation Secrets"),
    QuickVoiceCommand("Draft Social Post", "Draft an Instagram reel caption announcing my new AI workflow"),
    QuickVoiceCommand("Studio Mode", "Turn on Studio Key Light"),
    QuickVoiceCommand("Stock Brief", "Analyze NVDA stock trend and sentiment for research")
)

@Composable
fun CoreCommandScreen(
    profile: UserProfile?,
    tasks: List<AutomationTask>,
    memories: List<MemoryEntry>,
    automations: List<AutomationItem>,
    commandLogs: List<CommandLog>,
    voiceState: VoiceEngineState,
    execState: CommandExecutionState,
    onToggleVoiceListen: () -> Unit,
    onSubmitCommand: (String, CommandSource) -> Unit,
    onToggleVoiceReply: (Boolean) -> Unit,
    onDeleteLog: (String) -> Unit,
    onLaunchExternal: (ExternalAction) -> Unit,
    onInstallStarterKit: () -> Unit,
    onDismissError: () -> Unit,
    onSignOut: () -> Unit
) {
    var textInput by rememberSaveable { mutableStateOf("") }
    val greeting = remember {
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            else -> "Good evening"
        }
    }
    val userName = profile?.displayName?.ifBlank { "Commander" } ?: "Commander"
    val voiceReplyOn = profile?.voiceReplyEnabled != false

    val openTasksCount = tasks.count { !it.completed }
    val ytCount = automations.count { it.domain == AutomationDomain.YOUTUBE.id }
    val activeHomeCount = automations.count {
        it.domain == AutomationDomain.HOME.id && it.status == AutomationStatus.ACTIVE.id
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. HUD Top Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = SignalEmeraldContainer,
                                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(7.dp)
                                            .clip(CircleShape)
                                            .background(SignalEmerald)
                                    )
                                    Text(
                                        text = when {
                                            voiceState.listening -> stringResource(R.string.status_listening)
                                            execState.processing -> stringResource(R.string.status_thinking)
                                            voiceState.synthesizingVoice -> stringResource(R.string.status_synthesizing)
                                            voiceState.speaking && voiceState.elevenLabsConfig.isActive -> "ELEVENLABS • SPEAKING"
                                            voiceState.speaking -> stringResource(R.string.status_speaking)
                                            voiceState.elevenLabsConfig.isActive -> "ULTRON • ELEVENLABS READY"
                                            else -> stringResource(R.string.status_online)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SignalEmerald
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$greeting, $userName",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            IconButton(
                                onClick = { onToggleVoiceReply(!voiceReplyOn) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("toggle_voice_reply_button")
                            ) {
                                Icon(
                                    imageVector = if (voiceReplyOn) {
                                        Icons.AutoMirrored.Filled.VolumeUp
                                    } else {
                                        Icons.AutoMirrored.Filled.VolumeOff
                                    },
                                    contentDescription = stringResource(R.string.cd_toggle_voice_reply),
                                    tint = if (voiceReplyOn) IceCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = onSignOut,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("sign_out_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Logout,
                                    contentDescription = stringResource(R.string.cd_sign_out),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 2. Hero Interactive Ultron Reactor Core
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = HudCardSurface.copy(alpha = 0.84f)
                        ),
                        border = BorderStroke(
                            1.dp,
                            when {
                                voiceState.listening -> IceCyan.copy(alpha = 0.7f)
                                execState.processing -> ReactorOrange.copy(alpha = 0.7f)
                                else -> HudBorderSubtle
                            }
                        ),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            UltronOrbCore(
                                listening = voiceState.listening,
                                thinking = execState.processing || voiceState.synthesizingVoice,
                                speaking = voiceState.speaking,
                                rmsLevel = voiceState.rmsLevel,
                                contentDescriptionText = stringResource(R.string.cd_voice_orb),
                                size = 168.dp,
                                onClick = onToggleVoiceListen
                            )

                            VoiceWaveformBars(
                                active = voiceState.listening || voiceState.speaking || execState.processing || voiceState.synthesizingVoice,
                                rmsLevel = voiceState.rmsLevel
                            )

                            Text(
                                text = when {
                                    voiceState.listening && voiceState.partialTranscript.isNotBlank() ->
                                        "\"${voiceState.partialTranscript}\""
                                    voiceState.listening -> "Listening... speak your command"
                                    execState.processing -> "Ultron Gemini Core executing..."
                                    voiceState.synthesizingVoice -> "Synthesizing ElevenLabs voice..."
                                    execState.lastSpokenReply.isNotBlank() -> execState.lastSpokenReply
                                    else -> stringResource(R.string.tap_orb_hint)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (voiceState.listening) IceCyan else MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            AnimatedVisibility(visible = execState.lastActionBanner != null) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = ReactorContainer,
                                    border = BorderStroke(1.dp, ReactorOrange.copy(alpha = 0.5f))
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = ReactorAmber,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = execState.lastActionBanner.orEmpty(),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = ReactorAmber
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 3. Error / Voice Warning Banner
                val bannerError = execState.errorMessage ?: voiceState.lastVoiceError
                if (bannerError != null) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = bannerError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissError,
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Dismiss error",
                                        tint = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // 4. Compact 4-Metric HUD Summary Strip
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TelemetryMiniCard(
                            icon = Icons.Filled.CheckCircle,
                            value = "$openTasksCount",
                            label = "Tasks",
                            accent = ReactorOrange,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniCard(
                            icon = Icons.Filled.PlayCircle,
                            value = "$ytCount",
                            label = "YouTube",
                            accent = IceCyan,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniCard(
                            icon = Icons.Filled.Home,
                            value = "$activeHomeCount",
                            label = "Home On",
                            accent = SignalEmerald,
                            modifier = Modifier.weight(1f)
                        )
                        TelemetryMiniCard(
                            icon = Icons.Filled.Memory,
                            value = "${memories.size}",
                            label = "Memory",
                            accent = ReactorAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // 5. Quick "Hey Ultron" Voice Command Chips
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "QUICK VOICE PROTOCOLS",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(QUICK_COMMANDS) { qc ->
                                AssistChip(
                                    onClick = { onSubmitCommand(qc.command, CommandSource.QUICK_ACTION) },
                                    label = {
                                        Text(
                                            text = qc.label,
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Filled.Bolt,
                                            contentDescription = null,
                                            tint = ReactorAmber,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    colors = AssistChipDefaults.assistChipColors(
                                        containerColor = HudCardElevated,
                                        labelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = BorderStroke(1.dp, HudBorderSubtle),
                                    modifier = Modifier.testTag("quick_chip_${qc.label.lowercase().replace(" ", "_")}")
                                )
                            }
                        }
                    }
                }

                // 6. Command Feed Header
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "COMMAND EXECUTION LOG",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (tasks.isEmpty() && automations.isEmpty()) {
                            OutlinedButton(
                                onClick = onInstallStarterKit,
                                border = BorderStroke(1.dp, ReactorOrange.copy(alpha = 0.6f)),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.testTag("install_starter_kit_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RocketLaunch,
                                    contentDescription = null,
                                    tint = ReactorAmber,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(R.string.load_starter_kit),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ReactorAmber
                                )
                            }
                        }
                    }
                }

                // 7. Command Timeline or Empty State
                if (commandLogs.isEmpty()) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = HudCardSurface.copy(alpha = 0.7f)),
                            border = BorderStroke(1.dp, HudBorderSubtle),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    tint = IceCyan,
                                    modifier = Modifier.size(32.dp)
                                )
                                Text(
                                    text = stringResource(R.string.empty_commands_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.empty_commands_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(commandLogs, key = { it.id }) { log ->
                        CommandLogCard(
                            log = log,
                            onDelete = { onDeleteLog(log.id) },
                            onLaunchTarget = { target ->
                                LocalCommandRouter.targetAppToAction(target, title = log.prompt, body = log.reply)
                                    ?.let(onLaunchExternal)
                            }
                        )
                    }
                }

                item { Spacer(modifier = Modifier.height(16.dp)) }
            }

            // 8. Persistent Command Console Input Bar
            Surface(
                color = HudCardSurface.copy(alpha = 0.96f),
                tonalElevation = 4.dp,
                border = BorderStroke(1.dp, HudBorderSubtle),
                shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onToggleVoiceListen,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(if (voiceState.listening) IceCyan else ReactorContainer)
                            .testTag("console_mic_button")
                    ) {
                        Icon(
                            imageVector = if (voiceState.listening) Icons.Filled.Stop else Icons.Filled.Mic,
                            contentDescription = stringResource(R.string.cd_voice_orb),
                            tint = if (voiceState.listening) ObsidianVoid else ReactorAmber
                        )
                    }

                    OutlinedTextField(
                        value = textInput,
                        onValueChange = { textInput = it },
                        placeholder = {
                            Text(
                                text = stringResource(R.string.command_input_hint),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(
                            onSend = {
                                if (textInput.isNotBlank() && !execState.processing) {
                                    onSubmitCommand(textInput, CommandSource.TEXT)
                                    textInput = ""
                                }
                            }
                        ),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = IceCyan,
                            unfocusedBorderColor = HudBorderSubtle,
                            focusedContainerColor = ObsidianVoid.copy(alpha = 0.65f),
                            unfocusedContainerColor = ObsidianVoid.copy(alpha = 0.5f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("command_text_input")
                    )

                    Button(
                        onClick = {
                            if (textInput.isNotBlank() && !execState.processing) {
                                onSubmitCommand(textInput, CommandSource.TEXT)
                                textInput = ""
                            }
                        },
                        enabled = textInput.isNotBlank() && !execState.processing,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ReactorOrange,
                            contentColor = ObsidianVoid
                        ),
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("send_command_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.cd_send_command),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TelemetryMiniCard(
    icon: ImageVector,
    value: String,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = HudCardSurface.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, HudBorderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun CommandLogCard(
    log: CommandLog,
    onDelete: () -> Unit,
    onLaunchTarget: (String) -> Unit
) {
    val isLocal = log.processor == CommandProcessor.LOCAL.id
    val badgeBg = if (isLocal) CyanContainer else ReactorContainer
    val badgeColor = if (isLocal) IceCyan else ReactorAmber

    Card(
        colors = CardDefaults.cardColors(containerColor = HudCardSurface.copy(alpha = 0.88f)),
        border = BorderStroke(1.dp, HudBorderSubtle),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = badgeBg,
                    border = BorderStroke(1.dp, badgeColor.copy(alpha = 0.4f))
                ) {
                    Text(
                        text = if (isLocal) "LOCAL ENGINE" else "GEMINI BRAIN",
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_item),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = log.prompt,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Text(
                text = log.reply,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (log.actionTaken.isNotBlank() || log.targetApp.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (log.actionTaken.isNotBlank()) {
                        Text(
                            text = "⚡ ${log.actionTaken}",
                            style = MaterialTheme.typography.labelMedium,
                            color = SignalEmerald,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (log.targetApp.isNotBlank() && log.targetApp != "NONE") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = CyanContainer,
                            border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.5f)),
                            modifier = Modifier.clickable { onLaunchTarget(log.targetApp) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Open",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = IceCyan
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                                    contentDescription = stringResource(R.string.cd_launch_external),
                                    tint = IceCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
