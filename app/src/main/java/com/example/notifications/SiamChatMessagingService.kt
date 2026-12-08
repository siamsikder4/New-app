package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.R
import com.example.data.repository.AuthRepository
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SiamChatMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.d(TAG, "FCM token refreshed")
        if (FirebaseApp.getApps(applicationContext).isNotEmpty() && Firebase.auth.currentUser != null) {
            val repo = AuthRepository(applicationContext)
            serviceScope.launch {
                repo.updateFcmToken(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        createNotificationChannels(applicationContext)

        val data = message.data
        val conversationId = data["conversationId"]
        val chatType = data["conversationType"] ?: "DIRECT"
        val title = message.notification?.title ?: data["title"] ?: getString(R.string.app_name)
        val body = message.notification?.body ?: data["body"] ?: "New message"
        val timestampMs = data["timestampMs"]?.toLongOrNull() ?: System.currentTimeMillis()

        if (!conversationId.isNullOrBlank()) {
            if (!MessageNotificationTracker.shouldNotifyAndMark(applicationContext, conversationId, timestampMs)) {
                return
            }
        }

        MessageNotificationTracker.showMessageNotification(
            context = applicationContext,
            conversationId = conversationId,
            title = title,
            body = body,
            isGroup = chatType == "GROUP",
        )
    }

    companion object {
        private const val TAG = "SiamChatFCM"
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val directChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_direct_id),
                    context.getString(R.string.notification_channel_direct_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    enableVibration(true)
                }
                val groupChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_group_id),
                    context.getString(R.string.notification_channel_group_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    enableVibration(true)
                }
                val syncChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_sync_id),
                    context.getString(R.string.notification_channel_sync_name),
                    NotificationManager.IMPORTANCE_MIN
                ).apply {
                    setShowBadge(false)
                }
                manager.createNotificationChannel(directChannel)
                manager.createNotificationChannel(groupChannel)
                manager.createNotificationChannel(syncChannel)
            }
        }
    }
}
