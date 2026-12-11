package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PersonSearch
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontStyle
import kotlin.math.abs
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.UserStory
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.ChatListSkeletonLoader
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.TypingDotsWave
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.components.bouncyPress
import com.example.ui.components.rememberCoilImageModel
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.WarmButterGold
import com.example.ui.viewmodel.ChatFilter
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatsListScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenConversation: (String) -> Unit,
    onOpenDiscover: () -> Unit,
    onCreateGroup: () -> Unit,
    onOpenProfile: () -> Unit,
) {
    val context = LocalContext.current
    val conversationsState by viewModel.filteredConversations.collectAsStateWithLifecycle()
    val peerProfiles by viewModel.peerProfiles.collectAsStateWithLifecycle()
    val searchQuery by viewModel.chatSearchQuery.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val activeStories by viewModel.activeStories.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val isPublishingStory by viewModel.isPublishingStory.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showCreateStoryDialog by remember { mutableStateOf(false) }
    var viewingStoryAuthorUid by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    val onlinePeers = remember(peerProfiles, currentUser.uid) {
        val nowMs = System.currentTimeMillis()
        peerProfiles.values
            .filter { it.uid != currentUser.uid && it.isEffectivelyOnline(nowMs) }
            .sortedBy { it.displayName }
    }

    val recentMatchProfiles = remember(mutualMatchUids, peerProfiles) {
        mutualMatchUids.mapNotNull { peerProfiles[it] }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = OliveHeaderGreen,
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenDiscover,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                shape = CircleShape,
                modifier = Modifier
                    .bouncyPress()
                    .testTag("new_chat_fab")
            ) {
                Icon(Icons.Rounded.Edit, contentDescription = "New message")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OliveHeaderGreen)
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxSize()
            ) {
                // Olive Top Canvas matching reference design
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 12.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(24.dp))
                            .clickable(onClick = onOpenProfile)
                            .padding(end = 8.dp)
                    ) {
                        UserAvatar(
                            photoUrl = currentUser.photoUrl,
                            displayName = currentUser.displayName,
                            size = 42.dp,
                            isOnline = currentUser.isEffectivelyOnline(),
                            animateOnlinePulse = true
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Chats",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White
                                )
                                if (currentUser.verified) {
                                    VerifiedBadge(size = 18.dp)
                                }
                            }
                            Text(
                                text = "@${currentUser.username}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                        }
                    }

                    IconButton(
                        onClick = onCreateGroup,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("create_group_icon_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GroupAdd,
                            contentDescription = "Create group",
                            tint = Color.White
                        )
                    }
                }

                // Recent Matches & 24h Stories Portrait Strip inside Olive Header
                OliveStoriesAndMatchesStrip(
                    stories = activeStories,
                    recentMatches = recentMatchProfiles,
                    currentUser = currentUser,
                    peerProfiles = peerProfiles,
                    onAddStoryClick = { showCreateStoryDialog = true },
                    onOpenAuthorStories = { authorUid -> viewingStoryAuthorUid = authorUid },
                    onOpenMatchChat = { peer ->
                        scope.launch {
                            viewModel.openDirectChat(peer).onSuccess(onOpenConversation)
                        }
                    }
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Cream Rounded Overlapping Sheet
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Column(modifier = Modifier.fillMaxSize()) {
                        Spacer(modifier = Modifier.height(14.dp))

                        // Search Pill Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = viewModel::updateChatSearchQuery,
                            placeholder = {
                                Text(
                                    "Search conversations...",
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.updateChatSearchQuery("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                focusedBorderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                                unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp)
                                .testTag("chats_search_input")
                        )

                        // Filter Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ChatFilter.entries.forEach { filter ->
                                val label = when (filter) {
                                    ChatFilter.ALL -> "All"
                                    ChatFilter.UNREAD -> "Unread"
                                    ChatFilter.GROUPS -> "Groups"
                                }
                                FilterChip(
                                    selected = selectedFilter == filter,
                                    onClick = { viewModel.updateChatFilter(filter) },
                                    label = { Text(label) },
                                    shape = RoundedCornerShape(20.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }

                        // Real-time Active Peers Strip (if any peers online)
                        AnimatedVisibility(visible = onlinePeers.isNotEmpty()) {
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                Text(
                                    text = "ACTIVE NOW",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                                )
                                LazyRow(
                                    contentPadding = PaddingValues(horizontal = 20.dp),
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    items(
                                        items = onlinePeers,
                                        key = { it.uid },
                                        contentType = { "online_peer" }
                                    ) { peer ->
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            modifier = Modifier
                                                .width(60.dp)
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable {
                                                    scope.launch {
                                                        viewModel.openDirectChat(peer)
                                                            .onSuccess { convId -> onOpenConversation(convId) }
                                                    }
                                                }
                                                .padding(vertical = 4.dp)
                                        ) {
                                            UserAvatar(
                                                photoUrl = peer.photoUrl,
                                                displayName = peer.displayName,
                                                size = 48.dp,
                                                isOnline = true
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = peer.displayName.substringBefore(" "),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Conversations List
                        when (val state = conversationsState) {
                            is UiState.Loading -> ChatListSkeletonLoader()
                            is UiState.Error -> ErrorScreenState(state.message)
                            is UiState.Success -> {
                                if (state.data.isEmpty()) {
                                    EmptyChatsState(
                                        isFiltered = searchQuery.isNotBlank() || selectedFilter != ChatFilter.ALL,
                                        onFindUsers = onOpenDiscover
                                    )
                                } else {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxSize(),
                                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(
                                            items = state.data,
                                            key = { it.id },
                                            contentType = { "conversation_row" }
                                        ) { conversation ->
                                            val peer = conversation.peerUid(currentUser.uid)?.let { peerProfiles[it] }
                                            SwipeToPinMuteContainer(
                                                isPinned = conversation.isPinnedBy(currentUser.uid),
                                                isMuted = conversation.isMutedBy(currentUser.uid),
                                                onTogglePin = { viewModel.toggleConversationPinned(conversation) },
                                                onToggleMute = { viewModel.toggleConversationMuted(conversation) },
                                                modifier = Modifier.animateItem()
                                            ) {
                                                ConversationRowCard(
                                                    conversation = conversation,
                                                    currentUserId = currentUser.uid,
                                                    peer = peer,
                                                    onClick = { onOpenConversation(conversation.id) }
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
        }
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
}

private data class OliveStoryAuthor(
    val uid: String,
    val name: String,
    val photoUrl: String?,
    val hasUnseen: Boolean,
    val totalViews: Int,
)

@Composable
private fun OliveStoriesAndMatchesStrip(
    stories: List<UserStory>,
    recentMatches: List<UserProfile>,
    currentUser: UserProfile,
    peerProfiles: Map<String, UserProfile>,
    onAddStoryClick: () -> Unit,
    onOpenAuthorStories: (authorUid: String) -> Unit,
    onOpenMatchChat: (UserProfile) -> Unit,
) {
    val myStories = remember(stories, currentUser.uid) {
        stories.filter { it.authorUid == currentUser.uid }
    }
    val myTotalViews = remember(myStories) {
        myStories.sumOf { it.viewerUids.size }
    }
    val storyAuthors = remember(stories, currentUser.uid, peerProfiles) {
        stories
            .filter { it.authorUid != currentUser.uid }
            .groupBy { it.authorUid }
            .map { (uid, list) ->
                val profile = peerProfiles[uid]
                val latest = list.lastOrNull()
                OliveStoryAuthor(
                    uid = uid,
                    name = profile?.displayName?.ifBlank { latest?.authorName } ?: latest?.authorName ?: "Member",
                    photoUrl = profile?.photoUrl ?: latest?.authorPhotoUrl,
                    hasUnseen = list.any { !it.hasViewed(currentUser.uid) },
                    totalViews = list.sumOf { it.viewerUids.size }
                )
            }
    }

    val hasAnyUnseen = remember(myStories, storyAuthors) {
        myStories.isNotEmpty() || storyAuthors.any { it.hasUnseen }
    }
    val ringRotationAnim = remember { Animatable(0f) }
    LaunchedEffect(hasAnyUnseen) {
        if (hasAnyUnseen) {
            ringRotationAnim.snapTo(0f)
            ringRotationAnim.animateTo(
                targetValue = 360f,
                animationSpec = tween(durationMillis = 820, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            )
        }
    }
    val ringRotation = ringRotationAnim.value
    val activeMineBrush = remember {
        Brush.sweepGradient(listOf(WarmButterGold, Color(0xFF34D399), Color(0xFF38BDF8), WarmButterGold))
    }
    val inactiveMineBrush = remember {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White.copy(alpha = 0.45f)))
    }
    val activePeerBrush = remember {
        Brush.sweepGradient(listOf(WarmButterGold, Color(0xFFEC4899), Color(0xFF38BDF8), WarmButterGold))
    }
    val inactivePeerBrush = remember {
        Brush.linearGradient(listOf(Color.White.copy(alpha = 0.4f), Color.White.copy(alpha = 0.4f)))
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = if (recentMatches.isNotEmpty() || storyAuthors.isNotEmpty()) "Recent Stories & Matches" else "Stories",
            style = MaterialTheme.typography.labelLarge,
            color = Color.White.copy(alpha = 0.9f),
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Your Story Card with Circular Progress Ring
            item(key = "your_story_card", contentType = "story_tile") {
                val hasMine = myStories.isNotEmpty()
                val ringBrush = if (hasMine) activeMineBrush else inactiveMineBrush
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable {
                            if (hasMine) onOpenAuthorStories(currentUser.uid) else onAddStoryClick()
                        }
                        .testTag("your_story_button")
                ) {
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .graphicsLayer { if (hasMine && ringRotation < 359.5f) rotationZ = ringRotation }
                                .clip(CircleShape)
                                .border(
                                    width = if (hasMine) 2.5.dp else 1.2.dp,
                                    brush = ringBrush,
                                    shape = CircleShape
                                )
                        )
                        UserAvatar(
                            photoUrl = currentUser.photoUrl,
                            displayName = currentUser.displayName,
                            size = 56.dp
                        )
                        if (myTotalViews > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(2.dp)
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
                                .background(WarmButterGold)
                                .border(1.5.dp, OliveHeaderGreen, CircleShape)
                                .clickable(onClick = onAddStoryClick),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Add story",
                                tint = Color(0xFF4B5C36),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (hasMine) "Your Story" else "Add Story",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Peer Stories with Circular Progress Ring
            items(
                items = storyAuthors,
                key = { "story_${it.uid}" },
                contentType = { "story_tile" }
            ) { author ->
                val ringBrush = if (author.hasUnseen) activePeerBrush else inactivePeerBrush
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenAuthorStories(author.uid) }
                        .testTag("story_avatar_${author.uid}")
                ) {
                    Box(
                        modifier = Modifier.size(66.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .graphicsLayer { if (author.hasUnseen && ringRotation < 359.5f) rotationZ = ringRotation }
                                .clip(CircleShape)
                                .border(
                                    width = if (author.hasUnseen) 2.5.dp else 1.3.dp,
                                    brush = ringBrush,
                                    shape = CircleShape
                                )
                        )
                        UserAvatar(
                            photoUrl = author.photoUrl,
                            displayName = author.name,
                            size = 56.dp
                        )
                        if (author.totalViews > 0) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.65f),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(2.dp)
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
                                        text = author.totalViews.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = author.name.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        fontWeight = if (author.hasUnseen) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Real Mutual Matches not already shown in storyAuthors
            val storyUidsSet = storyAuthors.map { it.uid }.toSet()
            val extraMatches = recentMatches.filter { !storyUidsSet.contains(it.uid) }
            items(
                items = extraMatches,
                key = { "recent_match_${it.uid}" },
                contentType = { "match_tile" }
            ) { matchPeer ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenMatchChat(matchPeer) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(66.dp)
                            .clip(CircleShape)
                            .border(1.5.dp, Color.White.copy(alpha = 0.65f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        UserAvatar(
                            photoUrl = matchPeer.photoUrl,
                            displayName = matchPeer.displayName,
                            size = 56.dp,
                            isOnline = matchPeer.isEffectivelyOnline()
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = matchPeer.displayName.substringBefore(" "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun SwipeToPinMuteContainer(
    isPinned: Boolean,
    isMuted: Boolean,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val offsetX = remember { Animatable(0f) }
    val thresholdPx = with(density) { 74.dp.toPx() }
    val maxDragPx = with(density) { 108.dp.toPx() }
    var hapticFired by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .pointerInput(isPinned, isMuted) {
                detectHorizontalDragGestures(
                    onDragStart = { hapticFired = false },
                    onDragEnd = {
                        val current = offsetX.value
                        if (current >= thresholdPx) {
                            onTogglePin()
                        } else if (current <= -thresholdPx) {
                            onToggleMute()
                        }
                        scope.launch {
                            offsetX.animateTo(
                                targetValue = 0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            offsetX.animateTo(0f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
                        }
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        val next = (offsetX.value + dragAmount).coerceIn(-maxDragPx, maxDragPx)
                        if (abs(next) > 3f) change.consume()
                        if (!hapticFired && abs(next) >= thresholdPx) {
                            hapticFired = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                        scope.launch { offsetX.snapTo(next) }
                    }
                )
            }
    ) {
        val current = offsetX.value
        if (current > 4f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFF059669).copy(alpha = (current / thresholdPx).coerceIn(0.25f, 0.92f)))
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Start
            ) {
                Icon(
                    imageVector = Icons.Rounded.PushPin,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isPinned) "Unpin" else "Pin",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        } else if (current < -4f) {
            Row(
                modifier = Modifier
                    .matchParentSize()
                    .background(Color(0xFFD97706).copy(alpha = (-current / thresholdPx).coerceIn(0.25f, 0.92f)))
                    .padding(horizontal = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End
            ) {
                Text(
                    text = if (isMuted) "Unmute" else "Mute",
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (isMuted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        Box(modifier = Modifier.graphicsLayer { translationX = offsetX.value }) {
            content()
        }
    }
}

@Composable
private fun ConversationRowCard(
    conversation: Conversation,
    currentUserId: String,
    peer: UserProfile?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isGroup = conversation.conversationType == ConversationType.GROUP
    val title = if (isGroup) {
        conversation.title.ifBlank { "Group Chat" }
    } else {
        peer?.displayName?.ifBlank { "@${peer.username}" } ?: "Direct Message"
    }
    val photoUrl = if (isGroup) conversation.photoUrl else peer?.photoUrl
    val isOnline = !isGroup && (peer?.isEffectivelyOnline() == true)
    val isTyping = conversation.activeTypingUids(currentUserId).isNotEmpty()
    val unread = conversation.unreadCountFor(currentUserId)
    val timeLabel = remember(conversation.lastMessageAt, conversation.updatedAt, conversation.createdAt) {
        ChatDateFormatter.formatConversationTime(
            conversation.lastMessageAt ?: conversation.updatedAt ?: conversation.createdAt
        )
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        border = BorderStroke(
            width = 1.dp,
            color = if (unread > 0) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        ),
        color = if (unread > 0) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onClick)
            .testTag("conversation_card_${conversation.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                photoUrl = photoUrl,
                displayName = title,
                size = 54.dp,
                isOnline = isOnline,
                isGroup = isGroup
            )

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (!isGroup && peer?.verified == true) {
                            VerifiedBadge(size = 16.dp)
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    if (conversation.isPinnedBy(currentUserId)) {
                        Icon(
                            imageVector = Icons.Rounded.PushPin,
                            contentDescription = "Pinned chat",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    if (conversation.isMutedBy(currentUserId)) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = "Muted chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unread > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (unread > 0) FontWeight.SemiBold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isTyping) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TypingDotsWave(
                                    color = MaterialTheme.colorScheme.primary,
                                    dotSize = 4.dp
                                )
                                Text(
                                    text = "typing...",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        } else {
                            val mediaIcon = when (conversation.lastMsgType) {
                                MessageType.IMAGE -> Icons.Rounded.Image
                                MessageType.VIDEO -> Icons.Rounded.Videocam
                                MessageType.DOCUMENT -> Icons.Rounded.Description
                                MessageType.AUDIO -> Icons.Rounded.Audiotrack
                                else -> null
                            }
                            if (mediaIcon != null) {
                                Icon(
                                    imageVector = mediaIcon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier
                                        .size(15.dp)
                                        .padding(end = 4.dp)
                                )
                            }
                            val prefix = if (conversation.lastMessageSenderId == currentUserId &&
                                conversation.lastMessageText.isNotBlank() &&
                                conversation.lastMsgType != MessageType.SYSTEM
                            ) {
                                "You: "
                            } else {
                                ""
                            }
                            val previewText = conversation.lastMessageText.ifBlank { "No messages yet" }
                            Text(
                                text = "$prefix$previewText",
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (unread > 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (unread > 0) FontWeight.Medium else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (unread > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary)
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unread > 99) "99+" else unread.toString(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyChatsState(
    isFiltered: Boolean,
    onFindUsers: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_chat_welcome_1796723262591),
            contentDescription = "Empty conversations illustration",
            modifier = Modifier
                .size(164.dp)
                .clip(RoundedCornerShape(28.dp)),
            contentScale = ContentScale.Crop
        )
        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = if (isFiltered) "No matching chats" else stringResource(R.string.empty_chats_title),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = if (isFiltered) {
                "Try clearing your search or filter to view all real conversations."
            } else {
                stringResource(R.string.empty_chats_subtitle)
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (!isFiltered) {
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onFindUsers,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("empty_find_people_button")
            ) {
                Icon(Icons.Rounded.PersonSearch, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Find Registered Users")
            }
        }
    }
}
