package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.MessageType
import com.example.data.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class ChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    fun observeConversations(uid: String): Flow<List<Conversation>> =
        db.collection("conversations")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareByDescending<Conversation> { it.isPinnedBy(uid) }
                            .thenByDescending { conv ->
                                conv.lastMessageAt ?: conv.updatedAt ?: conv.createdAt ?: Timestamp(0, 0)
                            }
                    )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "conversations")
                throw error
            }

    fun observeConversation(conversationId: String): Flow<Conversation?> =
        db.collection("conversations").document(conversationId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "conversations/$conversationId")
                throw error
            }

    fun observeMessages(conversationId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("conversations").document(conversationId).collection("messages")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { msg -> msg.createdAt ?: Timestamp.now() }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "conversations/$conversationId/messages")
                throw error
            }

    fun observeUserProfile(uid: String): Flow<UserProfile?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "users/$uid")
                throw error
            }

    suspend fun getUsersByIds(uids: List<String>): Result<Map<String, UserProfile>> {
        if (uids.isEmpty()) return Result.success(emptyMap())
        return try {
            val result = mutableMapOf<String, UserProfile>()
            uids.distinct().forEach { uid ->
                val snap = db.collection("users").document(uid).get().await()
                val profile = snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (profile != null) {
                    result[uid] = profile
                }
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users")
            Result.failure(e)
        }
    }

    suspend fun searchUsers(query: String, excludeUid: String): Result<List<UserProfile>> {
        val clean = query.trim().removePrefix("@").lowercase()
        if (clean.length < 2) {
            return Result.success(emptyList())
        }
        return try {
            val snap = db.collection("users")
                .whereGreaterThanOrEqualTo("usernameLower", clean)
                .whereLessThanOrEqualTo("usernameLower", "$clean\uf8ff")
                .limit(25)
                .get()
                .await()
            val users = snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .filter { it.uid != excludeUid }
                .sortedBy { it.usernameLower }
            Result.success(users)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun searchUsersByUsernames(handles: List<String>, excludeUid: String): Result<List<UserProfile>> {
        val normalized = handles
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.length >= 2 }
            .distinct()
            .take(30)
        if (normalized.isEmpty()) return Result.success(emptyList())
        return try {
            val collected = mutableListOf<UserProfile>()
            normalized.chunked(10).forEach { chunk ->
                val snap = db.collection("users")
                    .whereIn("usernameLower", chunk)
                    .get()
                    .await()
                collected += snap.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            Result.success(
                collected
                    .distinctBy { it.uid }
                    .filter { it.uid != excludeUid }
                    .sortedBy { it.usernameLower }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "users")
            Result.failure(e)
        }
    }

    suspend fun setTypingStatus(conversationId: String, isTyping: Boolean) {
        val uid = auth.currentUser?.uid ?: return
        if (conversationId.isBlank()) return
        runCatching {
            val value: Any = if (isTyping) FieldValue.serverTimestamp() else FieldValue.delete()
            db.collection("conversations")
                .document(conversationId)
                .update(
                    mapOf(
                        "typingAt.$uid" to value,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                .await()
        }
    }

    suspend fun getOrCreateDirectConversation(
        currentUser: UserProfile,
        peerUser: UserProfile,
    ): Result<String> {
        return try {
            val uid = requireUserId()
            if (peerUser.uid.isBlank() || peerUser.uid == uid) {
                return Result.failure(IllegalArgumentException("Cannot message yourself."))
            }
            val sorted = listOf(uid, peerUser.uid).sorted()
            val conversationId = "dm_${sorted[0]}_${sorted[1]}"
            val docRef = db.collection("conversations").document(conversationId)

            val snap = docRef.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "type" to ConversationType.DIRECT.name,
                    "title" to "",
                    "createdBy" to uid,
                    "participantUids" to sorted,
                    "adminUids" to listOf(uid),
                    "lastMessageText" to "",
                    "lastMessageType" to MessageType.TEXT.name,
                    "lastMessageSenderId" to "",
                    "unreadCounts" to mapOf(sorted[0] to 0L, sorted[1] to 0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
            }
            Result.success(conversationId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun createGroupConversation(
        creator: UserProfile,
        title: String,
        memberUids: List<String>,
        photoUrl: String? = null,
    ): Result<String> {
        val uid = requireUserId()
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty() || trimmedTitle.length > 80) {
            return Result.failure(IllegalArgumentException("Group name must be 1 to 80 characters."))
        }
        val participants = (memberUids + uid).distinct()
        if (participants.size < 2 || participants.size > 100) {
            return Result.failure(IllegalArgumentException("Select between 1 and 99 members."))
        }

        val docRef = db.collection("conversations").document()
        return try {
            val unreadMap = participants.associateWith { 0L }
            val payload = mutableMapOf<String, Any>(
                "type" to ConversationType.GROUP.name,
                "title" to trimmedTitle,
                "createdBy" to uid,
                "participantUids" to participants,
                "adminUids" to listOf(uid),
                "lastMessageText" to "${creator.displayName.ifBlank { creator.username }} created the group",
                "lastMessageType" to MessageType.SYSTEM.name,
                "lastMessageSenderId" to uid,
                "lastMessageAt" to FieldValue.serverTimestamp(),
                "unreadCounts" to unreadMap,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!photoUrl.isNullOrBlank()) {
                payload["photoUrl"] = photoUrl
            }
            docRef.set(payload).await()

            // Create initial system message
            val sysMsgRef = docRef.collection("messages").document()
            sysMsgRef.set(
                mapOf(
                    "participantUids" to participants,
                    "senderId" to uid,
                    "senderName" to creator.displayName.ifBlank { creator.username },
                    "type" to MessageType.SYSTEM.name,
                    "text" to "Created group \"$trimmedTitle\"",
                    "readBy" to listOf(uid),
                    "edited" to false,
                    "deleted" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendMessage(
        conversation: Conversation,
        sender: UserProfile,
        type: MessageType,
        text: String,
        mediaUrl: String? = null,
        mediaName: String? = null,
        mediaSize: Long? = null,
        mediaMimeType: String? = null,
        audioDurationMs: Long? = null,
        replyTo: ChatMessage? = null,
        secret: Boolean = false,
        forwarded: Boolean = false,
    ): Result<Unit> {
        var targetPath = "conversations/${conversation.id}/messages"
        return try {
            val uid = requireUserId()
            if (conversation.id.isBlank()) {
                return Result.failure(IllegalArgumentException("Conversation is not ready yet."))
            }
            val trimmedText = text.trim()
            if (type == MessageType.TEXT && (trimmedText.isEmpty() || trimmedText.length > 4000)) {
                return Result.failure(IllegalArgumentException("Message must be 1 to 4000 characters."))
            }
            val convRef = db.collection("conversations").document(conversation.id)
            val msgRef = convRef.collection("messages").document()
            targetPath = msgRef.path

            val safeSenderName = sender.displayName.ifBlank { sender.username.ifBlank { "User" } }.take(80)
            val payload = mutableMapOf<String, Any?>(
                "participantUids" to conversation.participantUids,
                "senderId" to uid,
                "senderName" to safeSenderName,
                "senderPhotoUrl" to sender.photoUrl?.takeIf { it.isNotBlank() },
                "type" to type.name,
                "text" to trimmedText,
                "mediaUrl" to mediaUrl?.takeIf { it.isNotBlank() },
                "mediaName" to mediaName?.takeIf { it.isNotBlank() },
                "mediaSize" to mediaSize,
                "mediaMimeType" to mediaMimeType?.takeIf { it.isNotBlank() },
                "audioDurationMs" to audioDurationMs,
                "replyToMessageId" to replyTo?.id?.takeIf { it.isNotBlank() },
                "replyToSenderName" to replyTo?.senderName?.take(80)?.takeIf { it.isNotBlank() },
                "replyToPreview" to replyTo?.let { previewForMessage(it).take(200) }?.takeIf { it.isNotBlank() },
                "readBy" to listOf(uid),
                "reactions" to emptyMap<String, String>(),
                "secret" to secret,
                "revealedBy" to if (secret) listOf(uid) else emptyList<String>(),
                "forwarded" to forwarded,
                "edited" to false,
                "deleted" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>

            msgRef.set(payload).await()

            val preview = if (secret) {
                "Secret message"
            } else {
                when (type) {
                    MessageType.TEXT -> trimmedText.take(120)
                    MessageType.IMAGE -> trimmedText.ifBlank { "Photo" }.take(120)
                    MessageType.VIDEO -> trimmedText.ifBlank { "Video" }.take(120)
                    MessageType.DOCUMENT -> mediaName?.take(120) ?: "Document"
                    MessageType.AUDIO -> "Voice message"
                    MessageType.SYSTEM -> trimmedText.take(120)
                }
            }

            runCatching {
                val convUpdates = mutableMapOf<String, Any>(
                    "lastMessageText" to preview,
                    "lastMessageType" to type.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "unreadCounts.$uid" to 0L,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
                conversation.participantUids.forEach { participantUid ->
                    if (participantUid != uid) {
                        convUpdates["unreadCounts.$participantUid"] = FieldValue.increment(1L)
                    }
                }
                if (conversation.typingAt.containsKey(uid)) {
                    convUpdates["typingAt.$uid"] = FieldValue.delete()
                }
                convRef.update(convUpdates).await()
            }.onFailure {
                // Fallback with fresh snapshot if dot-path map update hit stale/missing field edge case
                runCatching {
                    val freshSnap = convRef.get().await()
                    val participants = (freshSnap.get("participantUids") as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.ifEmpty { conversation.participantUids }
                        ?: conversation.participantUids
                    @Suppress("UNCHECKED_CAST")
                    val existingUnread = (freshSnap.get("unreadCounts") as? Map<String, Any?>).orEmpty()
                    val updatedUnread = mutableMapOf<String, Long>()
                    participants.forEach { participantUid ->
                        updatedUnread[participantUid] = if (participantUid == uid) 0L
                        else ((existingUnread[participantUid] as? Number)?.toLong() ?: 0L) + 1L
                    }
                    convRef.update(
                        mapOf(
                            "lastMessageText" to preview,
                            "lastMessageType" to type.name,
                            "lastMessageSenderId" to uid,
                            "lastMessageAt" to FieldValue.serverTimestamp(),
                            "unreadCounts" to updatedUnread,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, targetPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMessageReaction(
        conversationId: String,
        message: ChatMessage,
        emoji: String,
    ): Result<Unit> {
        val uid = requireUserId()
        if (message.id.isBlank() || message.deleted) return Result.success(Unit)
        val cleanEmoji = emoji.trim().take(16)
        if (cleanEmoji.isEmpty()) return Result.success(Unit)
        val msgRef = db.collection("conversations").document(conversationId)
            .collection("messages").document(message.id)
        return try {
            val updated = message.reactions.toMutableMap()
            if (updated[uid] == cleanEmoji) {
                updated.remove(uid)
            } else {
                updated[uid] = cleanEmoji
            }
            msgRef.update(
                mapOf(
                    "reactions" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun editMessage(
        conversationId: String,
        messageId: String,
        newText: String,
    ): Result<Unit> {
        requireUserId()
        val trimmed = newText.trim()
        if (trimmed.isEmpty() || trimmed.length > 4000) {
            return Result.failure(IllegalArgumentException("Edited message must be 1 to 4000 characters."))
        }
        val msgRef = db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
        return try {
            msgRef.update(
                mapOf(
                    "text" to trimmed,
                    "edited" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMessage(
        conversationId: String,
        messageId: String,
    ): Result<Unit> {
        requireUserId()
        val msgRef = db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
        return try {
            msgRef.update(
                mapOf(
                    "text" to "",
                    "deleted" to true,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun revealSecretMessage(
        conversationId: String,
        messageId: String,
    ): Result<Unit> {
        val uid = requireUserId()
        val msgRef = db.collection("conversations").document(conversationId)
            .collection("messages").document(messageId)
        return try {
            msgRef.update(
                mapOf(
                    "revealedBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, msgRef.path)
            Result.failure(e)
        }
    }

    suspend fun pinMessage(
        conversationId: String,
        message: ChatMessage?,
    ): Result<Unit> {
        requireUserId()
        val convRef = db.collection("conversations").document(conversationId)
        return try {
            val updates = if (message == null) {
                mapOf(
                    "pinnedMessageId" to FieldValue.delete(),
                    "pinnedMessagePreview" to FieldValue.delete(),
                    "pinnedMessageSender" to FieldValue.delete(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            } else {
                mapOf(
                    "pinnedMessageId" to message.id.take(128),
                    "pinnedMessagePreview" to previewForMessage(message).take(200),
                    "pinnedMessageSender" to message.senderName.ifBlank { "Member" }.take(80),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            }
            convRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleConversationPinned(conversation: Conversation): Result<Boolean> {
        val uid = requireUserId()
        val currentlyPinned = conversation.isPinnedBy(uid)
        val updated = if (currentlyPinned) {
            conversation.pinnedBy.filter { it != uid }
        } else {
            (conversation.pinnedBy + uid).distinct()
        }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "pinnedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!currentlyPinned)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleConversationMuted(conversation: Conversation): Result<Boolean> {
        val uid = requireUserId()
        val currentlyMuted = conversation.isMutedBy(uid)
        val updated = if (currentlyMuted) {
            conversation.mutedBy.filter { it != uid }
        } else {
            (conversation.mutedBy + uid).distinct()
        }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "mutedBy" to updated,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(!currentlyMuted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun forwardMessages(
        targetConversations: List<Conversation>,
        messages: List<ChatMessage>,
        sender: UserProfile,
    ): Result<Int> {
        requireUserId()
        var forwardedCount = 0
        return try {
            for (targetConv in targetConversations) {
                for (msg in messages) {
                    if (msg.deleted || msg.messageType == MessageType.SYSTEM) continue
                    val res = sendMessage(
                        conversation = targetConv,
                        sender = sender,
                        type = msg.messageType,
                        text = msg.text,
                        mediaUrl = msg.mediaUrl,
                        mediaName = msg.mediaName,
                        mediaSize = msg.mediaSize,
                        mediaMimeType = msg.mediaMimeType,
                        audioDurationMs = msg.audioDurationMs,
                        replyTo = null,
                        secret = false,
                        forwarded = true,
                    )
                    if (res.isSuccess) forwardedCount++
                }
            }
            Result.success(forwardedCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "conversations")
            Result.failure(e)
        }
    }

    suspend fun markConversationRead(
        conversation: Conversation,
        unreadMessages: List<ChatMessage>,
        sendReadReceipts: Boolean = true,
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            if (conversation.unreadCountFor(uid) > 0) {
                val updatedUnread = conversation.unreadCounts.toMutableMap()
                updatedUnread[uid] = 0L
                convRef.update(
                    mapOf(
                        "unreadCounts" to updatedUnread,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            if (sendReadReceipts) {
                unreadMessages.forEach { msg ->
                    if (!msg.readBy.contains(uid)) {
                        convRef.collection("messages").document(msg.id)
                            .update("readBy", FieldValue.arrayUnion(uid))
                            .await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupDetails(
        conversationId: String,
        newTitle: String,
        newPhotoUrl: String?,
    ): Result<Unit> {
        requireUserId()
        val trimmed = newTitle.trim()
        if (trimmed.isEmpty() || trimmed.length > 80) {
            return Result.failure(IllegalArgumentException("Group title must be 1 to 80 characters."))
        }
        val convRef = db.collection("conversations").document(conversationId)
        return try {
            val updates = mutableMapOf<String, Any>(
                "title" to trimmed,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!newPhotoUrl.isNullOrBlank()) {
                updates["photoUrl"] = newPhotoUrl
            }
            convRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun updateGroupMembers(
        conversation: Conversation,
        newParticipantUids: List<String>,
        newAdminUids: List<String>,
        systemNote: String,
    ): Result<Unit> {
        val uid = requireUserId()
        if (newParticipantUids.isEmpty() || newParticipantUids.size > 100) {
            return Result.failure(IllegalArgumentException("Group must have 1 to 100 members."))
        }
        if (newAdminUids.isEmpty()) {
            return Result.failure(IllegalArgumentException("Group must have at least one administrator."))
        }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            convRef.update(
                mapOf(
                    "participantUids" to newParticipantUids.distinct(),
                    "adminUids" to newAdminUids.distinct(),
                    "lastMessageText" to systemNote.take(120),
                    "lastMessageType" to MessageType.SYSTEM.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // Sync denormalized participantUids on messages so newly added/removed members stay aligned
            val msgsSnap = convRef.collection("messages")
                .whereArrayContains("participantUids", uid)
                .get()
                .await()
            msgsSnap.documents.forEach { doc ->
                doc.reference.update("participantUids", newParticipantUids.distinct()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    suspend fun leaveGroup(conversation: Conversation): Result<Unit> {
        val uid = requireUserId()
        val remainingMembers = conversation.participantUids.filter { it != uid }
        val convRef = db.collection("conversations").document(conversation.id)
        return try {
            if (remainingMembers.isEmpty()) {
                convRef.delete().await()
                return Result.success(Unit)
            }
            val remainingAdmins = conversation.adminUids.filter { it != uid }
                .ifEmpty { listOf(remainingMembers.first()) }
            convRef.update(
                mapOf(
                    "participantUids" to remainingMembers,
                    "adminUids" to remainingAdmins,
                    "lastMessageText" to "A member left the group",
                    "lastMessageType" to MessageType.SYSTEM.name,
                    "lastMessageSenderId" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, convRef.path)
            Result.failure(e)
        }
    }

    companion object {
        fun previewForMessage(message: ChatMessage): String {
            if (message.deleted) return "Message deleted"
            return when (message.messageType) {
                MessageType.TEXT -> message.text
                MessageType.IMAGE -> message.text.ifBlank { "Photo" }
                MessageType.VIDEO -> message.text.ifBlank { "Video" }
                MessageType.DOCUMENT -> message.mediaName ?: "Document"
                MessageType.AUDIO -> "Voice message"
                MessageType.SYSTEM -> message.text
            }
        }
    }
}
