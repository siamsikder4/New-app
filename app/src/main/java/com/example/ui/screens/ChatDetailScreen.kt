package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.repository.ChatRepository
import com.example.data.repository.StorageRepository
import com.example.data.repository.UploadState
import com.example.media.VoiceNotePlayer
import com.example.media.VoiceNoteRecorder
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.ChatMessageBubbleRow
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.FloatingScrollToBottomButton
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.LoadingScreenState
import com.example.ui.components.ReportUserDialog
import com.example.ui.components.TypingDotsWave
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.components.WhatsAppVoiceRecorderBar
import com.example.ui.theme.ChatTheme
import com.example.ui.theme.resolvePalette
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    currentUser: UserProfile,
    conversationId: String = "",
    appPreferences: AppPreferences = AppPreferences(),
    peerProfiles: Map<String, UserProfile> = emptyMap(),
    onSelectChatTheme: (ChatTheme?) -> Unit = {},
    onBack: () -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit = { _, _ -> },
    onStartGroupCall: (Conversation, CallType) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val conversationState by viewModel.conversation.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val memberProfiles by viewModel.memberProfiles.collectAsStateWithLifecycle()
    val userConversations by viewModel.userConversations.collectAsStateWithLifecycle()
    val replyingTo by viewModel.replyingTo.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val uploadState by viewModel.uploadState.collectAsStateWithLifecycle()
    val searchQuery by viewModel.inChatSearchQuery.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val listState = rememberLazyListState()
    var messageText by remember { mutableStateOf("") }
    var showSearchBar by remember { mutableStateOf(false) }
    var showAttachMenu by remember { mutableStateOf(false) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showTopMenu by remember { mutableStateOf(false) }
    var showThemePicker by remember { mutableStateOf(false) }
    var isSecretMode by remember { mutableStateOf(false) }
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }
    var previewVideo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reportTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }

    // Selection, Forward, Search Jump & Highlight states
    var selectedMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var forwardTargetsList by remember { mutableStateOf<List<ChatMessage>>(emptyList()) }
    var activeSearchIndex by remember { mutableIntStateOf(0) }
    var pendingJumpMessageId by remember { mutableStateOf<String?>(null) }
    var highlightedMessageId by remember { mutableStateOf<String?>(null) }

    val selectionMode = selectedMessageIds.isNotEmpty()
    BackHandler(enabled = selectionMode) {
        selectedMessageIds = emptySet()
    }

    val storageRepository = remember { StorageRepository() }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember { VoiceNotePlayer() }
    val voicePlaybackState by voicePlayer.playbackState.collectAsStateWithLifecycle()
    var isRecording by remember { mutableStateOf(false) }
    var isRecordingPaused by remember { mutableStateOf(false) }
    var isDiscardingRecording by remember { mutableStateOf(false) }
    var isRecordingLocked by remember { mutableStateOf(false) }
    var slideCancelFraction by remember { mutableFloatStateOf(0f) }
    var lockUpFraction by remember { mutableFloatStateOf(0f) }
    var recordingMs by remember { mutableLongStateOf(0L) }
    val recordingAmplitudes = remember { mutableStateListOf<Float>() }
    var playingMessageId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.cancelRecording()
            voicePlayer.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingMs = 0L
            recordingAmplitudes.clear()
            while (isRecording) {
                delay(65L)
                recordingMs = voiceRecorder.currentElapsedMs()
                if (!voiceRecorder.isPaused) {
                    recordingAmplitudes.add(voiceRecorder.readNormalizedAmplitude())
                    if (recordingAmplitudes.size > 36) {
                        recordingAmplitudes.removeAt(0)
                    }
                }
            }
        } else {
            recordingAmplitudes.clear()
            isRecordingPaused = false
            isRecordingLocked = false
            slideCancelFraction = 0f
            lockUpFraction = 0f
        }
    }

    LaunchedEffect(editingMessage) {
        editingMessage?.let {
            messageText = it.text
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    LaunchedEffect(highlightedMessageId) {
        if (highlightedMessageId != null) {
            delay(1750L)
            highlightedMessageId = null
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val secretFlag = isSecretMode
            isSecretMode = false
            viewModel.sendMediaMessage(context, uri, MessageType.IMAGE, messageText, currentUser, secret = secretFlag)
            messageText = ""
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val secretFlag = isSecretMode
            isSecretMode = false
            viewModel.sendMediaMessage(context, uri, MessageType.VIDEO, messageText, currentUser, secret = secretFlag)
            messageText = ""
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val secretFlag = isSecretMode
            isSecretMode = false
            viewModel.sendMediaMessage(context, uri, MessageType.DOCUMENT, messageText, currentUser, secret = secretFlag)
            messageText = ""
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            voiceRecorder.startRecording()
                .onSuccess {
                    isRecordingPaused = false
                    isRecording = true
                }
                .onFailure {
                    isRecording = false
                    viewModel.showStatusMessage(it.localizedMessage ?: "Unable to start microphone recording.")
                }
        } else {
            viewModel.showStatusMessage("Microphone permission is needed for voice messages.")
        }
    }

    val finalizeAndSendVoiceNote: () -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        voiceRecorder.stopAndFinalize().onSuccess { recorded ->
            isRecording = false
            isRecordingPaused = false
            isDiscardingRecording = false
            isRecordingLocked = false
            slideCancelFraction = 0f
            lockUpFraction = 0f
            val secretFlag = isSecretMode
            isSecretMode = false
            viewModel.sendMediaMessage(
                context = context,
                uri = recorded.uri,
                messageType = MessageType.AUDIO,
                caption = "",
                sender = currentUser,
                audioDurationMs = recorded.durationMs,
                secret = secretFlag
            )
        }.onFailure { err ->
            isRecording = false
            isRecordingPaused = false
            isDiscardingRecording = false
            isRecordingLocked = false
            slideCancelFraction = 0f
            lockUpFraction = 0f
            viewModel.showStatusMessage(err.localizedMessage ?: "Voice note failed")
        }
    }

    val conv = (conversationState as? UiState.Success)?.data
    val effectiveConvId = conversationId.ifBlank { conv?.id.orEmpty() }
    val activeChatTheme = appPreferences.chatThemeFor(effectiveConvId)
    val isDarkTheme = MaterialTheme.colorScheme.background.luminance() < 0.4f
    val themePalette = remember(activeChatTheme, isDarkTheme) {
        activeChatTheme.resolvePalette(isDarkTheme)
    }
    val hasCustomChatTheme = effectiveConvId.isNotBlank() &&
        appPreferences.chatThemesByConvId.containsKey(effectiveConvId)
    val isGroup = conv?.conversationType == ConversationType.GROUP
    val peerUid = conv?.peerUid(currentUser.uid)
    val peerProfile = peerUid?.let { memberProfiles[it] ?: peerProfiles[it] }
    val peerOnline = !isGroup && (peerProfile?.isEffectivelyOnline() == true)
    val typingUids = conv?.activeTypingUids(currentUser.uid).orEmpty()
    val typingLabel = remember(typingUids, isGroup, memberProfiles) {
        when {
            typingUids.isEmpty() -> ""
            !isGroup -> "typing..."
            typingUids.size == 1 -> {
                val name = memberProfiles[typingUids.first()]?.displayName?.substringBefore(" ") ?: "Someone"
                "$name is typing..."
            }
            else -> "${typingUids.size} people typing..."
        }
    }

    val headerTitle = when {
        conv == null -> "Chat"
        isGroup -> conv.title.ifBlank { "Group Chat" }
        else -> peerProfile?.displayName?.ifBlank { "@${peerProfile.username}" } ?: "Direct Chat"
    }
    val headerSubtitle = when {
        conv == null -> ""
        typingLabel.isNotEmpty() -> typingLabel
        isGroup -> "${conv.participantUids.size} members"
        peerProfile != null -> ChatDateFormatter.formatLastSeen(peerOnline, peerProfile.lastSeen)
        else -> ""
    }

    val successState = messagesState as? UiState.Success
    val visibleMessages = successState?.data?.visibleMessages.orEmpty()
    val searchMatchIds = successState?.data?.searchMatchIds.orEmpty()

    val jumpToMessage: (String) -> Unit = { targetId ->
        viewModel.ensureMessageLoaded(targetId)
        pendingJumpMessageId = targetId
        highlightedMessageId = targetId
    }

    // Perform scroll when target message enters visibleMessages
    LaunchedEffect(pendingJumpMessageId, visibleMessages) {
        val targetId = pendingJumpMessageId ?: return@LaunchedEffect
        val idx = visibleMessages.indexOfFirst { it.id == targetId }
        if (idx >= 0) {
            val itemOffset = if (successState?.data?.hasOlderMessages == true) 1 else 0
            listState.animateScrollToItem(idx + itemOffset)
            pendingJumpMessageId = null
        }
    }

    // Reset active search match index and jump to latest match when search query changes
    LaunchedEffect(searchQuery, searchMatchIds) {
        if (searchQuery.isNotBlank() && searchMatchIds.isNotEmpty()) {
            val latestIdx = searchMatchIds.lastIndex
            activeSearchIndex = latestIdx
            jumpToMessage(searchMatchIds[latestIdx])
        } else {
            activeSearchIndex = 0
        }
    }

    val allSelectedMessages = remember(selectedMessageIds, visibleMessages) {
        visibleMessages.filter { selectedMessageIds.contains(it.id) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                label = "chat_topbar_mode"
            ) { inSelectMode ->
                if (inSelectMode) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer
                        ),
                        navigationIcon = {
                            IconButton(onClick = { selectedMessageIds = emptySet() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Cancel selection")
                            }
                        },
                        title = {
                            Text(
                                text = "${selectedMessageIds.size} selected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        actions = {
                            if (allSelectedMessages.any { it.text.isNotBlank() }) {
                                IconButton(onClick = {
                                    val combined = allSelectedMessages
                                        .filter { it.text.isNotBlank() }
                                        .joinToString("\n") { it.text }
                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(ClipData.newPlainText("SHONGI Messages", combined))
                                    selectedMessageIds = emptySet()
                                    viewModel.showStatusMessage("Copied to clipboard.")
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = "Copy selected")
                                }
                            }
                            IconButton(
                                onClick = { forwardTargetsList = allSelectedMessages },
                                modifier = Modifier.testTag("forward_selected_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = "Forward selected")
                            }
                            if (allSelectedMessages.isNotEmpty() && allSelectedMessages.all { it.senderId == currentUser.uid }) {
                                IconButton(onClick = {
                                    viewModel.deleteMessages(allSelectedMessages.map { it.id })
                                    selectedMessageIds = emptySet()
                                }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "Delete selected",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    )
                } else {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface
                        ),
                        navigationIcon = {
                            IconButton(onClick = onBack, modifier = Modifier.testTag("chat_back_button")) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        },
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable(enabled = conv != null) {
                                        if (isGroup && conv != null) onOpenGroupInfo(conv.id)
                                        else if (peerUid != null) onOpenUserProfile(peerUid)
                                    }
                            ) {
                                UserAvatar(
                                    photoUrl = if (isGroup) conv?.photoUrl else peerProfile?.photoUrl,
                                    displayName = headerTitle,
                                    size = 40.dp,
                                    isOnline = peerOnline,
                                    isGroup = isGroup,
                                    animateOnlinePulse = true
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        Text(
                                            text = headerTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (!isGroup && peerProfile?.verified == true) {
                                            VerifiedBadge(size = 16.dp)
                                        }
                                    }
                                    if (headerSubtitle.isNotBlank()) {
                                        Text(
                                            text = headerSubtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (typingLabel.isNotEmpty()) FontWeight.SemiBold else FontWeight.Normal,
                                            color = if (typingLabel.isNotEmpty() || peerOnline) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        },
                        actions = {
                            if (!isGroup && peerProfile != null) {
                                IconButton(
                                    onClick = { onStartCall(peerProfile, CallType.VOICE) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("voice_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Start voice call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onStartCall(peerProfile, CallType.VIDEO) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("video_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Start video call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            } else if (isGroup && conv != null && conv.participantUids.size >= 2) {
                                IconButton(
                                    onClick = { onStartGroupCall(conv, CallType.VOICE) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("group_voice_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Call,
                                        contentDescription = "Start group voice call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(
                                    onClick = { onStartGroupCall(conv, CallType.VIDEO) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("group_video_call_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Videocam,
                                        contentDescription = "Start group video call",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    showSearchBar = !showSearchBar
                                    if (!showSearchBar) viewModel.updateSearchQuery("")
                                },
                                modifier = Modifier.testTag("toggle_chat_search_button")
                            ) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search messages")
                            }
                            Box {
                                IconButton(onClick = { showTopMenu = true }) {
                                    Icon(Icons.Rounded.MoreVert, contentDescription = "More options")
                                }
                                DropdownMenu(
                                    expanded = showTopMenu,
                                    onDismissRequest = { showTopMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Chat theme") },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Rounded.Palette,
                                                contentDescription = null,
                                                tint = themePalette.accent
                                            )
                                        },
                                        onClick = {
                                            showTopMenu = false
                                            showThemePicker = true
                                        }
                                    )
                                    if (isGroup && conv != null) {
                                        DropdownMenuItem(
                                            text = { Text("Group info & members") },
                                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                onOpenGroupInfo(conv.id)
                                            }
                                        )
                                    } else if (peerUid != null) {
                                        DropdownMenuItem(
                                            text = { Text("View profile") },
                                            leadingIcon = { Icon(Icons.Rounded.Info, contentDescription = null) },
                                            onClick = {
                                                showTopMenu = false
                                                onOpenUserProfile(peerUid)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Block user") },
                                            onClick = {
                                                showTopMenu = false
                                                viewModel.blockUser(peerUid)
                                            }
                                        )
                                        DropdownMenuItem(
                                            text = { Text("Report user") },
                                            onClick = {
                                                showTopMenu = false
                                                reportTarget = peerUid to null
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    )
                }
            }
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                // Expanding Search Bar with match count & Up/Down jump arrows
                AnimatedVisibility(
                    visible = showSearchBar,
                    enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 2.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = viewModel::updateSearchQuery,
                                placeholder = { Text("Search in chat...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    IconButton(onClick = {
                                        viewModel.updateSearchQuery("")
                                        showSearchBar = false
                                    }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Close search")
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(20.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("in_chat_search_input")
                            )
                            if (searchQuery.isNotBlank()) {
                                val countLabel = if (searchMatchIds.isEmpty()) "0" else "${activeSearchIndex + 1}/${searchMatchIds.size}"
                                Text(
                                    text = countLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                                IconButton(
                                    enabled = searchMatchIds.isNotEmpty(),
                                    onClick = {
                                        val prev = (activeSearchIndex - 1 + searchMatchIds.size) % searchMatchIds.size
                                        activeSearchIndex = prev
                                        jumpToMessage(searchMatchIds[prev])
                                    }
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous match")
                                }
                                IconButton(
                                    enabled = searchMatchIds.isNotEmpty(),
                                    onClick = {
                                        val next = (activeSearchIndex + 1) % searchMatchIds.size
                                        activeSearchIndex = next
                                        jumpToMessage(searchMatchIds[next])
                                    }
                                ) {
                                    Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next match")
                                }
                            }
                        }
                    }
                }

                // Animated Pinned Message Banner
                val pinnedId = conv?.pinnedMessageId
                AnimatedVisibility(
                    visible = !pinnedId.isNullOrBlank(),
                    enter = fadeIn(tween(200)) + expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
                    exit = fadeOut(tween(160)) + shrinkVertically()
                ) {
                    if (!pinnedId.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { jumpToMessage(pinnedId) }
                                .testTag("pinned_message_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Pinned • ${conv.pinnedMessageSender?.ifBlank { "Message" } ?: "Message"}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = conv.pinnedMessagePreview?.ifBlank { "Pinned message" } ?: "Pinned message",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.pinMessage(null) },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Unpin message",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Messages List with Theme Backdrop
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .drawWithCache {
                            val bgBrush = Brush.verticalGradient(
                                colors = listOf(themePalette.backgroundTop, themePalette.backgroundBottom)
                            )
                            val primaryOrbCenter = Offset(size.width * 0.86f, size.height * 0.16f)
                            val primaryOrbRadius = size.width * 0.68f
                            val primaryOrbBrush = Brush.radialGradient(
                                colors = listOf(themePalette.glowPrimary.copy(alpha = 0.09f), Color.Transparent),
                                center = primaryOrbCenter,
                                radius = primaryOrbRadius.coerceAtLeast(1f)
                            )
                            val secondaryOrbCenter = Offset(size.width * 0.14f, size.height * 0.78f)
                            val secondaryOrbRadius = size.width * 0.66f
                            val secondaryOrbBrush = Brush.radialGradient(
                                colors = listOf(themePalette.glowSecondary.copy(alpha = 0.08f), Color.Transparent),
                                center = secondaryOrbCenter,
                                radius = secondaryOrbRadius.coerceAtLeast(1f)
                            )
                            val motifColor = themePalette.motifTint
                            val motifStroke = Stroke(width = 1.4.dp.toPx())
                            val cellStep = 76.dp.toPx()
                            val circleRadius = 11.dp.toPx()
                            val diamondRadius = 7.dp.toPx()

                            onDrawBehind {
                                drawRect(brush = bgBrush)
                                drawCircle(
                                    brush = primaryOrbBrush,
                                    radius = primaryOrbRadius,
                                    center = primaryOrbCenter
                                )
                                drawCircle(
                                    brush = secondaryOrbBrush,
                                    radius = secondaryOrbRadius,
                                    center = secondaryOrbCenter
                                )
                                var row = 0
                                var y = cellStep * 0.5f
                                while (y < size.height + cellStep) {
                                    val xShift = if (row % 2 == 1) cellStep * 0.5f else 0f
                                    var col = 0
                                    var x = xShift + cellStep * 0.45f
                                    while (x < size.width + cellStep) {
                                        if ((row + col) % 2 == 0) {
                                            drawCircle(
                                                color = motifColor,
                                                radius = circleRadius,
                                                center = Offset(x, y),
                                                style = motifStroke
                                            )
                                        } else {
                                            drawLine(
                                                color = motifColor,
                                                start = Offset(x - diamondRadius, y - diamondRadius),
                                                end = Offset(x + diamondRadius, y + diamondRadius),
                                                strokeWidth = motifStroke.width
                                            )
                                            drawLine(
                                                color = motifColor,
                                                start = Offset(x + diamondRadius, y - diamondRadius),
                                                end = Offset(x - diamondRadius, y + diamondRadius),
                                                strokeWidth = motifStroke.width
                                            )
                                        }
                                        col++
                                        x += cellStep
                                    }
                                    row++
                                    y += cellStep
                                }
                            }
                        }
                ) {
                    when (val state = messagesState) {
                        is UiState.Loading -> LoadingScreenState("Loading messages...")
                        is UiState.Error -> ErrorScreenState(state.message)
                        is UiState.Success -> {
                            val messages = state.data.visibleMessages
                            LaunchedEffect(messages.size) {
                                if (messages.isNotEmpty() && searchQuery.isBlank() && pendingJumpMessageId == null) {
                                    listState.animateScrollToItem(messages.lastIndex)
                                }
                            }

                            if (messages.isEmpty()) {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (searchQuery.isNotBlank()) "No messages match \"$searchQuery\""
                                        else "Say hello to start the conversation",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            } else {
                                val dayLabels = remember(messages) {
                                    messages.map { ChatDateFormatter.formatDayHeader(it.createdAt) }
                                }
                                val showScrollToBottom by remember {
                                    derivedStateOf { listState.canScrollForward }
                                }
                                Box(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = listState,
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (state.data.hasOlderMessages) {
                                            item(key = "load_more", contentType = "load_more") {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    OutlinedButton(
                                                        onClick = viewModel::loadOlderMessages,
                                                        shape = RoundedCornerShape(18.dp),
                                                        modifier = Modifier.testTag("load_older_messages_button")
                                                    ) {
                                                        Text("Load earlier messages")
                                                    }
                                                }
                                            }
                                        }

                                        itemsIndexed(
                                            items = messages,
                                            key = { _, msg -> msg.id },
                                            contentType = { _, msg -> msg.messageType }
                                        ) { index, msg ->
                                            val dayLabel = dayLabels[index]
                                            val prevDayLabel = if (index > 0) dayLabels[index - 1] else null
                                            if (dayLabel != prevDayLabel) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 8.dp),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = MaterialTheme.colorScheme.surfaceVariant
                                                    ) {
                                                        Text(
                                                            text = dayLabel,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                                        )
                                                    }
                                                }
                                            }

                                            val isSelected = selectedMessageIds.contains(msg.id)
                                            ChatMessageBubbleRow(
                                                message = msg,
                                                isOwnMessage = msg.senderId == currentUser.uid,
                                                isGroup = isGroup,
                                                isPlayingAudio = playingMessageId == msg.id,
                                                participantCount = conv?.participantUids?.size ?: 2,
                                                fontScaleMultiplier = appPreferences.messageFontScale.multiplier,
                                                currentUserId = currentUser.uid,
                                                voicePlaybackState = voicePlaybackState,
                                                isPinned = conv?.pinnedMessageId == msg.id,
                                                isHighlighted = highlightedMessageId == msg.id ||
                                                    (searchQuery.isNotBlank() && searchMatchIds.getOrNull(activeSearchIndex) == msg.id),
                                                selectionMode = selectionMode,
                                                isSelected = isSelected,
                                                onToggleSelect = {
                                                    selectedMessageIds = if (isSelected) {
                                                        selectedMessageIds - msg.id
                                                    } else {
                                                        selectedMessageIds + msg.id
                                                    }
                                                },
                                                onEnterMultiSelect = {
                                                    selectedMessageIds = selectedMessageIds + msg.id
                                                },
                                                onForwardSingle = {
                                                    forwardTargetsList = listOf(msg)
                                                },
                                                onPinToggle = {
                                                    val nextPin = if (conv?.pinnedMessageId == msg.id) null else msg
                                                    viewModel.pinMessage(nextPin)
                                                },
                                                onRevealSecret = {
                                                    viewModel.revealSecretMessage(msg.id)
                                                },
                                                onJumpToReply = { replyId ->
                                                    jumpToMessage(replyId)
                                                },
                                                onReact = { emoji -> viewModel.toggleMessageReaction(msg, emoji) },
                                                onReply = { viewModel.setReplyingTo(msg) },
                                                onEdit = { viewModel.setEditingMessage(msg) },
                                                onDelete = { viewModel.deleteMessage(msg.id) },
                                                onCopy = {
                                                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                    clipboard.setPrimaryClip(ClipData.newPlainText("SHONGI Message", msg.text))
                                                },
                                                onReport = { reportTarget = msg.senderId to msg.id },
                                                onImageClick = { url, title -> previewImage = url to title },
                                                onVideoClick = { url, title -> previewVideo = url to title },
                                                onDownloadClick = { viewModel.downloadAttachment(context, msg) },
                                                onToggleAudio = {
                                                    val url = msg.mediaUrl
                                                    if (!url.isNullOrBlank()) {
                                                        voicePlayer.playOrToggle(
                                                            context = context,
                                                            messageId = msg.id,
                                                            url = url,
                                                            fallbackDurationMs = msg.audioDurationMs ?: 0L,
                                                            onStateChanged = { playingMessageId = it },
                                                            onError = { err -> viewModel.showStatusMessage(err) }
                                                        )
                                                    }
                                                },
                                                onSeekAudio = { frac -> voicePlayer.seekToFraction(msg.id, frac) },
                                                onCycleAudioSpeed = { voicePlayer.cycleSpeed() },
                                                ownBubbleColor = themePalette.ownBubble,
                                                ownBubbleTextColor = themePalette.ownText,
                                                peerBubbleColor = themePalette.peerBubble,
                                                peerBubbleTextColor = themePalette.peerText,
                                                themeAccentColor = themePalette.accent,
                                                modifier = Modifier.animateItem()
                                            )
                                        }
                                    }

                                    FloatingScrollToBottomButton(
                                        visible = showScrollToBottom,
                                        onClick = {
                                            scope.launch {
                                                listState.animateScrollToItem(messages.lastIndex)
                                            }
                                        },
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .padding(end = 16.dp, bottom = 12.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Circular Expanding Attachment Menu Overlay
                    if (showAttachMenu) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.22f))
                                .clickable { showAttachMenu = false }
                        )
                    }
                    CircularAttachMenuOverlay(
                        expanded = showAttachMenu,
                        isSecretActive = isSecretMode,
                        onPickPhoto = {
                            showAttachMenu = false
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onPickVideo = {
                            showAttachMenu = false
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        },
                        onPickDocument = {
                            showAttachMenu = false
                            documentPicker.launch(arrayOf("*/*"))
                        },
                        onToggleSecret = {
                            isSecretMode = !isSecretMode
                            showAttachMenu = false
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        },
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(start = 24.dp, bottom = 12.dp)
                    )

                    // WhatsApp-style Floating Voice Lock Pill above the Mic while holding & sliding up
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isRecording && !isRecordingLocked && !isDiscardingRecording,
                        enter = fadeIn(tween(150)) + scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)),
                        exit = fadeOut(tween(120)) + scaleOut(tween(120)),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 14.dp, bottom = 12.dp)
                    ) {
                        val lockRisePx = with(density) { (18.dp * lockUpFraction).toPx() }
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 6.dp,
                            shadowElevation = 6.dp,
                            border = BorderStroke(
                                1.dp,
                                if (lockUpFraction > 0.35f) themePalette.accent
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            ),
                            modifier = Modifier.graphicsLayer {
                                translationY = -lockRisePx
                                val s = 1f + lockUpFraction * 0.12f
                                scaleX = s
                                scaleY = s
                            }
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Slide up to lock voice note",
                                    tint = if (lockUpFraction > 0.4f) themePalette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = null,
                                    tint = if (lockUpFraction > 0.4f) themePalette.accent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Live Typing Indicator Pill
                AnimatedVisibility(
                    visible = typingLabel.isNotEmpty(),
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(150)) + shrinkVertically()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                TypingDotsWave(
                                    color = MaterialTheme.colorScheme.primary,
                                    dotSize = 5.dp
                                )
                                Text(
                                    text = typingLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("live_typing_indicator")
                                )
                            }
                        }
                    }
                }

                // Animated Send File Upload Progress Banner
                val upload = uploadState
                AnimatedVisibility(
                    visible = upload is UploadState.Progress,
                    enter = fadeIn(tween(180)) + expandVertically(),
                    exit = fadeOut(tween(160)) + shrinkVertically()
                ) {
                    if (upload is UploadState.Progress) {
                        val smoothProgress by animateFloatAsState(
                            targetValue = upload.fraction.coerceIn(0f, 1f),
                            animationSpec = tween(220),
                            label = "upload_progress"
                        )
                        val pulseScale by rememberInfiniteTransition(label = "upload_pulse").animateFloat(
                            initialValue = 0.92f,
                            targetValue = 1.12f,
                            animationSpec = infiniteRepeatable(
                                animation = tween(650),
                                repeatMode = RepeatMode.Reverse
                            ),
                            label = "upload_icon_pulse"
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CloudUpload,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .size(18.dp)
                                            .graphicsLayer {
                                                scaleX = pulseScale
                                                scaleY = pulseScale
                                            }
                                    )
                                    Text(
                                        text = "Sending ${upload.fileName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = "${(smoothProgress * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { smoothProgress },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            }
                        }
                    }
                }

                // Secret Mode Pill Indicator
                AnimatedVisibility(
                    visible = isSecretMode && !isRecording && editingMessage == null,
                    enter = fadeIn(tween(150)) + expandVertically(),
                    exit = fadeOut(tween(130)) + shrinkVertically()
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.8f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Secret message mode ON • Recipient taps to reveal",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { isSecretMode = false },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Close,
                                    contentDescription = "Disable secret mode",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Inline Editing or Reply Context Banner
                val activeContextBanner = editingMessage?.let { "Editing message" to it.text }
                    ?: replyingTo?.let { "Replying to ${it.senderName}" to ChatRepository.previewForMessage(it) }

                AnimatedVisibility(
                    visible = activeContextBanner != null,
                    enter = fadeIn(tween(180)) + expandVertically(spring(dampingRatio = Spring.DampingRatioLowBouncy)),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    activeContextBanner?.let { banner ->
                        val isEditing = editingMessage != null
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(3.dp)
                                        .height(30.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(
                                            if (isEditing) MaterialTheme.colorScheme.secondary
                                            else MaterialTheme.colorScheme.primary
                                        )
                                )
                                if (isEditing) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = banner.first,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isEditing) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = banner.second,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = {
                                    viewModel.setReplyingTo(null)
                                    viewModel.setEditingMessage(null)
                                    if (isEditing) messageText = ""
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Cancel reply or edit")
                                }
                            }
                        }
                    }
                }

                // Quick Emoji Tray
                AnimatedVisibility(
                    visible = showEmojiTray && !isRecording,
                    enter = fadeIn(tween(160)) + expandVertically(),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    val quickEmojis = listOf("😊", "❤️", "😂", "😮", "😢", "🙏", "🔥", "🎉", "👍")
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            quickEmojis.forEach { emoji ->
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surface,
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            if (messageText.length + emoji.length <= 4000) {
                                                val updated = messageText + emoji
                                                messageText = updated
                                                viewModel.onComposerTextChanged(updated)
                                            }
                                        }
                                ) {
                                    Text(
                                        text = emoji,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Composer Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = isRecording,
                        transitionSpec = {
                            (slideInHorizontally(tween(200)) { if (targetState) it / 4 else -it / 4 } + fadeIn(tween(180))) togetherWith
                                (slideOutHorizontally(tween(160)) { if (targetState) -it / 4 else it / 4 } + fadeOut(tween(140)))
                        },
                        label = "composer_record_morph"
                    ) { recordingActive ->
                        if (recordingActive) {
                            val slideCancelThresholdPx = with(density) { 115.dp.toPx() }
                            var dragAccumulatedX by remember { mutableFloatStateOf(0f) }
                        WhatsAppVoiceRecorderBar(
                            recordingMs = recordingMs,
                            amplitudes = recordingAmplitudes,
                            isDiscarding = isDiscardingRecording,
                            isLocked = isRecordingLocked,
                            isPaused = isRecordingPaused,
                            slideCancelFraction = slideCancelFraction,
                            lockUpFraction = lockUpFraction,
                            onRequestDiscard = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isDiscardingRecording = true
                            },
                            onDiscardComplete = {
                                voiceRecorder.cancelRecording()
                                isRecording = false
                                isRecordingPaused = false
                                isDiscardingRecording = false
                                isRecordingLocked = false
                                slideCancelFraction = 0f
                                lockUpFraction = 0f
                            },
                            onLockClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isRecordingLocked = true
                                lockUpFraction = 0f
                            },
                            onTogglePauseResume = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                if (isRecordingPaused) {
                                    if (voiceRecorder.resumeRecording().isSuccess) {
                                        isRecordingPaused = false
                                    }
                                } else {
                                    if (voiceRecorder.pauseRecording().isSuccess) {
                                        isRecordingPaused = true
                                    }
                                }
                            },
                            onSendClick = finalizeAndSendVoiceNote,
                            modifier = Modifier.pointerInput(isRecordingLocked, isDiscardingRecording) {
                                if (isRecordingLocked || isDiscardingRecording) return@pointerInput
                                detectHorizontalDragGestures(
                                    onDragStart = { dragAccumulatedX = 0f },
                                    onDragEnd = {
                                        if (slideCancelFraction >= 0.85f) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isDiscardingRecording = true
                                        }
                                        slideCancelFraction = 0f
                                        dragAccumulatedX = 0f
                                    },
                                    onDragCancel = {
                                        slideCancelFraction = 0f
                                        dragAccumulatedX = 0f
                                    },
                                    onHorizontalDrag = { change, dragAmount ->
                                        change.consume()
                                        dragAccumulatedX = (dragAccumulatedX + dragAmount).coerceAtMost(0f)
                                        val frac = (-dragAccumulatedX / slideCancelThresholdPx).coerceIn(0f, 1f)
                                        slideCancelFraction = frac
                                        if (frac >= 0.85f && !isDiscardingRecording) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            isDiscardingRecording = true
                                        }
                                    }
                                )
                            }
                        )
                    } else {
                        val triggerSendText = {
                            if (messageText.isNotBlank()) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val toSend = messageText
                                val secretFlag = isSecretMode
                                messageText = ""
                                isSecretMode = false
                                showEmojiTray = false
                                viewModel.sendTextOrSaveEdit(
                                    text = toSend,
                                    sender = currentUser,
                                    secret = secretFlag,
                                    onSendFailed = { failed ->
                                        if (messageText.isBlank()) {
                                            messageText = failed
                                        }
                                    }
                                )
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.Bottom
                        ) {
                            IconButton(
                                onClick = { showEmojiTray = !showEmojiTray },
                                modifier = Modifier.testTag("toggle_emoji_tray_button")
                            ) {
                                Icon(
                                    imageVector = if (showEmojiTray) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,
                                    contentDescription = if (showEmojiTray) "Hide emoji tray" else "Quick emojis",
                                    tint = if (showEmojiTray) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            val attachRot by animateFloatAsState(
                                targetValue = if (showAttachMenu) 45f else 0f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                                label = "attach_rotate"
                            )
                            IconButton(
                                onClick = { showAttachMenu = !showAttachMenu },
                                modifier = Modifier.testTag("attach_media_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AttachFile,
                                    contentDescription = "Attach media or file",
                                    tint = if (showAttachMenu || isSecretMode) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.graphicsLayer { rotationZ = attachRot }
                                )
                            }

                            OutlinedTextField(
                                value = messageText,
                                onValueChange = {
                                    if (it.length <= 4000) {
                                        messageText = it
                                        viewModel.onComposerTextChanged(it)
                                    }
                                },
                                placeholder = {
                                    Text(if (isSecretMode) "Secret message..." else "Message...")
                                },
                                maxLines = 5,
                                singleLine = false,
                                keyboardOptions = if (appPreferences.enterToSend) {
                                    KeyboardOptions(imeAction = ImeAction.Send)
                                } else {
                                    KeyboardOptions.Default
                                },
                                keyboardActions = KeyboardActions(
                                    onSend = { triggerSendText() }
                                ),
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                    unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_composer_input")
                            )

                            Spacer(modifier = Modifier.width(8.dp))

                            if (messageText.isNotBlank()) {
                                val isEditingNow = editingMessage != null
                                IconButton(
                                    onClick = triggerSendText,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (isEditingNow) MaterialTheme.colorScheme.secondary
                                            else themePalette.accent
                                        )
                                        .testTag("send_message_button")
                                ) {
                                    AnimatedContent(
                                        targetState = isEditingNow,
                                        transitionSpec = {
                                            (scaleIn(spring()) + fadeIn(tween(140))) togetherWith
                                                (scaleOut(tween(110)) + fadeOut(tween(110)))
                                        },
                                        label = "send_edit_morph"
                                    ) { editing ->
                                        Icon(
                                            imageVector = if (editing) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = if (editing) "Save edit" else "Send message",
                                            tint = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            } else {
                                val lockThresholdPx = with(density) { 68.dp.toPx() }
                                val cancelThresholdPx = with(density) { 112.dp.toPx() }
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .testTag("record_voice_button")
                                        .pointerInput(Unit) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown(requireUnconsumed = false)
                                                val hasPerm = ContextCompat.checkSelfPermission(
                                                    context,
                                                    Manifest.permission.RECORD_AUDIO
                                                ) == PackageManager.PERMISSION_GRANTED
                                                if (!hasPerm) {
                                                    audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    return@awaitEachGesture
                                                }
                                                val downPos = down.position
                                                val downTime = System.currentTimeMillis()
                                                var startedHere = false
                                                voiceRecorder.startRecording()
                                                    .onSuccess {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        isRecordingPaused = false
                                                        isRecordingLocked = false
                                                        slideCancelFraction = 0f
                                                        lockUpFraction = 0f
                                                        isRecording = true
                                                        startedHere = true
                                                    }
                                                    .onFailure {
                                                        viewModel.showStatusMessage(it.localizedMessage ?: "Unable to start recording")
                                                    }
                                                if (!startedHere) return@awaitEachGesture

                                                var lockedViaGesture = false
                                                var cancelledViaGesture = false
                                                while (true) {
                                                    val event = awaitPointerEvent()
                                                    val change = event.changes.firstOrNull { it.id == down.id }
                                                        ?: event.changes.firstOrNull()
                                                    if (change == null || !change.pressed) break
                                                    val dyUp = -(change.position.y - downPos.y)
                                                    val dxLeft = -(change.position.x - downPos.x)
                                                    if (dyUp > 10f || dxLeft > 10f) change.consume()

                                                    val upFrac = (dyUp / lockThresholdPx).coerceIn(0f, 1f)
                                                    val cancelFrac = (dxLeft / cancelThresholdPx).coerceIn(0f, 1f)
                                                    lockUpFraction = upFrac
                                                    slideCancelFraction = cancelFrac

                                                    if (upFrac >= 0.92f) {
                                                        lockedViaGesture = true
                                                        isRecordingLocked = true
                                                        lockUpFraction = 0f
                                                        slideCancelFraction = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        break
                                                    }
                                                    if (cancelFrac >= 0.9f) {
                                                        cancelledViaGesture = true
                                                        isDiscardingRecording = true
                                                        lockUpFraction = 0f
                                                        slideCancelFraction = 0f
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        break
                                                    }
                                                }

                                                if (!lockedViaGesture && !cancelledViaGesture && isRecording && !isRecordingLocked) {
                                                    val heldMs = System.currentTimeMillis() - downTime
                                                    lockUpFraction = 0f
                                                    slideCancelFraction = 0f
                                                    if (heldMs >= 320L) {
                                                        finalizeAndSendVoiceNote()
                                                    }
                                                }
                                            }
                                        }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Hold or tap to record voice message",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                    }
                }
            }
        }
    }

    previewImage?.let { (url, title) ->
        FullScreenImageDialog(
            imageUrl = url,
            title = title,
            onDismiss = { previewImage = null },
            onDownload = {
                val msg = visibleMessages.firstOrNull { it.mediaUrl == url }
                if (msg != null) {
                    viewModel.downloadAttachment(context, msg)
                }
            }
        )
    }

    previewVideo?.let { (url, title) ->
        VideoPlayerDialog(
            mediaUrl = url,
            title = title,
            storageRepository = storageRepository,
            onDismiss = { previewVideo = null },
            onDownload = {
                val msg = visibleMessages.firstOrNull { it.mediaUrl == url }
                if (msg != null) {
                    viewModel.downloadAttachment(context, msg)
                }
            }
        )
    }

    reportTarget?.let { (uid, msgId) ->
        val name = memberProfiles[uid]?.displayName ?: "User"
        ReportUserDialog(
            targetName = name,
            onDismiss = { reportTarget = null },
            onSubmit = { reason, details ->
                viewModel.reportMessageOrUser(uid, msgId, reason, details)
                reportTarget = null
            }
        )
    }

    if (forwardTargetsList.isNotEmpty()) {
        ForwardMessagesDialog(
            conversations = userConversations.filter { it.id != conv?.id },
            currentUserId = currentUser.uid,
            peerProfiles = peerProfiles + memberProfiles,
            messageCount = forwardTargetsList.size,
            onDismiss = { forwardTargetsList = emptyList() },
            onForward = { chosenConvs ->
                val toSend = forwardTargetsList
                forwardTargetsList = emptyList()
                selectedMessageIds = emptySet()
                viewModel.forwardMessages(chosenConvs, toSend, currentUser)
            }
        )
    }

    if (showThemePicker) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showThemePicker = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 26.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Chat Theme",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Customize wallpaper & bubbles for this chat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasCustomChatTheme) {
                        TextButton(
                            onClick = {
                                onSelectChatTheme(null)
                                showThemePicker = false
                            },
                            modifier = Modifier.testTag("reset_chat_theme_button")
                        ) {
                            Text("Reset default")
                        }
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ChatTheme.entries, key = { it.name }) { option ->
                        val selected = option == activeChatTheme
                        val previewPalette = remember(option, isDarkTheme) {
                            option.resolvePalette(isDarkTheme)
                        }
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            },
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) previewPalette.accent else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectChatTheme(option)
                                    showThemePicker = false
                                }
                                .testTag("chat_theme_option_${option.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                // Two-tone circle swatch
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(
                                            Brush.linearGradient(
                                                listOf(option.swatchPrimary, option.swatchSecondary)
                                            )
                                        )
                                        .border(1.5.dp, Color.White.copy(alpha = 0.7f), CircleShape)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = option.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = option.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                // Mini dual-bubble preview pill
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            Brush.verticalGradient(
                                                listOf(previewPalette.backgroundTop, previewPalette.backgroundBottom)
                                            )
                                        )
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(previewPalette.peerBubble)
                                    )
                                    Box(
                                        modifier = Modifier
                                            .width(18.dp)
                                            .height(10.dp)
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(previewPalette.ownBubble)
                                    )
                                }

                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected theme",
                                        tint = previewPalette.accent,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CircularAttachMenuOverlay(
    expanded: Boolean,
    isSecretActive: Boolean,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickDocument: () -> Unit,
    onToggleSecret: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val expandFrac by animateFloatAsState(
        targetValue = if (expanded) 1f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "circular_attach_menu"
    )
    if (expandFrac <= 0.02f) return

    val density = LocalDensity.current
    val items = listOf(
        Triple(Icons.Rounded.Image, "Photo", onPickPhoto),
        Triple(Icons.Rounded.Videocam, "Video", onPickVideo),
        Triple(Icons.Rounded.Description, "Document", onPickDocument),
        Triple(Icons.Rounded.Lock, if (isSecretActive) "Secret ON" else "Secret", onToggleSecret),
    )
    val radiusPx = with(density) { 124.dp.toPx() }

    Box(modifier = modifier.size(210.dp), contentAlignment = Alignment.BottomStart) {
        items.forEachIndexed { index, (icon, label, action) ->
            // Spread smoothly along a 90-degree quadrant (-90 deg up to 0 deg right)
            val angleDeg = -90.0 + (index.toDouble() / (items.size - 1)) * 82.0
            val rad = Math.toRadians(angleDeg)
            val tx = (cos(rad) * radiusPx * expandFrac).toFloat()
            val ty = (sin(rad) * radiusPx * expandFrac).toFloat()

            CircularAttachItemPill(
                icon = icon,
                label = label,
                highlighted = index == 3 && isSecretActive,
                onClick = action,
                modifier = Modifier
                    .offset { IntOffset(tx.roundToInt(), ty.roundToInt()) }
                    .graphicsLayer {
                        alpha = expandFrac.coerceIn(0f, 1f)
                        scaleX = 0.55f + 0.45f * expandFrac
                        scaleY = 0.55f + 0.45f * expandFrac
                    }
            )
        }
    }
}

@Composable
private fun CircularAttachItemPill(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = if (highlighted) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surface,
        shadowElevation = 6.dp,
        tonalElevation = 4.dp,
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (highlighted) MaterialTheme.colorScheme.onSecondary else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ForwardMessagesDialog(
    conversations: List<Conversation>,
    currentUserId: String,
    peerProfiles: Map<String, UserProfile>,
    messageCount: Int,
    onDismiss: () -> Unit,
    onForward: (List<Conversation>) -> Unit,
) {
    var selectedIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        title = {
            Text(
                text = "Forward $messageCount message${if (messageCount > 1) "s" else ""}",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            if (conversations.isEmpty()) {
                Text(
                    text = "No other conversations available yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(conversations, key = { it.id }) { conv ->
                        val isGroup = conv.conversationType == ConversationType.GROUP
                        val peer = conv.peerUid(currentUserId)?.let { peerProfiles[it] }
                        val title = if (isGroup) {
                            conv.title.ifBlank { "Group Chat" }
                        } else {
                            peer?.displayName?.ifBlank { "@${peer.username}" } ?: "Direct Chat"
                        }
                        val photo = if (isGroup) conv.photoUrl else peer?.photoUrl
                        val checked = selectedIds.contains(conv.id)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    selectedIds = if (checked) selectedIds - conv.id else selectedIds + conv.id
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            UserAvatar(
                                photoUrl = photo,
                                displayName = title,
                                size = 40.dp,
                                isGroup = isGroup
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = null,
                                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = selectedIds.isNotEmpty(),
                onClick = {
                    val chosen = conversations.filter { selectedIds.contains(it.id) }
                    onForward(chosen)
                }
            ) {
                Text("Forward (${selectedIds.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
