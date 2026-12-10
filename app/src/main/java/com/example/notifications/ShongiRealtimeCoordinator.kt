package com.example.notifications

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.PrivateUserSettings
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.example.data.repository.CallRepository
import com.example.media.VoiceCallEngine
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

/**
 * Application-scoped real-time observer that runs silently without any ongoing foreground
 * notification. Handles background message notifications and incoming call alerts/ringtones
 * when the user has minimized or backed out of the app.
 */
object ShongiRealtimeCoordinator {
    private const val TAG = "ShongiRealtime"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var initialized = false

    @Volatile
    private var observerJob: Job? = null

    @Volatile
    private var observedUid: String? = null

    @Volatile
    private var latestSettings: PrivateUserSettings = PrivateUserSettings()

    @Volatile
    private var latestPrefs: AppPreferences = AppPreferences()

    @Volatile
    private var backgroundRingEngine: VoiceCallEngine? = null

    @Volatile
    private var isRingingInBackground = false

    private val cachedProfiles = ConcurrentHashMap<String, UserProfile>()
    private val activeNotifiedCallIds = ConcurrentHashMap.newKeySet<String>()

    fun init(context: Context) {
        if (initialized) return
        synchronized(this) {
            if (initialized) return
            initialized = true
        }
        val appContext = context.applicationContext
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            runCatching { FirebaseApp.initializeApp(appContext) }
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) return

        val auth = Firebase.auth
        auth.addAuthStateListener { firebaseAuth ->
            val uid = firebaseAuth.currentUser?.uid
            if (uid.isNullOrBlank()) {
                stopObserving(appContext)
            } else {
                startObserving(appContext, uid)
            }
        }
        auth.currentUser?.uid?.let { startObserving(appContext, it) }
    }

    fun stopRinging() {
        isRingingInBackground = false
        runCatching { backgroundRingEngine?.stopTones() }
    }

    private fun stopObserving(appContext: Context) {
        observedUid = null
        observerJob?.cancel()
        observerJob = null
        stopRinging()
        activeNotifiedCallIds.forEach { callId ->
            MessageNotificationTracker.cancelIncomingCallNotification(appContext, callId)
        }
        activeNotifiedCallIds.clear()
        cachedProfiles.clear()
    }

    private fun startObserving(appContext: Context, uid: String) {
        if (observedUid == uid && observerJob?.isActive == true) return
        observedUid = uid
        observerJob?.cancel()
        cachedProfiles.clear()

        val db = runCatching {
            FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        }.getOrNull() ?: return

        val callRepo = CallRepository(db)
        val prefsRepo = ThemePreferencesRepository(appContext)
        if (backgroundRingEngine == null) {
            backgroundRingEngine = VoiceCallEngine(appContext, callRepo)
        }

        observerJob = scope.launch {
            launch {
                prefsRepo.preferences.catch { }.collect { prefs ->
                    latestPrefs = prefs
                }
            }

            launch {
                db.collection("users").document(uid)
                    .collection("private").document("settings")
                    .snapshots()
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Settings observer warning: ${error.message}")
                    }
                    .collect { snap ->
                        if (snap.exists()) {
                            latestSettings = snap.toObject(
                                PrivateUserSettings::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            ) ?: PrivateUserSettings()
                        }
                    }
            }

            // Real-time unread message alerts
            launch {
                var isInitialSnapshot = true
                db.collection("conversations")
                    .whereArrayContains("participantUids", uid)
                    .snapshots()
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Conversations observer warning: ${error.message}")
                    }
                    .collect { snapshot ->
                        val conversations = snapshot.toObjects(
                            Conversation::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )

                        if (isInitialSnapshot) {
                            isInitialSnapshot = false
                            conversations.forEach { conv ->
                                val ts = conv.lastMessageAt?.toDate()?.time
                                    ?: conv.updatedAt?.toDate()?.time
                                    ?: 0L
                                if (ts > 0L) {
                                    MessageNotificationTracker.markConversationSeen(appContext, conv.id, ts)
                                }
                            }
                            return@collect
                        }

                        val appPrefs = latestPrefs
                        if (!appPrefs.backgroundAlertsEnabled && !MessageNotificationTracker.isAppForeground()) {
                            return@collect
                        }
                        val settings = latestSettings
                        val blocked = settings.blockedUids.toSet()

                        conversations.forEach { conv ->
                            val unread = conv.unreadCountFor(uid)
                            val senderId = conv.lastMessageSenderId
                            if (unread <= 0 || senderId.isBlank() || senderId == uid) return@forEach
                            if (blocked.contains(senderId)) return@forEach

                            val isGroup = conv.conversationType == ConversationType.GROUP
                            val allowed = if (isGroup) settings.notifyGroup else settings.notifyDirect
                            if (!allowed) return@forEach

                            val msgTs = conv.lastMessageAt?.toDate()?.time
                                ?: conv.updatedAt?.toDate()?.time
                                ?: return@forEach

                            if (!MessageNotificationTracker.shouldNotifyAndMark(appContext, conv.id, msgTs)) {
                                return@forEach
                            }
                            if (MessageNotificationTracker.isCurrentlyViewing(conv.id)) {
                                return@forEach
                            }

                            val senderProfile = resolveUserProfile(db, senderId)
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
                                prefs = appPrefs,
                            )
                            if (appPrefs.notificationSoundEnabled && MessageNotificationTracker.isAppForeground()) {
                                com.example.media.ShongiSoundPlayer.playMessageChime(appContext)
                            }
                        }
                    }
            }

            // Real-time background/closed-activity incoming call alerts
            launch {
                callRepo.observeIncomingCalls(uid)
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Calls observer warning: ${error.message}")
                    }
                    .collect { incomingCalls ->
                        val activeIds = incomingCalls.map { it.id }.toSet()
                        val staleIds = activeNotifiedCallIds.filter { !activeIds.contains(it) }
                        staleIds.forEach { staleId ->
                            MessageNotificationTracker.cancelIncomingCallNotification(appContext, staleId)
                            activeNotifiedCallIds.remove(staleId)
                        }

                        if (incomingCalls.isEmpty() || MessageNotificationTracker.isAppForeground()) {
                            stopRinging()
                            return@collect
                        }

                        val blocked = latestSettings.blockedUids.toSet()
                        val allowedCalls = incomingCalls.filter { !blocked.contains(it.callerId) }
                        if (allowedCalls.isEmpty()) {
                            stopRinging()
                            return@collect
                        }

                        allowedCalls.forEach { call ->
                            if (activeNotifiedCallIds.add(call.id)) {
                                MessageNotificationTracker.showIncomingCallNotification(
                                    context = appContext,
                                    callId = call.id,
                                    callerName = call.callerName,
                                    isVideo = call.type == com.example.data.model.CallType.VIDEO,
                                )
                            }
                        }

                        if (!isRingingInBackground) {
                            isRingingInBackground = true
                            runCatching { backgroundRingEngine?.startIncomingRingtone() }
                        }
                    }
            }
        }
    }

    private suspend fun resolveUserProfile(db: FirebaseFirestore, uid: String): UserProfile? {
        cachedProfiles[uid]?.let { return it }
        return runCatching {
            val snap = db.collection("users").document(uid).get().await()
            snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        }.getOrNull()?.also { profile ->
            cachedProfiles[uid] = profile
        }
    }
}
