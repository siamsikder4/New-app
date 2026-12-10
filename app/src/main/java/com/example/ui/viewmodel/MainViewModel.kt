package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.CallType
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.FeedPost
import com.example.data.model.MessageType
import com.example.data.model.PostComment
import com.example.data.model.PrivateUserSettings
import com.example.data.model.UiState
import com.example.data.model.UserLike
import com.example.data.model.UserProfile
import com.example.data.model.UserStory
import com.example.data.model.VoiceCallSession
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.CallRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.MediaCategory
import com.example.data.repository.SocialRepository
import com.example.data.repository.StorageRepository
import com.example.data.repository.StoryRepository
import com.example.data.repository.UploadState
import kotlinx.coroutines.flow.Flow
import com.example.notifications.MessageNotificationTracker
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class ChatFilter {
    ALL, UNREAD, GROUPS
}

class MainViewModel(
    private val authRepository: AuthRepository,
    private val chatRepository: ChatRepository,
    private val storageRepository: StorageRepository,
    val currentUserId: String,
    private val appContext: Context? = null,
    private val preferencesRepository: ThemePreferencesRepository? = null,
    private val storyRepository: StoryRepository? = null,
    private val callRepository: CallRepository? = null,
    private val socialRepository: SocialRepository? = null,
) : ViewModel() {

    val currentUserProfile: StateFlow<UiState<UserProfile?>> =
        authRepository.observeUserProfile(currentUserId)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing user profile", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load profile"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val privateSettings: StateFlow<PrivateUserSettings?> =
        authRepository.observePrivateSettings(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    private val rawConversations: StateFlow<UiState<List<Conversation>>> =
        chatRepository.observeConversations(currentUserId)
            .map<List<Conversation>, UiState<List<Conversation>>> { UiState.Success(it) }
            .catch { error ->
                val rootError = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing conversations", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: "Failed to load conversations"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _chatSearchQuery = MutableStateFlow("")
    val chatSearchQuery: StateFlow<String> = _chatSearchQuery.asStateFlow()

    private val _selectedFilter = MutableStateFlow(ChatFilter.ALL)
    val selectedFilter: StateFlow<ChatFilter> = _selectedFilter.asStateFlow()

    private val _peerProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val peerProfiles: StateFlow<Map<String, UserProfile>> = _peerProfiles.asStateFlow()

    private val _userSearchQuery = MutableStateFlow("")
    val userSearchQuery: StateFlow<String> = _userSearchQuery.asStateFlow()

    private val _discoveredUsers = MutableStateFlow<UiState<List<UserProfile>>>(UiState.Success(emptyList()))
    val discoveredUsers: StateFlow<UiState<List<UserProfile>>> = _discoveredUsers.asStateFlow()

    private val _contactMatches = MutableStateFlow<List<UserProfile>>(emptyList())
    val contactMatches: StateFlow<List<UserProfile>> = _contactMatches.asStateFlow()

    private val _avatarUploadState = MutableStateFlow<UploadState?>(null)
    val avatarUploadState: StateFlow<UploadState?> = _avatarUploadState.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isPublishingStory = MutableStateFlow(false)
    val isPublishingStory: StateFlow<Boolean> = _isPublishingStory.asStateFlow()

    val activeStories: StateFlow<List<UserStory>> = combine(
        storyRepository?.observeActiveStories(currentUserId) ?: flowOf(emptyList()),
        privateSettings,
    ) { stories, settings ->
        val blocked = settings?.blockedUids?.toSet() ?: emptySet()
        stories.filter { !blocked.contains(it.authorUid) }
    }
        .catch { error ->
            unwrapFirestoreError(error)
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val incomingCalls: StateFlow<List<VoiceCallSession>> =
        (callRepository?.observeIncomingCalls(currentUserId) ?: flowOf(emptyList()))
            .catch { error ->
                unwrapFirestoreError(error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    private val _isPublishingPost = MutableStateFlow(false)
    val isPublishingPost: StateFlow<Boolean> = _isPublishingPost.asStateFlow()

    val rawFeedPosts: StateFlow<List<FeedPost>> =
        (socialRepository?.observeFeedPosts() ?: flowOf(emptyList()))
            .catch { error ->
                unwrapFirestoreError(error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val userLikes: StateFlow<List<UserLike>> =
        (socialRepository?.observeUserLikes(currentUserId) ?: flowOf(emptyList()))
            .catch { error ->
                unwrapFirestoreError(error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    val likedByMeUids: StateFlow<Set<String>> =
        userLikes.map { likes ->
            likes.filter { it.fromUid == currentUserId }.map { it.toUid }.toSet()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val mutualMatchUids: StateFlow<Set<String>> =
        userLikes.map { likes ->
            val likedByMe = likes.filter { it.fromUid == currentUserId }.map { it.toUid }.toSet()
            val likedMe = likes.filter { it.toUid == currentUserId }.map { it.fromUid }.toSet()
            likedByMe.intersect(likedMe)
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val dmPeerUids: StateFlow<Set<String>> =
        rawConversations.map { state ->
            (state as? UiState.Success)?.data
                ?.filter { it.conversationType == ConversationType.DIRECT }
                ?.mapNotNull { it.peerUid(currentUserId) }
                ?.toSet()
                ?: emptySet()
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptySet()
        )

    val friendUids: StateFlow<Set<String>> = combine(
        dmPeerUids,
        mutualMatchUids,
        _contactMatches,
        privateSettings,
    ) { dmPeers, matches, contacts, settings ->
        val blocked = settings?.blockedUids?.toSet() ?: emptySet()
        (dmPeers + matches + contacts.map { it.uid })
            .filter { it.isNotBlank() && it != currentUserId && !blocked.contains(it) }
            .toSet()
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptySet()
    )

    val connectedFriends: StateFlow<List<UserProfile>> = combine(
        friendUids,
        _peerProfiles,
        _contactMatches,
    ) { uids, peers, contacts ->
        val contactMap = contacts.associateBy { it.uid }
        val nowMs = System.currentTimeMillis()
        uids.mapNotNull { uid -> peers[uid] ?: contactMap[uid] }
            .sortedWith(
                compareByDescending<UserProfile> { it.isEffectivelyOnline(nowMs) }
                    .thenBy { it.displayName.lowercase() }
            )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    val feedPosts: StateFlow<List<FeedPost>> = combine(
        rawFeedPosts,
        friendUids,
    ) { posts, friends ->
        posts.filter { it.authorUid == currentUserId || friends.contains(it.authorUid) }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = emptyList()
    )

    private val _appPreferences = MutableStateFlow(AppPreferences())

    val filteredConversations: StateFlow<UiState<List<Conversation>>> = combine(
        rawConversations,
        _chatSearchQuery,
        _selectedFilter,
        _peerProfiles,
        privateSettings,
    ) { state, query, filter, peers, settings ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val blocked = settings?.blockedUids?.toSet() ?: emptySet()
                val q = query.trim().lowercase()
                val filtered = state.data.filter { conv ->
                    val peerUid = conv.peerUid(currentUserId)
                    val isBlockedDm = conv.conversationType == com.example.data.model.ConversationType.DIRECT &&
                        peerUid != null && blocked.contains(peerUid)
                    if (isBlockedDm) return@filter false

                    val filterPass = when (filter) {
                        ChatFilter.ALL -> true
                        ChatFilter.UNREAD -> conv.unreadCountFor(currentUserId) > 0
                        ChatFilter.GROUPS -> conv.conversationType == com.example.data.model.ConversationType.GROUP
                    }
                    if (!filterPass) return@filter false

                    if (q.isEmpty()) true
                    else {
                        val displayTitle = if (conv.conversationType == com.example.data.model.ConversationType.GROUP) {
                            conv.title
                        } else {
                            val peer = peerUid?.let { peers[it] }
                            peer?.displayName ?: peer?.username ?: ""
                        }
                        displayTitle.lowercase().contains(q) ||
                            conv.lastMessageText.lowercase().contains(q)
                    }
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            preferencesRepository?.preferences?.collect { prefs ->
                _appPreferences.value = prefs
            }
        }
        viewModelScope.launch {
            rawConversations.collect { state ->
                if (state is UiState.Success) {
                    val allParticipantUids = state.data
                        .flatMap { it.participantUids }
                        .filter { it != currentUserId }
                        .distinct()
                    if (allParticipantUids.isNotEmpty()) {
                        chatRepository.getUsersByIds(allParticipantUids).onSuccess { map ->
                            _peerProfiles.value = _peerProfiles.value + map
                        }
                    }
                }
            }
        }
        viewModelScope.launch {
            activeStories.collect { stories ->
                val storyUids = stories
                    .flatMap { listOf(it.authorUid) + it.viewerUids }
                    .filter { it.isNotBlank() && it != currentUserId && !_peerProfiles.value.containsKey(it) }
                    .distinct()
                if (storyUids.isNotEmpty()) {
                    chatRepository.getUsersByIds(storyUids).onSuccess { map ->
                        _peerProfiles.value = _peerProfiles.value + map
                    }
                }
            }
        }
        viewModelScope.launch {
            userLikes.collect { likes ->
                val likeUids = likes
                    .flatMap { listOf(it.fromUid, it.toUid) }
                    .filter { it.isNotBlank() && it != currentUserId && !_peerProfiles.value.containsKey(it) }
                    .distinct()
                if (likeUids.isNotEmpty()) {
                    chatRepository.getUsersByIds(likeUids).onSuccess { map ->
                        _peerProfiles.value = _peerProfiles.value + map
                    }
                }
            }
        }
        viewModelScope.launch {
            friendUids.collect { friends ->
                storyRepository?.syncOwnStoriesVisibility(currentUserId, friends.toList())
            }
        }
        viewModelScope.launch {
            authRepository.ensureSuperAdminVerified()
            authRepository.setOnlinePresence(_appPreferences.value.showOnlineStatus)
            syncFcmToken()
        }
    }

    private suspend fun syncFcmToken() {
        try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isNotBlank()) {
                authRepository.updateFcmToken(token)
            }
        } catch (e: Exception) {
            Log.w(TAG, "FCM token sync skipped: ${e.message}")
        }
    }

    fun setOnline(online: Boolean) {
        viewModelScope.launch {
            withContext(NonCancellable) {
                val effective = online && _appPreferences.value.showOnlineStatus
                authRepository.setOnlinePresence(effective)
            }
        }
    }

    suspend fun refreshOnlineHeartbeat() {
        val effective = _appPreferences.value.showOnlineStatus
        authRepository.setOnlinePresence(effective)
    }

    fun updateChatSearchQuery(query: String) {
        _chatSearchQuery.value = query
    }

    fun updateChatFilter(filter: ChatFilter) {
        _selectedFilter.value = filter
    }

    val isCurrentUserSuperAdmin: Boolean
        get() = authRepository.isSuperAdmin()

    fun toggleUserVerified(targetUser: UserProfile) {
        if (!authRepository.isSuperAdmin()) return
        val newVerified = !targetUser.verified
        viewModelScope.launch {
            authRepository.setUserVerified(targetUser.uid, newVerified)
                .onSuccess {
                    val updatedUser = targetUser.copy(verified = newVerified)
                    _peerProfiles.value = _peerProfiles.value + (targetUser.uid to updatedUser)
                    val currentDiscover = _discoveredUsers.value
                    if (currentDiscover is UiState.Success) {
                        _discoveredUsers.value = UiState.Success(
                            currentDiscover.data.map { if (it.uid == targetUser.uid) updatedUser else it }
                        )
                    }
                    _contactMatches.value = _contactMatches.value.map {
                        if (it.uid == targetUser.uid) updatedUser else it
                    }
                    _actionMessage.value = if (newVerified) {
                        "Blue verified badge granted to ${targetUser.displayName}."
                    } else {
                        "Blue verified badge removed from ${targetUser.displayName}."
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Failed to update verification badge."
                }
        }
    }

    fun ensureProfilesLoaded(uids: List<String>) {
        val missing = uids.filter {
            it.isNotBlank() && it != currentUserId && !_peerProfiles.value.containsKey(it)
        }.distinct()
        if (missing.isEmpty()) return
        viewModelScope.launch {
            chatRepository.getUsersByIds(missing).onSuccess { map ->
                if (map.isNotEmpty()) {
                    _peerProfiles.value = _peerProfiles.value + map
                }
            }
        }
    }

    fun searchUsers(query: String) {
        _userSearchQuery.value = query
        val clean = query.trim().removePrefix("@")
        if (clean.length < 2) {
            _discoveredUsers.value = UiState.Success(emptyList())
            return
        }
        viewModelScope.launch {
            _discoveredUsers.value = UiState.Loading
            chatRepository.searchUsers(query, currentUserId)
                .onSuccess { list ->
                    _peerProfiles.value = _peerProfiles.value + list.associateBy { it.uid }
                    _discoveredUsers.value = UiState.Success(list)
                }
                .onFailure { error ->
                    _discoveredUsers.value = UiState.Error(error.localizedMessage ?: "Search failed")
                }
        }
    }

    fun matchContactsWithRegisteredUsers(context: Context) {
        viewModelScope.launch {
            val contactTokens = withContext(Dispatchers.IO) {
                val tokens = mutableSetOf<String>()
                context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                    while (cursor.moveToNext() && tokens.size < 120) {
                        val name = if (idx >= 0) cursor.getString(idx) else null
                        if (!name.isNullOrBlank()) {
                            val normalized = name.trim().lowercase().replace(Regex("[^a-z0-9_.]"), "")
                            if (normalized.length >= 3) tokens.add(normalized)
                            name.trim().lowercase().split(Regex("\\s+")).forEach { part ->
                                val cleanPart = part.replace(Regex("[^a-z0-9_.]"), "")
                                if (cleanPart.length >= 3) tokens.add(cleanPart)
                            }
                        }
                    }
                }
                tokens
            }
            if (contactTokens.isEmpty()) {
                _actionMessage.value = "No contacts found on this device."
                return@launch
            }
            chatRepository.searchUsersByUsernames(contactTokens.toList(), currentUserId)
                .onSuccess { matches ->
                    _peerProfiles.value = _peerProfiles.value + matches.associateBy { it.uid }
                    _contactMatches.value = matches
                    if (matches.isEmpty()) {
                        _actionMessage.value = "No matching @usernames found in your contacts. Search by @username directly."
                    } else {
                        _actionMessage.value = "Matched ${matches.size} contact(s) on SHONGI!"
                    }
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Contact lookup failed."
                }
        }
    }

    suspend fun saveProfile(
        username: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
        city: String? = null,
        age: Int? = null,
        interests: List<String>? = null,
        galleryPhotos: List<String>? = null,
    ): Result<Unit> = authRepository.saveUserProfile(
        usernameInput = username,
        displayNameInput = displayName,
        bioInput = bio,
        photoUrl = photoUrl,
        cityInput = city,
        ageInput = age,
        interestsInput = interests,
        galleryPhotosInput = galleryPhotos,
    )

    suspend fun checkUsernameAvailability(username: String): Result<Boolean> =
        authRepository.isUsernameAvailable(username, currentUserId)

    fun uploadAvatar(context: Context, uri: Uri, onUploaded: (String) -> Unit) {
        viewModelScope.launch {
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "avatars/$currentUserId",
                category = MediaCategory.AVATAR,
                fallbackMime = "image/jpeg"
            ).collect { state ->
                _avatarUploadState.value = state
                if (state is UploadState.Success) {
                    onUploaded(state.downloadUrl)
                    _avatarUploadState.value = null
                } else if (state is UploadState.Error) {
                    _actionMessage.value = state.message
                }
            }
        }
    }

    fun uploadGalleryPhoto(context: Context, uri: Uri, onUploaded: (String) -> Unit) {
        viewModelScope.launch {
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "gallery/$currentUserId",
                category = MediaCategory.GALLERY,
                fallbackMime = "image/jpeg"
            ).collect { state ->
                _avatarUploadState.value = state
                if (state is UploadState.Success) {
                    onUploaded(state.downloadUrl)
                    _avatarUploadState.value = null
                } else if (state is UploadState.Error) {
                    _actionMessage.value = state.message
                }
            }
        }
    }

    fun clearAvatarUploadState() {
        _avatarUploadState.value = null
    }

    suspend fun openDirectChat(peer: UserProfile): Result<String> {
        val current = (currentUserProfile.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Complete your profile first."))
        return chatRepository.getOrCreateDirectConversation(current, peer)
    }

    suspend fun createGroup(title: String, memberUids: List<String>, photoUrl: String?): Result<String> {
        val current = (currentUserProfile.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Complete your profile first."))
        return chatRepository.createGroupConversation(current, title, memberUids, photoUrl)
    }

    fun uploadGroupAvatar(context: Context, uri: Uri, tempId: String, onUploaded: (String) -> Unit) {
        viewModelScope.launch {
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "groups/$tempId",
                category = MediaCategory.GROUP_AVATAR,
                fallbackMime = "image/jpeg"
            ).collect { state ->
                _avatarUploadState.value = state
                if (state is UploadState.Success) {
                    onUploaded(state.downloadUrl)
                    _avatarUploadState.value = null
                } else if (state is UploadState.Error) {
                    _actionMessage.value = state.message
                }
            }
        }
    }

    fun updateNotificationPrefs(notifyDirect: Boolean, notifyGroup: Boolean) {
        viewModelScope.launch {
            authRepository.updateNotificationPreferences(notifyDirect, notifyGroup)
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to update preferences" }
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            authRepository.blockUser(targetUid)
                .onSuccess { _actionMessage.value = "User blocked." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to block user." }
        }
    }

    fun unblockUser(targetUid: String) {
        viewModelScope.launch {
            authRepository.unblockUser(targetUid)
                .onSuccess { _actionMessage.value = "User unblocked." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to unblock user." }
        }
    }

    fun submitReport(reportedUid: String, reason: String, details: String) {
        viewModelScope.launch {
            authRepository.submitReport(reportedUid, null, null, reason, details)
                .onSuccess { _actionMessage.value = "Report submitted." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to submit report." }
        }
    }

    fun publishImageStory(context: Context, uri: Uri, caption: String, onComplete: () -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = storyRepository ?: return
        if (_isPublishingStory.value) return
        viewModelScope.launch {
            _isPublishingStory.value = true
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "stories/$currentUserId",
                category = MediaCategory.IMAGE,
                fallbackMime = "image/jpeg",
                highQualityImages = _appPreferences.value.highQualityMedia
            ).collect { state ->
                when (state) {
                    is UploadState.Success -> {
                        repo.publishImageStory(
                            author = current,
                            mediaUrl = state.downloadUrl,
                            caption = caption,
                            friendUids = friendUids.value.toList()
                        )
                            .onSuccess {
                                _actionMessage.value = "Story shared with friends!"
                                onComplete()
                            }
                            .onFailure {
                                _actionMessage.value = it.localizedMessage ?: "Failed to publish story."
                            }
                        _isPublishingStory.value = false
                    }
                    is UploadState.Error -> {
                        _actionMessage.value = state.message
                        _isPublishingStory.value = false
                    }
                    is UploadState.Progress -> Unit
                }
            }
        }
    }

    fun publishVideoStory(context: Context, uri: Uri, caption: String, onComplete: () -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = storyRepository ?: return
        if (_isPublishingStory.value) return
        viewModelScope.launch {
            _isPublishingStory.value = true
            val visibleUids = (friendUids.value + currentUserId).distinct()
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "storyMedia/$currentUserId",
                category = MediaCategory.VIDEO,
                fallbackMime = "video/mp4",
                participantUids = visibleUids
            ).collect { state ->
                when (state) {
                    is UploadState.Success -> {
                        repo.publishVideoStory(
                            author = current,
                            mediaUrl = state.downloadUrl,
                            caption = caption,
                            friendUids = friendUids.value.toList()
                        )
                            .onSuccess {
                                _actionMessage.value = "Video story shared with friends!"
                                onComplete()
                            }
                            .onFailure {
                                _actionMessage.value = it.localizedMessage ?: "Failed to publish video story."
                            }
                        _isPublishingStory.value = false
                    }
                    is UploadState.Error -> {
                        _actionMessage.value = state.message
                        _isPublishingStory.value = false
                    }
                    is UploadState.Progress -> Unit
                }
            }
        }
    }

    fun publishTextStory(text: String, gradientIndex: Int, onComplete: () -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = storyRepository ?: return
        if (_isPublishingStory.value) return
        viewModelScope.launch {
            _isPublishingStory.value = true
            repo.publishTextStory(
                author = current,
                text = text,
                gradientIndex = gradientIndex,
                friendUids = friendUids.value.toList()
            )
                .onSuccess {
                    _actionMessage.value = "Story shared with friends!"
                    onComplete()
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Failed to publish story."
                }
            _isPublishingStory.value = false
        }
    }

    fun markStoryViewed(story: UserStory) {
        val repo = storyRepository ?: return
        viewModelScope.launch {
            repo.markStoryViewed(story)
        }
    }

    fun deleteStory(storyId: String) {
        val repo = storyRepository ?: return
        viewModelScope.launch {
            repo.deleteStory(storyId)
                .onSuccess { _actionMessage.value = "Story removed." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete story." }
        }
    }

    fun replyToStory(story: UserStory, replyText: String, onDone: (conversationId: String?) -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val clean = replyText.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val peer = _peerProfiles.value[story.authorUid]
                ?: chatRepository.getUsersByIds(listOf(story.authorUid)).getOrNull()?.get(story.authorUid)
                ?: UserProfile(
                    uid = story.authorUid,
                    username = story.authorUsername,
                    usernameLower = story.authorUsername.lowercase(),
                    displayName = story.authorName,
                    photoUrl = story.authorPhotoUrl
                )
            val convId = chatRepository.getOrCreateDirectConversation(current, peer).getOrElse { err ->
                _actionMessage.value = err.localizedMessage ?: "Unable to reply to story."
                onDone(null)
                return@launch
            }
            val conv = withTimeoutOrNull(4000L) {
                chatRepository.observeConversation(convId).first { it != null }
            }
            if (conv != null) {
                val contextHint = if (story.caption.isNotBlank()) " (${story.caption.take(40)})" else ""
                chatRepository.sendMessage(
                    conversation = conv,
                    sender = current,
                    type = MessageType.TEXT,
                    text = "Replied to your story$contextHint: $clean"
                ).onSuccess {
                    _actionMessage.value = "Reply sent to ${peer.displayName}"
                    onDone(convId)
                }.onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Reply failed."
                    onDone(null)
                }
            } else {
                onDone(null)
            }
        }
    }

    fun startCallWithPeer(
        conversationId: String,
        peer: UserProfile,
        callType: CallType,
        onCallStarted: (callId: String) -> Unit,
    ) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = callRepository ?: return
        viewModelScope.launch {
            repo.startCall(
                conversationId = conversationId,
                caller = current,
                callee = peer,
                callType = callType
            ).onSuccess { callId ->
                onCallStarted(callId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to place call."
            }
        }
    }

    fun startCallFromProfile(
        peer: UserProfile,
        callType: CallType,
        onCallStarted: (callId: String) -> Unit,
    ) {
        viewModelScope.launch {
            openDirectChat(peer)
                .onSuccess { convId ->
                    startCallWithPeer(convId, peer, callType, onCallStarted)
                }
                .onFailure { err ->
                    _actionMessage.value = err.localizedMessage ?: "Unable to connect call."
                }
        }
    }

    fun startGroupCall(
        conversation: Conversation,
        callType: CallType,
        onCallStarted: (callId: String) -> Unit,
    ) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = callRepository ?: return
        viewModelScope.launch {
            repo.startGroupCall(
                conversationId = conversation.id,
                groupTitle = conversation.title.ifBlank { "Group Call" },
                groupPhotoUrl = conversation.photoUrl,
                caller = current,
                participantUids = conversation.participantUids,
                callType = callType,
            ).onSuccess { callId ->
                onCallStarted(callId)
            }.onFailure { err ->
                _actionMessage.value = err.localizedMessage ?: "Failed to start group call."
            }
        }
    }

    fun toggleConversationPinned(conversation: Conversation) {
        viewModelScope.launch {
            chatRepository.toggleConversationPinned(conversation)
                .onSuccess { nowPinned ->
                    _actionMessage.value = if (nowPinned) "Chat pinned to top." else "Chat unpinned."
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Could not update pin state."
                }
        }
    }

    fun toggleConversationMuted(conversation: Conversation) {
        viewModelScope.launch {
            chatRepository.toggleConversationMuted(conversation)
                .onSuccess { nowMuted ->
                    _actionMessage.value = if (nowMuted) "Notifications muted for chat." else "Notifications unmuted."
                }
                .onFailure {
                    _actionMessage.value = it.localizedMessage ?: "Could not update mute state."
                }
        }
    }

    fun acceptIncomingCall(callId: String, onAccepted: () -> Unit) {
        val repo = callRepository ?: return
        viewModelScope.launch {
            repo.answerCall(callId)
                .onSuccess { onAccepted() }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to answer call." }
        }
    }

    fun declineIncomingCall(callId: String) {
        val repo = callRepository ?: return
        viewModelScope.launch {
            repo.declineCall(callId)
        }
    }

    fun logCallSummary(conversationId: String, summary: String) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        if (conversationId.isBlank() || summary.isBlank()) return
        viewModelScope.launch {
            val conv = (rawConversations.value as? UiState.Success)?.data
                ?.firstOrNull { it.id == conversationId }
                ?: withTimeoutOrNull(3000L) {
                    chatRepository.observeConversation(conversationId).first { it != null }
                }
            if (conv != null) {
                chatRepository.sendMessage(
                    conversation = conv,
                    sender = current,
                    type = MessageType.SYSTEM,
                    text = summary
                )
            }
        }
    }

    fun createFeedPost(
        context: Context,
        category: String,
        text: String,
        photoUris: List<Uri>,
        onDone: () -> Unit,
    ) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = socialRepository ?: return
        if (_isPublishingPost.value) return
        viewModelScope.launch {
            _isPublishingPost.value = true
            try {
                val uploadedUrls = mutableListOf<String>()
                for (uri in photoUris.take(4)) {
                    storageRepository.uploadFile(
                        context = context,
                        uri = uri,
                        storagePath = "posts/$currentUserId",
                        category = MediaCategory.GALLERY,
                        fallbackMime = "image/jpeg"
                    ).collect { state ->
                        if (state is UploadState.Success) {
                            uploadedUrls.add(state.downloadUrl)
                        } else if (state is UploadState.Error) {
                            throw IllegalStateException(state.message)
                        }
                    }
                }
                repo.createPost(current, category, text, uploadedUrls)
                    .onSuccess {
                        _actionMessage.value = "Post published!"
                        onDone()
                    }
                    .onFailure { err ->
                        _actionMessage.value = err.localizedMessage ?: "Failed to publish post."
                    }
            } catch (e: Exception) {
                _actionMessage.value = e.localizedMessage ?: "Failed to upload photos."
            } finally {
                _isPublishingPost.value = false
            }
        }
    }

    fun togglePostLike(post: FeedPost) {
        val repo = socialRepository ?: return
        viewModelScope.launch {
            repo.togglePostLike(post).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update like."
            }
        }
    }

    fun deleteFeedPost(postId: String) {
        val repo = socialRepository ?: return
        viewModelScope.launch {
            repo.deletePost(postId)
                .onSuccess { _actionMessage.value = "Post removed." }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Failed to delete post." }
        }
    }

    fun observePostComments(postId: String): Flow<List<PostComment>> =
        socialRepository?.observePostComments(postId) ?: flowOf(emptyList())

    fun addPostComment(
        post: FeedPost,
        text: String,
        parentCommentId: String? = null,
        replyToAuthorName: String? = null,
        onDone: () -> Unit,
    ) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = socialRepository ?: return
        viewModelScope.launch {
            repo.addPostComment(post, current, text, parentCommentId, replyToAuthorName)
                .onSuccess { onDone() }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Comment failed." }
        }
    }

    fun toggleCommentUpvote(postId: String, comment: PostComment) {
        val repo = socialRepository ?: return
        viewModelScope.launch {
            repo.toggleCommentUpvote(postId, comment).onFailure {
                _actionMessage.value = it.localizedMessage ?: "Failed to update vote."
            }
        }
    }

    fun toggleLikeUser(targetUser: UserProfile) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = socialRepository ?: return
        val currentlyLiked = likedByMeUids.value.contains(targetUser.uid)
        viewModelScope.launch {
            repo.toggleUserLike(current, targetUser, currentlyLiked)
                .onSuccess { nowLiked ->
                    val likedBack = userLikes.value.any { it.fromUid == targetUser.uid && it.toUid == currentUserId }
                    _actionMessage.value = when {
                        nowLiked && likedBack -> "It's a match with ${targetUser.displayName}!"
                        nowLiked -> "Liked ${targetUser.displayName}"
                        else -> "Like removed"
                    }
                }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Action failed." }
        }
    }

    fun downloadImage(context: Context, url: String, fileName: String) {
        viewModelScope.launch {
            storageRepository.saveMediaToDownloads(context, url, fileName, "image/jpeg")
                .onSuccess { _actionMessage.value = it }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Download failed." }
        }
    }

    fun showActionMessage(message: String) {
        _actionMessage.value = message
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    private companion object {
        const val TAG = "MainViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
