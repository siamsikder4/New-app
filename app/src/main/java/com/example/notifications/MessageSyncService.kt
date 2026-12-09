package com.example.notifications

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder

/**
 * Legacy service retained only as a safe no-op shim; ongoing "Listening for real-time messages"
 * foreground notification has been removed in favor of silent ShongiRealtimeCoordinator + FCM.
 */
class MessageSyncService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        MessageNotificationTracker.cancelLegacySyncNotification(applicationContext)
        stopSelf()
        return START_NOT_STICKY
    }

    companion object {
        fun start(context: Context) {
            MessageNotificationTracker.cancelLegacySyncNotification(context)
        }

        fun stop(context: Context) {
            MessageNotificationTracker.cancelLegacySyncNotification(context)
            runCatching {
                context.applicationContext.stopService(Intent(context.applicationContext, MessageSyncService::class.java))
            }
        }
    }
}
