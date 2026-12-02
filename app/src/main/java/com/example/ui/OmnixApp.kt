package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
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
import com.example.data.local.NoteReminderEntity
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.CreateNoteReminderDialog
import com.example.ui.components.OmnixBrandHeader
import com.example.ui.components.SensitiveActionConfirmDialog
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PhoneControlScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.CyberNavySurface
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.IceWhite
import com.example.ui.theme.MidnightNavy
import com.example.ui.theme.MutedSlateBlue

object OmnixRoutes {
    const val DASHBOARD = "dashboard"
    const val CHAT = "chat"
    const val CONTROL = "control"
    const val NOTES = "notes"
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
    viewModel: OmnixViewModel = viewModel()
) {
    OmnixApp(viewModel = viewModel)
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
    viewModel: OmnixViewModel
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val isOnline by viewModel.isOnline.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val streamState by viewModel.chatStreamState.collectAsStateWithLifecycle()
    val allNotesAndReminders by viewModel.allNotesAndReminders.collectAsStateWithLifecycle()
    val activeReminders by viewModel.activeReminders.collectAsStateWithLifecycle()
    val notesOnly by viewModel.notesOnly.collectAsStateWithLifecycle()

    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceRms by viewModel.voiceRms.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val pendingSensitiveAction by viewModel.pendingSensitiveAction.collectAsStateWithLifecycle()
    val updateUiState by viewModel.updateUiState.collectAsStateWithLifecycle()
    val pendingUpdateDialog by viewModel.pendingUpdateDialog.collectAsStateWithLifecycle()
    val phoneControlState by viewModel.phoneControlState.collectAsStateWithLifecycle()
    val incomingEvents by viewModel.incomingEvents.collectAsStateWithLifecycle()
    val isNotificationAccessGranted by viewModel.isNotificationAccessGranted.collectAsStateWithLifecycle()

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
        viewModel.toastEvent.collect { msg ->
            snackbarHostState.showSnackbar(msg)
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
                route = OmnixRoutes.CONTROL,
                label = strings.navControl,
                selectedIcon = Icons.Filled.Tune,
                unselectedIcon = Icons.Outlined.Tune,
                testTag = "nav_control"
            ),
            NavDestinationItem(
                route = OmnixRoutes.NOTES,
                label = strings.navNotes,
                selectedIcon = Icons.Filled.Description,
                unselectedIcon = Icons.Outlined.Description,
                testTag = "nav_notes"
            ),
            NavDestinationItem(
                route = OmnixRoutes.SETTINGS,
                label = strings.navSettings,
                selectedIcon = Icons.Filled.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings"
            )
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: OmnixRoutes.DASHBOARD

    val navigateToRoute: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(DeepSpaceNavy, MidnightNavy, DeepSpaceNavy)
                )
            )
    ) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = androidx.compose.ui.graphics.Color.Transparent,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = CyberNavySurface.copy(alpha = 0.96f),
                        contentColor = IceWhite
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
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.25f),
                                    unselectedIconColor = MutedSlateBlue,
                                    unselectedTextColor = MutedSlateBlue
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
                        containerColor = CyberNavySurface.copy(alpha = 0.96f),
                        contentColor = IceWhite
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
                                    selectedIconColor = ElectricCyan,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.25f),
                                    unselectedIconColor = MutedSlateBlue,
                                    unselectedTextColor = MutedSlateBlue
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
                        }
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
                                    activeReminders = activeReminders,
                                    recentNotes = notesOnly,
                                    onOpenChat = { navigateToRoute(OmnixRoutes.CHAT) },
                                    onOpenVoiceChat = {
                                        launchVoiceInChat = true
                                        navigateToRoute(OmnixRoutes.CHAT)
                                    },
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
                                    onOpenNotesTab = { navigateToRoute(OmnixRoutes.NOTES) },
                                    onToggleReminderComplete = viewModel::toggleNoteCompleted
                                )
                            }

                            composable(OmnixRoutes.CHAT) {
                                ChatScreen(
                                    strings = strings,
                                    messages = messages,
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
                                    onSendMessage = viewModel::sendChatMessage,
                                    onRetryFailed = viewModel::retryFailedPrompt,
                                    onDismissError = viewModel::dismissChatError,
                                    onRefreshConnectivity = { viewModel.refreshConnectivity() },
                                    onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                    onToggleSpeakMessage = viewModel::toggleSpeakMessage,
                                    onSaveAsNote = viewModel::saveAiReplyAsNote,
                                    onClearHistory = viewModel::clearChatHistory,
                                    onStartVoiceInput = viewModel::startVoiceInput,
                                    onStopVoiceInput = viewModel::stopVoiceInput,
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
                                    onOpenNotificationAccess = viewModel::openNotificationAccessSettings,
                                    onToggleAutoAnnounce = viewModel::setAutoAnnounceIncoming,
                                    onClearIncoming = viewModel::clearIncomingEvents,
                                    onGenerateAiReply = viewModel::generateAiReplyForEvent,
                                    onSendDirectReply = { eventId, replyText ->
                                        viewModel.sendIncomingReply(context, eventId, replyText)
                                    },
                                    onSpeakIncoming = viewModel::speakIncomingEvent,
                                    onCallNumber = viewModel::requestCallNumber,
                                    onSendMessage = viewModel::requestSendMessage,
                                    onGenerateMessageDraft = viewModel::generateAiMessageDraft,
                                    onToggleFlashlight = viewModel::toggleFlashlight,
                                    onMediaVolumeChange = viewModel::setMediaVolume,
                                    onRingVolumeChange = viewModel::setRingVolume,
                                    onToggleRingMute = viewModel::toggleRingMute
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

                            composable(OmnixRoutes.SETTINGS) {
                                SettingsScreen(
                                    strings = strings,
                                    settings = settings,
                                    notesCount = allNotesAndReminders.size,
                                    chatCount = messages.size,
                                    onSelectLanguage = viewModel::setLanguage,
                                    onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                    onSpeechRateChange = viewModel::setTtsSpeechRate,
                                    onTestVoice = viewModel::speakSampleVoice,
                                    onToggleConfirmSensitive = viewModel::setConfirmSensitiveActions,
                                    onToggleProPreview = viewModel::setProPreviewEnabled,
                                    onSelectResponseStyle = viewModel::setResponseStyle,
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
                                    onShowToast = viewModel::emitToast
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
