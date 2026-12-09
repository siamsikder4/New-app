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
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Search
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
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
import com.example.ui.theme.OliveAccentDeep
import com.example.ui.theme.WarmSandCard
import com.example.ui.viewmodel.ChatDetailViewModel
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PeopleDiscoverScreen(
    viewModel: MainViewModel,
    onOpenConversation: (String) -> Unit,
    onOpenUserProfile: (String) -> Unit,
    onCreateGroup: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val query by viewModel.userSearchQuery.collectAsStateWithLifecycle()
    val usersState by viewModel.discoveredUsers.collectAsStateWithLifecycle()
    val contactMatches by viewModel.contactMatches.collectAsStateWithLifecycle()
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

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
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
                    Text(
                        text = "Discover",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedButton(
                        onClick = onCreateGroup,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("discover_create_group_button")
                    ) {
                        Icon(Icons.Rounded.GroupAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Group")
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = viewModel::searchUsers,
                    placeholder = { Text("Search by @username...") },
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("discover_search_input")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .clip(RoundedCornerShape(18.dp))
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
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Contacts,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Discover from Contacts",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Matches locally on-device with permission",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                when (val state = usersState) {
                    is UiState.Loading -> LoadingScreenState("Searching registered users...")
                    is UiState.Error -> ErrorScreenState(state.message) { viewModel.searchUsers(query) }
                    is UiState.Success -> {
                        val list = state.data
                        if (list.isEmpty() && contactMatches.isEmpty()) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = stringResource(R.string.empty_search_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.empty_search_subtitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            LazyColumn(
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (contactMatches.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "FROM YOUR CONTACTS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(contactMatches, key = { "c_${it.uid}" }) { user ->
                                        UserDirectoryRow(
                                            user = user,
                                            isLiked = likedByMeUids.contains(user.uid),
                                            onToggleLike = { viewModel.toggleLikeUser(user) },
                                            onViewProfile = { onOpenUserProfile(user.uid) },
                                            onStartChat = {
                                                if (!isOpeningChat) {
                                                    isOpeningChat = true
                                                    scope.launch {
                                                        viewModel.openDirectChat(user)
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
                                        )
                                    }
                                }

                                if (list.isNotEmpty()) {
                                    item {
                                        Text(
                                            text = "REGISTERED USERS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                    items(list, key = { it.uid }) { user ->
                                        UserDirectoryRow(
                                            user = user,
                                            isLiked = likedByMeUids.contains(user.uid),
                                            onToggleLike = { viewModel.toggleLikeUser(user) },
                                            onViewProfile = { onOpenUserProfile(user.uid) },
                                            onStartChat = {
                                                if (!isOpeningChat) {
                                                    isOpeningChat = true
                                                    scope.launch {
                                                        viewModel.openDirectChat(user)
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

    if (showContactsConsentDialog) {
        AlertDialog(
            onDismissRequest = { showContactsConsentDialog = false },
            title = { Text("Contacts Privacy Notice") },
            text = {
                Text(
                    "SHONGI reads contact display names locally on your device only to match with already-registered SHONGI users. Your address book is never uploaded or stored on our servers."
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
private fun UserDirectoryRow(
    user: UserProfile,
    isLiked: Boolean,
    onToggleLike: () -> Unit,
    onViewProfile: () -> Unit,
    onStartChat: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onViewProfile)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            UserAvatar(
                photoUrl = user.photoUrl,
                displayName = user.displayName,
                size = 50.dp,
                isOnline = user.online
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                val title = buildString {
                    append(user.displayName)
                    if (user.age != null && user.age in 18..120) append(", ${user.age}")
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append("@${user.username}")
                        if (user.city.isNotBlank()) append(" • ${user.city}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(
                onClick = onToggleLike,
                modifier = Modifier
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
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onStartChat,
                modifier = Modifier
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .testTag("start_chat_${user.uid}")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Chat,
                    contentDescription = "Message ${user.displayName}",
                    tint = MaterialTheme.colorScheme.primary
                )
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
    val usersState by viewModel.discoveredUsers.collectAsStateWithLifecycle()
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

                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = "Select members (${selectedUids.size} selected)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(modifier = Modifier.height(8.dp))

                Box(modifier = Modifier.weight(1f)) {
                    when (val state = usersState) {
                        is UiState.Loading -> LoadingScreenState()
                        is UiState.Error -> ErrorScreenState(state.message)
                        is UiState.Success -> {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(state.data, key = { it.uid }) { user ->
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
    val discoveredState by mainViewModel.discoveredUsers.collectAsStateWithLifecycle()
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
                                isOnline = profile?.online == true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = profile?.displayName ?: "Member",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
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
        val candidates = (discoveredState as? UiState.Success)?.data
            ?.filter { user -> conv?.participantUids?.contains(user.uid) == false }
            .orEmpty()
        AlertDialog(
            onDismissRequest = { showAddMemberDialog = false },
            title = { Text("Add Member") },
            text = {
                if (candidates.isEmpty()) {
                    Text("No other registered users available to add.")
                } else {
                    LazyColumn(modifier = Modifier.height(260.dp)) {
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
                UserAvatar(
                    photoUrl = user.photoUrl,
                    displayName = user.displayName,
                    size = 104.dp,
                    isOnline = user.online
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = buildString {
                        append(user.displayName)
                        if (user.age != null && user.age in 18..120) append(", ${user.age}")
                    },
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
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
                    text = ChatDateFormatter.formatLastSeen(user.online, user.lastSeen),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (user.online) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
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
