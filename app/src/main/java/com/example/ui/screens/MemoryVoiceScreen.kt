package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MemoryCategory
import com.example.model.MemoryEntry
import com.example.model.UserProfile
import com.example.model.VoicePersona
import com.example.voice.ElevenLabsModel
import com.example.voice.VoiceEngineState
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MemoryVoiceScreen(
    profile: UserProfile?,
    memories: List<MemoryEntry>,
    voiceState: VoiceEngineState,
    onToggleMemory: (Boolean) -> Unit,
    onSaveIdentity: (
        displayName: String,
        channelName: String,
        niche: String,
        uploadSchedule: String,
        stylePreference: String
    ) -> Unit,
    onAddMemory: (label: String, factValue: String, category: MemoryCategory) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onSaveVoiceSettings: (VoicePersona, Float, Float, Boolean) -> Unit,
    onPreviewVoice: (VoicePersona, Float, Float) -> Unit,
    onSaveElevenLabs: (enabled: Boolean, apiKey: String, voiceId: String, modelId: String) -> Unit,
    onTestElevenLabs: (apiKey: String, voiceId: String, modelId: String) -> Unit
) {
    var displayName by remember { mutableStateOf(profile?.displayName ?: "") }
    var channelName by remember { mutableStateOf(profile?.channelName ?: "") }
    var niche by remember { mutableStateOf(profile?.niche ?: "") }
    var uploadSchedule by remember { mutableStateOf(profile?.uploadSchedule ?: "") }
    var stylePreference by remember { mutableStateOf(profile?.stylePreference ?: "") }

    var selectedPersona by remember {
        mutableStateOf(VoicePersona.fromRaw(profile?.voicePersona ?: VoicePersona.JATIN.id))
    }
    var voicePitch by remember { mutableFloatStateOf((profile?.voicePitch ?: 1.02).toFloat()) }
    var voiceRate by remember { mutableFloatStateOf((profile?.voiceRate ?: 1.08).toFloat()) }

    var elevenLabsEnabled by remember { mutableStateOf(voiceState.elevenLabsConfig.enabled) }
    var elevenLabsApiKey by remember { mutableStateOf(voiceState.elevenLabsConfig.apiKey) }
    var elevenLabsVoiceId by remember { mutableStateOf(voiceState.elevenLabsConfig.voiceId) }
    var elevenLabsModel by remember {
        mutableStateOf(ElevenLabsModel.fromId(voiceState.elevenLabsConfig.modelId))
    }
    var showApiKey by remember { mutableStateOf(false) }

    LaunchedEffect(profile?.updatedAt, profile?.displayName, profile?.voicePersona) {
        if (profile != null) {
            displayName = profile.displayName
            channelName = profile.channelName
            niche = profile.niche
            uploadSchedule = profile.uploadSchedule
            stylePreference = profile.stylePreference
            selectedPersona = VoicePersona.fromRaw(profile.voicePersona)
            voicePitch = profile.voicePitch.toFloat().coerceIn(0.5f, 2.0f)
            voiceRate = profile.voiceRate.toFloat().coerceIn(0.5f, 2.0f)
        }
    }

    LaunchedEffect(voiceState.elevenLabsConfig) {
        elevenLabsEnabled = voiceState.elevenLabsConfig.enabled
        if (elevenLabsApiKey.isEmpty() && voiceState.elevenLabsConfig.apiKey.isNotEmpty()) {
            elevenLabsApiKey = voiceState.elevenLabsConfig.apiKey
        }
        if (elevenLabsVoiceId.isEmpty() && voiceState.elevenLabsConfig.voiceId.isNotEmpty()) {
            elevenLabsVoiceId = voiceState.elevenLabsConfig.voiceId
        }
        elevenLabsModel = ElevenLabsModel.fromId(voiceState.elevenLabsConfig.modelId)
    }

    var showAddMemoryDialog by remember { mutableStateOf(false) }
    val memoryEnabled = profile?.memoryEnabled ?: true
    val voiceReplyEnabled = profile?.voiceReplyEnabled ?: true

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Text(
                    text = "Long-Term Memory & Voice",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // 1. Long-Term Memory Master Toggle (Step 6 in video)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                    border = BorderStroke(
                        1.dp,
                        if (memoryEnabled) ReactorOrange.copy(alpha = 0.6f) else HudBorderSubtle
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Memory,
                                contentDescription = null,
                                tint = if (memoryEnabled) ReactorOrange else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(28.dp)
                            )
                            Column {
                                Text(
                                    text = "Long-Term Memory",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Ultron recalls your channel, preferences, and facts across every voice session.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = memoryEnabled,
                            onCheckedChange = onToggleMemory,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = ReactorOrange
                            ),
                            modifier = Modifier.testTag("long_term_memory_switch")
                        )
                    }
                }
            }

            // 2. Core Identity & Creator Profile Card (Step 6 fields: Name, Channel, Niche, Upload, Style)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudCardElevated),
                    border = BorderStroke(1.dp, HudBorderSubtle),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "CORE IDENTITY MEMORY",
                            style = MaterialTheme.typography.labelMedium,
                            color = IceCyan
                        )

                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Name") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_name_input")
                        )
                        OutlinedTextField(
                            value = channelName,
                            onValueChange = { channelName = it },
                            label = { Text("YouTube Channel / Brand") },
                            placeholder = { Text("e.g. Beyond The Unknown") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = niche,
                            onValueChange = { niche = it },
                            label = { Text("Niche / Domain") },
                            placeholder = { Text("e.g. Space, Tech & Mysteries") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = uploadSchedule,
                            onValueChange = { uploadSchedule = it },
                            label = { Text("Upload Schedule") },
                            placeholder = { Text("e.g. Tue & Fri - 7:00 PM") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = stylePreference,
                            onValueChange = { stylePreference = it },
                            label = { Text("Style & Preferences") },
                            placeholder = { Text("e.g. Short hooks, dark visuals") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                onSaveIdentity(
                                    displayName,
                                    channelName,
                                    niche,
                                    uploadSchedule,
                                    stylePreference
                                )
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ReactorOrange,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("save_identity_button")
                        ) {
                            Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Save Core Identity", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // 2.5. ElevenLabs Custom AI Voice API Card
            item {
                val elevenActive = voiceState.elevenLabsConfig.isActive
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                    border = BorderStroke(
                        1.dp,
                        if (elevenActive) SignalEmerald.copy(alpha = 0.65f) else ReactorOrange.copy(alpha = 0.5f)
                    ),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.RecordVoiceOver,
                                    contentDescription = null,
                                    tint = if (elevenActive) SignalEmerald else ReactorAmber,
                                    modifier = Modifier.size(24.dp)
                                )
                                Column {
                                    Text(
                                        text = "ELEVENLABS VOICE API",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (elevenActive) SignalEmerald else ReactorAmber
                                    )
                                    Text(
                                        text = if (elevenActive) {
                                            "Active • Ultron speaks with your Voice ID"
                                        } else {
                                            "Enter your ElevenLabs API Key & Voice ID"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = elevenLabsEnabled,
                                onCheckedChange = { checked ->
                                    elevenLabsEnabled = checked
                                    onSaveElevenLabs(
                                        checked,
                                        elevenLabsApiKey,
                                        elevenLabsVoiceId,
                                        elevenLabsModel.id
                                    )
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = ObsidianVoid,
                                    checkedTrackColor = SignalEmerald
                                ),
                                modifier = Modifier.testTag("elevenlabs_enable_switch")
                            )
                        }

                        OutlinedTextField(
                            value = elevenLabsApiKey,
                            onValueChange = { elevenLabsApiKey = it },
                            label = { Text("ElevenLabs API Key") },
                            placeholder = { Text("sk_...") },
                            leadingIcon = {
                                Icon(Icons.Filled.Key, contentDescription = null, tint = ReactorAmber)
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { showApiKey = !showApiKey },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = if (showApiKey) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                        contentDescription = if (showApiKey) "Hide API key" else "Show API key"
                                    )
                                }
                            },
                            visualTransformation = if (showApiKey) {
                                VisualTransformation.None
                            } else {
                                PasswordVisualTransformation()
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("elevenlabs_api_key_input")
                        )

                        OutlinedTextField(
                            value = elevenLabsVoiceId,
                            onValueChange = { elevenLabsVoiceId = it },
                            label = { Text("ElevenLabs Voice ID") },
                            placeholder = { Text("e.g. 21m00Tcm4TlvDq8ikWAM") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("elevenlabs_voice_id_input")
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "VOICE MODEL",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                ElevenLabsModel.entries.forEach { model ->
                                    val selected = elevenLabsModel == model
                                    FilterChip(
                                        selected = selected,
                                        onClick = { elevenLabsModel = model },
                                        label = { Text(model.displayName) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = CyanContainer,
                                            selectedLabelColor = IceCyan
                                        ),
                                        modifier = Modifier.testTag("elevenlabs_model_${model.name.lowercase()}")
                                    )
                                }
                            }
                            Text(
                                text = elevenLabsModel.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        val elevenError = voiceState.lastVoiceError?.takeIf {
                            it.startsWith("ElevenLabs:", ignoreCase = true)
                        }
                        if (elevenError != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = elevenError,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    val shouldEnable = elevenLabsApiKey.isNotBlank() && elevenLabsVoiceId.isNotBlank()
                                    elevenLabsEnabled = shouldEnable || elevenLabsEnabled
                                    onSaveElevenLabs(
                                        elevenLabsEnabled,
                                        elevenLabsApiKey,
                                        elevenLabsVoiceId,
                                        elevenLabsModel.id
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ReactorOrange,
                                    contentColor = ObsidianVoid
                                ),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_elevenlabs_button")
                            ) {
                                Icon(Icons.Filled.Save, null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save", fontWeight = FontWeight.Bold)
                            }

                            OutlinedButton(
                                onClick = {
                                    elevenLabsEnabled = true
                                    onTestElevenLabs(
                                        elevenLabsApiKey,
                                        elevenLabsVoiceId,
                                        elevenLabsModel.id
                                    )
                                },
                                enabled = !voiceState.synthesizingVoice &&
                                    elevenLabsApiKey.isNotBlank() &&
                                    elevenLabsVoiceId.isNotBlank(),
                                border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.7f)),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("test_elevenlabs_button")
                            ) {
                                if (voiceState.synthesizingVoice) {
                                    CircularProgressIndicator(
                                        color = IceCyan,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp)
                                    )
                                } else {
                                    Icon(
                                        Icons.AutoMirrored.Filled.VolumeUp,
                                        null,
                                        tint = IceCyan,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text("Test Voice", color = IceCyan, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }

                        Text(
                            text = "Stored privately on this device only (never synced to Firestore).",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 3. Voice Studio (Step 2 in video: Jatin, Arjun, Meera, Ultron)
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                    border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.4f)),
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.GraphicEq, null, tint = IceCyan)
                                Text(
                                    text = "VOICE CORE STUDIO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IceCyan
                                )
                            }
                            OutlinedButton(
                                onClick = { onPreviewVoice(selectedPersona, voicePitch, voiceRate) },
                                border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.6f)),
                                modifier = Modifier.testTag("preview_voice_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, null, tint = IceCyan, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview", color = IceCyan)
                            }
                        }

                        VoicePersona.entries.forEach { persona ->
                            val isSelected = selectedPersona == persona
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (isSelected) ReactorContainer else HudCardElevated,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) ReactorOrange else HudBorderSubtle
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedPersona = persona
                                        voicePitch = persona.defaultPitch
                                        voiceRate = persona.defaultRate
                                        onSaveVoiceSettings(persona, voicePitch, voiceRate, voiceReplyEnabled)
                                    }
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = persona.displayName,
                                            style = MaterialTheme.typography.titleMedium,
                                            color = if (isSelected) ReactorAmber else MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = persona.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = SignalEmeraldContainer
                                        ) {
                                            Text(
                                                text = "ACTIVE",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SignalEmerald,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "Pitch: ${"%.2f".format(voicePitch)}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = voicePitch,
                                onValueChange = { voicePitch = it },
                                onValueChangeFinished = {
                                    onSaveVoiceSettings(selectedPersona, voicePitch, voiceRate, voiceReplyEnabled)
                                },
                                valueRange = 0.6f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ReactorOrange,
                                    activeTrackColor = ReactorOrange
                                )
                            )
                            Text(
                                text = "Speech Rate: ${"%.2f".format(voiceRate)}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Slider(
                                value = voiceRate,
                                onValueChange = { voiceRate = it },
                                onValueChangeFinished = {
                                    onSaveVoiceSettings(selectedPersona, voicePitch, voiceRate, voiceReplyEnabled)
                                },
                                valueRange = 0.7f..1.5f,
                                colors = SliderDefaults.colors(
                                    thumbColor = IceCyan,
                                    activeTrackColor = IceCyan
                                )
                            )
                        }
                    }
                }
            }

            // 4. Custom Memory Vault
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "SAVED MEMORY VAULT (${memories.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = { showAddMemoryDialog = true },
                        border = BorderStroke(1.dp, ReactorOrange.copy(alpha = 0.6f)),
                        modifier = Modifier.testTag("add_memory_button")
                    ) {
                        Icon(Icons.Filled.Add, null, tint = ReactorAmber, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add Fact", color = ReactorAmber)
                    }
                }
            }

            if (memories.isEmpty()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudCardSurface.copy(alpha = 0.7f)),
                        border = BorderStroke(1.dp, HudBorderSubtle),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.empty_memories_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.empty_memories_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(memories, key = { it.id }) { mem ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                        border = BorderStroke(1.dp, HudBorderSubtle),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = mem.label,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = SignalEmeraldContainer
                                    ) {
                                        Text(
                                            text = "SAVED",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SignalEmerald,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(Modifier.height(2.dp))
                                Text(
                                    text = mem.factValue,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onDeleteMemory(mem.id) },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(R.string.cd_delete_item),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showAddMemoryDialog) {
        AddMemoryDialog(
            onDismiss = { showAddMemoryDialog = false },
            onSave = { label, value, cat ->
                onAddMemory(label, value, cat)
                showAddMemoryDialog = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMemoryDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, MemoryCategory) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var value by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(MemoryCategory.PREFERENCE) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCardSurface,
        title = { Text("Save to Long-Term Memory") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text("Label (e.g. Thumbnail Style)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("Fact for Ultron to remember") },
                    maxLines = 3
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MemoryCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { if (label.isNotBlank() && value.isNotBlank()) onSave(label, value, category) },
                enabled = label.isNotBlank() && value.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ReactorOrange, contentColor = ObsidianVoid)
            ) {
                Text("Save Memory", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
