package com.aciknamaz.app.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aciknamaz.app.App
import com.aciknamaz.app.R
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.NotificationEvent
import com.aciknamaz.app.domain.NotificationPlanner
import com.aciknamaz.app.domain.NotificationVariant
import com.aciknamaz.app.domain.TimeKey
import kotlinx.coroutines.launch

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SHOW) return
        val timeKey = intent.getStringExtra(EXTRA_TIME_KEY)?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() } ?: return
        val variant = intent.getStringExtra(EXTRA_VARIANT)?.let { runCatching { NotificationVariant.valueOf(it) }.getOrNull() } ?: return
        val beforeMinutes = intent.getIntExtra(EXTRA_BEFORE_MINUTES, 0)
        val requestCode = intent.getIntExtra(EXTRA_REQUEST_CODE, 0)
        val channelId = intent.getStringExtra(EXTRA_CHANNEL_ID) ?: return
        val alarm = intent.getBooleanExtra(EXTRA_ALARM, false)
        val soundUri = intent.getStringExtra(EXTRA_SOUND_URI)
        val vibration = intent.getBooleanExtra(EXTRA_VIBRATION, true)
        val app = context.applicationContext as? App
        val title = NotificationPlanner.title(timeKey, variant, beforeMinutes)

        if (alarm) {
            val started = AlarmService.start(
                context,
                AlarmSpec(
                    title = title,
                    soundUri = soundUri,
                    vibration = vibration,
                    notificationId = requestCode,
                    channelId = channelId,
                ),
            )
            if (!started && hasNotificationPermission(context)) {
                val fallbackChannel = (app?.container?.channelManager ?: NotificationChannelManager(context))
                    .ensureFallbackAlarmChannel(timeKey, variant, soundUri, vibration)
                postFallbackAlarm(context, requestCode, title, soundUri, vibration, fallbackChannel)
            }
        } else if (hasNotificationPermission(context)) {
            val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            val contentIntent = PendingIntent.getActivity(
                context,
                requestCode,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            val notification = NotificationCompat.Builder(context, channelId)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setContentTitle(title)
                .setContentText("Açık Namaz")
                .setContentIntent(contentIntent)
                .setAutoCancel(true)
                .setCategory(NotificationCompat.CATEGORY_REMINDER)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()
            notifySafe(context, requestCode, notification)
        }

        if (app != null) {
            val pendingResult = goAsync()
            app.container.applicationScope.launch {
                runCatching { app.container.alarmScheduler.rescheduleAll() }
                pendingResult.finish()
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun notifySafe(context: Context, id: Int, notification: android.app.Notification) {
        if (!hasNotificationPermission(context)) return
        NotificationManagerCompat.from(context).notify(id, notification)
    }

    @SuppressLint("MissingPermission")
    private fun postFallbackAlarm(
        context: Context,
        requestCode: Int,
        title: String,
        soundUri: String?,
        vibration: Boolean,
        channelId: String,
    ) {
        val alarmIntent = AlarmActivity.intentFor(
            context = context,
            title = title,
            soundUri = soundUri,
            vibration = vibration,
            notificationId = requestCode,
            channelId = channelId,
        )
        val alarmPendingIntent = PendingIntent.getActivity(
            context,
            requestCode,
            alarmIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText("Durdurmak için dokun")
            .setContentIntent(alarmPendingIntent)
            .setFullScreenIntent(alarmPendingIntent, true)
            .setAutoCancel(false)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .build()
        notifySafe(context, requestCode, notification)
    }

    companion object {
        const val ACTION_SHOW = "com.aciknamaz.app.action.SHOW_PRAYER_NOTIFICATION"
        const val EXTRA_TIME_KEY = "time_key"
        const val EXTRA_VARIANT = "variant"
        const val EXTRA_BEFORE_MINUTES = "before_minutes"
        const val EXTRA_REQUEST_CODE = "request_code"
        const val EXTRA_CHANNEL_ID = "channel_id"
        const val EXTRA_ALARM = "alarm"
        const val EXTRA_SOUND_URI = "sound_uri"
        const val EXTRA_VIBRATION = "vibration"

        fun intentFor(context: Context, event: NotificationEvent, channelId: String, config: NotificationConfig): Intent =
            Intent(context, NotificationReceiver::class.java)
                .setAction(ACTION_SHOW)
                .putExtra(EXTRA_TIME_KEY, event.timeKey.name)
                .putExtra(EXTRA_VARIANT, event.variant.name)
                .putExtra(EXTRA_BEFORE_MINUTES, event.beforeMinutes)
                .putExtra(EXTRA_REQUEST_CODE, event.requestCode)
                .putExtra(EXTRA_CHANNEL_ID, channelId)
                .putExtra(EXTRA_ALARM, config.alertStyle == AlertStyle.ALARM)
                .putExtra(EXTRA_VIBRATION, config.vibration)
                .apply { if (config.soundUri != null) putExtra(EXTRA_SOUND_URI, config.soundUri) }

        fun hasNotificationPermission(context: Context): Boolean {
            val runtimeGranted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            return runtimeGranted && NotificationManagerCompat.from(context).areNotificationsEnabled()
        }
    }
}
