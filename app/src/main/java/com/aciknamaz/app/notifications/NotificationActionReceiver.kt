package com.aciknamaz.app.notifications

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.aciknamaz.app.App
import com.aciknamaz.app.R
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.prayer
import kotlinx.coroutines.launch
import java.time.LocalDate

class NotificationActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        val stopAlarm = intent.getBooleanExtra(EXTRA_STOP_ALARM, false)
        if (notificationId >= 0) {
            NotificationManagerCompat.from(context).cancel(notificationId)
            (context.applicationContext as? App)?.container?.prayerNotificationManager
                ?.onNotificationRemoved(notificationId)
        }
        if (stopAlarm) {
            context.stopService(Intent(context, AlarmService::class.java))
        }
        when (intent.action) {
            ACTION_MARK_PRAYED -> {
                val timeKey = intent.getStringExtra(EXTRA_TIME_KEY)
                    ?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() }
                    ?: return
                val target = markTarget(timeKey, intent.getStringExtra(EXTRA_DATE)) ?: return
                val app = context.applicationContext as? App ?: return
                val pendingResult = goAsync()
                app.container.applicationScope.launch {
                    runCatching {
                        app.container.prayerRecordRepository.setCompleted(target.first, target.second, true)
                    }
                    pendingResult.finish()
                }
            }
            ACTION_DISMISS -> Unit
        }
    }

    companion object {
        private const val ACTION_MARK_PRAYED = "com.aciknamaz.app.action.MARK_PRAYED"
        private const val ACTION_DISMISS = "com.aciknamaz.app.action.DISMISS_NOTIFICATION"
        private const val EXTRA_TIME_KEY = "time_key"
        private const val EXTRA_DATE = "date"
        private const val EXTRA_NOTIFICATION_ID = "notification_id"
        private const val EXTRA_STOP_ALARM = "stop_alarm"

        private const val REQUEST_MARK = 1
        private const val REQUEST_DISMISS = 2

        fun markPendingIntent(
            context: Context,
            requestCode: Int,
            notificationId: Int,
            timeKey: TimeKey?,
            date: String?,
            stopAlarm: Boolean,
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java)
                .setAction(ACTION_MARK_PRAYED)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                .putExtra(EXTRA_STOP_ALARM, stopAlarm)
                .apply {
                    if (timeKey != null) putExtra(EXTRA_TIME_KEY, timeKey.name)
                    if (date != null) putExtra(EXTRA_DATE, date)
                }
            return PendingIntent.getBroadcast(
                context,
                requestCode * 10 + REQUEST_MARK,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        fun dismissPendingIntent(
            context: Context,
            requestCode: Int,
            notificationId: Int,
            stopAlarm: Boolean,
        ): PendingIntent {
            val intent = Intent(context, NotificationActionReceiver::class.java)
                .setAction(ACTION_DISMISS)
                .putExtra(EXTRA_NOTIFICATION_ID, notificationId)
                .putExtra(EXTRA_STOP_ALARM, stopAlarm)
            return PendingIntent.getBroadcast(
                context,
                requestCode * 10 + REQUEST_DISMISS,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        internal fun markTarget(timeKey: TimeKey, dateText: String?): Pair<LocalDate, Prayer>? {
            val prayer = timeKey.prayer ?: return null
            val date = dateText?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now(TR_ZONE)
            return date to prayer
        }
    }
}
