package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Forward
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatMessage
import com.example.data.model.MessageType
import com.example.media.VoicePlaybackState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

private data class FloatingEmojiBurst(
    val id: Int,
    val emoji: String,
    val offsetsX: List<Float>,
    val speeds: List<Float>,
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatMessageBubbleRow(
    message: ChatMessage,
    isOwnMessage: Boolean,
    isGroup: Boolean,
    isPlayingAudio: Boolean,
    participantCount: Int,
    fontScaleMultiplier: Float = 1.0f,
    currentUserId: String = "",
    voicePlaybackState: VoicePlaybackState = VoicePlaybackState(),
    isPinned: Boolean = false,
    isHighlighted: Boolean = false,
    selectionMode: Boolean = false,
    isSelected: Boolean = false,
    onToggleSelect: () -> Unit = {},
    onEnterMultiSelect: () -> Unit = {},
    onForwardSingle: () -> Unit = {},
    onPinToggle: () -> Unit = {},
    onRevealSecret: () -> Unit = {},
    onJumpToReply: (String) -> Unit = {},
    onReact: (String) -> Unit = {},
    onReply: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCopy: () -> Unit,
    onReport: () -> Unit,
    onImageClick: (String, String) -> Unit,
    onVideoClick: (String, String) -> Unit,
    onDownloadClick: () -> Unit,
    onToggleAudio: () -> Unit,
    onSeekAudio: (Float) -> Unit = {},
    onCycleAudioSpeed: () -> Unit = {},
    ownBubbleColor: Color? = null,
    ownBubbleTextColor: Color? = null,
    peerBubbleColor: Color? = null,
    peerBubbleTextColor: Color? = null,
    themeAccentColor: Color? = null,
    modifier: Modifier = Modifier,
) {
    if (message.messageType == MessageType.SYSTEM) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
        return
    }

    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }
    var isVaporizing by remember(message.id, message.deleted) { mutableStateOf(false) }
    var isCollapsedOut by remember(message.id, message.deleted) { mutableStateOf(false) }

    // Track newly added/updated reactions to emit Floating Emoji Reaction bursts
    var prevReactions by remember(message.id) { mutableStateOf(message.reactions) }
    var burstSeq by remember(message.id) { mutableIntStateOf(0) }
    var activeBurst by remember(message.id) { mutableStateOf<FloatingEmojiBurst?>(null) }

    LaunchedEffect(message.reactions) {
        if (message.reactions != prevReactions) {
            val newEmoji = message.reactions.entries
                .firstOrNull { (uid, emoji) -> emoji.isNotBlank() && prevReactions[uid] != emoji }
                ?.value
            prevReactions = message.reactions
            if (!newEmoji.isNullOrBlank() && !message.deleted) {
                val rng = Random(System.currentTimeMillis().toInt())
                val nextId = burstSeq + 1
                burstSeq = nextId
                activeBurst = FloatingEmojiBurst(
                    id = nextId,
                    emoji = newEmoji,
                    offsetsX = List(4) { (rng.nextFloat() - 0.5f) * 72f },
                    speeds = List(4) { 0.85f + rng.nextFloat() * 0.45f },
                )
            }
        }
    }

    // WhatsApp-style Swipe-to-Reply spring state
    val swipeOffsetX = remember(message.id) { Animatable(0f) }
    val replyThresholdPx = with(density) { 54.dp.toPx() }
    val maxSwipePx = with(density) { 82.dp.toPx() }
    var triggeredSwipeHaptic by remember(message.id) { mutableStateOf(false) }

    val isSecretHidden = message.secret && !message.isRevealedFor(currentUserId) && !message.deleted

    val bubbleShape = if (isOwnMessage) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    val baseOwnColor = ownBubbleColor ?: MaterialTheme.colorScheme.primary
    val basePeerColor = peerBubbleColor ?: MaterialTheme.colorScheme.surface
    val resolvedAccent = themeAccentColor ?: MaterialTheme.colorScheme.primary

    val bubbleColor = when {
        isSelected -> resolvedAccent.copy(alpha = if (isOwnMessage) 0.85f else 0.16f)
        isOwnMessage -> baseOwnColor
        else -> basePeerColor
    }
    val textColor = if (isOwnMessage) {
        ownBubbleTextColor ?: MaterialTheme.colorScheme.onPrimary
    } else {
        peerBubbleTextColor ?: MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (isOwnMessage) {
        textColor.copy(alpha = 0.78f)
    } else {
        textColor.copy(alpha = 0.68f)
    }

    val highlightRingColor by animateColorAsState(
        targetValue = if (isHighlighted) MaterialTheme.colorScheme.secondary else Color.Transparent,
        animationSpec = tween(260),
        label = "bubble_highlight_ring"
    )
    val highlightScale by animateFloatAsState(
        targetValue = if (isHighlighted) 1.025f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "bubble_highlight_scale"
    )

    val isReadByOther = isOwnMessage && message.readBy.size >= participantCount.coerceAtLeast(2)
    val baseBodyStyle = MaterialTheme.typography.bodyLarge
    val scaledBodyStyle = baseBodyStyle.copy(
        fontSize = baseBodyStyle.fontSize * fontScaleMultiplier,
        lineHeight = baseBodyStyle.lineHeight * fontScaleMultiplier,
    )

    val dustColors = if (isOwnMessage) {
        listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.colorScheme.secondary,
            Color.White.copy(alpha = 0.9f),
        )
    } else {
        listOf(
            MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceVariant,
        )
    }

    AnimatedVisibility(
        visible = !isCollapsedOut,
        exit = shrinkVertically(animationSpec = tween(220, easing = FastOutSlowInEasing)) + fadeOut(tween(170)),
        modifier = modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                    else Color.Transparent
                )
                .then(
                    if (selectionMode) {
                        Modifier.clickable { onToggleSelect() }
                    } else {
                        Modifier
                    }
                )
                .pointerInput(message.id, message.deleted, isOwnMessage, selectionMode) {
                    if (message.deleted || selectionMode) return@pointerInput
                    detectHorizontalDragGestures(
                        onDragStart = { triggeredSwipeHaptic = false },
                        onDragEnd = {
                            val reached = abs(swipeOffsetX.value) >= replyThresholdPx
                            scope.launch {
                                swipeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMedium
                                    )
                                )
                            }
                            if (reached) {
                                onReply()
                            }
                        },
                        onDragCancel = {
                            scope.launch {
                                swipeOffsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)
                                )
                            }
                        },
                        onHorizontalDrag = { change, dragAmount ->
                            val next = if (isOwnMessage) {
                                (swipeOffsetX.value + dragAmount).coerceIn(-maxSwipePx, 0f)
                            } else {
                                (swipeOffsetX.value + dragAmount).coerceIn(0f, maxSwipePx)
                            }
                            if (abs(next) > 2f) {
                                change.consume()
                            }
                            if (!triggeredSwipeHaptic && abs(next) >= replyThresholdPx) {
                                triggeredSwipeHaptic = true
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            }
                            scope.launch {
                                swipeOffsetX.snapTo(next)
                            }
                        }
                    )
                }
        ) {
            // Reply icon revealed cleanly during swipe-to-reply
            val swipeFrac = (abs(swipeOffsetX.value) / replyThresholdPx).coerceIn(0f, 1.2f)
            if (swipeFrac > 0.06f) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .align(if (isOwnMessage) Alignment.CenterEnd else Alignment.CenterStart)
                        .padding(horizontal = 8.dp)
                        .size(34.dp)
                        .graphicsLayer {
                            val s = (0.4f + swipeFrac * 0.6f).coerceIn(0.4f, 1.1f)
                            scaleX = s
                            scaleY = s
                            alpha = swipeFrac.coerceIn(0f, 1f)
                        }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        translationX = swipeOffsetX.value
                        scaleX = highlightScale
                        scaleY = highlightScale
                    }
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(
                    visible = selectionMode,
                    enter = expandHorizontally(tween(180)) + fadeIn(tween(160)),
                    exit = shrinkHorizontally(tween(160)) + fadeOut(tween(120))
                ) {
                    IconButton(
                        onClick = onToggleSelect,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Icon(
                            imageVector = if (isSelected) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                            contentDescription = if (isSelected) "Selected" else "Select message",
                            tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start,
                    verticalAlignment = Alignment.Bottom
                ) {
                    if (!isOwnMessage && isGroup) {
                        UserAvatar(
                            photoUrl = message.senderPhotoUrl,
                            displayName = message.senderName,
                            size = 30.dp,
                            modifier = Modifier.padding(end = 8.dp, bottom = 2.dp)
                        )
                    }

                    VaporizeContainer(
                        isVaporizing = isVaporizing,
                        particleColors = dustColors,
                        onVaporizeComplete = {
                            scope.launch {
                                isCollapsedOut = true
                                delay(220L)
                                isVaporizing = false
                                onDelete()
                            }
                        }
                    ) {
                        Box {
                            Column(
                                horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start,
                                modifier = Modifier.animateContentSize(
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow)
                                )
                            ) {
                                Box {
                                    Surface(
                                        shape = bubbleShape,
                                        color = bubbleColor,
                                        border = if (isHighlighted) {
                                            BorderStroke(2.dp, highlightRingColor)
                                        } else null,
                                        tonalElevation = if (isOwnMessage) 0.dp else 2.dp,
                                        shadowElevation = if (isOwnMessage) 0.dp else 1.dp,
                                        modifier = Modifier
                                            .widthIn(min = 84.dp, max = 304.dp)
                                            .clip(bubbleShape)
                                            .combinedClickable(
                                                onClick = {
                                                    if (selectionMode) {
                                                        onToggleSelect()
                                                    } else if (isSecretHidden) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onRevealSecret()
                                                    } else if (!message.deleted && message.messageType == MessageType.IMAGE && !message.mediaUrl.isNullOrBlank()) {
                                                        onImageClick(message.mediaUrl, message.mediaName ?: "Photo")
                                                    } else if (!message.deleted && message.messageType == MessageType.VIDEO && !message.mediaUrl.isNullOrBlank()) {
                                                        onVideoClick(message.mediaUrl, message.mediaName ?: "Video")
                                                    } else if (!message.deleted && message.messageType == MessageType.AUDIO) {
                                                        onToggleAudio()
                                                    } else if (!message.deleted) {
                                                        menuExpanded = true
                                                    }
                                                },
                                                onLongClick = {
                                                    if (!message.deleted && !selectionMode) {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        menuExpanded = true
                                                    }
                                                }
                                            )
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                                            if (!isOwnMessage && isGroup) {
                                                Text(
                                                    text = message.senderName,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = resolvedAccent,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(bottom = 3.dp)
                                                )
                                            }

                                            if (message.forwarded && !message.deleted) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Forward,
                                                        contentDescription = null,
                                                        tint = secondaryTextColor,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                    Text(
                                                        text = "Forwarded",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontStyle = FontStyle.Italic),
                                                        color = secondaryTextColor
                                                    )
                                                }
                                            }

                                            if (message.secret && !message.deleted && !isSecretHidden) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Visibility,
                                                        contentDescription = null,
                                                        tint = secondaryTextColor,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Text(
                                                        text = if (isOwnMessage) "Secret message" else "Revealed secret",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = secondaryTextColor
                                                    )
                                                }
                                            }

                                            if (!message.deleted && !message.replyToMessageId.isNullOrBlank()) {
                                                Surface(
                                                    shape = RoundedCornerShape(10.dp),
                                                    color = if (isOwnMessage) {
                                                        Color.White.copy(alpha = 0.16f)
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(bottom = 6.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .clickable(enabled = !selectionMode) {
                                                            onJumpToReply(message.replyToMessageId)
                                                        }
                                                ) {
                                                    Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                        Text(
                                                            text = message.replyToSenderName ?: "Reply",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (isOwnMessage) textColor else resolvedAccent
                                                        )
                                                        Text(
                                                            text = message.replyToPreview.orEmpty(),
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = secondaryTextColor,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }

                                            if (message.deleted) {
                                                Text(
                                                    text = "This message was deleted",
                                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                                    color = secondaryTextColor
                                                )
                                            } else if (isSecretHidden) {
                                                SecretMessageSpoilerCard(
                                                    isOwnMessage = isOwnMessage,
                                                    onClick = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        onRevealSecret()
                                                    }
                                                )
                                            } else {
                                                when (message.messageType) {
                                                    MessageType.IMAGE -> {
                                                        if (!message.mediaUrl.isNullOrBlank()) {
                                                            AnimatedChatImage(
                                                                imageUrl = message.mediaUrl,
                                                                contentDescription = message.mediaName ?: "Shared image",
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .height(196.dp)
                                                                    .clip(RoundedCornerShape(14.dp))
                                                                    .clickable {
                                                                        if (selectionMode) onToggleSelect()
                                                                        else onImageClick(message.mediaUrl, message.mediaName ?: "Photo")
                                                                    }
                                                            )
                                                        }
                                                        if (message.text.isNotBlank()) {
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            Text(
                                                                text = message.text,
                                                                style = scaledBodyStyle,
                                                                color = textColor
                                                            )
                                                        }
                                                    }

                                                    MessageType.VIDEO -> {
                                                        val sizeLabel = ChatDateFormatter.formatFileSize(message.mediaSize)
                                                        val videoSub = if (sizeLabel.isNotBlank()) "$sizeLabel • Tap to play" else "Tap to play"
                                                        MediaFileAttachmentCard(
                                                            icon = Icons.Rounded.Videocam,
                                                            title = message.mediaName ?: "Video attachment",
                                                            subtitle = videoSub,
                                                            isOwnMessage = isOwnMessage,
                                                            onCardClick = {
                                                                if (selectionMode) {
                                                                    onToggleSelect()
                                                                } else {
                                                                    val url = message.mediaUrl
                                                                    if (!url.isNullOrBlank()) {
                                                                        onVideoClick(url, message.mediaName ?: "Video")
                                                                    } else {
                                                                        onDownloadClick()
                                                                    }
                                                                }
                                                            },
                                                            onDownloadClick = onDownloadClick
                                                        )
                                                        if (message.text.isNotBlank()) {
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            Text(
                                                                text = message.text,
                                                                style = scaledBodyStyle,
                                                                color = textColor
                                                            )
                                                        }
                                                    }

                                                    MessageType.DOCUMENT -> {
                                                        MediaFileAttachmentCard(
                                                            icon = Icons.Rounded.Description,
                                                            title = message.mediaName ?: "Document",
                                                            subtitle = ChatDateFormatter.formatFileSize(message.mediaSize).ifBlank { "Tap to save" },
                                                            isOwnMessage = isOwnMessage,
                                                            onCardClick = {
                                                                if (selectionMode) onToggleSelect()
                                                                else onDownloadClick()
                                                            },
                                                            onDownloadClick = onDownloadClick
                                                        )
                                                        if (message.text.isNotBlank()) {
                                                            Spacer(modifier = Modifier.height(6.dp))
                                                            Text(
                                                                text = message.text,
                                                                style = scaledBodyStyle,
                                                                color = textColor
                                                            )
                                                        }
                                                    }

                                                    MessageType.AUDIO -> {
                                                        WhatsAppVoiceBubbleContent(
                                                            messageId = message.id,
                                                            senderName = message.senderName,
                                                            senderPhotoUrl = message.senderPhotoUrl,
                                                            totalDurationMs = message.audioDurationMs,
                                                            playbackState = if (voicePlaybackState.activeMessageId == message.id) {
                                                                voicePlaybackState
                                                            } else if (isPlayingAudio) {
                                                                voicePlaybackState.copy(activeMessageId = message.id, isPlaying = true)
                                                            } else {
                                                                VoicePlaybackState()
                                                            },
                                                            isOwnMessage = isOwnMessage,
                                                            secondaryTextColor = secondaryTextColor,
                                                            onTogglePlay = {
                                                                if (selectionMode) onToggleSelect() else onToggleAudio()
                                                            },
                                                            onSeekFraction = onSeekAudio,
                                                            onCycleSpeed = onCycleAudioSpeed,
                                                            modifier = Modifier.widthIn(min = 210.dp, max = 272.dp)
                                                        )
                                                    }

                                                    MessageType.TEXT, MessageType.SYSTEM -> {
                                                        Text(
                                                            text = message.text,
                                                            style = scaledBodyStyle,
                                                            color = textColor
                                                        )
                                                    }
                                                }
                                            }

                                            Spacer(modifier = Modifier.height(4.dp))

                                            Row(
                                                modifier = Modifier.align(Alignment.End),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                if (isPinned && !message.deleted) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.PushPin,
                                                        contentDescription = "Pinned",
                                                        tint = secondaryTextColor,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                }
                                                if (message.edited && !message.deleted) {
                                                    Text(
                                                        text = "edited",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = secondaryTextColor
                                                    )
                                                }
                                                Text(
                                                    text = ChatDateFormatter.formatMessageTime(message.createdAt),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = secondaryTextColor
                                                )
                                                if (isOwnMessage && !message.deleted) {
                                                    Icon(
                                                        imageVector = if (isReadByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                                        contentDescription = if (isReadByOther) "Read" else "Sent",
                                                        tint = if (isReadByOther) Color(0xFF7CD4FD) else secondaryTextColor,
                                                        modifier = Modifier.size(15.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    DropdownMenu(
                                        expanded = menuExpanded,
                                        onDismissRequest = { menuExpanded = false }
                                    ) {
                                        if (!message.deleted && !isSecretHidden) {
                                            val quickReactions = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")
                                            val myReaction = message.reactions[currentUserId]
                                            Row(
                                                modifier = Modifier
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                quickReactions.forEach { emoji ->
                                                    val isEmojiSelected = myReaction == emoji
                                                    Surface(
                                                        shape = CircleShape,
                                                        color = if (isEmojiSelected) {
                                                            MaterialTheme.colorScheme.primaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                                        },
                                                        modifier = Modifier
                                                            .clip(CircleShape)
                                                            .clickable {
                                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                menuExpanded = false
                                                                onReact(emoji)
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
                                        DropdownMenuItem(
                                            text = { Text("Reply") },
                                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                onReply()
                                            }
                                        )
                                        if (!isSecretHidden) {
                                            DropdownMenuItem(
                                                text = { Text("Forward") },
                                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Forward, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onForwardSingle()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text(if (isPinned) "Unpin" else "Pin") },
                                                leadingIcon = { Icon(Icons.Rounded.PushPin, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onPinToggle()
                                                }
                                            )
                                            DropdownMenuItem(
                                                text = { Text("Select") },
                                                leadingIcon = { Icon(Icons.Rounded.CheckCircleOutline, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onEnterMultiSelect()
                                                }
                                            )
                                        }
                                        if (!isSecretHidden && message.text.isNotBlank()) {
                                            DropdownMenuItem(
                                                text = { Text("Copy text") },
                                                leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onCopy()
                                                }
                                            )
                                        }
                                        if (!isSecretHidden && !message.mediaUrl.isNullOrBlank()) {
                                            DropdownMenuItem(
                                                text = { Text("Download file") },
                                                leadingIcon = { Icon(Icons.Rounded.Download, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onDownloadClick()
                                                }
                                            )
                                        }
                                        if (isOwnMessage && message.messageType == MessageType.TEXT) {
                                            DropdownMenuItem(
                                                text = { Text("Edit") },
                                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onEdit()
                                                }
                                            )
                                        }
                                        if (isOwnMessage) {
                                            DropdownMenuItem(
                                                text = { Text("Delete", color = MaterialTheme.colorScheme.error) },
                                                leadingIcon = {
                                                    Icon(
                                                        Icons.Rounded.DeleteOutline,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.error
                                                    )
                                                },
                                                onClick = {
                                                    menuExpanded = false
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    isVaporizing = true
                                                }
                                            )
                                        } else {
                                            DropdownMenuItem(
                                                text = { Text("Report") },
                                                leadingIcon = { Icon(Icons.Rounded.Flag, contentDescription = null) },
                                                onClick = {
                                                    menuExpanded = false
                                                    onReport()
                                                }
                                            )
                                        }
                                    }
                                }

                                if (!message.deleted && message.reactions.isNotEmpty()) {
                                    val grouped = remember(message.reactions) {
                                        message.reactions.values
                                            .filter { it.isNotBlank() }
                                            .groupingBy { it }
                                            .eachCount()
                                            .entries
                                            .sortedByDescending { it.value }
                                    }
                                    if (grouped.isNotEmpty()) {
                                        Spacer(modifier = Modifier.height(3.dp))
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            grouped.forEach { (emoji, count) ->
                                                val reactedByMe = message.reactions[currentUserId] == emoji
                                                Surface(
                                                    shape = CircleShape,
                                                    color = if (reactedByMe) {
                                                        MaterialTheme.colorScheme.primaryContainer
                                                    } else {
                                                        MaterialTheme.colorScheme.surfaceVariant
                                                    },
                                                    tonalElevation = 1.dp,
                                                    modifier = Modifier
                                                        .clip(CircleShape)
                                                        .clickable(enabled = !selectionMode) {
                                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                            onReact(emoji)
                                                        }
                                                ) {
                                                    Text(
                                                        text = if (count > 1) "$emoji $count" else emoji,
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = if (reactedByMe) {
                                                            MaterialTheme.colorScheme.onPrimaryContainer
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurface
                                                        },
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // Floating Emoji Reaction Overlay Particles
                            activeBurst?.let { burst ->
                                FloatingEmojiReactionOverlay(
                                    burst = burst,
                                    onComplete = {
                                        if (activeBurst?.id == burst.id) {
                                            activeBurst = null
                                        }
                                    },
                                    modifier = Modifier.align(
                                        if (isOwnMessage) Alignment.TopEnd else Alignment.TopStart
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingEmojiReactionOverlay(
    burst: FloatingEmojiBurst,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val progress = remember(burst.id) { Animatable(0f) }

    LaunchedEffect(burst.id) {
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 920, easing = FastOutSlowInEasing)
        )
        onComplete()
    }

    val p = progress.value
    Box(modifier = modifier.padding(horizontal = 24.dp)) {
        burst.offsetsX.forEachIndexed { idx, xOffset ->
            val speed = burst.speeds[idx]
            val localP = (p * speed).coerceIn(0f, 1f)
            val riseY = -localP * 110f - idx * 8f
            val swayX = xOffset + sin(localP * PI * 2.0 + idx).toFloat() * 14f
            val scale = when {
                localP < 0.25f -> 0.5f + (localP / 0.25f) * 0.85f
                else -> 1.35f - (localP - 0.25f) * 0.45f
            }
            val alpha = (1f - localP * localP).coerceIn(0f, 1f)
            Text(
                text = burst.emoji,
                fontSize = 20.sp,
                modifier = Modifier
                    .offset { IntOffset(swayX.roundToInt(), riseY.roundToInt()) }
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
            )
        }
    }
}

@Composable
private fun SecretMessageSpoilerCard(
    isOwnMessage: Boolean,
    onClick: () -> Unit,
) {
    val transition = rememberInfiniteTransition(label = "secret_veil")
    val shimmerShift by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1700, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "secret_shimmer_shift"
    )
    val baseTint = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
    val spoilerPoints = remember {
        val rng = Random(77)
        List(28) { Triple(rng.nextFloat(), rng.nextFloat(), 1.5f + rng.nextFloat() * 2.2f) }
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isOwnMessage) Color.White.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            baseTint.copy(alpha = 0.08f + shimmerShift * 0.1f),
                            baseTint.copy(alpha = 0.22f),
                            baseTint.copy(alpha = 0.08f + (1f - shimmerShift) * 0.1f),
                        )
                    )
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                spoilerPoints.forEachIndexed { idx, (nx, ny, radius) ->
                    val drift = sin(shimmerShift * 6.283f + idx) * 4.dp.toPx()
                    drawCircle(
                        color = baseTint.copy(alpha = 0.25f + (idx % 3) * 0.12f),
                        radius = radius.dp.toPx(),
                        center = Offset(nx * size.width, (ny * size.height + drift).coerceIn(2f, size.height - 2f))
                    )
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "Hidden secret message",
                    tint = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Secret message • Tap to reveal",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun MediaFileAttachmentCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    isOwnMessage: Boolean,
    onCardClick: () -> Unit,
    onDownloadClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (isOwnMessage) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onCardClick)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(
                        if (isOwnMessage) Color.White.copy(alpha = 0.22f)
                        else MaterialTheme.colorScheme.primaryContainer
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (isOwnMessage) Color.White.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = onDownloadClick,
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = "Download attachment",
                    tint = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
