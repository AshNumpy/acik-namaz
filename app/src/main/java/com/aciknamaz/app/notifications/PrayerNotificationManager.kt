package com.aciknamaz.app.notifications

import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.aciknamaz.app.R
import com.aciknamaz.app.data.repository.PrayerTimesRepository
import com.aciknamaz.app.data.repository.SettingsRepository
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.UpcomingTime
import com.aciknamaz.app.domain.findNextTimeAfter
import com.aciknamaz.app.domain.nextPrayerText
import com.aciknamaz.app.domain.prayer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDateTime

class PrayerNotificationManager(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val prayerTimesRepository: PrayerTimesRepository,
) {
    private val notificationManager = NotificationManagerCompat.from(context)
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class CountdownRecord(
        val notificationId: Int,
        val requestCode: Int,
        val title: String,
        val channelId: String,
        val timeKey: String? = null,
        val date: String? = null,
        val fallbackContent: String,
        val targetEpochMs: Long,
        val targetKey: String,
    )

    @SuppressLint("MissingPermission")
    fun post(
        notificationId: Int,
        requestCode: Int,
        channelId: String,
        title: String,
        timeKey: TimeKey?,
        date: String?,
        target: UpcomingTime?,
        fallbackContent: String = DEFAULT_CONTENT,
    ) {
        if (target != null) {
            val record = CountdownRecord(
                notificationId = notificationId,
                requestCode = requestCode,
                title = title,
                channelId = channelId,
                timeKey = timeKey?.name,
                date = date,
                fallbackContent = fallbackContent,
                targetEpochMs = target.epochMillis(),
                targetKey = target.timeKey.name,
            )
            saveRecord(record)
            notificationManager.notify(notificationId, buildNotification(record))
            scheduleRefresh(record)
        } else {
            removeRecord(notificationId)
            cancelRefresh(notificationId)
            val notification = buildNotification(
                notificationId = notificationId,
                requestCode = requestCode,
                channelId = channelId,
                title = title,
                contentText = fallbackContent,
                timeKey = timeKey,
                date = date,
                targetEpochMs = null,
            )
            notificationManager.notify(notificationId, notification)
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun refresh(notificationId: Int) {
        val record = loadRecord(notificationId) ?: return
        if (!isNotificationActive(notificationId)) {
            removeRecord(notificationId)
            cancelRefresh(notificationId)
            return
        }
        val reference = Instant.ofEpochMilli(maxOf(record.targetEpochMs, System.currentTimeMillis()))
        val next = findNextTarget(reference) ?: return
        val updated = record.copy(
            targetEpochMs = next.epochMillis(),
            targetKey = next.timeKey.name,
        )
        saveRecord(updated)
        notificationManager.notify(notificationId, buildNotification(updated))
        scheduleRefresh(updated)
    }

    fun onNotificationRemoved(notificationId: Int) {
        removeRecord(notificationId)
        cancelRefresh(notificationId)
    }

    suspend fun nextTargetNow(): UpcomingTime? = findNextTarget(Instant.now())

    private suspend fun findNextTarget(reference: Instant): UpcomingTime? {
        val location = settingsRepository.current().location ?: return null
        val localReference = LocalDateTime.ofInstant(reference, TR_ZONE)
        val startDate = localReference.toLocalDate()
        val cached = prayerTimesRepository.loadCachedDays(location, startDate, 3)
        findNextTimeAfter(localReference, cached)?.let { return it }
        val loaded = prayerTimesRepository.loadDays(location, startDate, 3).getOrNull().orEmpty()
        return findNextTimeAfter(localReference, loaded)
    }

    private fun buildNotification(record: CountdownRecord): Notification {
        val key = runCatching { TimeKey.valueOf(record.targetKey) }.getOrNull()
        val content = if (key != null) {
            nextPrayerText(UpcomingTime.fromEpochMillis(record.targetEpochMs, key))
        } else {
            record.fallbackContent
        }
        return buildNotification(
            notificationId = record.notificationId,
            requestCode = record.requestCode,
            channelId = record.channelId,
            title = record.title,
            contentText = content,
            timeKey = record.timeKey?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() },
            date = record.date,
            targetEpochMs = record.targetEpochMs,
        )
    }

    private fun buildNotification(
        notificationId: Int,
        requestCode: Int,
        channelId: String,
        title: String,
        contentText: String,
        timeKey: TimeKey?,
        date: String?,
        targetEpochMs: Long?,
    ): Notification {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName) ?: Intent()
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val contentIntent = PendingIntent.getActivity(
            context,
            requestCode,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(title)
            .setContentText(contentText)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setDeleteIntent(CountdownReceiver.clearPendingIntent(context, notificationId))
        if (targetEpochMs != null) {
            builder.setWhen(targetEpochMs)
                .setShowWhen(true)
                .setUsesChronometer(true)
                .setChronometerCountDown(true)
        }
        if (timeKey?.prayer != null) {
            builder.addAction(
                R.drawable.ic_action_done,
                "Kıldım",
                NotificationActionReceiver.markPendingIntent(
                    context = context,
                    requestCode = requestCode,
                    notificationId = notificationId,
                    timeKey = timeKey,
                    date = date,
                    stopAlarm = false,
                ),
            )
        }
        return builder.build()
    }

    private fun isNotificationActive(notificationId: Int): Boolean {
        val active = runCatching { notificationManager.activeNotifications }.getOrNull() ?: return false
        return active.any { it.id == notificationId }
    }

    private fun scheduleRefresh(record: CountdownRecord) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            record.notificationId,
            CountdownReceiver.refreshIntent(context, record.notificationId),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val triggerAt = record.targetEpochMs
        val exact = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()
        try {
            if (exact) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            } else {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
            }
        } catch (e: SecurityException) {
            alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
        }
    }

    private fun cancelRefresh(notificationId: Int) {
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            CountdownReceiver.refreshIntent(context, notificationId),
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        ) ?: return
        alarmManager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun loadRecord(notificationId: Int): CountdownRecord? = synchronized(prefs) {
        val raw = prefs.getString(keyFor(notificationId), null) ?: return null
        runCatching { json.decodeFromString(CountdownRecord.serializer(), raw) }.getOrNull()
    }

    private fun saveRecord(record: CountdownRecord) {
        synchronized(prefs) {
            prefs.edit()
                .putString(keyFor(record.notificationId), json.encodeToString(CountdownRecord.serializer(), record))
                .apply()
        }
    }

    private fun removeRecord(notificationId: Int) {
        synchronized(prefs) {
            prefs.edit().remove(keyFor(notificationId)).apply()
        }
    }

    private fun keyFor(notificationId: Int): String = "countdown_$notificationId"

    companion object {
        const val DEFAULT_CONTENT = "Açık Namaz"
        private const val PREFS_NAME = "notification_countdown"
    }
}
