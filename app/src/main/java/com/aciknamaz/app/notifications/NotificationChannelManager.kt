package com.aciknamaz.app.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.provider.Settings
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.NotificationVariant
import com.aciknamaz.app.domain.TimeKey

class NotificationChannelManager(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun channelId(config: NotificationConfig, variant: NotificationVariant): String {
        val variantKey = if (variant == NotificationVariant.AT_TIME) "at" else "before"
        val styleKey = if (config.alertStyle == AlertStyle.ALARM) "alarm" else "notif"
        return "evt_${config.timeKey.name.lowercase()}_${variantKey}_${styleKey}_${soundKey(config.soundUri)}_${if (config.vibration) 1 else 0}"
    }

    fun ensureChannel(config: NotificationConfig, variant: NotificationVariant): String {
        val id = channelId(config, variant)
        val alarm = config.alertStyle == AlertStyle.ALARM
        val variantName = if (variant == NotificationVariant.AT_TIME) "vakti" else "öncesi"
        val name = if (alarm) {
            if (variant == NotificationVariant.AT_TIME) "${config.timeKey.label} alarmı" else "${config.timeKey.label} öncesi alarmı"
        } else {
            "${config.timeKey.label} $variantName"
        }
        val channel = buildChannel(
            id = id,
            name = name,
            description = if (alarm) "${config.timeKey.label} alarmı" else "${config.timeKey.label} bildirimi",
            soundUri = config.soundUri,
            vibration = config.vibration,
            alarm = alarm,
        )
        manager.createNotificationChannel(channel)
        return id
    }

    fun ensureTestChannel(config: NotificationConfig): String {
        manager.notificationChannels.filter { it.id.startsWith("test_") }.forEach { manager.deleteNotificationChannel(it.id) }
        val alarm = config.alertStyle == AlertStyle.ALARM
        val id = "test_${config.timeKey.name.lowercase()}_${if (alarm) "alarm" else "notif"}_${soundKey(config.soundUri)}_${if (config.vibration) 1 else 0}"
        val channel = buildChannel(
            id = id,
            name = "Test bildirimi",
            description = "Bildirim testi",
            soundUri = config.soundUri,
            vibration = config.vibration,
            alarm = alarm,
        )
        manager.createNotificationChannel(channel)
        return id
    }

    fun ensureFallbackAlarmChannel(
        timeKey: TimeKey,
        variant: NotificationVariant,
        soundUri: String?,
        vibration: Boolean,
    ): String {
        val variantKey = if (variant == NotificationVariant.AT_TIME) "at" else "before"
        val id = "fallback_alarm_${timeKey.name.lowercase()}_${variantKey}_${soundKey(soundUri)}_${if (vibration) 1 else 0}"
        val channel = NotificationChannel(id, "${timeKey.label} alarmı", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "${timeKey.label} alarmı"
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            enableVibration(vibration)
            if (vibration) vibrationPattern = longArrayOf(0, 700, 400, 700)
            if (soundUri == "silent") {
                setSound(null, null)
            } else {
                val uri = soundUri?.let { Uri.parse(it) } ?: Settings.System.DEFAULT_ALARM_ALERT_URI
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(uri, attrs)
            }
        }
        manager.createNotificationChannel(channel)
        return id
    }

    fun deleteUnusedChannels(activeIds: Set<String>) {
        manager.notificationChannels.forEach { channel ->
            if (channel.id.startsWith("evt_") && channel.id !in activeIds) {
                manager.deleteNotificationChannel(channel.id)
            }
        }
    }

    private fun buildChannel(
        id: String,
        name: String,
        description: String,
        soundUri: String?,
        vibration: Boolean,
        alarm: Boolean,
    ): NotificationChannel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
        this.description = description
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        if (alarm) {
            // Alarm sesi ve titreşimi AlarmService tarafından kesilene kadar döngüde çalınır.
            enableVibration(false)
            setSound(null, null)
        } else {
            enableVibration(vibration)
            if (vibration) vibrationPattern = longArrayOf(0, 300, 200, 300)
            if (soundUri == "silent") {
                setSound(null, null)
            } else {
                val uri = soundUri?.let { Uri.parse(it) } ?: Settings.System.DEFAULT_NOTIFICATION_URI
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                setSound(uri, attrs)
            }
        }
    }

    private fun soundKey(soundUri: String?): String = when {
        soundUri == null -> "default"
        soundUri == "silent" -> "silent"
        else -> "u" + Integer.toHexString(soundUri.hashCode())
    }
}
