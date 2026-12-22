package com.aciknamaz.app.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aciknamaz.app.App
import kotlinx.coroutines.launch

class CountdownReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId < 0) return
        val app = context.applicationContext as? App ?: return
        val manager = app.container.prayerNotificationManager
        when (intent.action) {
            ACTION_CLEARED -> manager.onNotificationRemoved(notificationId)
            ACTION_REFRESH -> {
                val pendingResult = goAsync()
                app.container.applicationScope.launch {
                    runCatching { manager.refresh(notificationId) }
                    pendingResult.finish()
                }
            }
        }
    }

    companion object {
        private const val ACTION_REFRESH = "com.aciknamaz.app.action.REFRESH_COUNTDOWN"
        private const val ACTION_CLEARED = "com.aciknamaz.app.action.COUNTDOWN_CLEARED"
        private const val EXTRA_NOTIFICATION_ID = "notification_id"

        fun refreshIntent(context: Context, notificationId: Int): Intent =
            Intent(context, CountdownReceiver::class.java)
                .setAction(ACTION_REFRESH)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)

        fun clearPendingIntent(context: Context, notificationId: Int): PendingIntent {
            val intent = Intent(context, CountdownReceiver::class.java)
                .setAction(ACTION_CLEARED)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
            return PendingIntent.getBroadcast(
                context,
                notificationId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }
    }
}
