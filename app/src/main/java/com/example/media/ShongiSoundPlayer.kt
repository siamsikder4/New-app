package com.example.media

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import com.example.R

object ShongiSoundPlayer {
    @Volatile
    private var lastPlayedAtMs: Long = 0L

    fun playMessageChime(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastPlayedAtMs < 450L) return
        lastPlayedAtMs = now

        val appContext = context.applicationContext
        Handler(Looper.getMainLooper()).post {
            runCatching {
                val player = MediaPlayer.create(
                    appContext,
                    R.raw.shongi_chime,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                    0
                ) ?: return@post
                player.setOnCompletionListener { mp ->
                    runCatching { mp.release() }
                }
                player.setOnErrorListener { mp, _, _ ->
                    runCatching { mp.release() }
                    true
                }
                player.start()
            }
        }
    }
}
