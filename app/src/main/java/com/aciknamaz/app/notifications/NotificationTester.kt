package com.aciknamaz.app.notifications

import android.content.Context
import com.aciknamaz.app.App
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.TR_ZONE
import java.time.LocalDate

object NotificationTester {
    internal const val TEST_ALARM_NOTIFICATION_ID = 19997

    suspend fun showTest(context: Context, config: NotificationConfig): Boolean {
        val app = context.applicationContext as? App ?: return false
        if (config.alertStyle == AlertStyle.ALARM) {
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
        val channelId = app.container.channelManager.ensureTestChannel(config)
        val next = app.container.prayerNotificationManager.nextTargetNow()
        app.container.prayerNotificationManager.post(
            notificationId = TEST_NOTIFICATION_ID,
            requestCode = TEST_REQUEST_CODE,
            channelId = channelId,
            title = "Test bildirimi",
            timeKey = config.timeKey,
            date = LocalDate.now(TR_ZONE).toString(),
            target = next,
            fallbackContent = "${config.timeKey.label} bildirimi çalışıyor.",
        )
        return true
    }

    fun cancelTest(context: Context) {
        context.getSystemService(android.app.NotificationManager::class.java)?.cancel(TEST_NOTIFICATION_ID)
        (context.applicationContext as? App)?.container?.prayerNotificationManager
            ?.onNotificationRemoved(TEST_NOTIFICATION_ID)
    }

    private const val TEST_REQUEST_CODE = 19999
    private const val TEST_NOTIFICATION_ID = 19998
}
