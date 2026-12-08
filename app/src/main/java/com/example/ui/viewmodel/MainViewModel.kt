package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.PrivateUserSettings
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.MediaCategory
import com.example.data.repository.StorageRepository
import com.example.data.repository.UploadState
import com.example.notifications.MessageNotificationTracker
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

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
                    _actionMessage.value = "None of your contacts have registered a SiamChat profile yet."
                }
            }
        }
    }

    suspend fun saveProfile(
        username: String,
        displayName: String,
        bio: String,
        photoUrl: String?,
    ): Result<Unit> = authRepository.saveUserProfile(username, displayName, bio, photoUrl)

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
