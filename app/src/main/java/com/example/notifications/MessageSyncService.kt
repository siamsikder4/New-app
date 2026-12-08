package com.example.notifications

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.Conversation
import com.example.data.model.ConversationType
import com.example.data.model.PrivateUserSettings
import com.example.data.model.UserProfile
import com.example.data.preferences.AppPreferences
import com.example.data.preferences.ThemePreferencesRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

class MessageSyncService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var observerJob: Job? = null
    private val cachedProfiles = ConcurrentHashMap<String, UserProfile>()

    @Volatile
    private var latestSettings: PrivateUserSettings = PrivateUserSettings()

    @Volatile
    private var latestAppPrefs: AppPreferences = AppPreferences()

    @Volatile
    private var activeUid: String? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (FirebaseApp.getApps(applicationContext).isEmpty()) {
            stopSelf()
            return START_NOT_STICKY
        }

        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForeground()
        startObservingUser(uid)
        return START_STICKY
    }

    private fun promoteToForeground() {
        SiamChatMessagingService.createNotificationChannels(applicationContext)
        val openAppIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            SYNC_NOTIFICATION_ID,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(
            applicationContext,
            getString(R.string.notification_channel_sync_id)
        )
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.app_name))
            .setContentText("Listening for real-time messages")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setContentIntent(pendingIntent)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                SYNC_NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_REMOTE_MESSAGING
            )
        } else {
            startForeground(SYNC_NOTIFICATION_ID, notification)
        }
    }

    private fun startObservingUser(uid: String) {
        if (activeUid == uid && observerJob?.isActive == true) return
        activeUid = uid
        observerJob?.cancel()

        val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        val prefsRepo = ThemePreferencesRepository(applicationContext)

        observerJob = serviceScope.launch {
            launch {
                prefsRepo.preferences.catch { }.collect { prefs ->
                    latestAppPrefs = prefs
                    if (!prefs.backgroundAlertsEnabled) {
                        stopSelf()
                    }
                }
            }

            launch {
                db.collection("users").document(uid)
                    .collection("private").document("settings")
                    .snapshots()
                    .catch { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Private settings listener error: ${error.message}")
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

            var isInitialSnapshot = true
            db.collection("conversations")
                .whereArrayContains("participantUids", uid)
                .snapshots()
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Conversations listener error: ${error.message}")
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
                                MessageNotificationTracker.markConversationSeen(
                                    applicationContext,
                                    conv.id,
                                    ts
                                )
                            }
                        }
                        return@collect
                    }

                    val settings = latestSettings
                    val appPrefs = latestAppPrefs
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

                        if (!MessageNotificationTracker.shouldNotifyAndMark(applicationContext, conv.id, msgTs)) {
                            return@forEach
                        }

                        if (MessageNotificationTracker.isCurrentlyViewing(conv.id)) {
                            return@forEach
                        }

                        val senderProfile = resolveUserProfile(db, senderId)
                        val senderName = senderProfile?.displayName?.ifBlank { senderProfile.username }
                            ?: "New message"
                        val title = if (isGroup) {
                            conv.title.ifBlank { "Group Chat" }
                        } else {
                            senderName
                        }
                        val previewText = conv.lastMessageText.ifBlank { "Sent a message" }
                        val body = if (isGroup && !senderProfile?.displayName.isNullOrBlank()) {
                            "${senderProfile?.displayName}: $previewText"
                        } else {
                            previewText
                        }

                        MessageNotificationTracker.showMessageNotification(
                            context = applicationContext,
                            conversationId = conv.id,
                            title = title,
                            body = body,
                            isGroup = isGroup,
                            prefs = appPrefs,
                        )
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

    override fun onDestroy() {
        observerJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "MessageSyncService"
        private const val SYNC_NOTIFICATION_ID = 4401
        private const val ACTION_STOP = "com.example.notifications.ACTION_STOP_SYNC"

        fun start(context: Context) {
            val appContext = context.applicationContext
            if (FirebaseApp.getApps(appContext).isEmpty()) return
            if (Firebase.auth.currentUser == null) return
            if (!MessageNotificationTracker.hasPostNotificationPermission(appContext)) return
            val intent = Intent(appContext, MessageSyncService::class.java)
            runCatching {
                ContextCompat.startForegroundService(appContext, intent)
            }.onFailure { err ->
                Log.w(TAG, "Unable to start MessageSyncService: ${err.message}")
            }
        }

        fun stop(context: Context) {
            val appContext = context.applicationContext
            runCatching {
                appContext.stopService(Intent(appContext, MessageSyncService::class.java))
            }
        }
    }
}
