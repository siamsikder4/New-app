package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.model.CallType
import com.example.data.model.FeedPost
import com.example.data.model.PostComment
import com.example.data.model.UiState
import com.example.data.model.UserLike
import com.example.data.model.UserProfile
import com.example.ui.components.AnimatedChatImage
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.LoadingScreenState
import com.example.ui.components.UserAvatar
import com.example.ui.components.VaporizeContainer
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.AwayAmber
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.PlayfairDisplayFamily
import com.example.ui.theme.WarmButterGold
import com.example.ui.theme.WarmSandCard
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val FEED_CATEGORIES = listOf("All", "Life", "Travel", "Technology", "Photography", "Music")

@Composable
fun FeedScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenUserProfile: (String) -> Unit,
    onOpenConversation: (String) -> Unit = {},
    onStartCall: (UserProfile, CallType) -> Unit = { _, _ -> },
    onCreateGroup: () -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val feedPosts by viewModel.feedPosts.collectAsStateWithLifecycle()
    val activeStories by viewModel.activeStories.collectAsStateWithLifecycle()
    val peerProfiles by viewModel.peerProfiles.collectAsStateWithLifecycle()
    val likedByMeUids by viewModel.likedByMeUids.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val isPublishing by viewModel.isPublishingPost.collectAsStateWithLifecycle()
    val isPublishingStory by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedCategory by remember { mutableStateOf("All") }
    var showCreatePostDialog by remember { mutableStateOf(false) }
    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var viewingStoryAuthorUid by remember { mutableStateOf<String?>(null) }
    var commentsPost by remember { mutableStateOf<FeedPost?>(null) }
    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }
    var isOpeningChat by remember { mutableStateOf(false) }

    LaunchedEffect(feedPosts) {
        viewModel.ensureProfilesLoaded(feedPosts.map { it.authorUid })
    }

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
                containerColor = OliveHeaderGreen,
                contentColor = Color.White,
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
                // Editorial top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "SHONGI",
                                style = MaterialTheme.typography.headlineSmall,
                                fontFamily = PlayfairDisplayFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(WarmButterGold)
                            )
                        }
                        Text(
                            text = "Feed & Stories",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = WarmSandCard,
                            border = BorderStroke(1.dp, WarmButterGold.copy(alpha = 0.6f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showCreateStoryDialog = true }
                                .testTag("feed_add_story_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AddCircleOutline,
                                    contentDescription = null,
                                    tint = OliveAccentDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Story",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = OliveAccentDeep
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = OliveHeaderGreen,
                            modifier = Modifier
                                .clip(RoundedCornerShape(18.dp))
                                .clickable { showCreatePostDialog = true }
                                .testTag("new_post_header_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 13.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Post",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Stories Strip (Instagram style right at top of scrollable feed)
                    item(key = "feed_stories_strip", contentType = "stories_strip") {
                        Column(modifier = Modifier.padding(top = 6.dp)) {
                            StoriesStripRow(
                                stories = activeStories,
                                currentUser = currentUser,
                                peerProfiles = peerProfiles,
                                onAddStoryClick = { showCreateStoryDialog = true },
                                onOpenAuthorStories = { authorUid -> viewingStoryAuthorUid = authorUid }
                            )
                            HorizontalDivider(
                                modifier = Modifier.padding(top = 6.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                            )
                        }
                    }

                    // Embedded User Search & Contacts Match (moved from removed Home tab)
                    item(key = "feed_user_search", contentType = "user_search") {
                        EmbeddedUserSearchSection(
                            viewModel = viewModel,
                            likedByMeUids = likedByMeUids,
                            mutualMatchUids = mutualMatchUids,
                            isOpeningChat = isOpeningChat,
                            onOpeningChatChange = { isOpeningChat = it },
                            onOpenConversation = onOpenConversation,
                            onOpenUserProfile = onOpenUserProfile,
                            onStartCall = onStartCall,
                            onCreateGroup = onCreateGroup,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                        )
                    }

                    // Category Filter Row
                    item(key = "feed_category_filters", contentType = "category_filters") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 16.dp, vertical = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FEED_CATEGORIES.forEach { category ->
                                FilterChip(
                                    selected = selectedCategory == category,
                                    onClick = { selectedCategory = category },
                                    label = {
                                        Text(
                                            text = category,
                                            fontWeight = if (selectedCategory == category) FontWeight.Bold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OliveHeaderGreen,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }

                    if (displayedPosts.isEmpty()) {
                        item(key = "feed_empty_state", contentType = "empty_state") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 32.dp, vertical = 52.dp),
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
                                    text = "Share your photos, travel moments, or thoughts with your friends on SHONGI.",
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
                        }
                    } else {
                        items(
                            items = displayedPosts,
                            key = { it.id },
                            contentType = { "feed_post" }
                        ) { post ->
                            val authorPeer = peerProfiles[post.authorUid]
                            val authorVerified = if (post.authorUid == currentUser.uid) {
                                currentUser.verified
                            } else {
                                authorPeer?.verified == true
                            }
                            FeedPostCard(
                                post = post,
                                currentUserId = currentUser.uid,
                                isAuthorOnline = authorPeer?.isEffectivelyOnline() == true,
                                isAuthorVerified = authorVerified,
                                onAuthorClick = { onOpenUserProfile(post.authorUid) },
                                onToggleLike = { viewModel.togglePostLike(post) },
                                onOpenComments = { commentsPost = post },
                                onMessageAuthor = {
                                    val target = authorPeer ?: UserProfile(
                                        uid = post.authorUid,
                                        username = post.authorUsername,
                                        usernameLower = post.authorUsername.lowercase(),
                                        displayName = post.authorName,
                                        photoUrl = post.authorPhotoUrl
                                    )
                                    scope.launch {
                                        viewModel.openDirectChat(target).onSuccess(onOpenConversation)
                                    }
                                },
                                onPhotoClick = { url -> zoomedImageUrl = url },
                                onDeletePost = { viewModel.deleteFeedPost(post.id) },
                                modifier = Modifier
                                    .animateItem()
                                    .padding(horizontal = 12.dp)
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

    if (showCreateStoryDialog) {
        CreateStoryDialog(
            isSubmitting = isPublishingStory,
            onDismiss = { showCreateStoryDialog = false },
            onPublishImageStory = { uri, caption ->
                viewModel.publishImageStory(context, uri, caption) {
                    showCreateStoryDialog = false
                }
            },
            onPublishVideoStory = { uri, caption ->
                viewModel.publishVideoStory(context, uri, caption) {
                    showCreateStoryDialog = false
                }
            },
            onPublishTextStory = { text, gradientIndex ->
                viewModel.publishTextStory(text, gradientIndex) {
                    showCreateStoryDialog = false
                }
            }
        )
    }

    val openAuthorUid = viewingStoryAuthorUid
    if (openAuthorUid != null && activeStories.isNotEmpty()) {
        FullScreenStoryViewerDialog(
            allStories = activeStories,
            initialAuthorUid = openAuthorUid,
            currentUser = currentUser,
            peerProfiles = peerProfiles,
            onMarkViewed = { story -> viewModel.markStoryViewed(story) },
            onDeleteStory = { story -> viewModel.deleteStory(story.id) },
            onReplyToStory = { story, reply ->
                viewModel.replyToStory(story, reply) { convId ->
                    viewingStoryAuthorUid = null
                    if (convId != null) {
                        onOpenConversation(convId)
                    }
                }
            },
            onDismiss = { viewingStoryAuthorUid = null }
        )
    }

    val openCommentsPost = commentsPost
    if (openCommentsPost != null) {
        val latestPost = feedPosts.firstOrNull { it.id == openCommentsPost.id } ?: openCommentsPost
        PostCommentsBottomSheet(
            post = latestPost,
            currentUser = currentUser,
            viewModel = viewModel,
            onAuthorClick = { uid ->
                commentsPost = null
                onOpenUserProfile(uid)
            },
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
    isAuthorOnline: Boolean = false,
    isAuthorVerified: Boolean = false,
    onAuthorClick: () -> Unit,
    onToggleLike: () -> Unit,
    onOpenComments: () -> Unit,
    onMessageAuthor: () -> Unit = {},
    onPhotoClick: (String) -> Unit,
    onDeletePost: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    var isVaporizing by remember(post.id) { mutableStateOf(false) }
    var showDoubleTapHeart by remember(post.id) { mutableStateOf(false) }
    var expandCaption by remember(post.id) { mutableStateOf(false) }
    val isMine = post.authorUid == currentUserId
    val isLiked = post.likedBy.contains(currentUserId)
    val heartScale by animateFloatAsState(
        targetValue = if (isLiked) 1.14f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "post_heart_scale"
    )
    val dateLabel = remember(post.createdAt) {
        ChatDateFormatter.formatConversationTime(post.createdAt).ifBlank {
            ChatDateFormatter.formatPostDate(post.createdAt)
        }
    }

    LaunchedEffect(showDoubleTapHeart) {
        if (showDoubleTapHeart) {
            delay(650L)
            showDoubleTapHeart = false
        }
    }

    VaporizeContainer(
        isVaporizing = isVaporizing,
        particleColors = listOf(OliveHeaderGreen, WarmButterGold, Color(0xFF96AE77), AwayAmber),
        onVaporizeComplete = {
            isVaporizing = false
            onDeletePost?.invoke()
        },
        modifier = modifier
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Instagram-style Post Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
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
                            size = 40.dp,
                            isOnline = isAuthorOnline
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Text(
                                    text = post.authorName.ifBlank { "@${post.authorUsername}" },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (isAuthorVerified) {
                                    VerifiedBadge(size = 15.dp)
                                }
                                val pillColors = categoryPillColors(post.category)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = pillColors.first
                                ) {
                                    Text(
                                        text = post.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = pillColors.second,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Text(
                                text = "@${post.authorUsername} • $dateLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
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

                // Media Carousel (Editorial framed Instagram photo pager with double-tap heart burst)
                if (post.photoUrls.isNotEmpty()) {
                    val pagerState = rememberPagerState(pageCount = { post.photoUrls.size })
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp)
                            .aspectRatio(1.04f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                    ) {
                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            val url = post.photoUrls[page]
                            AnimatedChatImage(
                                imageUrl = url,
                                contentDescription = "Post photo ${page + 1}",
                                maxSizePx = 1080,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .pointerInput(post.id, url) {
                                        detectTapGestures(
                                            onTap = { onPhotoClick(url) },
                                            onDoubleTap = {
                                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                showDoubleTapHeart = true
                                                if (!isLiked) onToggleLike()
                                            }
                                        )
                                    }
                            )
                        }

                        if (post.photoUrls.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1}/${post.photoUrls.size}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(bottom = 10.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(Color.Black.copy(alpha = 0.35f))
                                    .padding(horizontal = 8.dp, vertical = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(post.photoUrls.size) { index ->
                                    val selected = pagerState.currentPage == index
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 7.dp else 5.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (selected) Color.White
                                                else Color.White.copy(alpha = 0.5f)
                                            )
                                    )
                                }
                            }
                        }

                        androidx.compose.animation.AnimatedVisibility(
                            visible = showDoubleTapHeart,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(120)),
                            exit = scaleOut(tween(200)) + fadeOut(tween(200)),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(116.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.24f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Favorite,
                                    contentDescription = null,
                                    tint = Color(0xFFFF4D6D),
                                    modifier = Modifier.size(76.dp)
                                )
                            }
                        }
                    }
                } else if (post.text.isNotBlank()) {
                    // Text-only editorial block with double-tap like support
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 4.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(WarmSandCard.copy(alpha = 0.55f))
                            .pointerInput(post.id) {
                                detectTapGestures(
                                    onDoubleTap = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                        showDoubleTapHeart = true
                                        if (!isLiked) onToggleLike()
                                    }
                                )
                            }
                            .padding(16.dp)
                    ) {
                        Text(
                            text = post.text,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showDoubleTapHeart,
                            enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(tween(120)),
                            exit = scaleOut(tween(200)) + fadeOut(tween(200)),
                            modifier = Modifier.align(Alignment.Center)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = Color(0xFFFF4D6D),
                                modifier = Modifier.size(60.dp)
                            )
                        }
                    }
                }

                // Instagram Action Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onToggleLike()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("like_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Unlike post" else "Like post",
                            tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .size(25.dp)
                                .scale(heartScale)
                        )
                    }

                    IconButton(
                        onClick = onOpenComments,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("comments_post_${post.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "Comments",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(23.dp)
                        )
                    }

                    if (!isMine) {
                        IconButton(
                            onClick = onMessageAuthor,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Message author",
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (post.likedBy.isNotEmpty() || post.commentCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = WarmSandCard.copy(alpha = 0.72f),
                            modifier = Modifier.padding(end = 10.dp)
                        ) {
                            Text(
                                text = buildString {
                                    if (post.likedBy.isNotEmpty()) {
                                        append("${post.likedBy.size} like${if (post.likedBy.size == 1) "" else "s"}")
                                    }
                                    if (post.likedBy.isNotEmpty() && post.commentCount > 0) {
                                        append("  •  ")
                                    }
                                    if (post.commentCount > 0) {
                                        append("${post.commentCount} comment${if (post.commentCount == 1) "" else "s"}")
                                    }
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = OliveAccentDeep,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                // Inline Username + Caption (for photo posts) & View All Comments link
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (post.photoUrls.isNotEmpty() && post.text.isNotBlank()) {
                        val captionAnnotated = remember(post.authorUsername, post.text) {
                            buildAnnotatedString {
                                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                                    append(post.authorUsername.ifBlank { post.authorName })
                                    append("  ")
                                }
                                append(post.text)
                            }
                        }
                        Text(
                            text = captionAnnotated,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = if (expandCaption) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clickable { expandCaption = !expandCaption }
                        )
                    }

                    Text(
                        text = if (post.commentCount > 0) {
                            "View all ${post.commentCount} comments"
                        } else {
                            "Add a comment..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onOpenComments)
                            .padding(vertical = 2.dp)
                            .testTag("view_comments_link_${post.id}")
                    )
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

private enum class CommentSortMode { BEST, NEW }

private data class ThreadedCommentNode(
    val comment: PostComment,
    val depth: Int,
    val directReplyCount: Int,
    val isCollapsed: Boolean,
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PostCommentsBottomSheet(
    post: FeedPost,
    currentUser: UserProfile,
    viewModel: MainViewModel,
    onAuthorClick: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val peerProfiles by viewModel.peerProfiles.collectAsStateWithLifecycle()
    val comments by remember(post.id) {
        viewModel.observePostComments(post.id)
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(comments) {
        viewModel.ensureProfilesLoaded(comments.map { it.authorUid })
    }

    var sortMode by remember { mutableStateOf(CommentSortMode.BEST) }
    var collapsedIds by remember(post.id) { mutableStateOf<Set<String>>(emptySet()) }
    var replyingTo by remember(post.id) { mutableStateOf<PostComment?>(null) }
    var commentText by remember { mutableStateOf("") }

    val threadNodes = remember(comments, sortMode, collapsedIds) {
        buildRedditThreadNodes(
            comments = comments,
            sortMode = sortMode,
            collapsedIds = collapsedIds
        )
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp, max = 640.dp)
                .navigationBarsPadding()
                .imePadding()
        ) {
            // Sheet Header + Reddit Sort Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Discussion (${comments.size.coerceAtLeast(post.commentCount)})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (post.text.isNotBlank()) {
                        Text(
                            text = "${post.authorName}: ${post.text}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = sortMode == CommentSortMode.BEST,
                        onClick = { sortMode = CommentSortMode.BEST },
                        label = { Text("Best") },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = sortMode == CommentSortMode.NEW,
                        onClick = { sortMode = CommentSortMode.NEW },
                        label = { Text("New") },
                        shape = RoundedCornerShape(16.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(top = 6.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            )

            // Threaded Comment Tree
            if (threadNodes.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No comments yet",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Start the thread by sharing your thoughts below.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(
                        items = threadNodes,
                        key = { it.comment.id },
                        contentType = { "reddit_comment" }
                    ) { node ->
                        val commenterVerified = if (node.comment.authorUid == currentUser.uid) {
                            currentUser.verified
                        } else {
                            peerProfiles[node.comment.authorUid]?.verified == true
                        }
                        RedditThreadedCommentRow(
                            node = node,
                            postAuthorUid = post.authorUid,
                            currentUserId = currentUser.uid,
                            isAuthorVerified = commenterVerified,
                            onAuthorClick = { onAuthorClick(node.comment.authorUid) },
                            onToggleUpvote = { viewModel.toggleCommentUpvote(post.id, node.comment) },
                            onReplyClick = { replyingTo = node.comment },
                            onToggleCollapse = {
                                val id = node.comment.id
                                collapsedIds = if (collapsedIds.contains(id)) {
                                    collapsedIds - id
                                } else {
                                    collapsedIds + id
                                }
                            }
                        )
                    }
                }
            }

            // Sticky Reply Banner + Input Composer
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

            AnimatedVisibility(visible = replyingTo != null) {
                replyingTo?.let { target ->
                    Surface(
                        color = WarmSandCard,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Replying to ${target.authorName}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = OliveAccentDeep,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { replyingTo = null },
                                modifier = Modifier.size(28.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Cancel reply",
                                    tint = OliveAccentDeep,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    photoUrl = currentUser.photoUrl,
                    displayName = currentUser.displayName,
                    size = 34.dp
                )
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedTextField(
                    value = commentText,
                    onValueChange = { if (it.length <= 400) commentText = it },
                    placeholder = {
                        Text(
                            if (replyingTo != null) "Write a reply to ${replyingTo?.authorName}..."
                            else "Add a comment to the thread..."
                        )
                    },
                    maxLines = 3,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("reddit_comment_input")
                )
                Spacer(modifier = Modifier.width(8.dp))
                IconButton(
                    onClick = {
                        val clean = commentText.trim()
                        val target = replyingTo
                        if (clean.isNotEmpty()) {
                            viewModel.addPostComment(
                                post = post,
                                text = clean,
                                parentCommentId = target?.id,
                                replyToAuthorName = target?.authorName
                            ) {
                                commentText = ""
                                replyingTo = null
                            }
                        }
                    },
                    enabled = commentText.isNotBlank(),
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (commentText.isNotBlank()) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("send_reddit_comment_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send comment",
                        tint = if (commentText.isNotBlank()) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun RedditThreadedCommentRow(
    node: ThreadedCommentNode,
    postAuthorUid: String,
    currentUserId: String,
    isAuthorVerified: Boolean = false,
    onAuthorClick: () -> Unit,
    onToggleUpvote: () -> Unit,
    onReplyClick: () -> Unit,
    onToggleCollapse: () -> Unit,
) {
    val comment = node.comment
    val isOp = comment.authorUid == postAuthorUid
    val isUpvoted = comment.upvotedBy.contains(currentUserId)
    val upvoteColor = if (isUpvoted) AwayAmber else MaterialTheme.colorScheme.onSurfaceVariant
    val timeLabel = remember(comment.createdAt) {
        ChatDateFormatter.formatConversationTime(comment.createdAt).ifBlank { "now" }
    }
    val visualDepth = node.depth.coerceAtMost(3)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
    ) {
        // Reddit vertical thread guide bars
        repeat(visualDepth) { level ->
            Box(
                modifier = Modifier
                    .width(18.dp)
                    .fillMaxHeight()
                    .clickable(onClick = onToggleCollapse),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .width(2.dp)
                        .fillMaxHeight()
                        .background(
                            if (level == visualDepth - 1) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        )
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(14.dp))
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            // Author + OP badge + Timestamp
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onAuthorClick)
                ) {
                    UserAvatar(
                        photoUrl = comment.authorPhotoUrl,
                        displayName = comment.authorName,
                        size = 24.dp
                    )
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isAuthorVerified) {
                        VerifiedBadge(size = 14.dp)
                    }
                    if (isOp) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "OP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = OliveAccentDeep,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
                    Text(
                        text = "• $timeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }

                if (node.directReplyCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onToggleCollapse)
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = if (node.isCollapsed) Icons.Rounded.ExpandMore else Icons.Rounded.ExpandLess,
                            contentDescription = if (node.isCollapsed) "Expand replies" else "Collapse replies",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (node.isCollapsed) "${node.directReplyCount}" else "Hide",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (!node.isCollapsed) {
                if (!comment.replyToAuthorName.isNullOrBlank() && node.depth > 3) {
                    Text(
                        text = "↳ @${comment.replyToAuthorName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Text(
                    text = comment.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(top = 4.dp, bottom = 4.dp)
                )

                // Reddit Action Strip: Upvote + Count + Reply
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                if (isUpvoted) AwayAmber.copy(alpha = 0.14f)
                                else Color.Transparent
                            )
                            .clickable(onClick = onToggleUpvote)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("upvote_comment_${comment.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = if (isUpvoted) "Remove upvote" else "Upvote",
                            tint = upvoteColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = comment.upvotedBy.size.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (isUpvoted) FontWeight.Bold else FontWeight.Medium,
                            color = upvoteColor
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onReplyClick)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("reply_comment_${comment.id}")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Reply,
                            contentDescription = "Reply",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Reply",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "Thread collapsed • ${node.directReplyCount} repl${if (node.directReplyCount == 1) "y" else "ies"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clickable(onClick = onToggleCollapse)
                        .padding(vertical = 4.dp)
                )
            }
        }
    }
}

private fun buildRedditThreadNodes(
    comments: List<PostComment>,
    sortMode: CommentSortMode,
    collapsedIds: Set<String>,
): List<ThreadedCommentNode> {
    if (comments.isEmpty()) return emptyList()
    val byId = comments.associateBy { it.id }

    fun sortList(items: List<PostComment>): List<PostComment> = when (sortMode) {
        CommentSortMode.BEST -> items.sortedWith(
            compareByDescending<PostComment> { it.upvotedBy.size }
                .thenBy { it.createdAt?.toDate()?.time ?: 0L }
        )
        CommentSortMode.NEW -> items.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
    }

    val childrenMap = mutableMapOf<String, MutableList<PostComment>>()
    val roots = mutableListOf<PostComment>()

    comments.forEach { comment ->
        val parentId = comment.parentCommentId
        if (parentId.isNullOrBlank() || parentId == comment.id || !byId.containsKey(parentId)) {
            roots.add(comment)
        } else {
            childrenMap.getOrPut(parentId) { mutableListOf() }.add(comment)
        }
    }

    val result = mutableListOf<ThreadedCommentNode>()
    val visited = HashSet<String>(comments.size)

    fun dfs(comment: PostComment, depth: Int) {
        if (!visited.add(comment.id)) return
        val kids = sortList(childrenMap[comment.id].orEmpty())
        val isCollapsed = collapsedIds.contains(comment.id)
        result.add(
            ThreadedCommentNode(
                comment = comment,
                depth = depth,
                directReplyCount = kids.size,
                isCollapsed = isCollapsed
            )
        )
        if (!isCollapsed) {
            kids.forEach { child -> dfs(child, depth + 1) }
        }
    }

    sortList(roots).forEach { root -> dfs(root, 0) }
    return result
}

@Composable
fun LikesScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit,
    onCreateGroup: () -> Unit = {},
) {
    val scope = rememberCoroutineScope()
    val userLikes by viewModel.userLikes.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val likedByMeUids by viewModel.likedByMeUids.collectAsStateWithLifecycle()
    val peerProfiles by viewModel.peerProfiles.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Liked You, 1 = Your Likes
    var isOpeningChat by remember { mutableStateOf(false) }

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
                            text = "Search users or view people who liked you",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Embedded User Search & Contacts Match
                item(key = "likes_user_search", contentType = "user_search") {
                    EmbeddedUserSearchSection(
                        viewModel = viewModel,
                        likedByMeUids = likedByMeUids,
                        mutualMatchUids = mutualMatchUids,
                        isOpeningChat = isOpeningChat,
                        onOpeningChatChange = { isOpeningChat = it },
                        onOpenConversation = onOpenConversation,
                        onOpenUserProfile = onOpenUserProfile,
                        onStartCall = onStartCall,
                        onCreateGroup = onCreateGroup
                    )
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
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.Center
                                            ) {
                                                Text(
                                                    text = peer.displayName,
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (peer.verified) {
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    VerifiedBadge(size = 14.dp)
                                                }
                                            }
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
                                                    onClick = { onStartCall(peer, CallType.VOICE) },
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
                                        "Search by @username above and tap the heart icon on people you'd love to connect with."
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
                                .animateItem()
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
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = peer.displayName,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        if (peer.verified) {
                                            VerifiedBadge(size = 15.dp)
                                        }
                                    }
                                    Text(
                                        text = if (isMatch) "Mutual Match • @${peer.username}" else "@${peer.username}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (isMatch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (viewModel.isCurrentUserSuperAdmin) {
                                    IconButton(
                                        onClick = { viewModel.toggleUserVerified(peer) },
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(CircleShape)
                                            .background(
                                                if (peer.verified) Color(0xFF1D9BF0).copy(alpha = 0.16f)
                                                else MaterialTheme.colorScheme.surfaceVariant
                                            )
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = if (peer.verified) "Remove Blue Badge" else "Grant Blue Badge",
                                            tint = if (peer.verified) Color(0xFF1D9BF0) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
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

@Composable
fun EmbeddedUserSearchSection(
    viewModel: MainViewModel,
    likedByMeUids: Set<String>,
    mutualMatchUids: Set<String>,
    isOpeningChat: Boolean,
    onOpeningChatChange: (Boolean) -> Unit,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit,
    onCreateGroup: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val query by viewModel.userSearchQuery.collectAsStateWithLifecycle()
    val usersState by viewModel.discoveredUsers.collectAsStateWithLifecycle()
    val contactMatches by viewModel.contactMatches.collectAsStateWithLifecycle()
    var showContactsConsentDialog by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.matchContactsWithRegisteredUsers(context)
        } else {
            viewModel.showActionMessage("Contacts permission denied. You can still search by @username.")
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = viewModel::searchUsers,
            placeholder = { Text("Search users by @username or name...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { viewModel.searchUsers("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(22.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("embedded_user_search_input")
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.READ_CONTACTS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        viewModel.matchContactsWithRegisteredUsers(context)
                    } else {
                        showContactsConsentDialog = true
                    }
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("embedded_contacts_match_button")
            ) {
                Icon(Icons.Rounded.Contacts, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Find from Contacts", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            if (onCreateGroup != null) {
                OutlinedButton(
                    onClick = onCreateGroup,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.testTag("embedded_new_group_button")
                ) {
                    Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Group", maxLines = 1)
                }
            }
        }

        val cleanQuery = query.trim().removePrefix("@")
        if (cleanQuery.length >= 2) {
            when (val state = usersState) {
                is UiState.Loading -> LoadingScreenState("Searching users...")
                is UiState.Error -> ErrorScreenState(state.message)
                is UiState.Success -> {
                    if (state.data.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = WarmSandCard.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No users matched \"$query\". Try their exact @username.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        state.data.forEach { user ->
                            FriendConnectionCard(
                                user = user,
                                isLiked = likedByMeUids.contains(user.uid),
                                isMutualMatch = mutualMatchUids.contains(user.uid),
                                onToggleLike = { viewModel.toggleLikeUser(user) },
                                onViewProfile = { onOpenUserProfile(user.uid) },
                                onStartChat = {
                                    if (!isOpeningChat) {
                                        onOpeningChatChange(true)
                                        scope.launch {
                                            viewModel.openDirectChat(user)
                                                .onSuccess { cid ->
                                                    onOpeningChatChange(false)
                                                    onOpenConversation(cid)
                                                }
                                                .onFailure { err ->
                                                    onOpeningChatChange(false)
                                                    viewModel.showActionMessage(err.localizedMessage ?: "Failed to open chat")
                                                }
                                        }
                                    }
                                },
                                onVoiceCall = { onStartCall(user, CallType.VOICE) },
                                onVideoCall = { onStartCall(user, CallType.VIDEO) },
                                showAdminVerifyAction = viewModel.isCurrentUserSuperAdmin,
                                onToggleVerify = { viewModel.toggleUserVerified(user) }
                            )
                        }
                    }
                }
            }
        } else if (contactMatches.isNotEmpty()) {
            Text(
                text = "PEOPLE FROM YOUR CONTACTS",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )
            contactMatches.forEach { user ->
                FriendConnectionCard(
                    user = user,
                    isLiked = likedByMeUids.contains(user.uid),
                    isMutualMatch = mutualMatchUids.contains(user.uid),
                    onToggleLike = { viewModel.toggleLikeUser(user) },
                    onViewProfile = { onOpenUserProfile(user.uid) },
                    onStartChat = {
                        if (!isOpeningChat) {
                            onOpeningChatChange(true)
                            scope.launch {
                                viewModel.openDirectChat(user)
                                    .onSuccess { cid ->
                                        onOpeningChatChange(false)
                                        onOpenConversation(cid)
                                    }
                                    .onFailure { err ->
                                        onOpeningChatChange(false)
                                        viewModel.showActionMessage(err.localizedMessage ?: "Failed to open chat")
                                    }
                            }
                        }
                    },
                    onVoiceCall = { onStartCall(user, CallType.VOICE) },
                    onVideoCall = { onStartCall(user, CallType.VIDEO) },
                    showAdminVerifyAction = viewModel.isCurrentUserSuperAdmin,
                    onToggleVerify = { viewModel.toggleUserVerified(user) }
                )
            }
        }
    }

    if (showContactsConsentDialog) {
        AlertDialog(
            onDismissRequest = { showContactsConsentDialog = false },
            title = { Text("Match Your Contacts") },
            text = {
                Text("SHONGI only checks contact names locally to look up matching @usernames. Your full address book is never stored or uploaded.")
            },
            confirmButton = {
                Button(onClick = {
                    showContactsConsentDialog = false
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactsConsentDialog = false }) {
                    Text("Not now")
                }
            }
        )
    }
}
