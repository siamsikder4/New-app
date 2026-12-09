package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.notifications.MessageNotificationTracker
import com.example.notifications.ShongiRealtimeCoordinator
import com.example.notifications.SiamChatMessagingService

class ShongiApplication : Application(), ImageLoaderFactory {
    override fun onCreate() {
        super.onCreate()
        MessageNotificationTracker.cancelLegacySyncNotification(this)
        runCatching { SiamChatMessagingService.createNotificationChannels(this) }
        ShongiRealtimeCoordinator.init(this)
    }

    override fun newImageLoader(): ImageLoader =
        ImageLoader.Builder(this)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil_image_cache"))
                    .maxSizeBytes(50L * 1024L * 1024L)
                    .build()
            }
            .allowRgb565(true)
            .crossfade(false)
            .build()
}
