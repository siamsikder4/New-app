package com.example

import android.app.Application
import com.example.notifications.MessageNotificationTracker
import com.example.notifications.ShongiRealtimeCoordinator
import com.example.notifications.SiamChatMessagingService

class ShongiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        MessageNotificationTracker.cancelLegacySyncNotification(this)
        runCatching { SiamChatMessagingService.createNotificationChannels(this) }
        ShongiRealtimeCoordinator.init(this)
    }
}
