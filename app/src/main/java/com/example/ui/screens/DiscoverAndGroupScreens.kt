package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Contacts
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CallType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.repository.ChatRepository
import com.example.data.repository.UploadState
import com.example.ui.components.AnimatedChatImage
import com.example.ui.components.ChatDateFormatter
import com.example.ui.components.ErrorScreenState
import com.example.ui.components.FullScreenImageDialog
import com.example.ui.components.LoadingScreenState
import com.example.ui.components.ReportUserDialog
import com.example.ui.components.UserAvatar
import com.example.ui.components.VerifiedBadge
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.OliveHeaderGreen
import com.example.ui.theme.WarmButterGold
import com.example.ui.theme.WarmSandCard
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleDiscoverScreen(
    viewModel: MainViewModel,
    currentUser: UserProfile,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onStartCall: (UserProfile, CallType) -> Unit = { _, _ -> },
    onCreateGroup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val query by viewModel.userSearchQuery.collectAsStateWithLifecycle()
    val usersState by viewModel.discoveredUsers.collectAsStateWithLifecycle()
    val connectedFriends by viewModel.connectedFriends.collectAsStateWithLifecycle()
    val contactMatches by viewModel.contactMatches.collectAsStateWithLifecycle()
    val mutualMatchUids by viewModel.mutualMatchUids.collectAsStateWithLifecycle()
    val activeStories by viewModel.activeStories.collectAsStateWithLifecycle()
    val likedByMeUids by viewModel.likedByMeUids.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var showContactsConsentDialog by remember { mutableStateOf(false) }
    var isOpeningChat by remember { mutableStateOf(false) }

    val contactsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.matchContactsWithRegisteredUsers(context)
        }
    }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearActionMessage()
        }
    }

    val onlineFriends = remember(connectedFriends) {
        val nowMs = System.currentTimeMillis()
        connectedFriends.filter { it.isEffectivelyOnline(nowMs) }
    }
    val cleanQuery = query.trim().removePrefix("@")
    val isSearchActive = cleanQuery.length >= 2

    val openChatWithUser: (UserProfile) -> Unit = { target ->
        if (!isOpeningChat) {
            isOpeningChat = true
            scope.launch {
                viewModel.openDirectChat(target)
                    .onSuccess { convId ->
                        isOpeningChat = false
                        onOpenConversation(convId)
                    }
                    .onFailure { err ->
                        isOpeningChat = false
                        snackbarHostState.showSnackbar(
                            err.localizedMessage ?: "Failed to start chat"
                        )
                    }
            }
        }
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
                    .widthIn(max = 740.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Hero Greeting & Live Stats Card
                item(key = "home_hero", contentType = "home_hero") {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth(),
                        color = Color.Transparent
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(OliveHeaderGreen, OliveAccentDeep)
                                    )
                                )
                                .padding(18.dp)
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(
                                        photoUrl = currentUser.photoUrl,
                                        displayName = currentUser.displayName,
                                        size = 54.dp,
                                        isOnline = currentUser.isEffectivelyOnline()
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "SHONGI Home",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = WarmButterGold,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Hi, ${currentUser.displayName.substringBefore(" ")}",
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "@${currentUser.username}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.8f)
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = Color.White.copy(alpha = 0.16f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable(onClick = onCreateGroup)
                                            .testTag("discover_create_group_button")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                Icons.Rounded.GroupAdd,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Group",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = Color.White,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    HomeHeroStatPill(
                                        count = connectedFriends.size.toString(),
                                        label = "Friends",
                                        modifier = Modifier.weight(1f)
                                    )
                                    HomeHeroStatPill(
                                        count = onlineFriends.size.toString(),
                                        label = "Online Now",
                                        modifier = Modifier.weight(1f)
                                    )
                                    HomeHeroStatPill(
                                        count = activeStories.size.toString(),
                                        label = "24h Stories",
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }
                }

                // Explicit @username Search Card
                item(key = "home_search", contentType = "home_search") {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "FIND FRIENDS BY USERNAME",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OliveAccentDeep
                            )
                            OutlinedTextField(
                                value = query,
                                onValueChange = viewModel::searchUsers,
                                placeholder = { Text("Enter @username to connect...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (query.isNotEmpty()) {
                                        IconButton(onClick = { viewModel.searchUsers("") }) {
                                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                        }
                                    }
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(18.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("discover_search_input")
                            )
                            if (cleanQuery.isNotEmpty() && cleanQuery.length < 2) {
                                Text(
                                    text = "Type at least 2 characters of their @username.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (cleanQuery.isEmpty()) {
                                Text(
                                    text = "New accounts stay private — search by exact @username or match contacts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Search Results (only shown when user explicitly enters >= 2 chars)
                if (isSearchActive) {
                    when (val state = usersState) {
                        is UiState.Loading -> item(key = "search_loading", contentType = "status") {
                            LoadingScreenState("Searching @$cleanQuery...")
                        }
                        is UiState.Error -> item(key = "search_error", contentType = "status") {
                            ErrorScreenState(state.message) { viewModel.searchUsers(query) }
                        }
                        is UiState.Success -> {
                            val list = state.data
                            if (list.isEmpty()) {
                                item(key = "search_empty", contentType = "status") {
                                    Surface(
                                        shape = RoundedCornerShape(20.dp),
                                        color = WarmSandCard.copy(alpha = 0.65f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(22.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = "No user found matching \"@$cleanQuery\"",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.Center
                                            )
                                            Spacer(modifier = Modifier.height(4.dp))
                                            Text(
                                                text = "Check the exact username spelling and try again.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                    }
                                }
                            } else {
                                item(key = "search_header", contentType = "section_header") {
                                    Text(
                                        text = "SEARCH RESULTS (${list.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                }
                                items(
                                    items = list,
                                    key = { "search_${it.uid}" },
                                    contentType = { "friend_card" }
                                ) { user ->
                                    FriendConnectionCard(
                                        user = user,
                                        isLiked = likedByMeUids.contains(user.uid),
                                        isMutualMatch = mutualMatchUids.contains(user.uid),
                                        onToggleLike = { viewModel.toggleLikeUser(user) },
                                        onViewProfile = { onOpenUserProfile(user.uid) },
                                        onStartChat = { openChatWithUser(user) },
                                        onVoiceCall = { onStartCall(user, CallType.VOICE) },
                                        onVideoCall = { onStartCall(user, CallType.VIDEO) }
                                    )
                                }
                            }
                        }
                    }
                }

                // Quick Actions: Contacts & Create Group
                item(key = "quick_actions", contentType = "quick_actions") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = WarmSandCard,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.READ_CONTACTS
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        viewModel.matchContactsWithRegisteredUsers(context)
                                    } else {
                                        showContactsConsentDialog = true
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Contacts,
                                    contentDescription = null,
                                    tint = OliveAccentDeep,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "Contacts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = OliveAccentDeep
                                    )
                                    Text(
                                        text = "Match saved names",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = OliveAccentDeep.copy(alpha = 0.8f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = onCreateGroup)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = "New Group",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Chat with friends",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // Online Friends Strip
                if (onlineFriends.isNotEmpty()) {
                    item(key = "online_friends_strip", contentType = "online_strip") {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "ONLINE FRIENDS (${onlineFriends.size})",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = OliveAccentDeep,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(
                                    items = onlineFriends,
                                    key = { "online_${it.uid}" },
                                    contentType = { "online_friend_chip" }
                                ) { friend ->
                                    Surface(
                                        shape = RoundedCornerShape(18.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .width(104.dp)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { openChatWithUser(friend) }
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            UserAvatar(
                                                photoUrl = friend.photoUrl,
                                                displayName = friend.displayName,
                                                size = 48.dp,
                                                isOnline = true
                                            )
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = friend.displayName.substringBefore(" "),
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Tap to chat",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Contact Matches Section
                if (contactMatches.isNotEmpty()) {
                    item(key = "contacts_header", contentType = "section_header") {
                        Text(
                            text = "FROM YOUR CONTACTS (${contactMatches.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                    items(
                        items = contactMatches,
                        key = { "c_${it.uid}" },
                        contentType = { "friend_card" }
                    ) { user ->
                        FriendConnectionCard(
                            user = user,
                            isLiked = likedByMeUids.contains(user.uid),
                            isMutualMatch = mutualMatchUids.contains(user.uid),
                            onToggleLike = { viewModel.toggleLikeUser(user) },
                            onViewProfile = { onOpenUserProfile(user.uid) },
                            onStartChat = { openChatWithUser(user) },
                            onVoiceCall = { onStartCall(user, CallType.VOICE) },
                            onVideoCall = { onStartCall(user, CallType.VIDEO) }
                        )
                    }
                }

                // Connected Friends Section (DM peers + mutual matches + contacts — never random strangers)
                item(key = "friends_header", contentType = "section_header") {
                    Text(
                        text = if (connectedFriends.isEmpty()) "YOUR CIRCLE" else "YOUR FRIENDS (${connectedFriends.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

                if (connectedFriends.isEmpty()) {
                    item(key = "friends_empty", contentType = "empty_friends") {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(26.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_search_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Search a friend's exact @username above or match your contacts. People you chat with or match with appear here automatically, and can view your stories.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = connectedFriends,
                        key = { "friend_${it.uid}" },
                        contentType = { "friend_card" }
                    ) { user ->
                        FriendConnectionCard(
                            user = user,
                            isLiked = likedByMeUids.contains(user.uid),
                            isMutualMatch = mutualMatchUids.contains(user.uid),
                            onToggleLike = { viewModel.toggleLikeUser(user) },
                            onViewProfile = { onOpenUserProfile(user.uid) },
                            onStartChat = { openChatWithUser(user) },
                            onVoiceCall = { onStartCall(user, CallType.VOICE) },
                            onVideoCall = { onStartCall(user, CallType.VIDEO) }
                        )
                    }
                }
            }
        }
    }

    if (showContactsConsentDialog) {
        AlertDialog(
            onDismissRequest = { showContactsConsentDialog = false },
            title = { Text("Contacts Privacy Notice") },
            text = {
                Text(
                    "SHONGI reads contact display names locally on your device only to match with already-registered SHONGI @usernames. Your address book is never uploaded or stored on our servers."
                )
            },
            confirmButton = {
                Button(onClick = {
                    showContactsConsentDialog = false
                    contactsPermissionLauncher.launch(Manifest.permission.READ_CONTACTS)
                }) {
                    Text("Allow & Match")
                }
            },
            dismissButton = {
                TextButton(onClick = { showContactsConsentDialog = false }) {
                    Text("Not Now")
                }
            }
        )
    }
}

@Composable
private fun HomeHeroStatPill(
    count: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White.copy(alpha = 0.14f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.85f),
                maxLines = 1
            )
        }
    }
}

@Composable
fun FriendConnectionCard(
    user: UserProfile,
    isLiked: Boolean,
    isMutualMatch: Boolean,
    onToggleLike: () -> Unit,
    onViewProfile: () -> Unit,
    onStartChat: () -> Unit,
    onVoiceCall: () -> Unit,
    onVideoCall: () -> Unit,
    showAdminVerifyAction: Boolean = false,
    onToggleVerify: () -> Unit = {},
) {
    val isOnline = user.isEffectivelyOnline()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onViewProfile)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                UserAvatar(
                    photoUrl = user.photoUrl,
                    displayName = user.displayName,
                    size = 52.dp,
                    isOnline = isOnline
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    val title = buildString {
                        append(user.displayName)
                        if (user.age != null && user.age in 18..120) append(", ${user.age}")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (user.verified) {
                            Spacer(modifier = Modifier.width(5.dp))
                            VerifiedBadge(size = 16.dp)
                        }
                        if (isMutualMatch) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = WarmSandCard
                            ) {
                                Text(
                                    text = "Match",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = OliveAccentDeep,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append("@${user.username}")
                            if (user.city.isNotBlank()) append(" • ${user.city}")
                            append(" • ")
                            append(ChatDateFormatter.formatLastSeen(isOnline, user.lastSeen))
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (showAdminVerifyAction) {
                    IconButton(
                        onClick = onToggleVerify,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(
                                if (user.verified) Color(0xFF1D9BF0).copy(alpha = 0.18f)
                                else MaterialTheme.colorScheme.surfaceVariant
                            )
                            .testTag("admin_verify_user_${user.uid}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = if (user.verified) "Remove Blue Badge" else "Grant Blue Badge",
                            tint = if (user.verified) Color(0xFF1D9BF0) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                }
                IconButton(
                    onClick = onToggleLike,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .background(
                            if (isLiked) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .testTag("like_user_${user.uid}")
                ) {
                    Icon(
                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                        contentDescription = if (isLiked) "Unlike ${user.displayName}" else "Like ${user.displayName}",
                        tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onStartChat,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .height(42.dp)
                        .testTag("start_chat_${user.uid}")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Chat,
                        contentDescription = null,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Chat", style = MaterialTheme.typography.labelLarge)
                }
                OutlinedButton(
                    onClick = onVoiceCall,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Call,
                        contentDescription = "Voice call ${user.displayName}",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Voice", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onVideoCall,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(42.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = "Video call ${user.displayName}",
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Video", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateGroupScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onGroupCreated: (String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val connectedFriends by viewModel.connectedFriends.collectAsStateWithLifecycle()
    val usersState by viewModel.discoveredUsers.collectAsStateWithLifecycle()
    val searchQuery by viewModel.userSearchQuery.collectAsStateWithLifecycle()
    val uploadState by viewModel.avatarUploadState.collectAsStateWithLifecycle()

    val tempGroupId = remember { UUID.randomUUID().toString() }
    var groupTitle by remember { mutableStateOf("") }
    var groupPhotoUrl by remember { mutableStateOf<String?>(null) }
    var selectedUids by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isCreating by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.uploadGroupAvatar(context, uri, tempGroupId) { url ->
                groupPhotoUrl = url
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("New Group", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clickable {
                                imagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                    ) {
                        UserAvatar(
                            photoUrl = groupPhotoUrl,
                            displayName = groupTitle.ifBlank { "Group" },
                            size = 64.dp,
                            isGroup = true
                        )
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = "Group icon",
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { if (it.length <= 80) groupTitle = it },
                        label = { Text("Group name") },
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("group_title_input")
                    )
                }

                val upload = uploadState
                if (upload is UploadState.Progress) {
                    Spacer(modifier = Modifier.height(8.dp))
                    LinearProgressIndicator(progress = { upload.fraction }, modifier = Modifier.fillMaxWidth())
                }

                Spacer(modifier = Modifier.height(14.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = viewModel::searchUsers,
                    placeholder = { Text("Search friend by @username...") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Select members (${selectedUids.size} selected)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f)) {
                    val searchedList = (usersState as? UiState.Success)?.data.orEmpty()
                    val candidateList = remember(connectedFriends, searchedList) {
                        (searchedList + connectedFriends).distinctBy { it.uid }
                    }
                    when {
                        usersState is UiState.Loading -> LoadingScreenState()
                        candidateList.isEmpty() -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "Search by @username above to add members.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                        else -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(candidateList, key = { it.uid }, contentType = { "member_pick" }) { user ->
                                    val checked = selectedUids.contains(user.uid)
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(16.dp))
                                            .clickable {
                                                selectedUids = if (checked) selectedUids - user.uid else selectedUids + user.uid
                                            }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            UserAvatar(
                                                photoUrl = user.photoUrl,
                                                displayName = user.displayName,
                                                size = 42.dp
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                                Text("@${user.username}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            Checkbox(
                                                checked = checked,
                                                onCheckedChange = {
                                                    selectedUids = if (checked) selectedUids - user.uid else selectedUids + user.uid
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(vertical = 6.dp)
                    )
                }

                Button(
                    onClick = {
                        errorMessage = null
                        isCreating = true
                        scope.launch {
                            viewModel.createGroup(groupTitle, selectedUids.toList(), groupPhotoUrl)
                                .onSuccess { convId ->
                                    isCreating = false
                                    onGroupCreated(convId)
                                }
                                .onFailure { err ->
                                    isCreating = false
                                    errorMessage = err.localizedMessage ?: "Failed to create group."
                                }
                        }
                    },
                    enabled = !isCreating && groupTitle.isNotBlank() && selectedUids.isNotEmpty(),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("create_group_confirm_button")
                ) {
                    if (isCreating) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Text("Create Group", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupInfoScreen(
    detailViewModel: ChatDetailViewModel,
    mainViewModel: MainViewModel,
    onBack: () -> Unit,
    onLeftGroup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val convState by detailViewModel.conversation.collectAsStateWithLifecycle()
    val memberProfiles by detailViewModel.memberProfiles.collectAsStateWithLifecycle()
    val connectedFriends by mainViewModel.connectedFriends.collectAsStateWithLifecycle()
    val discoveredState by mainViewModel.discoveredUsers.collectAsStateWithLifecycle()
    val searchQuery by mainViewModel.userSearchQuery.collectAsStateWithLifecycle()
    val uploadState by detailViewModel.uploadState.collectAsStateWithLifecycle()
    val statusMessage by detailViewModel.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var showAddMemberDialog by remember { mutableStateOf(false) }
    var editingTitle by remember { mutableStateOf<String?>(null) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        val conv = (convState as? UiState.Success)?.data ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            detailViewModel.updateGroupDetails(context, conv.title, uri)
        }
    }

    LaunchedEffect(statusMessage) {
        statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            detailViewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Group Info", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        val conv = (convState as? UiState.Success)?.data
        if (conv == null) {
            LoadingScreenState()
            return@Scaffold
        }
        val isAdmin = conv.adminUids.contains(detailViewModel.currentUserId)

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxSize(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(92.dp)
                                .clickable(enabled = isAdmin) {
                                    imagePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                }
                        ) {
                            UserAvatar(
                                photoUrl = conv.photoUrl,
                                displayName = conv.title,
                                size = 92.dp,
                                isGroup = true
                            )
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (editingTitle != null) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                OutlinedTextField(
                                    value = editingTitle.orEmpty(),
                                    onValueChange = { if (it.length <= 80) editingTitle = it },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(onClick = {
                                    val t = editingTitle.orEmpty()
                                    editingTitle = null
                                    detailViewModel.updateGroupDetails(context, t, null)
                                }) {
                                    Icon(Icons.Rounded.Check, contentDescription = "Save title")
                                }
                            }
                        } else {
                            Text(
                                text = conv.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${conv.participantUids.size} members",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (isAdmin) {
                                TextButton(onClick = { editingTitle = conv.title }) {
                                    Text("Edit group name")
                                }
                            }
                        }
                        if (uploadState is UploadState.Progress) {
                            LinearProgressIndicator(
                                progress = { (uploadState as UploadState.Progress).fraction },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "MEMBERS",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isAdmin) {
                            TextButton(onClick = { showAddMemberDialog = true }) {
                                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Add member")
                            }
                        }
                    }
                }

                items(conv.participantUids, key = { it }) { uid ->
                    val profile = memberProfiles[uid]
                    val memberIsAdmin = conv.adminUids.contains(uid)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            UserAvatar(
                                photoUrl = profile?.photoUrl,
                                displayName = profile?.displayName ?: uid,
                                size = 44.dp,
                                isOnline = profile?.isEffectivelyOnline() == true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Text(
                                        text = profile?.displayName ?: "Member",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (profile?.verified == true) {
                                        VerifiedBadge(size = 14.dp)
                                    }
                                }
                                Text(
                                    text = buildString {
                                        append("@${profile?.username ?: uid.take(8)}")
                                        if (memberIsAdmin) append(" • Admin")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (isAdmin && uid != detailViewModel.currentUserId && uid != conv.createdBy) {
                                IconButton(onClick = { detailViewModel.toggleAdminRole(uid) }) {
                                    Icon(
                                        Icons.Rounded.AdminPanelSettings,
                                        contentDescription = "Toggle admin",
                                        tint = if (memberIsAdmin) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { detailViewModel.removeMember(uid) }) {
                                    Icon(
                                        Icons.Rounded.Delete,
                                        contentDescription = "Remove member",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                detailViewModel.leaveGroup().onSuccess { onLeftGroup() }
                            }
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Leave Group")
                    }
                }
            }
        }
    }

    if (showAddMemberDialog) {
        val conv = (convState as? UiState.Success)?.data
        val candidates = remember(connectedFriends, discoveredState, conv?.participantUids) {
            val searched = (discoveredState as? UiState.Success)?.data.orEmpty()
            (searched + connectedFriends)
                .distinctBy { it.uid }
                .filter { user -> conv?.participantUids?.contains(user.uid) == false }
        }
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Member") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = mainViewModel::searchUsers,
                        placeholder = { Text("Search @username...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (candidates.isEmpty()) {
                        Text("Search by @username above to add someone.")
                    } else {
                        LazyColumn(modifier = Modifier.height(220.dp)) {
                            items(candidates, key = { it.uid }) { user ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            detailViewModel.addMember(user)
                                            showAddMemberDialog = false
                                        }
                                        .padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    UserAvatar(user.photoUrl, user.displayName, size = 38.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(user.displayName, style = MaterialTheme.typography.titleSmall)
                                        Text("@${user.username}", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddMemberDialog = false }) { Text("Close") }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UserProfileViewScreen(
    userId: String,
    chatRepository: ChatRepository,
    mainViewModel: MainViewModel,
    onBack: () -> Unit,
    onOpenConversation: (String) -> Unit,
    onStartVoiceCall: (UserProfile) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val privateSettings by mainViewModel.privateSettings.collectAsStateWithLifecycle()
    val likedByMeUids by mainViewModel.likedByMeUids.collectAsStateWithLifecycle()
    val actionMessage by mainViewModel.actionMessage.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val profileState by remember(userId) {
        chatRepository.observeUserProfile(userId)
    }.collectAsStateWithLifecycle(initialValue = null)

    var showReportDialog by remember { mutableStateOf(false) }
    var isOpeningChat by remember { mutableStateOf(false) }
    var zoomedImageUrl by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(actionMessage) {
        actionMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainViewModel.clearActionMessage()
        }
    }

    val isBlocked = privateSettings?.blockedUids?.contains(userId) == true
    val isLiked = likedByMeUids.contains(userId)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("Profile", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    profileState?.let { target ->
                        if (target.uid != mainViewModel.currentUserId) {
                            IconButton(
                                onClick = { mainViewModel.toggleLikeUser(target) },
                                modifier = Modifier.testTag("profile_view_like_button")
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = if (isLiked) "Unlike" else "Like",
                                    tint = if (isLiked) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            )
        },
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        val user = profileState
        if (user == null) {
            LoadingScreenState("Loading profile...")
            return@Scaffold
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 560.dp)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                val userOnline = user.isEffectivelyOnline()
                UserAvatar(
                    photoUrl = user.photoUrl,
                    displayName = user.displayName,
                    size = 104.dp,
                    isOnline = userOnline,
                    animateOnlinePulse = true
                )
                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = buildString {
                            append(user.displayName)
                            if (user.age != null && user.age in 18..120) append(", ${user.age}")
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    if (user.verified) {
                        Spacer(modifier = Modifier.width(6.dp))
                        VerifiedBadge(size = 22.dp)
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "@${user.username}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (user.city.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.LocationOn,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = user.city,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = ChatDateFormatter.formatLastSeen(userOnline, user.lastSeen),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (userOnline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (user.bio.isNotBlank()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = user.bio,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
                if (user.interests.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        user.interests.forEach { tag ->
                            Surface(
                                shape = CircleShape,
                                color = WarmSandCard
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = OliveAccentDeep,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
                if (user.galleryPhotos.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(16.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(user.galleryPhotos) { url ->
                            AnimatedChatImage(
                                imageUrl = url,
                                contentDescription = "${user.displayName} photo",
                                modifier = Modifier
                                    .size(110.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable { zoomedImageUrl = url }
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(22.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = {
                            if (!isOpeningChat) {
                                isOpeningChat = true
                                scope.launch {
                                    mainViewModel.openDirectChat(user)
                                        .onSuccess { convId ->
                                            isOpeningChat = false
                                            onOpenConversation(convId)
                                        }
                                        .onFailure { err ->
                                            isOpeningChat = false
                                            snackbarHostState.showSnackbar(
                                                err.localizedMessage ?: "Failed to open chat"
                                            )
                                        }
                                }
                            }
                        },
                        enabled = !isOpeningChat,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("user_profile_send_message_button")
                    ) {
                        if (isOpeningChat) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Chat, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Message")
                        }
                    }

                    Button(
                        onClick = { onStartVoiceCall(user) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondary,
                            contentColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("user_profile_voice_call_button")
                    ) {
                        Icon(Icons.Rounded.Call, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Voice Call")
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                if (mainViewModel.isCurrentUserSuperAdmin) {
                    Button(
                        onClick = { mainViewModel.toggleUserVerified(user) },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (user.verified) MaterialTheme.colorScheme.surfaceVariant else Color(0xFF1D9BF0),
                            contentColor = if (user.verified) MaterialTheme.colorScheme.onSurface else Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("admin_profile_verify_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (user.verified) "Remove Blue Verified Badge" else "Grant Blue Verified Badge"
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (isBlocked) mainViewModel.unblockUser(userId)
                            else mainViewModel.blockUser(userId)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (isBlocked) "Unblock" else "Block")
                    }
                    OutlinedButton(
                        onClick = { showReportDialog = true },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Flag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Report")
                    }
                }
            }
        }
    }

    if (showReportDialog) {
        val user = profileState
        ReportUserDialog(
            targetName = user?.displayName ?: "User",
            onDismiss = { showReportDialog = false },
            onSubmit = { reason, details ->
                mainViewModel.submitReport(userId, reason, details)
                showReportDialog = false
            }
        )
    }

    val zoomUrl = zoomedImageUrl
    if (zoomUrl != null) {
        FullScreenImageDialog(
            imageUrl = zoomUrl,
            title = profileState?.displayName ?: "Photo",
            onDismiss = { zoomedImageUrl = null },
            onDownload = {
                mainViewModel.downloadImage(context, zoomUrl, "shongi_${System.currentTimeMillis()}.jpg")
            }
        )
    }
}
