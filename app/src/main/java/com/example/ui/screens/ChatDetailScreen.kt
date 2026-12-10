package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.CallType
import com.example.data.model.ChatMessage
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
import com.example.ui.components.bouncyPress
import com.example.ui.viewmodel.ChatDetailViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    viewModel: ChatDetailViewModel,
    currentUser: UserProfile,
    appPreferences: AppPreferences = AppPreferences(),
    onBack: () -> Unit,
    onOpenGroupInfo: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val conversationState by viewModel.conversation.collectAsStateWithLifecycle()
    val messagesState by viewModel.messagesState.collectAsStateWithLifecycle()
    val memberProfiles by viewModel.memberProfiles.collectAsStateWithLifecycle()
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
    var previewImage by remember { mutableStateOf<Pair<String, String>?>(null) }
    var previewVideo by remember { mutableStateOf<Pair<String, String>?>(null) }
    var reportTarget by remember { mutableStateOf<Pair<String, String?>?>(null) }

    val storageRepository = remember { StorageRepository() }
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember { VoiceNotePlayer() }
    val voicePlaybackState by voicePlayer.playbackState.collectAsStateWithLifecycle()
    var isRecording by remember { mutableStateOf(false) }
    var isDiscardingRecording by remember { mutableStateOf(false) }
    var isRecordingLocked by remember { mutableStateOf(false) }
    var slideCancelFraction by remember { mutableFloatStateOf(0f) }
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
                recordingMs += 65L
                recordingAmplitudes.add(voiceRecorder.readNormalizedAmplitude())
                if (recordingAmplitudes.size > 36) {
                    recordingAmplitudes.removeAt(0)
                }
            }
        } else {
            recordingAmplitudes.clear()
            isRecordingLocked = false
            slideCancelFraction = 0f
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

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaMessage(context, uri, MessageType.IMAGE, messageText, currentUser)
            messageText = ""
        }
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaMessage(context, uri, MessageType.VIDEO, messageText, currentUser)
            messageText = ""
        }
    }

    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.sendMediaMessage(context, uri, MessageType.DOCUMENT, messageText, currentUser)
            messageText = ""
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            voiceRecorder.startRecording()
                .onSuccess { isRecording = true }
                .onFailure {
                    isRecording = false
                    viewModel.showStatusMessage(it.localizedMessage ?: "Unable to start microphone recording.")
                }
        } else {
            viewModel.showStatusMessage("Microphone permission is needed for voice messages.")
        }
    }

    val conv = (conversationState as? UiState.Success)?.data
    val isGroup = conv?.conversationType == ConversationType.GROUP
    val peerUid = conv?.peerUid(currentUser.uid)
    val peerProfile = peerUid?.let { memberProfiles[it] }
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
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
                            isGroup = isGroup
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
                AnimatedVisibility(visible = showSearchBar) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = viewModel::updateSearchQuery,
                        placeholder = { Text("Search in conversation...") },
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
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .testTag("in_chat_search_input")
                    )
                }

                // Messages List
                val chatGlowPrimary = MaterialTheme.colorScheme.primary
                val chatGlowSecondary = MaterialTheme.colorScheme.secondary
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(chatGlowPrimary.copy(alpha = 0.06f), Color.Transparent),
                                    center = Offset(size.width * 0.88f, size.height * 0.16f),
                                    radius = size.width * 0.65f
                                ),
                                radius = size.width * 0.65f,
                                center = Offset(size.width * 0.88f, size.height * 0.16f)
                            )
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(chatGlowSecondary.copy(alpha = 0.05f), Color.Transparent),
                                    center = Offset(size.width * 0.12f, size.height * 0.78f),
                                    radius = size.width * 0.65f
                                ),
                                radius = size.width * 0.65f,
                                center = Offset(size.width * 0.12f, size.height * 0.78f)
                            )
                        }
                ) {
                    when (val state = messagesState) {
                        is UiState.Loading -> LoadingScreenState("Loading messages...")
                        is UiState.Error -> ErrorScreenState(state.message)
                        is UiState.Success -> {
                            val messages = state.data.visibleMessages
                            LaunchedEffect(messages.size) {
                                if (messages.isNotEmpty() && searchQuery.isBlank()) {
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
                                                        modifier = Modifier
                                                            .bouncyPress()
                                                            .testTag("load_older_messages_button")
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

                                            ChatMessageBubbleRow(
                                                message = msg,
                                                isOwnMessage = msg.senderId == currentUser.uid,
                                                isGroup = isGroup,
                                                isPlayingAudio = playingMessageId == msg.id,
                                                participantCount = conv?.participantUids?.size ?: 2,
                                                fontScaleMultiplier = appPreferences.messageFontScale.multiplier,
                                                currentUserId = currentUser.uid,
                                                voicePlaybackState = voicePlaybackState,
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
                }

                // Live Typing Indicator Pill with Animated Wave Dots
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

                // Upload Progress Banner
                val upload = uploadState
                if (upload is UploadState.Progress) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                            Text(
                                text = "Uploading ${upload.fileName} (${(upload.fraction * 100).toInt()}%)",
                                style = MaterialTheme.typography.labelMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            LinearProgressIndicator(
                                progress = { upload.fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // Reply or Edit Context Banner
                val activeContextBanner = editingMessage?.let { "Editing message" to it.text }
                    ?: replyingTo?.let { "Replying to ${it.senderName}" to ChatRepository.previewForMessage(it) }

                AnimatedVisibility(
                    visible = activeContextBanner != null,
                    enter = fadeIn(tween(160)) + expandVertically(),
                    exit = fadeOut(tween(140)) + shrinkVertically()
                ) {
                    activeContextBanner?.let { banner ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = banner.first,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.primary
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
                                    if (editingMessage != null) messageText = ""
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
                                        .bouncyPress()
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
                    if (isRecording) {
                        val slideCancelThresholdPx = with(density) { 120.dp.toPx() }
                        var dragAccumulatedX by remember { mutableFloatStateOf(0f) }
                        WhatsAppVoiceRecorderBar(
                            recordingMs = recordingMs,
                            amplitudes = recordingAmplitudes,
                            isDiscarding = isDiscardingRecording,
                            isLocked = isRecordingLocked,
                            slideCancelFraction = slideCancelFraction,
                            onRequestDiscard = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isDiscardingRecording = true
                            },
                            onDiscardComplete = {
                                voiceRecorder.cancelRecording()
                                isRecording = false
                                isDiscardingRecording = false
                                isRecordingLocked = false
                                slideCancelFraction = 0f
                            },
                            onLockClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                isRecordingLocked = true
                            },
                            onSendClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                voiceRecorder.stopAndFinalize().onSuccess { recorded ->
                                    isRecording = false
                                    isDiscardingRecording = false
                                    isRecordingLocked = false
                                    slideCancelFraction = 0f
                                    viewModel.sendMediaMessage(
                                        context = context,
                                        uri = recorded.uri,
                                        messageType = MessageType.AUDIO,
                                        caption = "",
                                        sender = currentUser,
                                        audioDurationMs = recorded.durationMs
                                    )
                                }.onFailure { err ->
                                    isRecording = false
                                    isDiscardingRecording = false
                                    isRecordingLocked = false
                                    slideCancelFraction = 0f
                                    viewModel.showStatusMessage(err.localizedMessage ?: "Voice note failed")
                                }
                            },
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
                                messageText = ""
                                showEmojiTray = false
                                viewModel.sendTextOrSaveEdit(
                                    text = toSend,
                                    sender = currentUser,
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
                                modifier = Modifier
                                    .bouncyPress()
                                    .testTag("toggle_emoji_tray_button")
                            ) {
                                Icon(
                                    imageVector = if (showEmojiTray) Icons.Rounded.Keyboard else Icons.Rounded.EmojiEmotions,
                                    contentDescription = if (showEmojiTray) "Hide emoji tray" else "Quick emojis",
                                    tint = if (showEmojiTray) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Box {
                                IconButton(
                                    onClick = { showAttachMenu = true },
                                    modifier = Modifier
                                        .bouncyPress()
                                        .testTag("attach_media_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AttachFile,
                                        contentDescription = "Attach media or file",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                DropdownMenu(
                                    expanded = showAttachMenu,
                                    onDismissRequest = { showAttachMenu = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Photo") },
                                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            imagePicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Video") },
                                        leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            videoPicker.launch(
                                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                            )
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Document") },
                                        leadingIcon = { Icon(Icons.Rounded.Description, contentDescription = null) },
                                        onClick = {
                                            showAttachMenu = false
                                            documentPicker.launch(arrayOf("*/*"))
                                        }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = messageText,
                                onValueChange = {
                                    if (it.length <= 4000) {
                                        messageText = it
                                        viewModel.onComposerTextChanged(it)
                                    }
                                },
                                placeholder = { Text("Message...") },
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
                                IconButton(
                                    onClick = triggerSendText,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .bouncyPress()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .testTag("send_message_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send message",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = {
                                        val hasPerm = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.RECORD_AUDIO
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (hasPerm) {
                                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                            voiceRecorder.startRecording()
                                                .onSuccess { isRecording = true }
                                                .onFailure {
                                                    viewModel.showStatusMessage(it.localizedMessage ?: "Unable to start recording")
                                                }
                                        } else {
                                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                        }
                                    },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .bouncyPress()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .testTag("record_voice_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Mic,
                                        contentDescription = "Record voice message",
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

    previewImage?.let { (url, title) ->
        FullScreenImageDialog(
            imageUrl = url,
            title = title,
            onDismiss = { previewImage = null },
            onDownload = {
                val msg = (messagesState as? UiState.Success)?.data?.visibleMessages
                    ?.firstOrNull { it.mediaUrl == url }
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
                val msg = (messagesState as? UiState.Success)?.data?.visibleMessages
                    ?.firstOrNull { it.mediaUrl == url }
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
}
