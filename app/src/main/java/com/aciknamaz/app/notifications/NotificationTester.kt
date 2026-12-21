package com.aciknamaz.app.notifications

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.aciknamaz.app.App
import com.aciknamaz.app.R
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.prayer
import java.time.LocalDate

object NotificationTester {
    internal const val TEST_ALARM_NOTIFICATION_ID = 19997

    @SuppressLint("MissingPermission")
    fun showTest(context: Context, config: NotificationConfig): Boolean {
        if (config.alertStyle == AlertStyle.ALARM) {
            val app = context.applicationContext as? App ?: return false
            val channelId = app.container.channelManager.ensureTestChannel(config)
            val spec = AlarmSpec(
                title = "Test alarmı",
                soundUri = config.soundUri,
                vibration = config.vibration,
                notificationId = TEST_ALARM_NOTIFICATION_ID,
                channelId = channelId,
                timeKey = config.timeKey,
                date = LocalDate.now(TR_ZONE).toString(),
            )
            if (!AlarmService.start(context, spec)) return false
            return runCatching {
                context.startActivity(AlarmActivity.previewIntent(context, config, channelId))
                true
            }.getOrDefault(false)
        }
        if (!NotificationReceiver.hasNotificationPermission(context)) return false
        val app = context.applicationContext as? App ?: return false
        val channelId = app.container.channelManager.ensureTestChannel(config)
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val contentIntent = PendingIntent.getActivity(
            context,
            TEST_REQUEST_CODE,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle("Test bildirimi")
            .setContentText("${config.timeKey.label} bildirimi çalışıyor.")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
        if (config.timeKey.prayer != null) {
            builder.addAction(
                R.drawable.ic_action_done,
                "Kıldım",
                NotificationActionReceiver.markPendingIntent(
                    context = context,
                    requestCode = TEST_REQUEST_CODE,
                    notificationId = TEST_NOTIFICATION_ID,
                    timeKey = config.timeKey,
                    date = LocalDate.now(TR_ZONE).toString(),
                    stopAlarm = false,
                ),
            )
        }
        NotificationManagerCompat.from(context).notify(TEST_NOTIFICATION_ID, builder.build())
        return true
    }

    fun cancelTest(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(TEST_NOTIFICATION_ID)
    }

    private const val TEST_REQUEST_CODE = 19999
    private const val TEST_NOTIFICATION_ID = 19998
}
