package com.example.ui.screens

import android.net.Uri
import android.widget.MediaController
import android.widget.VideoView
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.example.data.model.StoryMediaType
import com.example.data.model.UserProfile
import com.example.data.model.UserStory
import com.example.data.repository.StorageRepository
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaporizeContainer
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.bouncyPress
import com.example.ui.components.rememberCoilImageModel
import kotlinx.coroutines.delay
import java.io.File

val STORY_GRADIENTS: List<List<Color>> = listOf(
    listOf(Color(0xFF155EEF), Color(0xFF06AED4)),
    listOf(Color(0xFF7C3AED), Color(0xFFEC4899)),
    listOf(Color(0xFF059669), Color(0xFF0EA5E9)),
    listOf(Color(0xFFEA580C), Color(0xFFE11D48)),
    listOf(Color(0xFF1E293B), Color(0xFF334155)),
    listOf(Color(0xFF0F766E), Color(0xFF84CC16)),
)

private data class AuthorStoryGroup(
    val authorUid: String,
    val authorName: String,
    val authorPhotoUrl: String?,
    val stories: List<UserStory>,
    val hasUnseen: Boolean,
    val totalViews: Int,
)

@Composable
fun StoriesStripRow(
    stories: List<UserStory>,
    currentUser: UserProfile,
    peerProfiles: Map<String, UserProfile>,
    onAddStoryClick: () -> Unit,
    onOpenAuthorStories: (authorUid: String) -> Unit,
) {
    val myStories = remember(stories, currentUser.uid) {
        stories.filter { it.authorUid == currentUser.uid }
    }
    val myTotalViews = remember(myStories) {
        myStories.sumOf { it.viewerUids.size }
    }
    val peerGroups = remember(stories, currentUser.uid, peerProfiles) {
        stories
            .filter { it.authorUid != currentUser.uid }
            .groupBy { it.authorUid }
            .map { (uid, list) ->
                val profile = peerProfiles[uid]
                val latest = list.lastOrNull()
                AuthorStoryGroup(
                    authorUid = uid,
                    authorName = profile?.displayName?.ifBlank { latest?.authorName } ?: latest?.authorName ?: "User",
                    authorPhotoUrl = profile?.photoUrl ?: latest?.authorPhotoUrl,
                    stories = list,
                    hasUnseen = list.any { !it.hasViewed(currentUser.uid) },
                    totalViews = list.sumOf { it.viewerUids.size }
                )
            }
            .sortedWith(
                compareByDescending<AuthorStoryGroup> { it.hasUnseen }
                    .thenByDescending { it.stories.lastOrNull()?.createdAt?.toDate()?.time ?: 0L }
            )
    }

    val hasAnyUnseen = remember(myStories, peerGroups) {
        myStories.isNotEmpty() || peerGroups.any { it.hasUnseen }
    }
    val ringRotation by if (hasAnyUnseen) {
        rememberInfiniteTransition(label = "story_ring_rotation").animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "story_ring_angle"
        )
    } else {
        remember { mutableFloatStateOf(0f) }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "your_story") {
                val hasMine = myStories.isNotEmpty()
                val ringBrush = if (hasMine) {
                    Brush.sweepGradient(
                        listOf(Color(0xFF155EEF), Color(0xFF06AED4), Color(0xFF10B981), Color(0xFF155EEF))
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.outlineVariant,
                            MaterialTheme.colorScheme.outlineVariant
                        )
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .bouncyPress()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (hasMine) onOpenAuthorStories(currentUser.uid)
                            else onAddStoryClick()
                        }
                        .padding(vertical = 2.dp)
                        .testTag("your_story_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .graphicsLayer {
                                        if (hasMine) rotationZ = ringRotation
                                    }
                                    .clip(CircleShape)
                                    .border(width = if (hasMine) 2.5.dp else 1.2.dp, brush = ringBrush, shape = CircleShape)
                            )
                            UserAvatar(
                                photoUrl = currentUser.photoUrl,
                                displayName = currentUser.displayName,
                                size = 52.dp
                            )
                        }
                        if (myTotalViews > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = myTotalViews.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .border(2.dp, MaterialTheme.colorScheme.background, CircleShape)
                                .clickable(onClick = onAddStoryClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add story",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasMine) "Your Story" else "Add Story",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            items(peerGroups, key = { it.authorUid }, contentType = { "story_tile" }) { group ->
                val ringBrush = if (group.hasUnseen) {
                    Brush.sweepGradient(
                        listOf(Color(0xFF155EEF), Color(0xFF06AED4), Color(0xFFEC4899), Color(0xFF155EEF))
                    )
                } else {
                    Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                        )
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .animateItem()
                        .width(68.dp)
                        .bouncyPress()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenAuthorStories(group.authorUid) }
                        .padding(vertical = 2.dp)
                        .testTag("story_avatar_${group.authorUid}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Box(modifier = Modifier.size(62.dp), contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(62.dp)
                                    .graphicsLayer {
                                        if (group.hasUnseen) rotationZ = ringRotation
                                    }
                                    .clip(CircleShape)
                                    .border(width = if (group.hasUnseen) 2.5.dp else 1.5.dp, brush = ringBrush, shape = CircleShape)
                            )
                            UserAvatar(
                                photoUrl = group.authorPhotoUrl,
                                displayName = group.authorName,
                                size = 52.dp
                            )
                        }
                        if (group.totalViews > 0) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.Black.copy(alpha = 0.7f),
                                modifier = Modifier.align(Alignment.TopStart)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(10.dp)
                                    )
                                    Text(
                                        text = group.totalViews.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = group.authorName.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (group.hasUnseen) FontWeight.Bold else FontWeight.Normal,
                        color = if (group.hasUnseen) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
fun CreateStoryDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPublishImageStory: (Uri, String) -> Unit,
    onPublishVideoStory: (Uri, String) -> Unit = { _, _ -> },
    onPublishTextStory: (String, Int) -> Unit,
) {
    var mode by remember { mutableStateOf(StoryMediaType.IMAGE) }
    var selectedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedVideoUri by remember { mutableStateOf<Uri?>(null) }
    var captionText by remember { mutableStateOf("") }
    var statusText by remember { mutableStateOf("") }
    var selectedGradientIndex by remember { mutableIntStateOf(0) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedImageUri = uri
    }

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) selectedVideoUri = uri
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(26.dp),
        title = {
            Text("Create Story", fontWeight = FontWeight.Bold)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = mode == StoryMediaType.IMAGE,
                        onClick = { mode = StoryMediaType.IMAGE },
                        leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Photo") }
                    )
                    FilterChip(
                        selected = mode == StoryMediaType.VIDEO,
                        onClick = { mode = StoryMediaType.VIDEO },
                        leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Video") }
                    )
                    FilterChip(
                        selected = mode == StoryMediaType.TEXT,
                        onClick = { mode = StoryMediaType.TEXT },
                        leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        label = { Text("Text") }
                    )
                }

                when (mode) {
                    StoryMediaType.IMAGE -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                .clickable(enabled = !isSubmitting) {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selectedImageUri != null) {
                                AsyncImage(
                                    model = selectedImageUri,
                                    contentDescription = "Selected story photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Icon(
                                        imageVector = Icons.Rounded.Image,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = "Tap to select a photo",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = captionText,
                            onValueChange = { if (it.length <= 200) captionText = it },
                            label = { Text("Caption (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    StoryMediaType.VIDEO -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(190.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(
                                    if (selectedVideoUri != null) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    }
                                )
                                .clickable(enabled = !isSubmitting) {
                                    videoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                    )
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(16.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Videocam,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(44.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = if (selectedVideoUri != null) {
                                        "Video selected • Tap to change"
                                    } else {
                                        "Tap to select a video (up to 15 MB)"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        OutlinedTextField(
                            value = captionText,
                            onValueChange = { if (it.length <= 200) captionText = it },
                            label = { Text("Caption (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    StoryMediaType.TEXT -> {
                        val gradient = STORY_GRADIENTS[selectedGradientIndex.coerceIn(STORY_GRADIENTS.indices)]
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(170.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(Brush.linearGradient(gradient))
                                .padding(20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = statusText.ifBlank { "Type your 24h status..." },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (statusText.isBlank()) Color.White.copy(alpha = 0.65f) else Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            STORY_GRADIENTS.forEachIndexed { idx, colors ->
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(colors))
                                        .border(
                                            width = if (idx == selectedGradientIndex) 2.5.dp else 1.dp,
                                            color = if (idx == selectedGradientIndex) MaterialTheme.colorScheme.onSurface else Color.White.copy(alpha = 0.5f),
                                            shape = CircleShape
                                        )
                                        .clickable { selectedGradientIndex = idx }
                                )
                            }
                        }

                        OutlinedTextField(
                            value = statusText,
                            onValueChange = { if (it.length <= 300) statusText = it },
                            label = { Text("Status text") },
                            maxLines = 3,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    when (mode) {
                        StoryMediaType.IMAGE -> selectedImageUri?.let { onPublishImageStory(it, captionText) }
                        StoryMediaType.VIDEO -> selectedVideoUri?.let { onPublishVideoStory(it, captionText) }
                        StoryMediaType.TEXT -> onPublishTextStory(statusText, selectedGradientIndex)
                    }
                },
                enabled = !isSubmitting && (
                    (mode == StoryMediaType.IMAGE && selectedImageUri != null) ||
                        (mode == StoryMediaType.VIDEO && selectedVideoUri != null) ||
                        (mode == StoryMediaType.TEXT && statusText.isNotBlank())
                    ),
                modifier = Modifier.testTag("publish_story_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Share Story")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun FullScreenStoryViewerDialog(
    allStories: List<UserStory>,
    initialAuthorUid: String,
    currentUser: UserProfile,
    peerProfiles: Map<String, UserProfile>,
    onMarkViewed: (UserStory) -> Unit,
    onDeleteStory: (UserStory) -> Unit,
    onReplyToStory: (UserStory, String) -> Unit,
    onDismiss: () -> Unit,
) {
    val groupedByAuthor = remember(allStories) {
        allStories.groupBy { it.authorUid }
    }
    val orderedAuthors = remember(groupedByAuthor, initialAuthorUid) {
        val keys = groupedByAuthor.keys.toList()
        if (keys.contains(initialAuthorUid)) {
            listOf(initialAuthorUid) + keys.filter { it != initialAuthorUid }
        } else {
            keys
        }
    }

    val haptic = LocalHapticFeedback.current
    var authorIndex by remember { mutableIntStateOf(0) }
    var slideIndex by remember { mutableIntStateOf(0) }
    var isHoldPaused by remember { mutableStateOf(false) }
    var showViewersDialog by remember { mutableStateOf(false) }
    var isVaporizingDelete by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    var progressFraction by remember { mutableFloatStateOf(0f) }
    var burstEmoji by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(burstEmoji) {
        if (burstEmoji != null) {
            delay(650L)
            burstEmoji = null
        }
    }

    val currentAuthorUid = orderedAuthors.getOrNull(authorIndex)
    val authorStories = currentAuthorUid?.let { groupedByAuthor[it] }.orEmpty()
    val safeSlideIndex = slideIndex.coerceIn(0, (authorStories.size - 1).coerceAtLeast(0))
    val currentStory = authorStories.getOrNull(safeSlideIndex)

    LaunchedEffect(orderedAuthors.size, authorStories.size) {
        if (orderedAuthors.isEmpty() || currentStory == null) {
            onDismiss()
        }
    }

    if (currentStory == null) return

    val goNext = {
        if (safeSlideIndex < authorStories.lastIndex) {
            slideIndex = safeSlideIndex + 1
            progressFraction = 0f
        } else if (authorIndex < orderedAuthors.lastIndex) {
            authorIndex += 1
            slideIndex = 0
            progressFraction = 0f
        } else {
            onDismiss()
        }
    }

    val goPrevious = {
        if (safeSlideIndex > 0) {
            slideIndex = safeSlideIndex - 1
            progressFraction = 0f
        } else if (authorIndex > 0) {
            val prevAuthorStories = groupedByAuthor[orderedAuthors[authorIndex - 1]].orEmpty()
            authorIndex -= 1
            slideIndex = (prevAuthorStories.size - 1).coerceAtLeast(0)
            progressFraction = 0f
        } else {
            progressFraction = 0f
        }
    }

    LaunchedEffect(currentStory.id) {
        progressFraction = 0f
        isVaporizingDelete = false
        onMarkViewed(currentStory)
    }

    val isVideoSlide = currentStory.storyType == StoryMediaType.VIDEO
    val paused = isHoldPaused || showViewersDialog || isVaporizingDelete || replyText.isNotEmpty() || isVideoSlide
    LaunchedEffect(currentStory.id, paused) {
        if (paused) return@LaunchedEffect
        val totalMs = 5500f
        val stepMs = 50L
        while (progressFraction < 1f) {
            delay(stepMs)
            progressFraction = (progressFraction + stepMs / totalMs).coerceAtMost(1f)
        }
        goNext()
    }

    val isOwnStory = currentStory.authorUid == currentUser.uid
    val authorProfile = peerProfiles[currentStory.authorUid]
    val displayAuthorName = if (isOwnStory) {
        "Your Story"
    } else {
        authorProfile?.displayName?.ifBlank { currentStory.authorName } ?: currentStory.authorName
    }
    val displayAuthorVerified = if (isOwnStory) currentUser.verified else (authorProfile?.verified == true)
    val displayAuthorPhoto = if (isOwnStory) currentUser.photoUrl else (authorProfile?.photoUrl ?: currentStory.authorPhotoUrl)

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            VaporizeContainer(
                isVaporizing = isVaporizingDelete,
                particleColors = listOf(Color.White, Color(0xFF38BDF8), Color(0xFF155EEF), Color(0xFFF472B6)),
                onVaporizeComplete = {
                    val deleting = currentStory
                    isVaporizingDelete = false
                    onDeleteStory(deleting)
                },
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(currentStory.id) {
                            detectTapGestures(
                                onPress = {
                                    isHoldPaused = true
                                    tryAwaitRelease()
                                    isHoldPaused = false
                                },
                                onTap = { offset ->
                                    if (offset.x < size.width * 0.3f) {
                                        goPrevious()
                                    } else {
                                        goNext()
                                    }
                                }
                            )
                        }
                ) {
                    AnimatedContent(
                        targetState = currentStory,
                        transitionSpec = {
                            (fadeIn(tween(260)) + scaleIn(
                                initialScale = 0.96f,
                                animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
                            )) togetherWith fadeOut(tween(180))
                        },
                        label = "story_slide"
                    ) { slide ->
                        if (slide.storyType == StoryMediaType.TEXT) {
                            val colors = STORY_GRADIENTS[slide.gradientIndex.coerceIn(STORY_GRADIENTS.indices)]
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Brush.verticalGradient(colors))
                                    .padding(horizontal = 32.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = slide.caption,
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else if (slide.storyType == StoryMediaType.VIDEO) {
                            val context = LocalContext.current
                            val storageRepository = remember { StorageRepository() }
                            var localVideoFile by remember(slide.id, slide.mediaUrl) { mutableStateOf<File?>(null) }
                            var videoError by remember(slide.id, slide.mediaUrl) { mutableStateOf<String?>(null) }
                            LaunchedEffect(slide.id, slide.mediaUrl) {
                                videoError = null
                                localVideoFile = null
                                val rawUrl = slide.mediaUrl.orEmpty()
                                if (rawUrl.isBlank()) {
                                    videoError = "Video unavailable."
                                } else if (!rawUrl.startsWith("http://") && !rawUrl.startsWith("https://")) {
                                    storageRepository.resolveMediaToCacheFile(
                                        context,
                                        rawUrl,
                                        "story_${slide.id}.mp4"
                                    ).onSuccess {
                                        localVideoFile = it
                                    }.onFailure {
                                        videoError = it.localizedMessage ?: "Failed to load video story."
                                    }
                                }
                            }
                            val readyPath = if (slide.mediaUrl?.startsWith("http") == true) {
                                slide.mediaUrl
                            } else {
                                localVideoFile?.absolutePath
                            }

                            Box(modifier = Modifier.fillMaxSize()) {
                                when {
                                    videoError != null -> {
                                        Text(
                                            text = videoError.orEmpty(),
                                            color = Color.White,
                                            modifier = Modifier
                                                .align(Alignment.Center)
                                                .padding(24.dp),
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                    readyPath == null -> {
                                        Column(
                                            modifier = Modifier.align(Alignment.Center),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            CircularProgressIndicator(color = Color.White)
                                            Spacer(modifier = Modifier.height(10.dp))
                                            Text("Loading video story...", color = Color.White)
                                        }
                                    }
                                    else -> {
                                        AndroidView(
                                            factory = { ctx ->
                                                VideoView(ctx).apply {
                                                    val controller = MediaController(ctx)
                                                    controller.setAnchorView(this)
                                                    setMediaController(controller)
                                                    setVideoPath(readyPath)
                                                    setOnPreparedListener { mp ->
                                                        mp.isLooping = false
                                                        progressFraction = 0.5f
                                                        start()
                                                    }
                                                    setOnCompletionListener {
                                                        progressFraction = 1f
                                                        goNext()
                                                    }
                                                    setOnErrorListener { _, _, _ ->
                                                        videoError = "Unable to play video story."
                                                        true
                                                    }
                                                }
                                            },
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(vertical = 84.dp)
                                        )
                                    }
                                }
                                if (slide.caption.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.Black.copy(alpha = 0.58f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 24.dp, vertical = 96.dp)
                                    ) {
                                        Text(
                                            text = slide.caption,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            val imageModel = rememberCoilImageModel(slide.mediaUrl)
                            var photoAppeared by remember(slide.id) { mutableStateOf(false) }
                            val photoScale by animateFloatAsState(
                                targetValue = if (photoAppeared) 1f else 1.05f,
                                animationSpec = tween(durationMillis = 480),
                                label = "story_photo_zoom"
                            )
                            LaunchedEffect(slide.id) { photoAppeared = true }

                            Box(modifier = Modifier.fillMaxSize()) {
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = slide.caption.ifBlank { "Story photo" },
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .graphicsLayer {
                                            scaleX = photoScale
                                            scaleY = photoScale
                                        }
                                )
                                if (slide.caption.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = Color.Black.copy(alpha = 0.58f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(horizontal = 24.dp, vertical = 96.dp)
                                    ) {
                                        Text(
                                            text = slide.caption,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = Color.White,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Top Segmented Progress Bars & Author Header
            Column(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    authorStories.forEachIndexed { idx, _ ->
                        val targetProgress = when {
                            idx < safeSlideIndex -> 1f
                            idx == safeSlideIndex -> progressFraction
                            else -> 0f
                        }
                        val animatedSegment by animateFloatAsState(
                            targetValue = targetProgress,
                            animationSpec = if (idx == safeSlideIndex && progressFraction > 0f) tween(55, easing = LinearEasing) else tween(1),
                            label = "story_segment_progress_$idx"
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(3.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(Color.White.copy(alpha = 0.32f))
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(animatedSegment)
                                    .fillMaxHeight()
                                    .background(Color.White)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    UserAvatar(
                        photoUrl = displayAuthorPhoto,
                        displayName = displayAuthorName,
                        size = 38.dp
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = displayAuthorName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (displayAuthorVerified) {
                                VerifiedBadge(size = 14.dp)
                            }
                        }
                        Text(
                            text = formatStoryRelativeTime(currentStory.createdAt?.toDate()?.time),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.78f)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(enabled = isOwnStory) { showViewersDialog = true }
                            .testTag("story_header_views_badge")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = "Story views",
                                tint = Color.White,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = currentStory.viewerUids.size.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    if (isOwnStory) {
                        IconButton(
                            onClick = { isVaporizingDelete = true },
                            modifier = Modifier.testTag("delete_story_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete story",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close story",
                            tint = Color.White
                        )
                    }
                }
            }

            // Bottom Viewers Pill (Own Story) or Reply Composer + Reactions (Peer Story)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.72f))
                        )
                    )
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                if (isOwnStory) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = Color.White.copy(alpha = 0.16f),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { showViewersDialog = true }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Seen by ${currentStory.viewerUids.size}",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val quickEmojis = listOf("❤️", "🔥", "😍", "👏", "😂")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            quickEmojis.forEach { emoji ->
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.18f),
                                    modifier = Modifier
                                        .bouncyPress()
                                        .clip(CircleShape)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            burstEmoji = emoji
                                            onReplyToStory(currentStory, emoji)
                                        }
                                ) {
                                    Text(
                                        text = emoji,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = replyText,
                                onValueChange = { if (it.length <= 500) replyText = it },
                                placeholder = {
                                    Text("Reply to story...", color = Color.White.copy(alpha = 0.7f))
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedContainerColor = Color.White.copy(alpha = 0.14f),
                                    unfocusedContainerColor = Color.White.copy(alpha = 0.14f),
                                    focusedBorderColor = Color.White.copy(alpha = 0.55f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.3f)
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(
                                onClick = {
                                    val text = replyText.trim()
                                    if (text.isNotEmpty()) {
                                        replyText = ""
                                        onReplyToStory(currentStory, text)
                                    }
                                },
                                enabled = replyText.isNotBlank(),
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.Send,
                                    contentDescription = "Send story reply",
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = burstEmoji != null,
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(120)),
                exit = scaleOut(tween(220)) + fadeOut(tween(220)),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Text(
                    text = burstEmoji.orEmpty(),
                    fontSize = 84.sp
                )
            }
        }
    }

    if (showViewersDialog) {
        AlertDialog(
            onDismissRequest = { showViewersDialog = false },
            title = { Text("Viewed by (${currentStory.viewerUids.size})") },
            text = {
                if (currentStory.viewerUids.isEmpty()) {
                    Text("No views yet. Only your connected friends can see your stories.")
                } else {
                    LazyColumn(
                        modifier = Modifier.height(220.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(currentStory.viewerUids, key = { it }) { uid ->
                            val viewer = peerProfiles[uid]
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    photoUrl = viewer?.photoUrl,
                                    displayName = viewer?.displayName ?: uid.take(6),
                                    size = 36.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = viewer?.displayName ?: "SHONGI User",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        if (viewer?.verified == true) {
                                            VerifiedBadge(size = 14.dp)
                                        }
                                    }
                                    viewer?.username?.takeIf { it.isNotBlank() }?.let { un ->
                                        Text(
                                            text = "@$un",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showViewersDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun formatStoryRelativeTime(createdMs: Long?): String {
    if (createdMs == null) return "Just now"
    val diffSec = ((System.currentTimeMillis() - createdMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        else -> "${diffSec / 3600L}h ago"
    }
}
