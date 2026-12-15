package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.ApprovalStatus
import com.example.data.local.ValidationStatus
import com.example.data.model.GroqModels
import com.example.ui.MainViewModel
import com.example.ui.components.ChatComposer
import com.example.ui.components.ChatMessageBubble
import com.example.ui.components.IntelligentTypingIndicator
import com.example.ui.components.NexusReactiveBackdrop
import com.example.ui.components.OrbState
import com.example.ui.components.WelcomeScreen
import com.example.ui.components.ZsMonogramLogo
import com.example.ui.i18n.AppLocalization
import com.example.ui.theme.LocalZsNexusColors
import kotlinx.coroutines.launch

@Composable
fun ZsNexusApp(viewModel: MainViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val activeConversationId by viewModel.activeConversationId.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingImageDataUri by viewModel.pendingImageDataUri.collectAsStateWithLifecycle()
    val pendingMediaIsVideo by viewModel.pendingMediaIsVideo.collectAsStateWithLifecycle()
    val pendingVideoDurationMs by viewModel.pendingVideoDurationMs.collectAsStateWithLifecycle()
    val isEncodingImage by viewModel.isEncodingImage.collectAsStateWithLifecycle()
    val isGenerating by viewModel.isGenerating.collectAsStateWithLifecycle()
    val visionWarning by viewModel.visionWarning.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()
    val connectionTestState by viewModel.connectionTestState.collectAsStateWithLifecycle()
    val availableModels by viewModel.availableModels.collectAsStateWithLifecycle()
    val isFetchingModels by viewModel.isFetchingModels.collectAsStateWithLifecycle()
    val modelsFetchError by viewModel.modelsFetchError.collectAsStateWithLifecycle()
    val suggestedReplacementModel by viewModel.suggestedReplacementModel.collectAsStateWithLifecycle()
    val isListening by viewModel.isListening.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val rmsLevel by viewModel.rmsLevel.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val isSearchingWeb by viewModel.isSearchingWeb.collectAsStateWithLifecycle()
    val manualWebSearchRequested by viewModel.manualWebSearchRequested.collectAsStateWithLifecycle()
    val isImageGenMode by viewModel.isImageGenMode.collectAsStateWithLifecycle()
    val isGeneratingImage by viewModel.isGeneratingImage.collectAsStateWithLifecycle()
    val messageSourcesMap by viewModel.messageSourcesMap.collectAsStateWithLifecycle()

    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val problemSolutions by viewModel.problemSolutions.collectAsStateWithLifecycle()
    val diagnosticLogs by viewModel.diagnosticLogs.collectAsStateWithLifecycle()
    val healingProposals by viewModel.healingProposals.collectAsStateWithLifecycle()
    val configSnapshots by viewModel.configSnapshots.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val latestDiagnosisReport by viewModel.latestDiagnosisReport.collectAsStateWithLifecycle()
    val isRunningDiagnosis by viewModel.isRunningDiagnosis.collectAsStateWithLifecycle()

    var showSettings by remember { mutableStateOf(false) }
    var showMemoryVault by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showMicRationale by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val strings = remember(settings.language) { AppLocalization.forLanguage(settings.language) }
    val layoutDirection = if (settings.language.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    LaunchedEffect(statusBanner) {
        val msg = statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri ->
            if (uri != null) {
                viewModel.attachImageFromUri(context, uri)
            }
        }
    )

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                viewModel.toggleVoiceInput()
            } else {
                scope.launch {
                    snackbarHostState.showSnackbar(strings.micDeniedMessage)
                }
            }
        }
    )

    val onVoiceClick: () -> Unit = {
        if (isListening) {
            viewModel.toggleVoiceInput()
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                viewModel.toggleVoiceInput()
            } else {
                showMicRationale = true
            }
        }
    }

    val orbState = when {
        isListening -> OrbState.LISTENING
        isGenerating -> OrbState.THINKING
        speakingMessageId != null -> OrbState.SPEAKING
        else -> OrbState.IDLE
    }

    val activeOverlay = when {
        showAbout -> "about"
        showMemoryVault -> "vault"
        showSettings -> "settings"
        else -> "chat"
    }

    CompositionLocalProvider(LocalLayoutDirection provides layoutDirection) {
        AnimatedContent(
            targetState = activeOverlay,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "screen_transition"
        ) { screen ->
            when (screen) {
                "about" -> {
                    AboutScreen(
                        language = settings.language,
                        onBack = { showAbout = false }
                    )
                }

                "vault" -> {
                    MemoryAndHealingScreen(
                        memories = memories,
                        problemSolutions = problemSolutions,
                        diagnosticLogs = diagnosticLogs,
                        healingProposals = healingProposals,
                        configSnapshots = configSnapshots,
                        auditLogs = auditLogs,
                        latestDiagnosisReport = latestDiagnosisReport,
                        isRunningDiagnosis = isRunningDiagnosis,
                        onBack = { showMemoryVault = false },
                        onRunDiagnosis = viewModel::runSelfDiagnosis,
                        onApproveProposal = viewModel::approveAndApplyProposal,
                        onRejectProposal = viewModel::rejectProposal,
                        onCreateBackup = viewModel::createManualBackup,
                        onRollbackSnapshot = viewModel::rollbackToSnapshot,
                        onSaveOrUpdateMemory = viewModel::saveOrUpdateMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                        onUpdateSolution = viewModel::updateProblemSolution,
                        onVerifySolution = viewModel::verifyProblemSolution,
                        onDeleteSolution = viewModel::deleteProblemSolution,
                        onClearLogs = viewModel::clearDiagnosticLogs
                    )
                }

                "settings" -> {
                    SettingsScreen(
                        settings = settings,
                        connectionTestState = connectionTestState,
                        availableModels = availableModels,
                        isFetchingModels = isFetchingModels,
                        modelsFetchError = modelsFetchError,
                        onRefreshModels = { viewModel.refreshAvailableModels(forceRefresh = true) },
                        onBack = { showSettings = false },
                        onSaveApiKey = viewModel::saveGroqApiKey,
                        onRemoveApiKey = viewModel::removeGroqApiKey,
                        onTestConnection = { apiKey -> viewModel.testConnection(apiKey) },
                        onSelectModel = viewModel::selectModel,
                        onSaveCustomModel = viewModel::saveCustomModel,
                        onSelectLanguage = viewModel::setLanguage,
                        onSelectTheme = viewModel::setThemePreset,
                        onToggleGlassmorphism = viewModel::setGlassmorphismEnabled,
                        onToggleAutoSpeak = viewModel::setAutoSpeakResponses,
                        onVoiceRateChange = viewModel::setVoiceRate,
                        onVoicePitchChange = viewModel::setVoicePitch,
                        onTestVoice = viewModel::testVoiceSample,
                        onToggleSaveHistory = viewModel::setSaveChatHistory,
                        onClearChatHistory = viewModel::clearAllChatHistory,
                        onClearAllLocalData = viewModel::clearAllLocalData,
                        onOpenMemoryVault = {
                            showSettings = false
                            showMemoryVault = true
                        },
                        onOpenAbout = {
                            showSettings = false
                            showAbout = true
                        },
                        onSaveTavilyApiKey = viewModel::saveTavilyApiKey,
                        onToggleAutoWebSearch = viewModel::setAutoWebSearchEnabled,
                        onSaveGeminiApiKey = viewModel::saveGeminiApiKey,
                        strings = strings
                    )
                }

                else -> {
                val colors = LocalZsNexusColors.current
                val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
                val pendingSafeProposals = healingProposals.filter {
                    it.approvalStatus == ApprovalStatus.AWAITING_AUTHORIZATION &&
                        it.validationStatus == ValidationStatus.VALIDATED_SAFE
                }

                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val isWideScreen = maxWidth >= 840.dp

                    BackHandler(enabled = !isWideScreen && drawerState.isOpen) {
                        scope.launch { drawerState.close() }
                    }

                    val drawerBody: @Composable () -> Unit = {
                        SidebarDrawerContent(
                            conversations = conversations,
                            activeConversationId = activeConversationId,
                            onNewChat = {
                                viewModel.startNewConversation()
                                if (!isWideScreen) scope.launch { drawerState.close() }
                            },
                            onSelectConversation = { id ->
                                viewModel.selectConversation(id)
                                if (!isWideScreen) scope.launch { drawerState.close() }
                            },
                            onRenameConversation = viewModel::renameConversation,
                            onDeleteConversation = viewModel::deleteConversation,
                            onClearAllHistory = viewModel::clearAllChatHistory,
                            onOpenMemoryVault = {
                                if (!isWideScreen) scope.launch { drawerState.close() }
                                showMemoryVault = true
                            },
                            pendingHealingCount = pendingSafeProposals.size,
                            onOpenSettings = {
                                if (!isWideScreen) scope.launch { drawerState.close() }
                                showSettings = true
                            },
                            onOpenAbout = {
                                if (!isWideScreen) scope.launch { drawerState.close() }
                                showAbout = true
                            },
                            strings = strings
                        )
                    }

                val chatContent: @Composable () -> Unit = {
                    val listState = rememberLazyListState()

                    LaunchedEffect(messages.size, isGenerating) {
                        val totalItems = messages.size + if (isGenerating) 1 else 0
                        if (totalItems > 0) {
                            listState.animateScrollToItem(totalItems - 1)
                        }
                    }

                    Box(
                        modifier = Modifier.fillMaxSize()
                    ) {
                        NexusReactiveBackdrop(
                            orbState = orbState,
                            modifier = Modifier.matchParentSize()
                        )

                        Column(modifier = Modifier.fillMaxSize()) {
                            // Command HUD Top Bar
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(colors.background.copy(alpha = 0.72f))
                                    .statusBarsPadding()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (!isWideScreen) {
                                    IconButton(
                                        onClick = { scope.launch { drawerState.open() } },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.cardElevated.copy(alpha = 0.72f))
                                            .border(1.dp, colors.goldBorder, RoundedCornerShape(14.dp))
                                            .testTag("open_drawer_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Menu,
                                            contentDescription = "Open conversations menu",
                                            tint = colors.goldLight
                                        )
                                    }
                                } else {
                                    Spacer(modifier = Modifier.width(6.dp))
                                }

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { showSettings = true }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    ZsMonogramLogo(size = 36.dp)
                                    Column {
                                        Text(
                                            text = "ZS NEXUS AI",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.goldLight,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val modelLabel = GroqModels.findById(settings.activeModelId)?.displayName
                                            ?: settings.activeModelId
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (settings.isConfigured) colors.cyberCyan else colors.emberCrimson
                                                    )
                                            )
                                            Text(
                                                text = modelLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.textMuted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                IconButton(
                                    onClick = { viewModel.startNewConversation() },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardElevated.copy(alpha = 0.72f))
                                        .border(1.dp, colors.cyberCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                        .testTag("top_new_chat_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Add,
                                        contentDescription = "Start new conversation",
                                        tint = colors.cyberCyan
                                    )
                                }

                                IconButton(
                                    onClick = { showSettings = true },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.cardElevated.copy(alpha = 0.72f))
                                        .border(1.dp, colors.goldBorder, RoundedCornerShape(14.dp))
                                        .testTag("top_settings_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Settings,
                                        contentDescription = "Open settings",
                                        tint = colors.goldLight
                                    )
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(1.2.dp)
                                    .background(
                                        Brush.horizontalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                colors.cyberCyan.copy(alpha = 0.55f),
                                                colors.goldLight.copy(alpha = 0.75f),
                                                colors.emberCrimson.copy(alpha = 0.55f),
                                                Color.Transparent
                                            )
                                        )
                                    )
                            )

                            // Chat Area or Welcome Screen
                            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                if (messages.isEmpty()) {
                                    WelcomeScreen(
                                        settings = settings,
                                        orbState = orbState,
                                        rmsLevel = rmsLevel,
                                        onSelectPrompt = { prompt ->
                                            if (settings.isConfigured) {
                                                viewModel.sendMessage(prompt)
                                            } else {
                                                viewModel.updateComposerText(prompt)
                                                viewModel.notifyApiKeyRequired()
                                                showSettings = true
                                            }
                                        },
                                        onOpenSettings = { showSettings = true },
                                        onSelectLanguage = viewModel::setLanguage,
                                        strings = strings
                                    )
                                } else {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(top = 8.dp, bottom = 16.dp)
                                    ) {
                                        items(messages, key = { it.id }) { msg ->
                                            ChatMessageBubble(
                                                message = msg,
                                                isSpeakingThis = speakingMessageId == msg.id,
                                                onToggleSpeak = { viewModel.toggleSpeakMessage(msg) },
                                                onOpenSettings = { showSettings = true },
                                                onRetry = if (msg.isError) {
                                                    { viewModel.retryFailedMessage(msg) }
                                                } else null,
                                                sources = messageSourcesMap[msg.id].orEmpty(),
                                                strings = strings
                                            )
                                        }

                                        if (isGenerating) {
                                            item(key = "typing_indicator") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 14.dp, vertical = 6.dp)
                                                ) {
                                                    IntelligentTypingIndicator(
                                                        label = if (isGeneratingImage) {
                                                            "Creating artwork with Gemini"
                                                        } else {
                                                            "ZS Nexus is thinking"
                                                        }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                SnackbarHost(
                                    hostState = snackbarHostState,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .padding(12.dp)
                                )
                            }

                            // Validated self-healing proposal awaiting user authorization
                            val topPendingProposal = pendingSafeProposals.firstOrNull()
                            if (topPendingProposal != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 4.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(colors.card)
                                        .border(1.dp, colors.goldPrimary.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Self-Heal Ready: ${topPendingProposal.proposedFixSummary}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.goldLight,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    androidx.compose.material3.TextButton(
                                        onClick = { viewModel.approveAndApplyProposal(topPendingProposal.id) },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Approve", color = colors.goldPrimary)
                                    }
                                    androidx.compose.material3.TextButton(
                                        onClick = { showMemoryVault = true },
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    ) {
                                        Text("Inspect", color = colors.textMuted)
                                    }
                                }
                            } else {
                                // Model replacement prompt if selected model is deprecated/unavailable
                                val replacement = suggestedReplacementModel
                                if (!replacement.isNullOrBlank()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 4.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(colors.card)
                                            .border(1.dp, colors.goldPrimary.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                                            .padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Switch to active model: $replacement",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = colors.goldLight,
                                            modifier = Modifier.weight(1f)
                                        )
                                        androidx.compose.material3.TextButton(
                                            onClick = { viewModel.switchToReplacementModel(replacement) },
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Switch", color = colors.goldPrimary)
                                        }
                                        androidx.compose.material3.TextButton(
                                            onClick = viewModel::dismissReplacementSuggestion,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text("Dismiss", color = colors.textMuted)
                                        }
                                    }
                                }
                            }

                            // Composer
                            ChatComposer(
                                text = composerText,
                                onTextChange = viewModel::updateComposerText,
                                pendingImageDataUri = pendingImageDataUri,
                                pendingMediaIsVideo = pendingMediaIsVideo,
                                pendingVideoDurationMs = pendingVideoDurationMs,
                                isEncodingImage = isEncodingImage,
                                isGenerating = isGenerating,
                                isListening = isListening,
                                partialTranscript = partialTranscript,
                                visionWarning = visionWarning,
                                isSearchingWeb = isSearchingWeb,
                                manualWebSearchRequested = manualWebSearchRequested,
                                isImageGenMode = isImageGenMode,
                                isGeneratingImage = isGeneratingImage,
                                onPickImage = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                },
                                onRemoveImage = viewModel::removePendingImage,
                                onSwitchToVisionModel = viewModel::switchToRecommendedVisionModel,
                                onToggleVoiceInput = onVoiceClick,
                                onToggleManualWebSearch = viewModel::toggleManualWebSearch,
                                onToggleImageGenMode = viewModel::toggleImageGenMode,
                                onSend = { viewModel.sendMessage() },
                                language = settings.language,
                                strings = strings
                            )
                        }
                    }
                }

                if (isWideScreen) {
                    PermanentNavigationDrawer(
                        drawerContent = {
                            PermanentDrawerSheet(
                                drawerContainerColor = colors.sidebar,
                                modifier = Modifier.width(300.dp)
                            ) {
                                drawerBody()
                            }
                        },
                        content = chatContent
                    )
                } else {
                    ModalNavigationDrawer(
                        drawerState = drawerState,
                        drawerContent = {
                            ModalDrawerSheet(
                                drawerContainerColor = colors.sidebar,
                                modifier = Modifier.width(304.dp)
                            ) {
                                drawerBody()
                            }
                        },
                        content = chatContent
                    )
                }

                if (showMicRationale) {
                    AlertDialog(
                        onDismissRequest = { showMicRationale = false },
                        containerColor = colors.card,
                        titleContentColor = colors.goldLight,
                        textContentColor = colors.textPrimary,
                        title = { Text(strings.micPermissionTitle) },
                        text = { Text(strings.micPermissionMessage) },
                        confirmButton = {
                            TextButton(
                                onClick = {
                                    showMicRationale = false
                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            ) {
                                Text(strings.allowMicButton, color = colors.goldPrimary)
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showMicRationale = false }) {
                                Text(strings.cancelLabel, color = colors.textMuted)
                            }
                        }
                    )
                }
            }
            }
        }
    }
    }
}
