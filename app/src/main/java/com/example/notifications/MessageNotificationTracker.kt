package com.example.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.preferences.AppPreferences

object MessageNotificationTracker {
    private const val PREFS_NAME = "siamchat_notif_state"
    private const val KEY_PREFIX_LAST_TS = "last_ts_"
    private const val TEST_NOTIF_ID = 9001
    private const val LEGACY_SYNC_NOTIF_ID = 4401

    private val lock = Any()

    @Volatile
    private var activeConversationId: String? = null

    @Volatile
    private var isAppInForeground: Boolean = false

    fun setActiveConversationId(conversationId: String?) {
        activeConversationId = conversationId
    }

    fun setAppForeground(inForeground: Boolean) {
        isAppInForeground = inForeground
    }

    fun isAppForeground(): Boolean = isAppInForeground

    fun isCurrentlyViewing(conversationId: String): Boolean =
        isAppInForeground && activeConversationId == conversationId

    fun cancelLegacySyncNotification(context: Context) {
        runCatching {
            val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(LEGACY_SYNC_NOTIF_ID)
        }
    }

    fun hasPostNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun markConversationSeen(context: Context, conversationId: String, timestampMs: Long) {
        if (conversationId.isBlank() || timestampMs <= 0L) return
        synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = KEY_PREFIX_LAST_TS + conversationId
            val existing = prefs.getLong(key, 0L)
            if (timestampMs > existing) {
                prefs.edit().putLong(key, timestampMs).apply()
            }
        }
    }

    fun shouldNotifyAndMark(context: Context, conversationId: String, timestampMs: Long): Boolean {
        if (conversationId.isBlank() || timestampMs <= 0L) return false
        synchronized(lock) {
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val key = KEY_PREFIX_LAST_TS + conversationId
            val existing = prefs.getLong(key, 0L)
            return if (timestampMs > existing) {
                prefs.edit().putLong(key, timestampMs).apply()
                true
            } else {
                false
            }
        }
    }

    fun clearAll(context: Context) {
        synchronized(lock) {
            context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .clear()
                .apply()
        }
    }

    @SuppressLint("MissingPermission")
    fun showIncomingCallNotification(
        context: Context,
        callId: String,
        callerName: String,
        isVideo: Boolean,
    ) {
        val appContext = context.applicationContext
        if (!hasPostNotificationPermission(appContext)) return

        SiamChatMessagingService.createNotificationChannels(appContext)

        val channelId = appContext.getString(R.string.notification_channel_calls_id)
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(SiamChatMessagingService.EXTRA_CALL_ID, callId)
        }
        val openPending = PendingIntent.getActivity(
            appContext,
            ("open_call_$callId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val answerIntent = Intent(appContext, CallNotificationReceiver::class.java).apply {
            action = CallNotificationReceiver.ACTION_ANSWER_CALL
            putExtra(SiamChatMessagingService.EXTRA_CALL_ID, callId)
        }
        val answerPending = PendingIntent.getBroadcast(
            appContext,
            ("answer_call_$callId").hashCode(),
            answerIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val declineIntent = Intent(appContext, CallNotificationReceiver::class.java).apply {
            action = CallNotificationReceiver.ACTION_DECLINE_CALL
            putExtra(SiamChatMessagingService.EXTRA_CALL_ID, callId)
        }
        val declinePending = PendingIntent.getBroadcast(
            appContext,
            ("decline_call_$callId").hashCode(),
            declineIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val kindLabel = if (isVideo) "Incoming video call on SHONGI" else "Incoming voice call on SHONGI"
        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(callerName.ifBlank { "SHONGI Member" })
            .setContentText(kindLabel)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setAutoCancel(true)
            .setTimeoutAfter(45_000L)
            .setVibrate(longArrayOf(0L, 600L, 400L, 600L))
            .setContentIntent(openPending)
            .addAction(0, "Decline", declinePending)
            .addAction(0, "Answer", answerPending)

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(callNotificationId(callId), builder.build())
    }

    fun cancelIncomingCallNotification(context: Context, callId: String) {
        runCatching {
            val manager = context.applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.cancel(callNotificationId(callId))
        }
    }

    private fun callNotificationId(callId: String): Int = ("call_notif_$callId").hashCode()

    @SuppressLint("MissingPermission")
    fun showMessageNotification(
        context: Context,
        conversationId: String?,
        title: String,
        body: String,
        isGroup: Boolean,
        prefs: AppPreferences = AppPreferences(),
        bypassActiveCheck: Boolean = false,
    ) {
        val appContext = context.applicationContext
        if (!hasPostNotificationPermission(appContext)) return
        if (!bypassActiveCheck && !conversationId.isNullOrBlank() && isCurrentlyViewing(conversationId)) {
            return
        }

        SiamChatMessagingService.createNotificationChannels(appContext)

        val channelId = if (isGroup) {
            appContext.getString(R.string.notification_channel_group_id)
        } else {
            appContext.getString(R.string.notification_channel_direct_id)
        }

        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!conversationId.isNullOrBlank()) {
                putExtra(SiamChatMessagingService.EXTRA_CONVERSATION_ID, conversationId)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            appContext,
            (conversationId ?: "shongi").hashCode(),
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val displayBody = if (prefs.showNotificationPreview) {
            body.ifBlank { "New message" }
        } else {
            "New message"
        }

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title.ifBlank { appContext.getString(R.string.app_name) })
            .setContentText(displayBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(displayBody))
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)

        if (!prefs.notificationSoundEnabled && !prefs.notificationVibrateEnabled) {
            builder.setSilent(true)
        } else {
            if (!prefs.notificationSoundEnabled) {
                builder.setSilent(true)
            }
            if (!prefs.notificationVibrateEnabled) {
                builder.setVibrate(longArrayOf(0L))
            } else {
                builder.setVibrate(longArrayOf(0L, 180L, 90L, 180L))
            }
        }

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notifId = (conversationId ?: System.currentTimeMillis().toString()).hashCode()
        manager.notify(notifId, builder.build())
    }

    fun showTestNotification(context: Context, prefs: AppPreferences): Boolean {
        if (!hasPostNotificationPermission(context)) return false
        SiamChatMessagingService.createNotificationChannels(context)
        val appContext = context.applicationContext
        val channelId = appContext.getString(R.string.notification_channel_direct_id)
        val tapIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            TEST_NOTIF_ID,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val body = if (prefs.showNotificationPreview) {
            "SHONGI message and call notifications are working on this device."
        } else {
            "New message alert preview is hidden."
        }
        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("SHONGI Alerts Active")
            .setContentText(body)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)

        if (!prefs.notificationSoundEnabled) {
            builder.setSilent(true)
        }
        if (prefs.notificationVibrateEnabled && prefs.notificationSoundEnabled) {
            builder.setVibrate(longArrayOf(0L, 160L, 80L, 160L))
        }

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.notify(TEST_NOTIF_ID, builder.build())
        return true
    }
}
