package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.MainActivity
import com.example.data.repository.CallRepository
import com.google.firebase.FirebaseApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class CallNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val callId = intent.getStringExtra(SiamChatMessagingService.EXTRA_CALL_ID) ?: return
        val action = intent.action ?: return
        val appContext = context.applicationContext

        ShongiRealtimeCoordinator.stopRinging()
        MessageNotificationTracker.cancelIncomingCallNotification(appContext, callId)

        if (FirebaseApp.getApps(appContext).isEmpty()) return
        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val repo = CallRepository(appContext)
                when (action) {
                    ACTION_ANSWER_CALL -> {
                        repo.answerCall(callId)
                        val openIntent = Intent(appContext, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                            putExtra(SiamChatMessagingService.EXTRA_CALL_ID, callId)
                        }
                        appContext.startActivity(openIntent)
                    }
                    ACTION_DECLINE_CALL -> {
                        repo.declineCall(callId)
                    }
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_ANSWER_CALL = "com.example.notifications.ACTION_ANSWER_CALL"
        const val ACTION_DECLINE_CALL = "com.example.notifications.ACTION_DECLINE_CALL"
    }
}
