package com.example.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.model.ChatMessage
import com.example.data.model.MessageType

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
) {
    if (message.messageType == MessageType.SYSTEM) {
        Box(
            modifier = Modifier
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

    var menuExpanded by remember { mutableStateOf(false) }
    var isVaporizing by remember(message.id) { mutableStateOf(false) }

    val bubbleShape = if (isOwnMessage) {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 20.dp, bottomEnd = 6.dp)
    } else {
        RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 6.dp, bottomEnd = 20.dp)
    }

    val bubbleColor = if (isOwnMessage) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.surface
    }
    val textColor = if (isOwnMessage) {
        MaterialTheme.colorScheme.onPrimary
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val secondaryTextColor = if (isOwnMessage) {
        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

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

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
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
                isVaporizing = false
                onDelete()
            }
        ) {
            Column(
                horizontalAlignment = if (isOwnMessage) Alignment.End else Alignment.Start
            ) {
            Box {
                Surface(
                    shape = bubbleShape,
                    color = bubbleColor,
                    tonalElevation = if (isOwnMessage) 0.dp else 2.dp,
                    shadowElevation = if (isOwnMessage) 0.dp else 1.dp,
                    modifier = Modifier
                        .widthIn(min = 84.dp, max = 300.dp)
                        .clip(bubbleShape)
                    .combinedClickable(
                        onClick = {
                            if (!message.deleted && message.messageType == MessageType.IMAGE && !message.mediaUrl.isNullOrBlank()) {
                                onImageClick(message.mediaUrl, message.mediaName ?: "Photo")
                            } else if (!message.deleted && message.messageType == MessageType.VIDEO && !message.mediaUrl.isNullOrBlank()) {
                                onVideoClick(message.mediaUrl, message.mediaName ?: "Video")
                            } else if (!message.deleted) {
                                menuExpanded = true
                            }
                        },
                        onLongClick = { if (!message.deleted) menuExpanded = true }
                    )
            ) {
                Column(modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)) {
                    if (!isOwnMessage && isGroup) {
                        Text(
                            text = message.senderName,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(bottom = 3.dp)
                        )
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
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                Text(
                                    text = message.replyToSenderName ?: "Reply",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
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
                                                onImageClick(message.mediaUrl, message.mediaName ?: "Photo")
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
                                        val url = message.mediaUrl
                                        if (!url.isNullOrBlank()) {
                                            onVideoClick(url, message.mediaName ?: "Video")
                                        } else {
                                            onDownloadClick()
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
                                    onCardClick = onDownloadClick,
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
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                ) {
                                    IconButton(
                                        onClick = onToggleAudio,
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isOwnMessage) Color.White.copy(alpha = 0.2f)
                                                else MaterialTheme.colorScheme.primaryContainer
                                            )
                                    ) {
                                        Icon(
                                            imageVector = if (isPlayingAudio) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                            contentDescription = if (isPlayingAudio) "Pause voice message" else "Play voice message",
                                            tint = if (isOwnMessage) Color.White else MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            val heights = listOf(10, 18, 14, 22, 16, 12, 20, 15, 11, 17, 13, 9)
                                            heights.forEach { h ->
                                                Box(
                                                    modifier = Modifier
                                                        .width(3.dp)
                                                        .height(h.dp)
                                                        .clip(RoundedCornerShape(2.dp))
                                                        .background(
                                                            if (isOwnMessage) Color.White.copy(alpha = 0.85f)
                                                            else MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
                                                        )
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(
                                            text = ChatDateFormatter.formatDuration(message.audioDurationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = secondaryTextColor
                                        )
                                    }
                                }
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
                if (!message.deleted) {
                    val quickReactions = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")
                    val myReaction = message.reactions[currentUserId]
                    Row(
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        quickReactions.forEach { emoji ->
                            val isSelected = myReaction == emoji
                            Surface(
                                shape = CircleShape,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                },
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .clickable {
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
                if (message.text.isNotBlank()) {
                    DropdownMenuItem(
                        text = { Text("Copy text") },
                        leadingIcon = { Icon(Icons.Rounded.ContentCopy, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onCopy()
                        }
                    )
                }
                if (!message.mediaUrl.isNullOrBlank()) {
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
                val grouped = message.reactions.values
                    .filter { it.isNotBlank() }
                    .groupingBy { it }
                    .eachCount()
                    .entries
                    .sortedByDescending { it.value }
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
                                    .clickable { onReact(emoji) }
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
