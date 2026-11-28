package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.signOutUser
import com.example.data.UltronAiBrain
import com.example.data.UltronRepository
import com.example.model.CommandSource
import com.example.model.UiState
import com.example.ui.components.AuthScreen
import com.example.ui.components.CyberGridBackground
import com.example.ui.screens.AutomationHubScreen
import com.example.ui.screens.CoreCommandScreen
import com.example.ui.screens.MemoryVoiceScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.DeepSpaceSurface
import com.example.ui.theme.IceCyan
import com.example.ui.theme.ReactorAmber
import com.example.ui.theme.ReactorContainer
import com.example.viewmodel.UltronUiEvent
import com.example.viewmodel.UltronViewModel
import com.example.voice.LocalCommandRouter
import com.example.voice.VoiceAssistantEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class NavDestination(
    val routeId: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_DESTINATIONS = listOf(
    NavDestination("core_command", R.string.tab_core, Icons.Filled.Mic, Icons.Outlined.Mic),
    NavDestination("automation_hub", R.string.tab_hub, Icons.Filled.Hub, Icons.Outlined.Hub),
    NavDestination("ultron_tasks", R.string.tab_tasks, Icons.Filled.Checklist, Icons.Outlined.Checklist),
    NavDestination("memory_voice", R.string.tab_memory, Icons.Filled.Memory, Icons.Outlined.Memory)
)

@Composable
fun UltronApp() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            onAuthSuccess = {
                currentUser = Firebase.auth.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            MainUltronShell(
                currentUserId = uid,
                userDisplayName = user.displayName ?: "Commander",
                userEmail = user.email ?: ""
            )
        }
    }
}

@Composable
private fun MainUltronShell(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: UltronViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                UltronViewModel(
                    repository = UltronRepository(db),
                    aiBrain = UltronAiBrain(),
                    currentUserId = currentUserId,
                    authDisplayName = userDisplayName
                )
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()
    val automationsState by viewModel.automationsState.collectAsStateWithLifecycle()
    val logsState by viewModel.commandLogsState.collectAsStateWithLifecycle()
    val execState by viewModel.execState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val memories = (memoriesState as? UiState.Success)?.data.orEmpty()
    val automations = (automationsState as? UiState.Success)?.data.orEmpty()
    val commandLogs = (logsState as? UiState.Success)?.data.orEmpty()

    // Local SpeechRecognizer + TextToSpeech Voice Engine
    val voiceEngine = remember(context) {
        VoiceAssistantEngine(
            context = context,
            onFinalTranscript = { spokenText ->
                viewModel.submitCommand(spokenText, CommandSource.VOICE)
            }
        )
    }
    DisposableEffect(voiceEngine) {
        onDispose { voiceEngine.destroy() }
    }
    val voiceState by voiceEngine.state.collectAsStateWithLifecycle()

    // Keep TTS tuning synced with Firestore profile
    LaunchedEffect(profile?.voicePitch, profile?.voiceRate) {
        if (profile != null) {
            voiceEngine.updateVoiceTuning(
                pitch = profile.voicePitch.toFloat(),
                rate = profile.voiceRate.toFloat()
            )
        }
    }

    // Handle one-shot TTS replies, real Android Intent/Hardware dispatches, and snackbars
    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                is UltronUiEvent.Speak -> voiceEngine.speak(event.text)
                is UltronUiEvent.LaunchAction -> {
                    val resultMsg = LocalCommandRouter.executeExternalAction(context, event.action)
                    snackbarHostState.showSnackbar(resultMsg)
                }
                is UltronUiEvent.ShowMessage -> {
                    snackbarHostState.showSnackbar(event.message)
                }
            }
        }
    }

    // Runtime RECORD_AUDIO permission request flow
    val micPermissionDeniedMsg = stringResource(R.string.mic_permission_needed)
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceEngine.startListening()
        } else {
            scope.launch { snackbarHostState.showSnackbar(micPermissionDeniedMsg) }
        }
    }

    val onToggleVoiceListen: () -> Unit = {
        if (voiceState.listening) {
            voiceEngine.stopListening()
        } else {
            val hasMic = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasMic) {
                voiceEngine.startListening()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    // BackHandler returns from secondary tabs back to Core Command screen
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    CyberGridBackground {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = DeepSpaceSurface.copy(alpha = 0.96f),
                            tonalElevation = 0.dp
                        ) {
                            NAV_DESTINATIONS.forEachIndexed { index, dest ->
                                val selected = selectedTab == index
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { selectedTab = index },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ReactorAmber,
                                        selectedTextColor = ReactorAmber,
                                        indicatorColor = ReactorContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_tab_${dest.routeId}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = DeepSpaceSurface.copy(alpha = 0.94f),
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            NAV_DESTINATIONS.forEachIndexed { index, dest ->
                                val selected = selectedTab == index
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { selectedTab = index },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = ReactorAmber,
                                        selectedTextColor = ReactorAmber,
                                        indicatorColor = ReactorContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("rail_tab_${dest.routeId}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (selectedTab) {
                            0 -> CoreCommandScreen(
                                profile = profile,
                                tasks = tasks,
                                memories = memories,
                                automations = automations,
                                commandLogs = commandLogs,
                                voiceState = voiceState,
                                execState = execState,
                                onToggleVoiceListen = onToggleVoiceListen,
                                onSubmitCommand = { cmd, src -> viewModel.submitCommand(cmd, src) },
                                onToggleVoiceReply = { enabled ->
                                    if (!enabled) voiceEngine.stopSpeaking()
                                    viewModel.toggleVoiceReplyEnabled(enabled)
                                },
                                onDeleteLog = { viewModel.deleteCommandLog(it) },
                                onLaunchExternal = { viewModel.triggerExternalAction(it) },
                                onInstallStarterKit = { viewModel.installStarterKit() },
                                onDismissError = {
                                    viewModel.dismissError()
                                    voiceEngine.clearVoiceError()
                                },
                                onSignOut = {
                                    voiceEngine.stopSpeaking()
                                    voiceEngine.stopListening()
                                    signOutUser(credentialManager, scope)
                                }
                            )

                            1 -> AutomationHubScreen(
                                profile = profile,
                                userEmail = userEmail,
                                automations = automations,
                                generatingAsset = execState.generatingAsset,
                                onGenerateYouTube = { topic, sched ->
                                    viewModel.generateYouTubeBlueprint(topic, sched)
                                },
                                onGenerateSocial = { topic, platform ->
                                    viewModel.generateSocialDraft(topic, platform)
                                },
                                onAddManualAutomation = { domain, title, sub, body, status, sched, platform ->
                                    viewModel.addManualAutomation(domain, title, sub, body, status, sched, platform)
                                },
                                onUpdateStatus = { id, status -> viewModel.updateAutomationStatus(id, status) },
                                onDeleteAutomation = { viewModel.deleteAutomation(it) },
                                onLaunchExternal = { viewModel.triggerExternalAction(it) }
                            )

                            2 -> TasksScreen(
                                tasks = tasks,
                                onAddTask = { title, cat, trig -> viewModel.addTask(title, cat, trig) },
                                onToggleTask = { id, done -> viewModel.toggleTask(id, done) },
                                onDeleteTask = { viewModel.deleteTask(it) },
                                onRunTaskWithUltron = { task ->
                                    selectedTab = 0
                                    viewModel.submitCommand(
                                        "Execute my task: ${task.title}",
                                        CommandSource.QUICK_ACTION
                                    )
                                },
                                onInstallStarterKit = { viewModel.installStarterKit() }
                            )

                            else -> MemoryVoiceScreen(
                                profile = profile,
                                memories = memories,
                                voiceState = voiceState,
                                onToggleMemory = { viewModel.toggleMemoryEnabled(it) },
                                onSaveIdentity = { name, ch, niche, sched, style ->
                                    viewModel.saveProfileIdentity(name, ch, niche, sched, style)
                                },
                                onAddMemory = { label, value, cat -> viewModel.addMemory(label, value, cat) },
                                onDeleteMemory = { viewModel.deleteMemory(it) },
                                onSaveVoiceSettings = { persona, pitch, rate, replyOn ->
                                    voiceEngine.updateVoiceTuning(pitch, rate)
                                    viewModel.saveVoiceSettings(persona, pitch, rate, replyOn)
                                },
                                onPreviewVoice = { persona, pitch, rate ->
                                    voiceEngine.updateVoiceTuning(pitch, rate)
                                    voiceEngine.speak(
                                        "Hey ${profile?.displayName ?: "Commander"}, this is Ultron Harmes using the ${persona.displayName} voice core. All systems online."
                                    )
                                },
                                onSaveElevenLabs = { enabled, apiKey, voiceId, modelId ->
                                    val saved = voiceEngine.saveElevenLabsConfig(
                                        enabled = enabled,
                                        apiKey = apiKey,
                                        voiceId = voiceId,
                                        modelId = modelId
                                    )
                                    scope.launch {
                                        val msg = when {
                                            saved.isActive -> "ElevenLabs AI Voice activated."
                                            enabled && !saved.isConfigured -> "Saved. Enter both API Key and Voice ID to activate ElevenLabs."
                                            else -> "Switched to on-device voice."
                                        }
                                        snackbarHostState.showSnackbar(msg)
                                    }
                                },
                                onTestElevenLabs = { apiKey, voiceId, modelId ->
                                    val name = profile?.displayName?.ifBlank { "Commander" } ?: "Commander"
                                    voiceEngine.testElevenLabsVoice(
                                        apiKey = apiKey,
                                        voiceId = voiceId,
                                        modelId = modelId,
                                        sampleText = "Hello $name, Ultron Harmes is online with your ElevenLabs voice. All systems ready.",
                                        onResult = { res ->
                                            scope.launch {
                                                res.onSuccess {
                                                    snackbarHostState.showSnackbar("ElevenLabs voice playing!")
                                                }
                                            }
                                        }
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
