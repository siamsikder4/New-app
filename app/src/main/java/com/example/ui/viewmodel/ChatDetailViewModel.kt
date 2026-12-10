package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.unwrapFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.MessageType
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.AuthRepository
import com.example.data.repository.ChatRepository
import com.example.data.repository.MediaCategory
import com.example.data.repository.StorageRepository
import com.example.data.repository.UploadState
import com.example.media.ShongiSoundPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

data class PaginatedMessagesState(
    val visibleMessages: List<ChatMessage> = emptyList(),
    val hasOlderMessages: Boolean = false,
    val totalCount: Int = 0,
    val searchMatchIds: List<String> = emptyList(),
)

class ChatDetailViewModel(
    private val chatRepository: ChatRepository,
    private val authRepository: AuthRepository,
    private val storageRepository: StorageRepository,
    val conversationId: String,
    val currentUserId: String,
    private val preferencesRepository: ThemePreferencesRepository? = null,
    private val appContext: Context? = null,
) : ViewModel() {

    val conversation: StateFlow<UiState<Conversation?>> =
        chatRepository.observeConversation(conversationId)
            .map<Conversation?, UiState<Conversation?>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing conversation", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load conversation"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val userConversations: StateFlow<List<Conversation>> =
        chatRepository.observeConversations(currentUserId)
            .catch { error ->
                unwrapFirestoreError(error)
                emit(emptyList())
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = emptyList()
            )

    private val allMessages: StateFlow<UiState<List<ChatMessage>>> =
        chatRepository.observeMessages(conversationId, currentUserId)
            .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
            .catch { error ->
                val root = unwrapFirestoreError(error)
                Log.w(TAG, "Error observing messages", root)
                emit(UiState.Error(root.localizedMessage ?: "Failed to load messages"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _pageLimit = MutableStateFlow(PAGE_SIZE)
    private val _inChatSearchQuery = MutableStateFlow("")
    val inChatSearchQuery: StateFlow<String> = _inChatSearchQuery.asStateFlow()

    val messagesState: StateFlow<UiState<PaginatedMessagesState>> = combine(
        allMessages,
        _pageLimit,
        _inChatSearchQuery,
    ) { msgState, limit, search ->
        when (msgState) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> msgState
            is UiState.Success -> {
                val q = search.trim().lowercase()
                val fullList = msgState.data
                val matchIds = if (q.isEmpty()) {
                    emptyList()
                } else {
                    fullList.filter {
                        !it.deleted &&
                            (!it.secret || it.isRevealedFor(currentUserId)) &&
                            (it.text.lowercase().contains(q) || (it.mediaName?.lowercase()?.contains(q) == true))
                    }.map { it.id }
                }
                val total = fullList.size
                val visible = if (total > limit) fullList.takeLast(limit) else fullList
                UiState.Success(
                    PaginatedMessagesState(
                        visibleMessages = visible,
                        hasOlderMessages = total > limit,
                        totalCount = total,
                        searchMatchIds = matchIds,
                    )
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private val _memberProfiles = MutableStateFlow<Map<String, UserProfile>>(emptyMap())
    val memberProfiles: StateFlow<Map<String, UserProfile>> = _memberProfiles.asStateFlow()

    private val _replyingTo = MutableStateFlow<ChatMessage?>(null)
    val replyingTo: StateFlow<ChatMessage?> = _replyingTo.asStateFlow()

    private val _editingMessage = MutableStateFlow<ChatMessage?>(null)
    val editingMessage: StateFlow<ChatMessage?> = _editingMessage.asStateFlow()

    private val _uploadState = MutableStateFlow<UploadState?>(null)
    val uploadState: StateFlow<UploadState?> = _uploadState.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val _appPreferences = MutableStateFlow(AppPreferences())
    private var lastTypingSentAtMs: Long = 0L
    private var typingClearJob: Job? = null

    init {
        viewModelScope.launch {
            preferencesRepository?.preferences?.collect { prefs ->
                _appPreferences.value = prefs
            }
        }
        viewModelScope.launch {
            conversation.collect { convState ->
                if (convState is UiState.Success && convState.data != null) {
                    val uids = convState.data.participantUids
                    chatRepository.getUsersByIds(uids).onSuccess { map ->
                        _memberProfiles.value = map
                    }
                }
            }
        }
        viewModelScope.launch {
            combine(conversation, allMessages, _appPreferences) { convState, msgState, prefs ->
                Triple(convState, msgState, prefs)
            }.collect { (convState, msgState, prefs) ->
                val conv = (convState as? UiState.Success)?.data ?: return@collect
                val msgs = (msgState as? UiState.Success)?.data ?: return@collect
                val unread = msgs.filter { !it.readBy.contains(currentUserId) }
                if (conv.unreadCountFor(currentUserId) > 0 || (prefs.readReceiptsEnabled && unread.isNotEmpty())) {
                    chatRepository.markConversationRead(conv, unread, sendReadReceipts = prefs.readReceiptsEnabled)
                }
            }
        }
        viewModelScope.launch {
            var initialized = false
            val seenMessageIds = mutableSetOf<String>()
            allMessages.collect { msgState ->
                if (msgState is UiState.Success) {
                    val msgs = msgState.data
                    if (!initialized) {
                        msgs.forEach { seenMessageIds.add(it.id) }
                        initialized = true
                    } else {
                        val hasNewPeerMsg = msgs.any {
                            !seenMessageIds.contains(it.id) &&
                                it.senderId != currentUserId &&
                                !it.deleted &&
                                it.messageType != MessageType.SYSTEM
                        }
                        msgs.forEach { seenMessageIds.add(it.id) }
                        val ctx = appContext
                        if (hasNewPeerMsg && ctx != null && _appPreferences.value.notificationSoundEnabled) {
                            ShongiSoundPlayer.playMessageChime(ctx)
                        }
                    }
                }
            }
        }
    }

    fun onComposerTextChanged(text: String) {
        if (_editingMessage.value != null) return
        val isNonBlank = text.isNotBlank()
        typingClearJob?.cancel()
        if (!isNonBlank) {
            if (lastTypingSentAtMs != 0L) {
                lastTypingSentAtMs = 0L
                viewModelScope.launch {
                    chatRepository.setTypingStatus(conversationId, false)
                }
            }
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastTypingSentAtMs >= 2500L) {
            lastTypingSentAtMs = now
            viewModelScope.launch {
                chatRepository.setTypingStatus(conversationId, true)
            }
        }
        typingClearJob = viewModelScope.launch {
            delay(3200L)
            lastTypingSentAtMs = 0L
            chatRepository.setTypingStatus(conversationId, false)
        }
    }

    fun loadOlderMessages() {
        _pageLimit.value += PAGE_SIZE
    }

    fun ensureMessageLoaded(messageId: String) {
        val full = (allMessages.value as? UiState.Success)?.data ?: return
        val idx = full.indexOfFirst { it.id == messageId }
        if (idx < 0) return
        val requiredLimit = full.size - idx
        if (requiredLimit > _pageLimit.value) {
            _pageLimit.value = requiredLimit + 5
        }
    }

    fun updateSearchQuery(query: String) {
        _inChatSearchQuery.value = query
    }

    fun setReplyingTo(message: ChatMessage?) {
        _editingMessage.value = null
        _replyingTo.value = message
    }

    fun setEditingMessage(message: ChatMessage?) {
        _replyingTo.value = null
        _editingMessage.value = message
    }

    private suspend fun resolveConversationOrNotify(): Conversation? {
        val state = if (conversation.value is UiState.Loading) {
            withTimeoutOrNull(5000L) {
                conversation.filter { it !is UiState.Loading }.first()
            } ?: conversation.value
        } else {
            conversation.value
        }
        return when (state) {
            is UiState.Success -> {
                if (state.data == null) {
                    _statusMessage.value = "Conversation not found. Go back and open the chat again."
                }
                state.data
            }
            is UiState.Error -> {
                _statusMessage.value = state.message
                null
            }
            is UiState.Loading -> {
                _statusMessage.value = "Conversation is still syncing. Please try again."
                null
            }
        }
    }

    fun sendTextOrSaveEdit(
        text: String,
        sender: UserProfile,
        secret: Boolean = false,
        onSendFailed: (String) -> Unit = {},
    ) {
        if (text.trim().isEmpty()) return
        val editing = _editingMessage.value
        if (editing != null) {
            viewModelScope.launch {
                chatRepository.editMessage(conversationId, editing.id, text)
                    .onSuccess { _editingMessage.value = null }
                    .onFailure {
                        _statusMessage.value = it.localizedMessage ?: "Failed to edit message"
                        onSendFailed(text)
                    }
            }
            return
        }

        val reply = _replyingTo.value
        typingClearJob?.cancel()
        lastTypingSentAtMs = 0L
        viewModelScope.launch {
            val conv = resolveConversationOrNotify()
            if (conv == null) {
                onSendFailed(text)
                return@launch
            }
            chatRepository.sendMessage(
                conversation = conv,
                sender = sender,
                type = MessageType.TEXT,
                text = text,
                replyTo = reply,
                secret = secret,
            ).onSuccess {
                _replyingTo.value = null
            }.onFailure {
                _statusMessage.value = it.localizedMessage ?: "Failed to send message"
                onSendFailed(text)
            }
        }
    }

    fun sendMediaMessage(
        context: Context,
        uri: Uri,
        messageType: MessageType,
        caption: String,
        sender: UserProfile,
        audioDurationMs: Long? = null,
        secret: Boolean = false,
    ) {
        val category = when (messageType) {
            MessageType.IMAGE -> MediaCategory.IMAGE
            MessageType.VIDEO -> MediaCategory.VIDEO
            MessageType.DOCUMENT -> MediaCategory.DOCUMENT
            MessageType.AUDIO -> MediaCategory.AUDIO
            else -> MediaCategory.DOCUMENT
        }
        val fallbackMime = when (messageType) {
            MessageType.IMAGE -> "image/jpeg"
            MessageType.VIDEO -> "video/mp4"
            MessageType.AUDIO -> "audio/mp4"
            else -> "application/octet-stream"
        }
        val reply = _replyingTo.value

        viewModelScope.launch {
            val conv = resolveConversationOrNotify() ?: return@launch
            storageRepository.uploadFile(
                context = context,
                uri = uri,
                storagePath = "conversations/$conversationId/${category.folderName}",
                category = category,
                fallbackMime = fallbackMime,
                participantUids = conv.participantUids,
                highQualityImages = _appPreferences.value.highQualityMedia,
            ).collect { state ->
                _uploadState.value = state
                when (state) {
                    is UploadState.Success -> {
                        chatRepository.sendMessage(
                            conversation = conv,
                            sender = sender,
                            type = messageType,
                            text = caption,
                            mediaUrl = state.downloadUrl,
                            mediaName = state.fileName,
                            mediaSize = state.fileSize,
                            mediaMimeType = state.mimeType,
                            audioDurationMs = audioDurationMs,
                            replyTo = reply,
                            secret = secret,
                        ).onSuccess {
                            _replyingTo.value = null
                        }.onFailure {
                            _statusMessage.value = it.localizedMessage ?: "Failed to send media message"
                        }
                        _uploadState.value = null
                    }
                    is UploadState.Error -> {
                        _statusMessage.value = state.message
                        _uploadState.value = null
                    }
                    is UploadState.Progress -> Unit
                }
            }
        }
    }

    fun deleteMessage(messageId: String) {
        viewModelScope.launch {
            chatRepository.deleteMessage(conversationId, messageId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to delete message" }
        }
    }

    fun deleteMessages(messageIds: List<String>) {
        if (messageIds.isEmpty()) return
        viewModelScope.launch {
            messageIds.forEach { id ->
                chatRepository.deleteMessage(conversationId, id)
            }
        }
    }

    fun revealSecretMessage(messageId: String) {
        viewModelScope.launch {
            chatRepository.revealSecretMessage(conversationId, messageId)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to reveal message" }
        }
    }

    fun pinMessage(message: ChatMessage?) {
        viewModelScope.launch {
            chatRepository.pinMessage(conversationId, message)
                .onSuccess {
                    _statusMessage.value = if (message == null) "Message unpinned." else "Message pinned to chat."
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update pinned message" }
        }
    }

    fun forwardMessages(
        targetConversations: List<Conversation>,
        messages: List<ChatMessage>,
        sender: UserProfile,
        onDone: (Int) -> Unit = {},
    ) {
        if (targetConversations.isEmpty() || messages.isEmpty()) return
        viewModelScope.launch {
            chatRepository.forwardMessages(targetConversations, messages, sender)
                .onSuccess { count ->
                    _statusMessage.value = if (count > 0) "Forwarded $count message(s)." else "Nothing to forward."
                    onDone(count)
                }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Forward failed" }
        }
    }

    fun toggleMessageReaction(message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            chatRepository.toggleMessageReaction(conversationId, message, emoji)
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to react to message" }
        }
    }

    fun downloadAttachment(context: Context, message: ChatMessage) {
        val url = message.mediaUrl ?: return
        val name = message.mediaName ?: "siamchat_media_${message.id}"
        viewModelScope.launch {
            _statusMessage.value = "Saving $name..."
            storageRepository.saveMediaToDownloads(context, url, name, message.mediaMimeType)
                .onSuccess { msg -> _statusMessage.value = msg }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Download failed" }
        }
    }

    fun showStatusMessage(message: String) {
        _statusMessage.value = message
    }

    fun updateGroupDetails(context: Context, newTitle: String, newImageUri: Uri?) {
        val conv = (conversation.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            if (newImageUri != null) {
                storageRepository.uploadFile(
                    context = context,
                    uri = newImageUri,
                    storagePath = "groups/${conv.id}",
                    category = MediaCategory.GROUP_AVATAR,
                    fallbackMime = "image/jpeg"
                ).collect { state ->
                    _uploadState.value = state
                    if (state is UploadState.Success) {
                        chatRepository.updateGroupDetails(conv.id, newTitle, state.downloadUrl)
                            .onSuccess { _statusMessage.value = "Group updated." }
                            .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
                        _uploadState.value = null
                    } else if (state is UploadState.Error) {
                        _statusMessage.value = state.message
                        _uploadState.value = null
                    }
                }
            } else {
                chatRepository.updateGroupDetails(conv.id, newTitle, conv.photoUrl)
                    .onSuccess { _statusMessage.value = "Group updated." }
                    .onFailure { _statusMessage.value = it.localizedMessage ?: "Update failed" }
            }
        }
    }

    fun addMember(user: UserProfile) {
        val conv = (conversation.value as? UiState.Success)?.data ?: return
        if (conv.participantUids.contains(user.uid)) return
        viewModelScope.launch {
            val updatedMembers = conv.participantUids + user.uid
            chatRepository.updateGroupMembers(
                conversation = conv,
                newParticipantUids = updatedMembers,
                newAdminUids = conv.adminUids,
                systemNote = "${user.displayName.ifBlank { user.username }} joined the group"
            ).onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to add member" }
        }
    }

    fun removeMember(targetUid: String) {
        val conv = (conversation.value as? UiState.Success)?.data ?: return
        if (targetUid == conv.createdBy) {
            _statusMessage.value = "Group creator cannot be removed."
            return
        }
        viewModelScope.launch {
            val updatedMembers = conv.participantUids.filter { it != targetUid }
            val updatedAdmins = conv.adminUids.filter { it != targetUid }
            chatRepository.updateGroupMembers(
                conversation = conv,
                newParticipantUids = updatedMembers,
                newAdminUids = updatedAdmins,
                systemNote = "A member was removed"
            ).onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to remove member" }
        }
    }

    fun toggleAdminRole(targetUid: String) {
        val conv = (conversation.value as? UiState.Success)?.data ?: return
        if (targetUid == conv.createdBy) {
            _statusMessage.value = "Group creator remains an admin."
            return
        }
        viewModelScope.launch {
            val updatedAdmins = if (conv.adminUids.contains(targetUid)) {
                conv.adminUids.filter { it != targetUid }
            } else {
                conv.adminUids + targetUid
            }
            chatRepository.updateGroupMembers(
                conversation = conv,
                newParticipantUids = conv.participantUids,
                newAdminUids = updatedAdmins,
                systemNote = "Group admin roles updated"
            ).onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to update admin role" }
        }
    }

    suspend fun leaveGroup(): Result<Unit> {
        val conv = (conversation.value as? UiState.Success)?.data
            ?: return Result.failure(IllegalStateException("Conversation not loaded"))
        return chatRepository.leaveGroup(conv)
    }

    fun reportMessageOrUser(reportedUid: String, messageId: String?, reason: String, details: String) {
        viewModelScope.launch {
            authRepository.submitReport(reportedUid, conversationId, messageId, reason, details)
                .onSuccess { _statusMessage.value = "Report submitted." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to report" }
        }
    }

    fun blockUser(targetUid: String) {
        viewModelScope.launch {
            authRepository.blockUser(targetUid)
                .onSuccess { _statusMessage.value = "User blocked." }
                .onFailure { _statusMessage.value = it.localizedMessage ?: "Failed to block user" }
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    override fun onCleared() {
        typingClearJob?.cancel()
        if (lastTypingSentAtMs != 0L) {
            lastTypingSentAtMs = 0L
            CoroutineScope(NonCancellable + Dispatchers.IO).launch {
                chatRepository.setTypingStatus(conversationId, false)
            }
        }
        super.onCleared()
    }

    private companion object {
        const val TAG = "ChatDetailVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val PAGE_SIZE = 30
    }
}
