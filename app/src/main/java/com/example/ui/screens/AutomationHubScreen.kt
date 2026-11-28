package com.example.ui.screens

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.VolumeDown
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PowerSettingsNew
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoCall
import androidx.compose.material.icons.filled.Wifi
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
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AutomationDomain
import com.example.model.AutomationItem
import com.example.model.AutomationStatus
import com.example.model.ExternalAction
import com.example.model.UserProfile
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
fun AutomationHubScreen(
    profile: UserProfile?,
    userEmail: String,
    automations: List<AutomationItem>,
    generatingAsset: Boolean,
    onGenerateYouTube: (topic: String, schedule: String) -> Unit,
    onGenerateSocial: (topic: String, platform: String) -> Unit,
    onAddManualAutomation: (
        domain: AutomationDomain,
        title: String,
        subtitle: String,
        body: String,
        status: AutomationStatus,
        scheduleLabel: String,
        platform: String
    ) -> Unit,
    onUpdateStatus: (String, AutomationStatus) -> Unit,
    onDeleteAutomation: (String) -> Unit,
    onLaunchExternal: (ExternalAction) -> Unit
) {
    var selectedSection by rememberSaveable { mutableIntStateOf(0) }
    val sections = listOf("YouTube", "Home", "Social & Acct")

    var showAddHomeDialog by remember { mutableStateOf(false) }
    var showAddMeetingDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Automation Control Hub",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    sections.forEachIndexed { index, label ->
                        SegmentedButton(
                            selected = selectedSection == index,
                            onClick = { selectedSection = index },
                            shape = SegmentedButtonDefaults.itemShape(index, sections.size),
                            colors = SegmentedButtonDefaults.colors(
                                activeContainerColor = ReactorContainer,
                                activeContentColor = ReactorAmber,
                                inactiveContainerColor = HudCardSurface,
                                inactiveContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                activeBorderColor = ReactorOrange,
                                inactiveBorderColor = HudBorderSubtle
                            ),
                            modifier = Modifier.testTag("hub_segment_$index")
                        ) {
                            Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }

            when (selectedSection) {
                0 -> YouTubeHubSection(
                    profile = profile,
                    items = automations.filter { it.domain == AutomationDomain.YOUTUBE.id },
                    generating = generatingAsset,
                    onGenerate = onGenerateYouTube,
                    onUpdateStatus = onUpdateStatus,
                    onDelete = onDeleteAutomation,
                    onLaunchExternal = onLaunchExternal
                )
                1 -> HomeDeviceHubSection(
                    items = automations.filter { it.domain == AutomationDomain.HOME.id },
                    onToggleDevice = { item, active ->
                        onUpdateStatus(
                            item.id,
                            if (active) AutomationStatus.ACTIVE else AutomationStatus.INACTIVE
                        )
                    },
                    onDelete = onDeleteAutomation,
                    onLaunchExternal = onLaunchExternal,
                    onOpenAddDialog = { showAddHomeDialog = true }
                )
                else -> SocialAndAccountHubSection(
                    userEmail = userEmail,
                    socialItems = automations.filter { it.domain == AutomationDomain.SOCIAL.id },
                    meetingItems = automations.filter { it.domain == AutomationDomain.MEETING.id },
                    generating = generatingAsset,
                    onGenerateSocial = onGenerateSocial,
                    onUpdateStatus = onUpdateStatus,
                    onDelete = onDeleteAutomation,
                    onLaunchExternal = onLaunchExternal,
                    onOpenAddMeeting = { showAddMeetingDialog = true }
                )
            }
        }
    }

    if (showAddHomeDialog) {
        AddHomeDeviceDialog(
            onDismiss = { showAddHomeDialog = false },
            onSave = { name, room, trigger ->
                onAddManualAutomation(
                    AutomationDomain.HOME,
                    name,
                    "Voice phrase: Turn on $name",
                    trigger,
                    AutomationStatus.INACTIVE,
                    "Voice / Manual",
                    room.ifBlank { "Smart Home" }
                )
                showAddHomeDialog = false
            }
        )
    }

    if (showAddMeetingDialog) {
        AddMeetingNoteDialog(
            onDismiss = { showAddMeetingDialog = false },
            onSave = { title, schedule, notes ->
                onAddManualAutomation(
                    AutomationDomain.MEETING,
                    title,
                    "Meeting & Call Brief",
                    notes,
                    AutomationStatus.ACTIVE,
                    schedule.ifBlank { "Today" },
                    "Google Meet"
                )
                showAddMeetingDialog = false
            }
        )
    }
}

@Composable
private fun YouTubeHubSection(
    profile: UserProfile?,
    items: List<AutomationItem>,
    generating: Boolean,
    onGenerate: (String, String) -> Unit,
    onUpdateStatus: (String, AutomationStatus) -> Unit,
    onDelete: (String) -> Unit,
    onLaunchExternal: (ExternalAction) -> Unit
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var schedule by rememberSaveable { mutableStateOf(profile?.uploadSchedule?.ifBlank { "Fri • 7:00 PM" } ?: "Fri • 7:00 PM") }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Channel Header + Real Studio Launchers
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                border = BorderStroke(1.dp, ReactorOrange.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "ULTRON • YOUTUBE MANAGING",
                                style = MaterialTheme.typography.labelSmall,
                                color = ReactorAmber
                            )
                            Text(
                                text = profile?.channelName?.ifBlank { "Set Channel in Memory Tab" }
                                    ?: "YouTube Command Center",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val meta = listOfNotNull(
                                profile?.niche?.takeIf { it.isNotBlank() },
                                profile?.uploadSchedule?.takeIf { it.isNotBlank() }
                            ).joinToString(" • ")
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(
                            imageVector = Icons.Filled.PlayCircle,
                            contentDescription = null,
                            tint = ReactorOrange,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.LaunchPackageOrUrl(
                                        "com.google.android.apps.youtube.creator",
                                        "https://studio.youtube.com",
                                        "YouTube Studio"
                                    )
                                )
                            },
                            border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_youtube_studio_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, null, tint = IceCyan, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YT Studio", color = IceCyan)
                        }
                        OutlinedButton(
                            onClick = {
                                onLaunchExternal(ExternalAction.OpenUrl("https://www.youtube.com", "YouTube"))
                            },
                            border = BorderStroke(1.dp, HudBorderSubtle),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("open_youtube_app_button")
                        ) {
                            Icon(Icons.Filled.PlayCircle, null, tint = ReactorAmber, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("YouTube", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }

        // AI Video Blueprint Generator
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.AutoAwesome, null, tint = IceCyan, modifier = Modifier.size(20.dp))
                        Text(
                            text = "AI Video Title, Hook & Script Generator",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Video topic or idea") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("youtube_topic_input")
                    )

                    OutlinedTextField(
                        value = schedule,
                        onValueChange = { schedule = it },
                        label = { Text("Target upload slot (e.g. Fri 7:00 PM)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            if (topic.isNotBlank()) {
                                onGenerate(topic, schedule)
                                topic = ""
                            }
                        },
                        enabled = topic.isNotBlank() && !generating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ReactorOrange,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_youtube_blueprint_button")
                    ) {
                        if (generating) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = ObsidianVoid, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Generating with Gemini...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Generate & Schedule Blueprint", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Video Queue Items
        if (items.isEmpty()) {
            item {
                EmptyHubCard(
                    title = "No YouTube videos queued",
                    subtitle = "Generate an AI video blueprint above or tell Ultron by voice to schedule an upload."
                )
            }
        } else {
            items(items, key = { it.id }) { item ->
                AutomationContentCard(
                    item = item,
                    onCycleStatus = {
                        val next = when (AutomationStatus.fromRaw(item.status)) {
                            AutomationStatus.DRAFT -> AutomationStatus.SCHEDULED
                            AutomationStatus.SCHEDULED -> AutomationStatus.PUBLISHED
                            else -> AutomationStatus.DRAFT
                        }
                        onUpdateStatus(item.id, next)
                    },
                    onShare = {
                        onLaunchExternal(
                            ExternalAction.ShareText(
                                text = "${item.title}\n\n${item.subtitle}\n\n${item.body}",
                                title = item.title
                            )
                        )
                    },
                    onDelete = { onDelete(item.id) }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HomeDeviceHubSection(
    items: List<AutomationItem>,
    onToggleDevice: (AutomationItem, Boolean) -> Unit,
    onDelete: (String) -> Unit,
    onLaunchExternal: (ExternalAction) -> Unit,
    onOpenAddDialog: () -> Unit
) {
    var torchOn by rememberSaveable { mutableStateOf(false) }

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Real Local Device Hardware & System Controls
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
                    Text(
                        text = "LOCAL DEVICE & HARDWARE CONTROLS",
                        style = MaterialTheme.typography.labelMedium,
                        color = IceCyan
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        HardwareControlPill(
                            icon = Icons.Filled.FlashlightOn,
                            label = if (torchOn) "Torch ON" else "Torch OFF",
                            highlighted = torchOn,
                            testTag = "local_flashlight_button",
                            onClick = {
                                torchOn = !torchOn
                                onLaunchExternal(ExternalAction.ToggleFlashlight(torchOn))
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.AutoMirrored.Filled.VolumeUp,
                            label = "Vol +",
                            highlighted = false,
                            testTag = "local_vol_up_button",
                            onClick = { onLaunchExternal(ExternalAction.AdjustVolume(+1)) }
                        )
                        HardwareControlPill(
                            icon = Icons.AutoMirrored.Filled.VolumeDown,
                            label = "Vol -",
                            highlighted = false,
                            testTag = "local_vol_down_button",
                            onClick = { onLaunchExternal(ExternalAction.AdjustVolume(-1)) }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Timer,
                            label = "5m Timer",
                            highlighted = false,
                            testTag = "local_timer_button",
                            onClick = { onLaunchExternal(ExternalAction.SetTimer(300, "Ultron Focus Timer")) }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Alarm,
                            label = "7:30 Alarm",
                            highlighted = false,
                            testTag = "local_alarm_button",
                            onClick = { onLaunchExternal(ExternalAction.SetAlarm(7, 30, "Ultron Morning Briefing")) }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Home,
                            label = "Google Home",
                            highlighted = false,
                            testTag = "open_google_home_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.LaunchPackageOrUrl(
                                        "com.google.android.apps.chromecast.app",
                                        "https://home.google.com",
                                        "Google Home"
                                    )
                                )
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Wifi,
                            label = "Wi-Fi",
                            highlighted = false,
                            testTag = "open_wifi_settings_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.OpenSettings(Settings.ACTION_WIFI_SETTINGS, "Wi-Fi")
                                )
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Bluetooth,
                            label = "Bluetooth",
                            highlighted = false,
                            testTag = "open_bluetooth_settings_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.OpenSettings(Settings.ACTION_BLUETOOTH_SETTINGS, "Bluetooth")
                                )
                            }
                        )
                    }
                }
            }
        }

        // Smart Home Scenes & Devices Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SMART HOME SCENES & DEVICES",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenAddDialog,
                    border = BorderStroke(1.dp, ReactorOrange.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("add_home_device_button")
                ) {
                    Icon(Icons.Filled.Add, null, tint = ReactorAmber, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Scene", color = ReactorAmber)
                }
            }
        }

        if (items.isEmpty()) {
            item {
                EmptyHubCard(
                    title = "No Smart Home devices configured",
                    subtitle = "Add a room device or scene (e.g., Studio Key Light, Recording Mode) to toggle by tap or voice."
                )
            }
        } else {
            items(items, key = { it.id }) { item ->
                val isActive = item.status == AutomationStatus.ACTIVE.id
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isActive) SignalEmeraldContainer.copy(alpha = 0.55f) else HudCardSurface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (isActive) SignalEmerald.copy(alpha = 0.6f) else HudBorderSubtle
                    ),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .background(
                                    if (isActive) SignalEmerald.copy(alpha = 0.2f) else HudCardElevated,
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PowerSettingsNew,
                                contentDescription = null,
                                tint = if (isActive) SignalEmerald else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${item.platform.ifBlank { "Smart Home" }} • ${item.subtitle.ifBlank { "Voice controlled" }}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2
                            )
                        }
                        Switch(
                            checked = isActive,
                            onCheckedChange = { onToggleDevice(item, it) },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = ObsidianVoid,
                                checkedTrackColor = SignalEmerald
                            )
                        )
                        IconButton(
                            onClick = { onDelete(item.id) },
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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialAndAccountHubSection(
    userEmail: String,
    socialItems: List<AutomationItem>,
    meetingItems: List<AutomationItem>,
    generating: Boolean,
    onGenerateSocial: (String, String) -> Unit,
    onUpdateStatus: (String, AutomationStatus) -> Unit,
    onDelete: (String) -> Unit,
    onLaunchExternal: (ExternalAction) -> Unit,
    onOpenAddMeeting: () -> Unit
) {
    var topic by rememberSaveable { mutableStateOf("") }
    var selectedPlatform by rememberSaveable { mutableStateOf("Instagram") }
    val platforms = listOf("Instagram", "X", "LinkedIn", "YouTube Post")

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Connected Account & Workspace Quick Launchers
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = HudCardSurface),
                border = BorderStroke(1.dp, SignalEmerald.copy(alpha = 0.45f)),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Filled.VerifiedUser, null, tint = SignalEmerald, modifier = Modifier.size(20.dp))
                        Column {
                            Text(
                                text = "ACCOUNT AUTOMATION CONNECTED",
                                style = MaterialTheme.typography.labelSmall,
                                color = SignalEmerald
                            )
                            Text(
                                text = userEmail.ifBlank { "Google Account Active" },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        HardwareControlPill(
                            icon = Icons.Filled.VideoCall,
                            label = "Google Meet",
                            highlighted = false,
                            testTag = "launch_meet_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.LaunchPackageOrUrl(
                                        "com.google.android.apps.tachyon",
                                        "https://meet.google.com/new",
                                        "Google Meet"
                                    )
                                )
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.CalendarMonth,
                            label = "Calendar",
                            highlighted = false,
                            testTag = "launch_calendar_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.CreateCalendarEvent("Ultron Sync", "Scheduled via Ultron Harmes")
                                )
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Email,
                            label = "Gmail",
                            highlighted = false,
                            testTag = "launch_gmail_button",
                            onClick = {
                                onLaunchExternal(
                                    ExternalAction.ComposeEmail("", "Update from Ultron Harmes", "")
                                )
                            }
                        )
                        HardwareControlPill(
                            icon = Icons.Filled.Call,
                            label = "Dialer",
                            highlighted = false,
                            testTag = "launch_dialer_button",
                            onClick = { onLaunchExternal(ExternalAction.DialNumber("")) }
                        )
                    }
                }
            }
        }

        // AI Social Post Drafter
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
                        text = "AI Social Media Post Studio",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        platforms.forEach { p ->
                            FilterChip(
                                selected = selectedPlatform == p,
                                onClick = { selectedPlatform = p },
                                label = { Text(p) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = CyanContainer,
                                    selectedLabelColor = IceCyan
                                )
                            )
                        }
                    }
                    OutlinedTextField(
                        value = topic,
                        onValueChange = { topic = it },
                        label = { Text("Post topic or announcement") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("social_topic_input")
                    )
                    Button(
                        onClick = {
                            if (topic.isNotBlank()) {
                                onGenerateSocial(topic, selectedPlatform)
                                topic = ""
                            }
                        },
                        enabled = topic.isNotBlank() && !generating,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IceCyan,
                            contentColor = ObsidianVoid
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("generate_social_post_button")
                    ) {
                        if (generating) {
                            CircularProgressIndicator(Modifier.size(20.dp), color = ObsidianVoid, strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text("Drafting post...")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Draft $selectedPlatform Post", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Social Queue
        item {
            Text(
                text = "SOCIAL POST QUEUE (${socialItems.size})",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (socialItems.isEmpty()) {
            item {
                EmptyHubCard(
                    title = "No social posts queued",
                    subtitle = "Draft a caption above and tap Share to publish straight to Instagram, X, or LinkedIn."
                )
            }
        } else {
            items(socialItems, key = { it.id }) { item ->
                AutomationContentCard(
                    item = item,
                    onCycleStatus = {
                        val next = if (item.status == AutomationStatus.PUBLISHED.id) {
                            AutomationStatus.DRAFT
                        } else {
                            AutomationStatus.PUBLISHED
                        }
                        onUpdateStatus(item.id, next)
                    },
                    onShare = {
                        onLaunchExternal(
                            ExternalAction.ShareText(
                                text = item.body.ifBlank { item.title },
                                title = item.title
                            )
                        )
                    },
                    onDelete = { onDelete(item.id) }
                )
            }
        }

        // Meetings & Calls Notes
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "MEETINGS & CALL BRIEFS (${meetingItems.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedButton(
                    onClick = onOpenAddMeeting,
                    border = BorderStroke(1.dp, IceCyan.copy(alpha = 0.6f)),
                    modifier = Modifier.testTag("add_meeting_note_button")
                ) {
                    Icon(Icons.Filled.Add, null, tint = IceCyan, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add Note", color = IceCyan)
                }
            }
        }
        if (meetingItems.isEmpty()) {
            item {
                EmptyHubCard(
                    title = "No meeting notes logged",
                    subtitle = "Ask Ultron to log call details or add a meeting brief to keep follow-ups synced."
                )
            }
        } else {
            items(meetingItems, key = { it.id }) { item ->
                AutomationContentCard(
                    item = item,
                    onCycleStatus = {
                        val next = if (item.status == AutomationStatus.COMPLETED.id) {
                            AutomationStatus.ACTIVE
                        } else {
                            AutomationStatus.COMPLETED
                        }
                        onUpdateStatus(item.id, next)
                    },
                    onShare = {
                        onLaunchExternal(
                            ExternalAction.CreateCalendarEvent(
                                title = item.title,
                                description = item.body
                            )
                        )
                    },
                    onDelete = { onDelete(item.id) }
                )
            }
        }
    }
}

@Composable
private fun HardwareControlPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) ReactorContainer else HudCardElevated,
        border = BorderStroke(1.dp, if (highlighted) ReactorOrange else HudBorderSubtle),
        modifier = Modifier
            .testTag(testTag)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) ReactorAmber else IceCyan,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (highlighted) ReactorAmber else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun AutomationContentCard(
    item: AutomationItem,
    onCycleStatus: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val statusEnum = AutomationStatus.fromRaw(item.status)
    val statusColor = when (statusEnum) {
        AutomationStatus.PUBLISHED, AutomationStatus.COMPLETED, AutomationStatus.ACTIVE -> SignalEmerald
        AutomationStatus.SCHEDULED -> IceCyan
        else -> ReactorAmber
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = HudCardSurface),
        border = BorderStroke(1.dp, HudBorderSubtle),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                        modifier = Modifier.clickable(onClick = onCycleStatus)
                    ) {
                        Text(
                            text = statusEnum.label.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    if (item.platform.isNotBlank()) {
                        Text(
                            text = item.platform,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row {
                    IconButton(onClick = onShare, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share or launch",
                            tint = IceCyan,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(48.dp)) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (item.subtitle.isNotBlank()) {
                Text(
                    text = item.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (item.scheduleLabel.isNotBlank()) {
                Text(
                    text = "Schedule: ${item.scheduleLabel}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ReactorAmber
                )
            }

            AnimatedVisibility(visible = expanded && item.body.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = ObsidianVoid.copy(alpha = 0.65f),
                    border = BorderStroke(1.dp, HudBorderSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = item.body,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyHubCard(title: String, subtitle: String) {
    Card(
        colors = CardDefaults.cardColors(containerColor = HudCardSurface.copy(alpha = 0.7f)),
        border = BorderStroke(1.dp, HudBorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AddHomeDeviceDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var room by remember { mutableStateOf("Studio") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCardSurface,
        title = { Text("Add Smart Home Scene / Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Device or Scene Name") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = room,
                    onValueChange = { room = it },
                    label = { Text("Room / Zone") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Automation notes") },
                    maxLines = 3
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (name.isNotBlank()) onSave(name, room, notes) },
                enabled = name.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = ReactorOrange, contentColor = ObsidianVoid)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun AddMeetingNoteDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var schedule by remember { mutableStateOf("Today • 4:00 PM") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = HudCardSurface,
        title = { Text("Add Meeting / Call Brief") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Meeting or Caller") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = schedule,
                    onValueChange = { schedule = it },
                    label = { Text("Time / Date") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Action items & follow-ups") },
                    maxLines = 4
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (title.isNotBlank()) onSave(title, schedule, notes) },
                enabled = title.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = IceCyan, contentColor = ObsidianVoid)
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
