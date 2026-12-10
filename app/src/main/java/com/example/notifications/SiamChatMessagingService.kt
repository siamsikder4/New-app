package com.example.notifications

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import android.util.Log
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
        val payloadType = data["type"]?.lowercase()
        val callId = data["callId"]
        if (payloadType == "call" || !callId.isNullOrBlank()) {
            val callerName = data["callerName"] ?: message.notification?.title ?: "SHONGI Member"
            val isVideo = data["callType"].equals("VIDEO", ignoreCase = true)
            if (!callId.isNullOrBlank()) {
                MessageNotificationTracker.showIncomingCallNotification(
                    context = applicationContext,
                    callId = callId,
                    callerName = callerName,
                    isVideo = isVideo,
                )
            }
            return
        }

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
        private const val TAG = "ShongiFCM"
        const val EXTRA_CONVERSATION_ID = "extra_conversation_id"
        const val EXTRA_CALL_ID = "extra_call_id"
        const val EXTRA_CALL_ACTION = "extra_call_action"

        fun createNotificationChannels(context: Context) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                val chimeUri = android.net.Uri.parse("android.resource://${context.packageName}/${R.raw.shongi_chime}")
                val msgSoundAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()

                val directChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_direct_id),
                    context.getString(R.string.notification_channel_direct_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(chimeUri, msgSoundAttrs)
                    enableVibration(true)
                }
                val groupChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_group_id),
                    context.getString(R.string.notification_channel_group_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(chimeUri, msgSoundAttrs)
                    enableVibration(true)
                }
                val ringtoneUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                val ringtoneAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                val callsChannel = NotificationChannel(
                    context.getString(R.string.notification_channel_calls_id),
                    context.getString(R.string.notification_channel_calls_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    setSound(ringtoneUri, ringtoneAttrs)
                    enableVibration(true)
                    vibrationPattern = longArrayOf(0L, 600L, 400L, 600L)
                }
                manager.createNotificationChannel(directChannel)
                manager.createNotificationChannel(groupChannel)
                manager.createNotificationChannel(callsChannel)
                // Remove legacy channels so old silent/default sound channels are replaced cleanly
                runCatching { manager.deleteNotificationChannel(context.getString(R.string.notification_channel_sync_id)) }
                runCatching { manager.deleteNotificationChannel("siamchat_direct_messages") }
                runCatching { manager.deleteNotificationChannel("siamchat_group_messages") }
            }
        }
    }
}
