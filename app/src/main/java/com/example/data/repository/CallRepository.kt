package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.CallAudioFrame
import com.example.data.model.CallStatus
import com.example.data.model.CallType
import com.example.data.model.CallVideoFrame
import com.example.data.model.UserProfile
import com.example.data.model.VoiceCallSession
import com.google.firebase.Firebase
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

class CallRepository(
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
            ?: throw IllegalStateException("User must be signed in with Google before starting calls.")

    fun observeIncomingCalls(uid: String): Flow<List<VoiceCallSession>> =
        db.collection("calls")
            .whereArrayContains("participantUids", uid)
            .snapshots()
            .map { snapshot ->
                val nowMs = System.currentTimeMillis()
                snapshot.toObjects(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { call ->
                        val ageMs = nowMs - (call.createdAt?.toDate()?.time ?: nowMs)
                        val isTarget = if (call.groupCall) {
                            call.callerId != uid && !call.activeParticipantUids.contains(uid)
                        } else {
                            call.calleeId == uid
                        }
                        val validStatus = if (call.groupCall) {
                            call.callStatus == CallStatus.RINGING || call.callStatus == CallStatus.ACTIVE
                        } else {
                            call.callStatus == CallStatus.RINGING
                        }
                        isTarget && validStatus && ageMs < 90_000L
                    }
                    .sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.LIST, "calls")
                throw error
            }

    fun observeCall(callId: String): Flow<VoiceCallSession?> =
        db.collection("calls").document(callId)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(VoiceCallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else {
                    null
                }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                handleFirestoreError(error, OperationType.GET, "calls/$callId")
                throw error
            }

    suspend fun startCall(
        conversationId: String,
        caller: UserProfile,
        callee: UserProfile,
        callType: CallType,
    ): Result<String> {
        val docRef = db.collection("calls").document()
        return try {
            val uid = requireUserId()
            if (callee.uid.isBlank() || callee.uid == uid) {
                return Result.failure(IllegalArgumentException("Cannot call yourself."))
            }
            val payload = mutableMapOf<String, Any?>(
                "conversationId" to conversationId,
                "callerId" to uid,
                "callerName" to caller.displayName.ifBlank { caller.username.ifBlank { "User" } }.take(80),
                "callerPhotoUrl" to caller.photoUrl?.takeIf { it.isNotBlank() },
                "calleeId" to callee.uid,
                "calleeName" to callee.displayName.ifBlank { callee.username.ifBlank { "User" } }.take(80),
                "calleePhotoUrl" to callee.photoUrl?.takeIf { it.isNotBlank() },
                "participantUids" to listOf(uid, callee.uid),
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "callerMuted" to false,
                "calleeMuted" to false,
                "groupCall" to false,
                "mutedUids" to emptyList<String>(),
                "activeParticipantUids" to listOf(uid),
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

    suspend fun startGroupCall(
        conversationId: String,
        groupTitle: String,
        groupPhotoUrl: String?,
        caller: UserProfile,
        participantUids: List<String>,
        callType: CallType,
    ): Result<String> {
        val docRef = db.collection("calls").document()
        return try {
            val uid = requireUserId()
            val participants = (listOf(uid) + participantUids).distinct().take(32)
            if (participants.size < 2) {
                return Result.failure(IllegalArgumentException("Group needs at least 2 members to start a call."))
            }
            val safeTitle = groupTitle.ifBlank { "Group Call" }.take(80)
            val payload = mutableMapOf<String, Any?>(
                "conversationId" to conversationId,
                "callerId" to uid,
                "callerName" to caller.displayName.ifBlank { caller.username.ifBlank { "User" } }.take(80),
                "callerPhotoUrl" to caller.photoUrl?.takeIf { it.isNotBlank() },
                "calleeId" to conversationId,
                "calleeName" to safeTitle,
                "calleePhotoUrl" to groupPhotoUrl?.takeIf { it.isNotBlank() },
                "participantUids" to participants,
                "callType" to callType.name,
                "status" to CallStatus.RINGING.name,
                "callerMuted" to false,
                "calleeMuted" to false,
                "groupCall" to true,
                "groupTitle" to safeTitle,
                "mutedUids" to emptyList<String>(),
                "activeParticipantUids" to listOf(uid),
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

    suspend fun answerCall(callId: String): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "status" to CallStatus.ACTIVE.name,
                    "activeParticipantUids" to FieldValue.arrayUnion(uid),
                    "startedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun declineCall(callId: String): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            docRef.update(
                mapOf(
                    "status" to CallStatus.DECLINED.name,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun endCall(callId: String, missed: Boolean = false): Result<Unit> {
        requireUserId()
        val docRef = db.collection("calls").document(callId)
        return try {
            val status = if (missed) CallStatus.MISSED.name else CallStatus.ENDED.name
            docRef.update(
                mapOf(
                    "status" to status,
                    "endedAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun setMuted(call: VoiceCallSession, muted: Boolean): Result<Unit> {
        val uid = requireUserId()
        val docRef = db.collection("calls").document(call.id)
        return try {
            val updates = mutableMapOf<String, Any>(
                "mutedUids" to if (muted) FieldValue.arrayUnion(uid) else FieldValue.arrayRemove(uid),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (uid == call.callerId) {
                updates["callerMuted"] = muted
            } else if (uid == call.calleeId) {
                updates["calleeMuted"] = muted
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun sendAudioFrame(
        call: VoiceCallSession,
        seq: Int,
        encodedBase64: String,
    ) {
        val uid = auth.currentUser?.uid ?: return
        val frameId = "${uid}_${seq % 24}"
        val frameRef = db.collection("calls").document(call.id)
            .collection("frames").document(frameId)
        try {
            frameRef.set(
                mapOf(
                    "participantUids" to call.participantUids,
                    "senderId" to uid,
                    "seq" to seq,
                    "data" to encodedBase64,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun observeRemoteAudioFrames(callId: String, currentUid: String): Flow<List<CallAudioFrame>> =
        db.collection("calls").document(callId).collection("frames")
            .whereArrayContains("participantUids", currentUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CallAudioFrame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.senderId != currentUid }
                    .sortedWith(
                        compareBy<CallAudioFrame> { it.seq }
                            .thenBy { it.createdAt?.toDate()?.time ?: 0L }
                    )
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyList())
            }

    suspend fun sendVideoFrame(
        call: VoiceCallSession,
        seq: Int,
        encodedBase64: String,
    ) {
        val uid = auth.currentUser?.uid ?: return
        val frameRef = db.collection("calls").document(call.id)
            .collection("videoFrames").document(uid)
        try {
            frameRef.set(
                mapOf(
                    "participantUids" to call.participantUids,
                    "senderId" to uid,
                    "seq" to seq,
                    "data" to encodedBase64,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
        }
    }

    fun observeRemoteVideoFrame(callId: String, currentUid: String): Flow<CallVideoFrame?> =
        db.collection("calls").document(callId).collection("videoFrames")
            .whereArrayContains("participantUids", currentUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CallVideoFrame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.senderId != currentUid && it.data.isNotBlank() }
                    .maxByOrNull { it.seq }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(null)
            }

    fun observeRemoteVideoFramesMap(callId: String, currentUid: String): Flow<Map<String, CallVideoFrame>> =
        db.collection("calls").document(callId).collection("videoFrames")
            .whereArrayContains("participantUids", currentUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(CallVideoFrame::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.senderId != currentUid && it.data.isNotBlank() }
                    .groupBy { it.senderId }
                    .mapValues { (_, frames) -> frames.maxBy { it.seq } }
            }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(emptyMap())
            }

    suspend fun cleanupCallFrames(callId: String, currentUid: String) {
        runCatching {
            val snap = db.collection("calls").document(callId)
                .collection("frames")
                .whereArrayContains("participantUids", currentUid)
                .get()
                .await()
            snap.documents.forEach { it.reference.delete().await() }
        }
        runCatching {
            val vSnap = db.collection("calls").document(callId)
                .collection("videoFrames")
                .whereArrayContains("participantUids", currentUid)
                .get()
                .await()
            vSnap.documents.forEach { it.reference.delete().await() }
        }
    }
}
