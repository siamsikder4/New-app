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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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

    val activeStories: StateFlow<List<UserStory>> =
        (storyRepository?.observeActiveStories() ?: flowOf(emptyList()))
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

    val feedPosts: StateFlow<List<FeedPost>> =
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
        if (appContext != null) {
            viewModelScope.launch {
                var initializedBaseline = false
                combine(
                    rawConversations,
                    privateSettings,
                    _appPreferences,
                    _peerProfiles
                ) { convState, settings, prefs, peers ->
                    listOf(convState, settings, prefs, peers)
                }.collect { values ->
                    @Suppress("UNCHECKED_CAST")
                    val convState = values[0] as UiState<List<Conversation>>
                    val settings = values[1] as? PrivateUserSettings
                    val prefs = values[2] as AppPreferences
                    @Suppress("UNCHECKED_CAST")
                    val peers = values[3] as Map<String, UserProfile>

                    if (convState !is UiState.Success) return@collect
                    val list = convState.data
                    if (!initializedBaseline) {
                        initializedBaseline = true
                        list.forEach { conv ->
                            val ts = conv.lastMessageAt?.toDate()?.time
                                ?: conv.updatedAt?.toDate()?.time
                                ?: 0L
                            if (ts > 0L) {
                                MessageNotificationTracker.markConversationSeen(appContext, conv.id, ts)
                            }
                        }
                        return@collect
                    }

                    val blocked = settings?.blockedUids?.toSet() ?: emptySet()
                    val allowDirect = settings?.notifyDirect ?: true
                    val allowGroup = settings?.notifyGroup ?: true

                    list.forEach { conv ->
                        val unread = conv.unreadCountFor(currentUserId)
                        val senderId = conv.lastMessageSenderId
                        if (unread <= 0 || senderId.isBlank() || senderId == currentUserId) return@forEach
                        if (blocked.contains(senderId)) return@forEach

                        val isGroup = conv.conversationType == ConversationType.GROUP
                        if ((isGroup && !allowGroup) || (!isGroup && !allowDirect)) return@forEach

                        val ts = conv.lastMessageAt?.toDate()?.time
                            ?: conv.updatedAt?.toDate()?.time
                            ?: return@forEach

                        if (!MessageNotificationTracker.shouldNotifyAndMark(appContext, conv.id, ts)) {
                            return@forEach
                        }

                        if (MessageNotificationTracker.isCurrentlyViewing(conv.id)) {
                            return@forEach
                        }

                        val senderProfile = peers[senderId]
                        val senderName = senderProfile?.displayName?.ifBlank { senderProfile.username }
                            ?: "New message"
                        val title = if (isGroup) conv.title.ifBlank { "Group Chat" } else senderName
                        val previewText = conv.lastMessageText.ifBlank { "Sent a message" }
                        val body = if (isGroup && !senderProfile?.displayName.isNullOrBlank()) {
                            "${senderProfile?.displayName}: $previewText"
                        } else {
                            previewText
                        }

                        MessageNotificationTracker.showMessageNotification(
                            context = appContext,
                            conversationId = conv.id,
                            title = title,
                            body = body,
                            isGroup = isGroup,
                            prefs = prefs,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            authRepository.setOnlinePresence(_appPreferences.value.showOnlineStatus)
            syncFcmToken()
        }
        searchUsers("")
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
            val effective = online && _appPreferences.value.showOnlineStatus
            authRepository.setOnlinePresence(effective)
        }
    }

    fun updateChatSearchQuery(query: String) {
        _chatSearchQuery.value = query
    }

    fun updateChatFilter(filter: ChatFilter) {
        _selectedFilter.value = filter
    }

    fun searchUsers(query: String) {
        _userSearchQuery.value = query
        viewModelScope.launch {
            _discoveredUsers.value = UiState.Loading
            chatRepository.searchUsers(query, currentUserId)
                .onSuccess { list ->
                    _discoveredUsers.value = UiState.Success(list)
                }
                .onFailure { error ->
                    _discoveredUsers.value = UiState.Error(error.localizedMessage ?: "Search failed")
                }
        }
    }

    fun matchContactsWithRegisteredUsers(context: Context) {
        viewModelScope.launch {
            val contactTerms = withContext(Dispatchers.IO) {
                val terms = mutableSetOf<String>()
                context.contentResolver.query(
                    ContactsContract.Contacts.CONTENT_URI,
                    arrayOf(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME_PRIMARY)
                    while (cursor.moveToNext() && terms.size < 100) {
                        val name = if (idx >= 0) cursor.getString(idx) else null
                        if (!name.isNullOrBlank()) {
                            terms.add(name.trim().lowercase())
                        }
                    }
                }
                terms
            }
            if (contactTerms.isEmpty()) {
                _actionMessage.value = "No contacts found on this device."
                return@launch
            }
            chatRepository.searchUsers("", currentUserId).onSuccess { registered ->
                val matches = registered.filter { user ->
                    val dn = user.displayName.lowercase()
                    val un = user.usernameLower
                    contactTerms.any { term -> term.contains(un) || dn.contains(term) || term.contains(dn) }
                }
                _contactMatches.value = matches
                if (matches.isEmpty()) {
                    _actionMessage.value = "None of your contacts have registered a SHONGI profile yet."
                }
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
                        repo.publishImageStory(current, state.downloadUrl, caption)
                            .onSuccess {
                                _actionMessage.value = "Story shared!"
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

    fun publishTextStory(text: String, gradientIndex: Int, onComplete: () -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = storyRepository ?: return
        if (_isPublishingStory.value) return
        viewModelScope.launch {
            _isPublishingStory.value = true
            repo.publishTextStory(current, text, gradientIndex)
                .onSuccess {
                    _actionMessage.value = "Story shared!"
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

    fun addPostComment(post: FeedPost, text: String, onDone: () -> Unit) {
        val current = (currentUserProfile.value as? UiState.Success)?.data ?: return
        val repo = socialRepository ?: return
        viewModelScope.launch {
            repo.addPostComment(post, current, text)
                .onSuccess { onDone() }
                .onFailure { _actionMessage.value = it.localizedMessage ?: "Comment failed." }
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
