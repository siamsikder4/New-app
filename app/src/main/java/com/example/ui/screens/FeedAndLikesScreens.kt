package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.FeedPost
import com.example.data.model.UserLike
import com.example.data.model.UserProfile
import com.example.ui.components.AnimatedChatImage
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaporizeContainer
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.WarmSandCard
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

private val FEED_CATEGORIES = listOf("All", "Life", "Travel", "Technology", "Photography", "Music")

@Composable
fun FeedScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenUserProfile: (String) -> Unit,
) {
    val context = LocalContext.current
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishingPost.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedCategory by remember { mutableStateOf("All") }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var commentsPost by remember { mutableStateOf<FeedPost?>(null) }
    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    val displayedPosts = remember(feedPosts, selectedCategory) {
        if (selectedCategory == "All") feedPosts
        else feedPosts.filter { it.category.equals(selectedCategory, ignoreCase = true) }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showCreatePostDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier.testTag("create_post_fab")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = "Create post")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "Feed",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Moments from you & your friends",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showCreatePostDialog = true }
                            .testTag("new_post_header_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = OliveAccentDeep,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "New Post",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = OliveAccentDeep
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FEED_CATEGORIES.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { selectedCategory = category },
                            label = { Text(category) },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                if (displayedPosts.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(72.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = if (selectedCategory == "All") "No posts from friends yet" else "No $selectedCategory posts yet",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Share your travel notes, photos, or thoughts with your friends on SHONGI.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = { showCreatePostDialog = true },
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Create First Post")
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(
                            items = displayedPosts,
                            key = { it.id },
                            contentType = { "feed_post" }
                        ) { post ->
                            FeedPostCard(
                                post = post,
                                currentUserId = currentUser.uid,
                                onAuthorClick = { onOpenUserProfile(post.authorUid) },
                                onToggleLike = { viewModel.togglePostLike(post) },
                                onOpenComments = { commentsPost = post },
                                onPhotoClick = { url -> zoomedImageUrl = url },
                                onDeletePost = { viewModel.deleteFeedPost(post.id) },
                                modifier = Modifier.animateItem()
                            )
                        }
                    }
                }
            }
        }
    }

    if (showCreatePostDialog) {
        CreatePostDialog(
            isSubmitting = isPublishing,
            onDismiss = { showCreatePostDialog = false },
            onPublish = { category, text, uris ->
                viewModel.createFeedPost(context, category, text, uris) {
                    showCreatePostDialog = false
                }
            }
        )
    }

    val openCommentsPost = commentsPost
    if (openCommentsPost != null) {
        val latestPost = feedPosts.firstOrNull { it.id == openCommentsPost.id } ?: openCommentsPost
        PostCommentsDialog(
            post = latestPost,
            viewModel = viewModel,
            onDismiss = { commentsPost = null }
        )
    }

    val zoomUrl = zoomedImageUrl
    if (zoomUrl != null) {
        FullScreenImageDialog(
            imageUrl = zoomUrl,
            title = "SHONGI Photo",
            onDismiss = { zoomedImageUrl = null },
            onDownload = {
                viewModel.downloadImage(context, zoomUrl, "shongi_${System.currentTimeMillis()}.jpg")
            }
        )
    }
}

@Composable
fun FeedPostCard(
    post: FeedPost,
    currentUserId: String,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onPhotoClick: (String) -> Unit,
    onDeletePost: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    var isVaporizing by remember(post.id) { mutableStateOf(false) }
    val isMine = post.authorUid == currentUserId
    val isLiked = post.likedBy.contains(currentUserId)
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "post_heart_scale"
    )
    val dateLabel = remember(post.createdAt) {
        ChatDateFormatter.formatPostDate(post.createdAt)
    }

    VaporizeContainer(
        isVaporizing = isVaporizing,
        particleColors = listOf(OliveHeaderGreen, Color(0xFFE7D996), Color(0xFF96AE77), Color(0xFFD99B26)),
        onVaporizeComplete = {
            isVaporizing = false
            onDeletePost?.invoke()
        },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onAuthorClick)
                    ) {
                        UserAvatar(
                            photoUrl = post.authorPhotoUrl,
                            displayName = post.authorName,
                            size = 44.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            val titleText = buildString {
                                append(post.authorName.ifBlank { "@${post.authorUsername}" })
                                if (post.authorAge != null && post.authorAge in 18..120) {
                                    append(", ${post.authorAge}")
                                }
                            }
                            Text(
                                text = titleText,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dateLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (isMine && onDeletePost != null) {
                        IconButton(
                            onClick = { isVaporizing = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("delete_post_${post.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete post",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Category Pill matching reference design
                val pillColors = categoryPillColors(post.category)
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = pillColors.first
                ) {
                    Text(
                        text = post.category,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = pillColors.second,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                if (post.text.isNotBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = post.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (post.photoUrls.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    FeedPhotoCollage(
                        photoUrls = post.photoUrls,
                        onPhotoClick = onPhotoClick
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onToggleLike)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("like_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike post" else "Like post",
                            tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(20.dp)
                                .scale(heartScale)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = post.likedBy.size.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(onClick = onOpenComments)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("comments_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(19.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = post.commentCount.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedPhotoCollage(
    photoUrls: List<String>,
    onPhotoClick: (String) -> Unit,
) {
    when (photoUrls.size) {
        1 -> {
            AnimatedChatImage(
                imageUrl = photoUrls[0],
                contentDescription = "Post photo",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable { onPhotoClick(photoUrls[0]) }
            )
        }
        2 -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photoUrls.forEach { url ->
                    AnimatedChatImage(
                        imageUrl = url,
                        contentDescription = "Post photo",
                        modifier = Modifier
                            .weight(1f)
                            .height(148.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPhotoClick(url) }
                    )
                }
            }
        }
        else -> {
            val extraCount = (photoUrls.size - 3).coerceAtLeast(0)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                photoUrls.take(3).forEachIndexed { idx, url ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPhotoClick(url) }
                    ) {
                        AnimatedChatImage(
                            imageUrl = url,
                            contentDescription = "Post photo ${idx + 1}",
                            modifier = Modifier.fillMaxSize()
                        )
                        if (idx == 2 && extraCount > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.45f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$extraCount",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun categoryPillColors(category: String): Pair<Color, Color> = when (category.lowercase()) {
    "travel" -> Color(0xFFDBEAFE) to Color(0xFF1D4ED8)
    "technology" -> WarmSandCard to OliveAccentDeep
    "photography" -> Color(0xFFEDE9FE) to Color(0xFF6D28D9)
    "music" -> Color(0xFFFCE7F3) to Color(0xFFBE185D)
    else -> Color(0xFFE7EFE0) to OliveAccentDeep
}

@Composable
fun CreatePostDialog(
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onPublish: (category: String, text: String, photoUris: List<Uri>) -> Unit,
) {
    val categories = FEED_CATEGORIES.filter { it != "All" }
    var selectedCategory by remember { mutableStateOf(categories.first()) }
    var text by remember { mutableStateOf("") }
    var selectedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedUris = (selectedUris + uris).distinct().take(4)
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isSubmitting) onDismiss() },
        shape = RoundedCornerShape(26.dp),
        title = { Text("Create Post", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat) }
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 1000) text = it },
                    label = { Text("Share what's on your mind...") },
                    maxLines = 5,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_post_text_input")
                )

                if (selectedUris.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(selectedUris) { uri ->
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected post photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(4.dp)
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.65f))
                                        .clickable { selectedUris = selectedUris - uri },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Remove photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    enabled = !isSubmitting && selectedUris.size < 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (selectedUris.isEmpty()) "Add Photos (up to 4)"
                        else "Add More Photos (${selectedUris.size}/4)"
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onPublish(selectedCategory, text, selectedUris) },
                enabled = !isSubmitting && (text.isNotBlank() || selectedUris.isNotEmpty()),
                modifier = Modifier.testTag("publish_post_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Publish")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSubmitting) { Text("Cancel") }
        }
    )
}

@Composable
fun PostCommentsDialog(
    post: FeedPost,
    viewModel: MainViewModel,
    onDismiss: () -> Unit,
) {
    val comments by remember(post.id) {
        viewModel.observePostComments(post.id)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var commentText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(26.dp),
        title = {
            Text(
                text = "Comments (${post.commentCount})",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (comments.isEmpty()) {
                    Text(
                        text = "No comments yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(comments, key = { it.id }) { comment ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.Top
                            ) {
                                UserAvatar(
                                    photoUrl = comment.authorPhotoUrl,
                                    displayName = comment.authorName,
                                    size = 34.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                                        Text(
                                            text = comment.authorName,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = comment.text,
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = commentText,
                        onValueChange = { if (it.length <= 400) commentText = it },
                        placeholder = { Text("Write a comment...") },
                        singleLine = true,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    IconButton(
                        onClick = {
                            val clean = commentText.trim()
                            if (clean.isNotEmpty()) {
                                viewModel.addPostComment(post, clean) {
                                    commentText = ""
                                }
                            }
                        },
                        enabled = commentText.isNotBlank(),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send comment",
                            tint = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@Composable
fun LikesScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartVoiceCall: (UserProfile) -> Unit,
) {
    val scope = rememberCoroutineScope()
    val userLikes by viewModel.userLikes.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val peerProfiles by viewModel.peerProfiles.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Liked You, 1 = Your Likes

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    val likedMe = remember(userLikes, currentUser.uid) {
        userLikes.filter { it.toUid == currentUser.uid }
    }
    val likedByMe = remember(userLikes, currentUser.uid) {
        userLikes.filter { it.fromUid == currentUser.uid }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 720.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    Column {
                        Text(
                            text = "Likes & Matches",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Real connections from people who liked you",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Olive summary card
                item {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = OliveHeaderGreen,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            LikesStatItem(count = mutualMatchUids.size, label = "Matches")
                            LikesStatItem(count = likedMe.size, label = "Liked You")
                            LikesStatItem(count = likedByMe.size, label = "Your Likes")
                        }
                    }
                }

                // Mutual Matches horizontal strip (when real mutual matches exist)
                if (mutualMatchUids.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "MUTUAL MATCHES",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = mutualMatchUids.toList(),
                                    key = { "match_$it" },
                                    contentType = { "mutual_match" }
                                ) { uid ->
                                    val peer = resolveLikePeerProfile(uid, userLikes, peerProfiles, currentUser.uid)
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .width(142.dp)
                                            .clip(RoundedCornerShape(20.dp))
                                            .clickable { onOpenUserProfile(uid) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(12.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            UserAvatar(
                                                photoUrl = peer.photoUrl,
                                                displayName = peer.displayName,
                                                size = 64.dp,
                                                isOnline = peer.isEffectivelyOnline()
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Text(
                                                text = peer.displayName,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(8.dp))
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                IconButton(
                                                    onClick = {
                                                        scope.launch {
                                                            viewModel.openDirectChat(peer).onSuccess(onOpenConversation)
                                                        }
                                                    },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                                        contentDescription = "Chat",
                                                        tint = OliveAccentDeep,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                                IconButton(
                                                    onClick = { onStartVoiceCall(peer) },
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(MaterialTheme.colorScheme.primary)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Call,
                                                        contentDescription = "Voice call",
                                                        tint = Color.White,
                                                        modifier = Modifier.size(18.dp)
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

                // Filter tabs: Liked You / Your Likes
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            label = { Text("Liked You (${likedMe.size})") },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                        FilterChip(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            label = { Text("Your Likes (${likedByMe.size})") },
                            shape = RoundedCornerShape(20.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                val currentList = if (selectedTab == 0) likedMe else likedByMe
                if (currentList.isEmpty()) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = WarmSandCard.copy(alpha = 0.7f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(28.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = if (selectedTab == 0) "No likes received yet" else "You haven't liked anyone yet",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = if (selectedTab == 0) {
                                        "Complete your profile and post on the Feed so people on SHONGI can discover you."
                                    } else {
                                        "Explore the Discover tab and tap the heart icon on people you'd love to connect with."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = currentList,
                        key = { it.id },
                        contentType = { "like_row" }
                    ) { like ->
                        val peerUid = if (selectedTab == 0) like.fromUid else like.toUid
                        val peer = resolveLikePeerProfile(peerUid, userLikes, peerProfiles, currentUser.uid)
                        val isMatch = mutualMatchUids.contains(peerUid)
                        val likedByMeFlag = likedByMe.any { it.toUid == peerUid }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onOpenUserProfile(peerUid) }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                UserAvatar(
                                    photoUrl = peer.photoUrl,
                                    displayName = peer.displayName,
                                    size = 52.dp,
                                    isOnline = peer.isEffectivelyOnline()
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = peer.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isMatch) "Mutual Match • @${peer.username}" else "@${peer.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { viewModel.toggleLikeUser(peer) },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(
                                            if (likedByMeFlag) MaterialTheme.colorScheme.errorContainer
                                            else MaterialTheme.colorScheme.primaryContainer
                                        )
                                ) {
                                    Icon(
                                        imageVector = if (likedByMeFlag) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                        contentDescription = if (likedByMeFlag) "Unlike" else "Like back",
                                        tint = if (likedByMeFlag) MaterialTheme.colorScheme.error else OliveAccentDeep
                                    )
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            viewModel.openDirectChat(peer).onSuccess(onOpenConversation)
                                        }
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                                        contentDescription = "Message",
                                        tint = Color.White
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
private fun LikesStatItem(count: Int, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = Color.White.copy(alpha = 0.86f)
        )
    }
}

private fun resolveLikePeerProfile(
    peerUid: String,
    likes: List<UserLike>,
    peerProfiles: Map<String, UserProfile>,
    currentUserId: String,
): UserProfile {
    peerProfiles[peerUid]?.let { return it }
    val matchingLike = likes.firstOrNull { it.fromUid == peerUid || it.toUid == peerUid }
    return if (matchingLike != null && matchingLike.fromUid == peerUid) {
        UserProfile(
            uid = peerUid,
            username = matchingLike.fromUsername.ifBlank { peerUid.take(8) },
            usernameLower = matchingLike.fromUsername.lowercase(),
            displayName = matchingLike.fromName.ifBlank { "SHONGI Member" },
            photoUrl = matchingLike.fromPhotoUrl
        )
    } else if (matchingLike != null) {
        UserProfile(
            uid = peerUid,
            username = matchingLike.toUsername.ifBlank { peerUid.take(8) },
            usernameLower = matchingLike.toUsername.lowercase(),
            displayName = matchingLike.toName.ifBlank { "SHONGI Member" },
            photoUrl = matchingLike.toPhotoUrl
        )
    } else {
        UserProfile(uid = peerUid, username = peerUid.take(8), displayName = "SHONGI Member")
    }
}
