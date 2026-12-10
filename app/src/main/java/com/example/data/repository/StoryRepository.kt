package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.StoryMediaType
import com.example.data.model.UserProfile
import com.example.data.model.UserStory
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
import java.util.Date

class StoryRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before accessing stories.")

    fun observeActiveStories(currentUid: String): Flow<List<UserStory>> =
        db.collection("stories")
            .whereArrayContains("visibleToUids", currentUid)
            .limit(60)
            .snapshots()
            .map { snapshot ->
                val nowMs = System.currentTimeMillis()
                snapshot.toObjects(UserStory::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { !it.isExpired(nowMs) }
                    .sortedBy { it.createdAt ?: Timestamp.now() }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "stories")
                throw error
            }

    suspend fun publishImageStory(
        author: UserProfile,
        mediaUrl: String,
        caption: String,
        friendUids: List<String> = emptyList(),
    ): Result<String> = publishMediaStory(
        author = author,
        mediaType = StoryMediaType.IMAGE,
        mediaUrl = mediaUrl,
        caption = caption,
        friendUids = friendUids,
    )

    suspend fun publishVideoStory(
        author: UserProfile,
        mediaUrl: String,
        caption: String,
        friendUids: List<String> = emptyList(),
    ): Result<String> = publishMediaStory(
        author = author,
        mediaType = StoryMediaType.VIDEO,
        mediaUrl = mediaUrl,
        caption = caption,
        friendUids = friendUids,
    )

    private suspend fun publishMediaStory(
        author: UserProfile,
        mediaType: StoryMediaType,
        mediaUrl: String,
        caption: String,
        friendUids: List<String> = emptyList(),
    ): Result<String> {
        val docRef = db.collection("stories").document()
        return try {
            val uid = requireUserId()
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + STORY_TTL_MS))
            val visibleTo = (friendUids + uid).distinct().take(500)
            val payload = mutableMapOf<String, Any?>(
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { author.username.ifBlank { "User" } }.take(80),
                "authorUsername" to author.username.ifBlank { "user" }.take(24),
                "authorPhotoUrl" to author.photoUrl?.takeIf { it.isNotBlank() },
                "mediaType" to mediaType.name,
                "mediaUrl" to mediaUrl,
                "caption" to caption.trim().take(300),
                "gradientIndex" to 0,
                "viewerUids" to emptyList<String>(),
                "visibleToUids" to visibleTo,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt,
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun publishTextStory(
        author: UserProfile,
        text: String,
        gradientIndex: Int,
        friendUids: List<String> = emptyList(),
    ): Result<String> {
        val cleanText = text.trim().take(300)
        if (cleanText.isEmpty()) {
            return Result.failure(IllegalArgumentException("Enter story text first."))
        }
        val docRef = db.collection("stories").document()
        return try {
            val uid = requireUserId()
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + STORY_TTL_MS))
            val visibleTo = (friendUids + uid).distinct().take(500)
            val payload = mutableMapOf<String, Any?>(
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { author.username.ifBlank { "User" } }.take(80),
                "authorUsername" to author.username.ifBlank { "user" }.take(24),
                "authorPhotoUrl" to author.photoUrl?.takeIf { it.isNotBlank() },
                "mediaType" to StoryMediaType.TEXT.name,
                "caption" to cleanText,
                "gradientIndex" to gradientIndex.coerceIn(0, 10),
                "viewerUids" to emptyList<String>(),
                "visibleToUids" to visibleTo,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expiresAt,
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun syncOwnStoriesVisibility(uid: String, friendUids: List<String>) {
        if (auth.currentUser?.uid != uid) return
        val targetVisible = (friendUids + uid).distinct().take(500)
        val targetSet = targetVisible.toSet()
        runCatching {
            val snap = db.collection("stories")
                .whereEqualTo("authorUid", uid)
                .get()
                .await()
            val nowMs = System.currentTimeMillis()
            snap.documents.forEach { doc ->
                val story = doc.toObject(UserStory::class.java)
                if (story != null && !story.isExpired(nowMs) && story.visibleToUids.toSet() != targetSet) {
                    doc.reference.update("visibleToUids", targetVisible).await()
                }
            }
        }
    }

    suspend fun markStoryViewed(story: UserStory): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (story.authorUid == uid || story.viewerUids.contains(uid)) {
            return Result.success(Unit)
        }
        val docRef = db.collection("stories").document(story.id)
        return try {
            docRef.update("viewerUids", FieldValue.arrayUnion(uid)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteStory(storyId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("stories").document(storyId)
        return try {
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    companion object {
        private const val STORY_TTL_MS = 24L * 60L * 60L * 1000L
    }
}
