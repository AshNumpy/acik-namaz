package com.aciknamaz.app.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.NotificationVariant
import com.aciknamaz.app.domain.TimeKey

class NotificationChannelManager(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun channelId(config: NotificationConfig, variant: NotificationVariant): String {
        val variantKey = if (variant == NotificationVariant.AT_TIME) "at" else "before"
        return "evt_${config.timeKey.name.lowercase()}_${variantKey}_${soundKey(config.soundUri)}_${if (config.vibration) 1 else 0}"
    }

    fun ensureChannel(config: NotificationConfig, variant: NotificationVariant): String {
        val id = channelId(config, variant)
        val variantName = if (variant == NotificationVariant.AT_TIME) "vakti" else "öncesi"
        val channel = buildChannel(
            id = id,
            name = "${config.timeKey.label} $variantName",
            description = "${config.timeKey.label} bildirimi",
            soundUri = config.soundUri,
            vibration = config.vibration,
        )
        manager.createNotificationChannel(channel)
        return id
    }

    fun ensureTestChannel(config: NotificationConfig): String {
        manager.notificationChannels.filter { it.id.startsWith("test_") }.forEach { manager.deleteNotificationChannel(it.id) }
        val id = "test_${config.timeKey.name.lowercase()}_${soundKey(config.soundUri)}_${if (config.vibration) 1 else 0}"
        val channel = buildChannel(
            id = id,
            name = "Test bildirimi",
            description = "Bildirim testi",
            soundUri = config.soundUri,
            vibration = config.vibration,
        )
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
    ): NotificationChannel = NotificationChannel(id, name, NotificationManager.IMPORTANCE_HIGH).apply {
        this.description = description
        lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        enableVibration(vibration)
        if (vibration) {
            vibrationPattern = longArrayOf(0, 300, 200, 300)
        }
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

    private fun soundKey(soundUri: String?): String = when {
        soundUri == null -> "default"
        soundUri == "silent" -> "silent"
        else -> "u" + Integer.toHexString(soundUri.hashCode())
    }
}
