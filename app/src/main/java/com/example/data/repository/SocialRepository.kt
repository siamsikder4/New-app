package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FeedPost
import com.example.data.model.PostComment
import com.example.data.model.UserLike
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

class SocialRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google first.")

    fun observeFeedPosts(): Flow<List<FeedPost>> =
        db.collection("posts")
            .limit(40)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(FeedPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "posts")
                throw error
            }

    suspend fun createPost(
        author: UserProfile,
        category: String,
        text: String,
        photoUrls: List<String>,
    ): Result<String> {
        val docRef = db.collection("posts").document()
        return try {
            val uid = requireUserId()
            val cleanText = text.trim().take(1000)
            val cleanPhotos = photoUrls.filter { it.isNotBlank() }.take(4)
            if (cleanText.isEmpty() && cleanPhotos.isEmpty()) {
                return Result.failure(IllegalArgumentException("Add text or a photo to publish a post."))
            }
            val payload = mutableMapOf<String, Any?>(
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { author.username.ifBlank { "Member" } }.take(80),
                "authorUsername" to author.username.ifBlank { "member" }.take(24),
                "authorPhotoUrl" to author.photoUrl?.takeIf { it.isNotBlank() },
                "authorAge" to author.age?.takeIf { it in 18..120 },
                "category" to category.trim().ifBlank { "Life" }.take(30),
                "text" to cleanText,
                "photoUrls" to cleanPhotos,
                "likedBy" to emptyList<String>(),
                "commentCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun togglePostLike(post: FeedPost): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("posts").document(post.id)
        return try {
            val alreadyLiked = post.likedBy.contains(uid)
            val update = if (alreadyLiked) {
                mapOf(
                    "likedBy" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "likedBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deletePost(postId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("posts").document(postId)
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

    fun observePostComments(postId: String): Flow<List<PostComment>> =
        db.collection("posts").document(postId).collection("comments")
            .limit(100)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(PostComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "posts/$postId/comments")
                emit(emptyList())
            }

    suspend fun addPostComment(
        post: FeedPost,
        author: UserProfile,
        text: String,
        parentCommentId: String? = null,
        replyToAuthorName: String? = null,
    ): Result<Unit> {
        val clean = text.trim().take(400)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Comment cannot be empty."))
        val postRef = db.collection("posts").document(post.id)
        val commentRef = postRef.collection("comments").document()
        return try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "authorUid" to uid,
                "authorName" to author.displayName.ifBlank { author.username.ifBlank { "Member" } }.take(80),
                "authorPhotoUrl" to author.photoUrl?.takeIf { it.isNotBlank() },
                "text" to clean,
                "parentCommentId" to parentCommentId?.takeIf { it.isNotBlank() }?.take(128),
                "replyToAuthorName" to replyToAuthorName?.takeIf { it.isNotBlank() }?.take(80),
                "upvotedBy" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null } as Map<String, Any>
            commentRef.set(payload).await()
            runCatching {
                postRef.update(
                    mapOf(
                        "commentCount" to FieldValue.increment(1),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, commentRef.path)
            Result.failure(e)
        }
    }

    suspend fun toggleCommentUpvote(postId: String, comment: PostComment): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("posts").document(postId).collection("comments").document(comment.id)
        return try {
            val alreadyUpvoted = comment.upvotedBy.contains(uid)
            val update = if (alreadyUpvoted) {
                mapOf(
                    "upvotedBy" to FieldValue.arrayRemove(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            } else {
                mapOf(
                    "upvotedBy" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            }
            docRef.update(update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeUserLikes(uid: String): Flow<List<UserLike>> =
        db.collection("likes")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(UserLike::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "likes")
                throw error
            }

    suspend fun toggleUserLike(currentUser: UserProfile, targetUser: UserProfile, currentlyLiked: Boolean): Result<Boolean> {
        val uid = requireUserId()
        if (targetUser.uid.isBlank() || targetUser.uid == uid) {
            return Result.failure(IllegalArgumentException("Invalid target user."))
        }
        val likeId = "${uid}__${targetUser.uid}"
        val docRef = db.collection("likes").document(likeId)
        return try {
            if (currentlyLiked) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mutableMapOf<String, Any?>(
                    "fromUid" to uid,
                    "toUid" to targetUser.uid,
                    "participantUids" to listOf(uid, targetUser.uid),
                    "fromName" to currentUser.displayName.ifBlank { currentUser.username }.take(80),
                    "fromUsername" to currentUser.username.take(24),
                    "fromPhotoUrl" to currentUser.photoUrl?.takeIf { it.isNotBlank() },
                    "toName" to targetUser.displayName.ifBlank { targetUser.username }.take(80),
                    "toUsername" to targetUser.username.take(24),
                    "toPhotoUrl" to targetUser.photoUrl?.takeIf { it.isNotBlank() },
                    "createdAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }
}
