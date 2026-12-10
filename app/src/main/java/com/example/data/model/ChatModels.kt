package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

enum class ConversationType {
    DIRECT,
    GROUP;

    companion object {
        fun fromRaw(raw: String?): ConversationType =
            entries.firstOrNull { it.name == raw } ?: DIRECT
    }
}

enum class MessageType {
    TEXT,
    IMAGE,
    VIDEO,
    DOCUMENT,
    AUDIO,
    SYSTEM;

    companion object {
        fun fromRaw(raw: String?): MessageType =
            entries.firstOrNull { it.name == raw } ?: TEXT
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val uid: String = "",
    val username: String = "",
    val usernameLower: String = "",
    val displayName: String = "",
    val bio: String = "",
    val photoUrl: String? = null,
    val city: String = "",
    val age: Int? = null,
    val interests: List<String> = emptyList(),
    val galleryPhotos: List<String> = emptyList(),
    val online: Boolean = false,
    val verified: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun isEffectivelyOnline(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        val seenMs = lastSeen?.toDate()?.time ?: return false
        return (nowMs - seenMs) in -60_000L..85_000L
    }

    fun completionPercent(): Int {
        var score = 20 // Signed in + username
        if (displayName.isNotBlank()) score += 15
        if (!photoUrl.isNullOrBlank()) score += 20
        if (bio.isNotBlank()) score += 15
        if (city.isNotBlank() || age != null) score += 10
        if (interests.isNotEmpty()) score += 10
        if (galleryPhotos.isNotEmpty()) score += 10
        return score.coerceIn(0, 100)
    }
}

@Keep
@IgnoreExtraProperties
data class PrivateUserSettings(
    @DocumentId val id: String = "",
    val email: String = "",
    val fcmToken: String? = null,
    val notifyDirect: Boolean = true,
    val notifyGroup: Boolean = true,
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val type: String = ConversationType.DIRECT.name,
    val title: String = "",
    val photoUrl: String? = null,
    val createdBy: String = "",
    val participantUids: List<String> = emptyList(),
    val adminUids: List<String> = emptyList(),
    val lastMessageText: String = "",
    val lastMessageType: String = MessageType.TEXT.name,
    val lastMessageSenderId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    val unreadCounts: Map<String, Long> = emptyMap(),
    val typingAt: Map<String, Timestamp> = emptyMap(),
    val pinnedMessageId: String? = null,
    val pinnedMessagePreview: String? = null,
    val pinnedMessageSender: String? = null,
    val pinnedBy: List<String> = emptyList(),
    val mutedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val conversationType: ConversationType
        get() = ConversationType.fromRaw(type)

    val lastMsgType: MessageType
        get() = MessageType.fromRaw(lastMessageType)

    fun unreadCountFor(uid: String): Int =
        (unreadCounts[uid] as? Number)?.toInt() ?: 0

    fun isPinnedBy(uid: String): Boolean = pinnedBy.contains(uid)

    fun isMutedBy(uid: String): Boolean = mutedBy.contains(uid)

    fun peerUid(currentUserId: String): String? =
        participantUids.firstOrNull { it != currentUserId }

    fun activeTypingUids(currentUserId: String, nowMs: Long = System.currentTimeMillis()): List<String> =
        typingAt.entries
            .filter { (uid, ts) ->
                uid != currentUserId && (nowMs - ts.toDate().time) < 6_500L
            }
            .map { it.key }
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val senderName: String = "",
    val senderPhotoUrl: String? = null,
    val type: String = MessageType.TEXT.name,
    val text: String = "",
    val mediaUrl: String? = null,
    val mediaName: String? = null,
    val mediaSize: Long? = null,
    val mediaMimeType: String? = null,
    val audioDurationMs: Long? = null,
    val replyToMessageId: String? = null,
    val replyToSenderName: String? = null,
    val replyToPreview: String? = null,
    val readBy: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val secret: Boolean = false,
    val revealedBy: List<String> = emptyList(),
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val deleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val messageType: MessageType
        get() = MessageType.fromRaw(type)

    fun isRevealedFor(uid: String): Boolean =
        !secret || senderId == uid || revealedBy.contains(uid)
}

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val reportedUserId: String = "",
    val conversationId: String? = null,
    val messageId: String? = null,
    val reason: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class StoryMediaType {
    IMAGE,
    VIDEO,
    TEXT;

    companion object {
        fun fromRaw(raw: String?): StoryMediaType =
            entries.firstOrNull { it.name == raw } ?: IMAGE
    }
}

@Keep
@IgnoreExtraProperties
data class UserStory(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String? = null,
    val mediaType: String = StoryMediaType.IMAGE.name,
    val mediaUrl: String? = null,
    val caption: String = "",
    val gradientIndex: Int = 0,
    val viewerUids: List<String> = emptyList(),
    val visibleToUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
) {
    val storyType: StoryMediaType
        get() = StoryMediaType.fromRaw(mediaType)

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        val exp = expiresAt?.toDate()?.time ?: return false
        return exp <= nowMs
    }

    fun hasViewed(uid: String): Boolean =
        authorUid == uid || viewerUids.contains(uid)
}

enum class CallType {
    VOICE,
    VIDEO;

    companion object {
        fun fromRaw(raw: String?): CallType =
            entries.firstOrNull { it.name == raw } ?: VOICE
    }
}

enum class CallStatus {
    RINGING,
    ACTIVE,
    ENDED,
    DECLINED,
    MISSED;

    companion object {
        fun fromRaw(raw: String?): CallStatus =
            entries.firstOrNull { it.name == raw } ?: ENDED
    }
}

@Keep
@IgnoreExtraProperties
data class VoiceCallSession(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerPhotoUrl: String? = null,
    val calleeId: String = "",
    val calleeName: String = "",
    val calleePhotoUrl: String? = null,
    val participantUids: List<String> = emptyList(),
    val callType: String = CallType.VOICE.name,
    val status: String = CallStatus.RINGING.name,
    val callerMuted: Boolean = false,
    val calleeMuted: Boolean = false,
    val groupCall: Boolean = false,
    val groupTitle: String? = null,
    val mutedUids: List<String> = emptyList(),
    val activeParticipantUids: List<String> = emptyList(),
    @ServerTimestamp val startedAt: Timestamp? = null,
    @ServerTimestamp val endedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val type: CallType
        get() = CallType.fromRaw(callType)

    val callStatus: CallStatus
        get() = CallStatus.fromRaw(status)

    fun isMutedFor(uid: String): Boolean =
        mutedUids.contains(uid) || when (uid) {
            callerId -> callerMuted
            calleeId -> calleeMuted
            else -> false
        }

    fun peerUid(currentUid: String): String =
        if (currentUid == callerId) calleeId else callerId

    fun peerName(currentUid: String): String =
        if (groupCall) {
            groupTitle?.ifBlank { calleeName } ?: calleeName.ifBlank { "Group Call" }
        } else {
            if (currentUid == callerId) calleeName else callerName
        }

    fun peerPhotoUrl(currentUid: String): String? =
        if (groupCall) calleePhotoUrl ?: callerPhotoUrl
        else if (currentUid == callerId) calleePhotoUrl else callerPhotoUrl
}

@Keep
@IgnoreExtraProperties
data class CallAudioFrame(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val seq: Int = 0,
    val data: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CallVideoFrame(
    @DocumentId val id: String = "",
    val participantUids: List<String> = emptyList(),
    val senderId: String = "",
    val seq: Int = 0,
    val data: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FeedPost(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorUsername: String = "",
    val authorPhotoUrl: String? = null,
    val authorAge: Int? = null,
    val category: String = "Life",
    val text: String = "",
    val photoUrls: List<String> = emptyList(),
    val likedBy: List<String> = emptyList(),
    val commentCount: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class PostComment(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String? = null,
    val text: String = "",
    val parentCommentId: String? = null,
    val replyToAuthorName: String? = null,
    val upvotedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class UserLike(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val toUid: String = "",
    val participantUids: List<String> = emptyList(),
    val fromName: String = "",
    val fromUsername: String = "",
    val fromPhotoUrl: String? = null,
    val toName: String = "",
    val toUsername: String = "",
    val toPhotoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)


