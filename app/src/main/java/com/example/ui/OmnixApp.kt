package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.core.AppLanguage
import com.example.core.OmnixStrings
import com.example.core.PendingSensitiveAction
import com.example.core.SensitiveActionType
import com.example.core.stringsFor
import com.example.data.local.MemoryCategory
import com.example.data.local.NoteReminderEntity
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CreateNoteReminderDialog
import com.example.ui.components.OmnixBrandHeader
import com.example.ui.components.SensitiveActionConfirmDialog
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.LifeToolsAndAiStudioScreen
import com.example.ui.screens.MemoryManagerScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VoiceAssistantScreen
import com.example.ui.theme.LocalOmnixPalette
import com.example.ui.theme.OmnixTheme

object OmnixRoutes {
    const val DASHBOARD = "dashboard"
    const val CHAT = "chat"
    const val VOICE = "voice"
    const val CONTROL = "control"
    const val HUB = "hub"
    const val NOTES = "notes"
    const val MEMORY = "memory"
    const val SETTINGS = "settings"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun OmnixRoot(
    launchRoute: String? = null,
    launchVoicePrompt: String? = null,
    onConsumedLaunchRoute: () -> Unit = {},
    onConsumedLaunchVoicePrompt: () -> Unit = {},
    viewModel: OmnixViewModel = viewModel()
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    OmnixTheme(
        isDarkTheme = settings.isDarkTheme,
        accentPalette = settings.accentPalette
    ) {
        OmnixApp(
            viewModel = viewModel,
            launchRoute = launchRoute,
            launchVoicePrompt = launchVoicePrompt,
            onConsumedLaunchRoute = onConsumedLaunchRoute,
            onConsumedLaunchVoicePrompt = onConsumedLaunchVoicePrompt
        )
    }
}

private fun launchAppUrlShareSheet(
    context: Context,
    appUrl: String,
    strings: OmnixStrings
) {
    val shareBody = "${strings.shareAppMessagePrefix}\n$appUrl"
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, strings.appName)
        putExtra(Intent.EXTRA_TEXT, shareBody)
    }
    context.startActivity(Intent.createChooser(intent, strings.shareAppChooserTitle))
}

private fun openExternalUrl(
    context: Context,
    url: String,
    onFailed: () -> Unit
) {
    try {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    } catch (_: Exception) {
        onFailed()
    }
}

@Composable
fun OmnixApp(
    viewModel: OmnixViewModel,
    launchRoute: String? = null,
    launchVoicePrompt: String? = null,
    onConsumedLaunchRoute: () -> Unit = {},
    onConsumedLaunchVoicePrompt: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = LocalOmnixPalette.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val chatSearchResults by viewModel.chatSearchResults.collectAsStateWithLifecycle()
    val streamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val allNotesAndReminders by viewModel.allNotesAndReminders.collectAsStateWithLifecycle()
    val activeReminders by viewModel.activeReminders.collectAsStateWithLifecycle()
    val notesOnly by viewModel.notesOnly.collectAsStateWithLifecycle()

    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceRms by viewModel.voiceRms.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val availableTtsVoices by viewModel.availableTtsVoices.collectAsStateWithLifecycle()
    val ttsVolume by viewModel.ttsVolume.collectAsStateWithLifecycle()
    val wakeRuntimeState by viewModel.wakeRuntimeState.collectAsStateWithLifecycle()
    val wakeCapabilityReport by viewModel.wakeCapabilityReport.collectAsStateWithLifecycle()
    val isBluetoothMicConnected by viewModel.isBluetoothMicConnected.collectAsStateWithLifecycle()

    val pendingSensitiveAction by viewModel.pendingSensitiveAction.collectAsStateWithLifecycle()
    val pendingSensitiveMemory by viewModel.pendingSensitiveMemory.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val pendingUpdateDialog by viewModel.pendingUpdateDialog.collectAsStateWithLifecycle()
    val phoneControlState by viewModel.phoneControlState.collectAsStateWithLifecycle()
    val incomingEvents by viewModel.incomingEvents.collectAsStateWithLifecycle()
    val isNotificationAccessGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val isAuthBusy by viewModel.isAuthBusy.collectAsStateWithLifecycle()
    val firebaseConfigStatus by viewModel.firebaseConfigStatus.collectAsStateWithLifecycle()
    val backendHealthState by viewModel.backendHealthState.collectAsStateWithLifecycle()
    val billingUiState by viewModel.billingUiState.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val diagnostics by viewModel.diagnostics.collectAsStateWithLifecycle()
    val weatherState by viewModel.weatherState.collectAsStateWithLifecycle()
    val currencyRates by viewModel.currencyRates.collectAsStateWithLifecycle()
    val aiStudioState by viewModel.aiStudioState.collectAsStateWithLifecycle()

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPhoneControlStatus()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val strings = remember(settings.language) { stringsFor(settings.language) }

    var createDialogMode by remember { mutableStateOf<Boolean?>(null) }
    var editingNoteItem by remember { mutableStateOf<NoteReminderEntity?>(null) }
    var launchVoiceInChat by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.attemptAutoSignIn(context)
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val navigateToRoute: (String) -> Unit = { route ->
        val resolved = when (route) {
            OmnixRoutes.DASHBOARD,
            OmnixRoutes.CHAT,
            OmnixRoutes.VOICE,
            OmnixRoutes.CONTROL,
            OmnixRoutes.HUB,
            OmnixRoutes.NOTES,
            OmnixRoutes.MEMORY,
            OmnixRoutes.SETTINGS -> route
            else -> OmnixRoutes.DASHBOARD
        }
        navController.navigate(resolved) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.navigationEvent.collect { targetRoute ->
            navigateToRoute(targetRoute)
        }
    }

    LaunchedEffect(launchRoute, settings.hasCompletedOnboarding) {
        if (!launchRoute.isNullOrBlank() && settings.hasCompletedOnboarding) {
            navigateToRoute(launchRoute)
            onConsumedLaunchRoute()
        }
    }

    LaunchedEffect(launchVoicePrompt, settings.hasCompletedOnboarding) {
        if (!launchVoicePrompt.isNullOrBlank() && settings.hasCompletedOnboarding) {
            navigateToRoute(OmnixRoutes.VOICE)
            viewModel.sendChatMessage(
                rawPrompt = launchVoicePrompt,
                fromVoiceSession = true
            )
            onConsumedLaunchVoicePrompt()
        }
    }

    val navItems = remember(strings) {
        listOf(
            NavDestinationItem(
                route = OmnixRoutes.DASHBOARD,
                label = strings.navDashboard,
                selectedIcon = Icons.Filled.Dashboard,
                unselectedIcon = Icons.Outlined.Dashboard,
                testTag = "nav_dashboard"
            ),
            NavDestinationItem(
                route = OmnixRoutes.CHAT,
                label = strings.navChat,
                selectedIcon = Icons.AutoMirrored.Filled.Chat,
                unselectedIcon = Icons.AutoMirrored.Outlined.Chat,
                testTag = "nav_chat"
            ),
            NavDestinationItem(
                route = OmnixRoutes.VOICE,
                label = strings.navVoice,
                selectedIcon = Icons.Filled.GraphicEq,
                unselectedIcon = Icons.Outlined.GraphicEq,
                testTag = "nav_voice"
            ),
            NavDestinationItem(
                route = OmnixRoutes.CONTROL,
                label = strings.navControl,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_control"
            ),
            NavDestinationItem(
                route = OmnixRoutes.HUB,
                label = strings.navHub,
                selectedIcon = Icons.Filled.Explore,
                unselectedIcon = Icons.Outlined.Explore,
                testTag = "nav_hub"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: OmnixRoutes.DASHBOARD

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(palette.backgroundTop, palette.backgroundBottom, palette.backgroundTop)
                )
            )
    ) {
        if (!settings.hasCompletedOnboarding) {
            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
            ) { innerPadding ->
                OnboardingScreen(
                    strings = strings,
                    language = settings.language,
                    isAuthBusy = isAuthBusy,
                    isSignedIn = currentUser != null,
                    onSelectLanguage = viewModel::setLanguage,
                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                    onCompleteOnboarding = { viewModel.setHasCompletedOnboarding(true) },
                    modifier = Modifier.padding(innerPadding)
                )
            }
            return@BoxWithConstraints
        }

        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = palette.surfaceCard.copy(alpha = 0.96f),
                        contentColor = palette.textPrimary
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = palette.primaryAccent,
                                    selectedTextColor = palette.primaryAccent,
                                    indicatorColor = palette.secondaryAccent.copy(alpha = 0.22f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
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
                        containerColor = palette.surfaceCard.copy(alpha = 0.96f),
                        contentColor = palette.textPrimary
                    ) {
                        navItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToRoute(item.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = palette.primaryAccent,
                                    selectedTextColor = palette.primaryAccent,
                                    indicatorColor = palette.secondaryAccent.copy(alpha = 0.22f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(item.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxSize()) {
                    OmnixBrandHeader(
                        language = settings.language,
                        isOnline = isOnline,
                        strings = strings,
                        onToggleLanguage = viewModel::toggleLanguage,
                        onShareApp = {
                            launchAppUrlShareSheet(
                                context = context,
                                appUrl = settings.appShareUrl,
                                strings = strings
                            )
                        },
                        onOpenSettings = { navigateToRoute(OmnixRoutes.SETTINGS) }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        NavHost(
                            navController = navController,
                            startDestination = OmnixRoutes.DASHBOARD
                        ) {
                            composable(OmnixRoutes.DASHBOARD) {
                                DashboardScreen(
                                    strings = strings,
                                    language = settings.language,
                                    isOnline = isOnline,
                                    memoriesCount = memories.size,
                                    activeReminders = activeReminders,
                                    recentNotes = notesOnly,
                                    onOpenChat = { navigateToRoute(OmnixRoutes.CHAT) },
                                    onQuickAskSubmit = { query ->
                                        navigateToRoute(OmnixRoutes.CHAT)
                                        viewModel.sendChatMessage(query)
                                    },
                                    onOpenVoiceAssistant = { navigateToRoute(OmnixRoutes.VOICE) },
                                    onOpenSmartBrief = {
                                        val briefPrompt = if (settings.language == AppLanguage.HINDI) {
                                            "आज के लिए एक संक्षिप्त और प्रभावी दैनिक कार्य योजना तैयार करें।"
                                        } else {
                                            "Create a crisp, high-impact daily briefing and top 3 priorities for today."
                                        }
                                        navigateToRoute(OmnixRoutes.CHAT)
                                        viewModel.sendChatMessage(briefPrompt)
                                    },
                                    onOpenCreateNote = { createDialogMode = false },
                                    onOpenCreateReminder = { createDialogMode = true },
                                    onRequestCall = {
                                        viewModel.requestSensitiveAction(
                                            PendingSensitiveAction(type = SensitiveActionType.CALL)
                                        )
                                    },
                                    onRequestMessage = {
                                        viewModel.requestSensitiveAction(
                                            PendingSensitiveAction(type = SensitiveActionType.MESSAGE)
                                        )
                                    },
                                    onOpenHubTab = { navigateToRoute(OmnixRoutes.HUB) },
                                    onOpenMemoryScreen = { navigateToRoute(OmnixRoutes.MEMORY) },
                                    onOpenNotesTab = { navigateToRoute(OmnixRoutes.NOTES) },
                                    onToggleReminderComplete = viewModel::toggleNoteCompleted
                                )
                            }

                            composable(OmnixRoutes.CHAT) {
                                ChatScreen(
                                    strings = strings,
                                    messages = messages,
                                    searchResults = chatSearchResults,
                                    streamState = streamState,
                                    isOnline = isOnline,
                                    isListening = isListening,
                                    partialTranscript = partialTranscript,
                                    voiceRms = voiceRms,
                                    isSpeaking = isSpeaking,
                                    speakingMessageId = speakingMessageId,
                                    autoSpeakReplies = settings.autoSpeakReplies,
                                    triggerVoiceOnLaunch = launchVoiceInChat,
                                    onConsumedVoiceLaunch = { launchVoiceInChat = false },
                                    onSendMessage = { prompt, bmp, bytes, mime, label ->
                                        viewModel.sendChatMessage(
                                            rawPrompt = prompt,
                                            attachedBitmap = bmp,
                                            attachedBytes = bytes,
                                            attachedMimeType = mime,
                                            attachmentLabel = label,
                                            fromVoiceSession = false
                                        )
                                    },
                                    onSearchQueryChange = viewModel::searchChatHistory,
                                    onRetryFailed = viewModel::retryFailedPrompt,
                                    onDismissError = viewModel::dismissChatError,
                                    onRefreshConnectivity = { viewModel.refreshConnectivity() },
                                    onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                    onToggleSpeakMessage = viewModel::toggleSpeakMessage,
                                    onSaveAsNote = viewModel::saveAiReplyAsNote,
                                    onRememberText = { text ->
                                        viewModel.requestSaveMemory(
                                            title = text.lineSequence().firstOrNull()?.take(40).orEmpty(),
                                            content = text,
                                            category = MemoryCategory.CONTEXT
                                        )
                                    },
                                    onClearHistory = viewModel::clearChatHistory,
                                    onStartVoiceInput = viewModel::startVoiceInput,
                                    onStopVoiceInput = viewModel::stopVoiceInput,
                                    onShowToast = viewModel::emitToast
                                )
                            }

                            composable(OmnixRoutes.VOICE) {
                                val lastModelReply = remember(messages) {
                                    messages.lastOrNull { it.role == "model" }
                                }
                                VoiceAssistantScreen(
                                    strings = strings,
                                    language = settings.language,
                                    isOnline = isOnline,
                                    isListening = isListening,
                                    isSpeaking = isSpeaking,
                                    partialTranscript = partialTranscript,
                                    voiceRms = voiceRms,
                                    streamState = streamState,
                                    continuousMode = settings.continuousVoiceMode,
                                    speechRate = settings.ttsSpeechRate,
                                    ttsPitch = settings.ttsPitch,
                                    ttsVolume = ttsVolume,
                                    voiceStylePreset = settings.voiceStylePreset,
                                    selectedVoiceName = settings.selectedTtsVoiceName,
                                    availableVoices = availableTtsVoices,
                                    wakeWordEnabled = settings.handsFreeWakeWordEnabled,
                                    wakePhrase = settings.wakePhrase,
                                    wakeRuntimeState = wakeRuntimeState,
                                    wakeCapabilityReport = wakeCapabilityReport,
                                    isBluetoothMicConnected = isBluetoothMicConnected,
                                    lastReply = lastModelReply,
                                    continuousTrigger = viewModel.continuousListenTrigger,
                                    onToggleContinuousMode = viewModel::setContinuousVoiceMode,
                                    onSpeechRateChange = viewModel::setTtsSpeechRate,
                                    onPitchChange = viewModel::setTtsPitch,
                                    onVolumeChange = viewModel::setTtsVolume,
                                    onSelectVoiceStyle = viewModel::setVoiceStylePreset,
                                    onSelectVoice = viewModel::setSelectedTtsVoiceName,
                                    onPreviewVoice = viewModel::previewVoice,
                                    onToggleWakeWord = viewModel::setHandsFreeWakeWordEnabled,
                                    onSelectWakePhrase = viewModel::setWakePhrase,
                                    onOpenBatterySettings = viewModel::openBatteryOptimizationSettings,
                                    onStartVoiceInput = viewModel::startVoiceInput,
                                    onStopVoiceInput = viewModel::stopVoiceInput,
                                    onStopSpeaking = viewModel::stopSpeaking,
                                    onSendVoicePrompt = { spoken ->
                                        viewModel.sendChatMessage(
                                            rawPrompt = spoken,
                                            fromVoiceSession = true
                                        )
                                    },
                                    onShowToast = viewModel::emitToast
                                )
                            }

                            composable(OmnixRoutes.CONTROL) {
                                PhoneControlScreen(
                                    strings = strings,
                                    language = settings.language,
                                    isOnline = isOnline,
                                    autoAnnounceIncoming = settings.autoAnnounceIncoming,
                                    isNotificationAccessGranted = isNotificationAccessGranted,
                                    incomingEvents = incomingEvents,
                                    phoneControlState = phoneControlState,
                                    diagnostics = diagnostics,
                                    installedApps = installedApps,
                                    onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                                    onToggleAutoAnnounce = viewModel::setAutoAnnounceIncoming,
                                    onClearIncoming = viewModel::clearIncomingEvents,
                                    onGenerateAiReply = viewModel::generateAiReplyForEvent,
                                    onSendDirectReply = { eventId, replyText ->
                                        viewModel.sendIncomingReply(context, eventId, replyText)
                                    },
                                    onSpeakIncoming = viewModel::speakIncomingEvent,
                                    onCallNumber = viewModel::requestCallNumber,
                                    onSendMessage = { phone, body ->
                                        viewModel.requestSendMessage(phone, body, viaWhatsApp = false)
                                    },
                                    onSendWhatsApp = { phone, body ->
                                        viewModel.requestSendMessage(phone, body, viaWhatsApp = true)
                                    },
                                    onGenerateMessageDraft = viewModel::generateAiMessageDraft,
                                    onToggleFlashlight = viewModel::toggleFlashlight,
                                    onMediaVolumeChange = viewModel::setMediaVolume,
                                    onRingVolumeChange = viewModel::setRingVolume,
                                    onToggleRingMute = viewModel::toggleRingMute,
                                    onRefreshDiagnosticsAndApps = {
                                        viewModel.refreshPhoneControlStatus()
                                        viewModel.refreshInstalledApps()
                                    },
                                    onLaunchInstalledApp = viewModel::launchInstalledApp
                                )
                            }

                            composable(OmnixRoutes.HUB) {
                                LifeToolsAndAiStudioScreen(
                                    strings = strings,
                                    language = settings.language,
                                    isOnline = isOnline,
                                    weatherState = weatherState,
                                    currencyRates = currencyRates,
                                    aiStudioState = aiStudioState,
                                    onFetchWeather = viewModel::fetchWeather,
                                    onRefreshCurrency = viewModel::refreshCurrencyRates,
                                    onRunAiStudioTool = viewModel::runAiStudioTool,
                                    onSaveResultAsNote = viewModel::saveAiReplyAsNote
                                )
                            }

                            composable(OmnixRoutes.NOTES) {
                                NotesScreen(
                                    strings = strings,
                                    language = settings.language,
                                    items = allNotesAndReminders,
                                    onToggleCompleted = viewModel::toggleNoteCompleted,
                                    onEditItem = { item -> editingNoteItem = item },
                                    onDeleteItem = viewModel::deleteNoteItem,
                                    onOpenCreateDialog = { isReminder -> createDialogMode = isReminder }
                                )
                            }

                            composable(OmnixRoutes.MEMORY) {
                                MemoryManagerScreen(
                                    strings = strings,
                                    language = settings.language,
                                    memories = memories,
                                    personaNote = settings.userPersonaNote,
                                    cloudSyncEnabled = settings.cloudMemorySyncEnabled,
                                    isSignedIn = currentUser != null,
                                    chatSearchResults = chatSearchResults,
                                    onBack = { navController.popBackStack() },
                                    onSavePersonaNote = viewModel::setUserPersonaNote,
                                    onAddMemory = viewModel::requestSaveMemory,
                                    onUpdateMemory = viewModel::updateMemoryItem,
                                    onTogglePin = viewModel::toggleMemoryPinned,
                                    onDeleteMemory = viewModel::deleteMemoryItem,
                                    onClearAllMemories = viewModel::clearAllMemories,
                                    onSyncNow = viewModel::syncAllMemoriesNow,
                                    onSearchChatHistory = viewModel::searchChatHistory,
                                    onShowToast = viewModel::emitToast
                                )
                            }

                            composable(OmnixRoutes.SETTINGS) {
                                SettingsScreen(
                                    strings = strings,
                                    settings = settings,
                                    currentUser = currentUser,
                                    isAuthBusy = isAuthBusy,
                                    firebaseConfigStatus = firebaseConfigStatus,
                                    backendHealthState = backendHealthState,
                                    billingUiState = billingUiState,
                                    memoriesCount = memories.size,
                                    notesCount = allNotesAndReminders.size,
                                    chatCount = messages.size,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onToggleDarkTheme = viewModel::setDarkTheme,
                                    onSelectAccentPalette = viewModel::setAccentPalette,
                                    onSelectNetworkPreference = viewModel::setNetworkPreference,
                                    onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                    onSpeechRateChange = viewModel::setTtsSpeechRate,
                                    onTestVoice = viewModel::speakSampleVoice,
                                    onToggleAssistantNotification = viewModel::setAssistantNotificationEnabled,
                                    onToggleConfirmSensitive = viewModel::setConfirmSensitiveActions,
                                    onToggleCloudMemorySync = viewModel::setCloudMemorySyncEnabled,
                                    onSignInGoogle = { viewModel.signInWithGoogle(context) },
                                    onSignOut = { viewModel.signOut(context) },
                                    onOpenMemoryVault = { navigateToRoute(OmnixRoutes.MEMORY) },
                                    onSelectResponseStyle = viewModel::setResponseStyle,
                                    onSaveBackendUrl = viewModel::setBackendBaseUrl,
                                    onToggleBackendGateway = viewModel::setUseBackendGateway,
                                    onTestBackendConnection = viewModel::testBackendConnection,
                                    onSyncBackendNow = { viewModel.syncProfileAndEntitlements(quiet = false) },
                                    onSubscribePro = viewModel::launchProSubscription,
                                    onRestorePlayPurchases = viewModel::restorePlayPurchases,
                                    onUpdateAppShareUrl = viewModel::setAppShareUrl,
                                    onShareAppUrl = { urlToShare ->
                                        launchAppUrlShareSheet(
                                            context = context,
                                            appUrl = urlToShare,
                                            strings = strings
                                        )
                                    },
                                    updateUiState = updateUiState,
                                    onToggleAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                                    onCheckForUpdates = { viewModel.checkForUpdates(isManual = true) },
                                    onDownloadUpdate = { downloadUrl ->
                                        openExternalUrl(
                                            context = context,
                                            url = downloadUrl,
                                            onFailed = { viewModel.emitToast(strings.updateCheckFailedLabel) }
                                        )
                                    },
                                    onExportDataJson = viewModel::exportAllUserDataJson,
                                    onDeleteAllData = viewModel::deleteAllLocalAndCloudData,
                                    onShowToast = viewModel::emitToast,
                                    onAppCheckVerificationResult = viewModel::refreshFirebaseDiagnostics
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    val activeEditorIsReminder = editingNoteItem?.isReminder ?: createDialogMode
    if (activeEditorIsReminder != null) {
        CreateNoteReminderDialog(
            initialIsReminder = activeEditorIsReminder,
            editingItem = editingNoteItem,
            language = settings.language,
            strings = strings,
            onDismiss = {
                createDialogMode = null
                editingNoteItem = null
            },
            onShowToast = viewModel::emitToast,
            onSave = { title, content, reminderFlag, reminderAtMillis, priority ->
                val existing = editingNoteItem
                if (existing != null) {
                    viewModel.updateNoteOrReminder(
                        existing = existing,
                        title = title,
                        content = content,
                        isReminder = reminderFlag,
                        reminderAtMillis = reminderAtMillis,
                        priority = priority
                    )
                } else {
                    viewModel.createNoteOrReminder(
                        title = title,
                        content = content,
                        isReminder = reminderFlag,
                        reminderAtMillis = reminderAtMillis,
                        priority = priority
                    )
                }
                createDialogMode = null
                editingNoteItem = null
            }
        )
    }

    pendingSensitiveAction?.let { action ->
        SensitiveActionConfirmDialog(
            action = action,
            strings = strings,
            onDismiss = viewModel::dismissSensitiveAction,
            onConfirm = { phone, body ->
                viewModel.confirmSensitiveAction(
                    context = context,
                    type = action.type,
                    phoneNumber = phone,
                    messageBody = body
                )
            }
        )
    }

    pendingSensitiveMemory?.let { draft ->
        val isHi = settings.language == AppLanguage.HINDI
        AlertDialog(
            onDismissRequest = viewModel::dismissSensitiveMemoryPrompt,
            containerColor = palette.surfaceCard,
            titleContentColor = palette.textPrimary,
            textContentColor = palette.textSecondary,
            shape = RoundedCornerShape(22.dp),
            icon = { Icon(Icons.Filled.Shield, contentDescription = null, tint = palette.primaryAccent) },
            title = {
                Text(if (isHi) "संवेदनशील मेमोरी की पुष्टि" else "Confirm Saving Sensitive Memory")
            },
            text = {
                Column {
                    Text(strings.sensitiveMemoryWarning, style = MaterialTheme.typography.bodyMedium)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("${draft.title}: ${draft.content}", style = MaterialTheme.typography.bodySmall, color = palette.primaryAccent)
                }
            },
            confirmButton = {
                Button(
                    onClick = viewModel::confirmSensitiveMemorySave,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryAccent, contentColor = Color.White)
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = viewModel::dismissSensitiveMemoryPrompt,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(strings.cancel, color = palette.textSecondary)
                }
            }
        )
    }

    pendingUpdateDialog?.let { release ->
        AppUpdateDialog(
            release = release,
            strings = strings,
            onDismiss = viewModel::dismissUpdateDialog,
            onSkipVersion = { viewModel.skipUpdateVersion(release.tagName) },
            onDownloadUpdate = {
                viewModel.dismissUpdateDialog()
                openExternalUrl(
                    context = context,
                    url = release.downloadUrl,
                    onFailed = { viewModel.emitToast(strings.updateCheckFailedLabel) }
                )
            }
        )
    }
}
