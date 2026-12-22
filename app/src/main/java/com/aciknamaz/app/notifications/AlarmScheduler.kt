package com.aciknamaz.app.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.aciknamaz.app.data.repository.PrayerTimesRepository
import com.aciknamaz.app.data.repository.SettingsRepository
import com.aciknamaz.app.domain.NotificationPlanner
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.findNextTimeAfter
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.time.LocalDate
import java.time.LocalDateTime

class AlarmScheduler(
    private val context: Context,
    private val settingsRepository: SettingsRepository,
    private val prayerTimesRepository: PrayerTimesRepository,
    private val channelManager: NotificationChannelManager,
) {
    private val alarmManager = context.getSystemService(AlarmManager::class.java)
    private val prefs = context.getSharedPreferences("alarms", Context.MODE_PRIVATE)
    private val mutex = Mutex()

    fun canScheduleExactAlarms(): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S || alarmManager.canScheduleExactAlarms()

    suspend fun rescheduleAll() = mutex.withLock {
        val settings = settingsRepository.current()
        val oldCodes = prefs.getStringSet(KEY_CODES, emptySet()).orEmpty()
            .mapNotNull { it.toIntOrNull() }
        oldCodes.forEach { cancelRequest(it) }

        val location = settings.location
        if (location == null) {
            prefs.edit().remove(KEY_CODES).apply()
            channelManager.deleteUnusedChannels(emptySet())
            return@withLock
        }

        val today = LocalDate.now(TR_ZONE)
        val days = NotificationPlanner.monthsNeeded(today)
            .flatMap { month -> prayerTimesRepository.getMonth(location, month).getOrNull()?.days.orEmpty() }
            .distinctBy { it.date }
        val events = NotificationPlanner.plan(
            now = LocalDateTime.now(TR_ZONE),
            days = days,
            configs = settings.notifications,
        )

        val activeChannels = mutableSetOf<String>()
        val scheduledCodes = mutableSetOf<String>()
        val exact = canScheduleExactAlarms()
        events.forEach { event ->
            val config = settings.notifications[event.timeKey] ?: return@forEach
            val channelId = channelManager.ensureChannel(config, event.variant)
            activeChannels += channelId
            val eventTime = event.triggerAt.atZone(TR_ZONE).toLocalDateTime()
            val nextTime = findNextTimeAfter(eventTime, days)
            val intent = NotificationReceiver.intentFor(context, event, channelId, config, nextTime)
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                event.requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            try {
                if (exact) {
                    alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.triggerAt.toEpochMilli(), pendingIntent)
                } else {
                    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.triggerAt.toEpochMilli(), pendingIntent)
                }
                scheduledCodes += event.requestCode.toString()
            } catch (e: SecurityException) {
                alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, event.triggerAt.toEpochMilli(), pendingIntent)
                scheduledCodes += event.requestCode.toString()
            }
        }
        channelManager.deleteUnusedChannels(activeChannels)
        prefs.edit().putStringSet(KEY_CODES, scheduledCodes).apply()
    }

    private fun cancelRequest(requestCode: Int) {
        val intent = Intent(context, NotificationReceiver::class.java).setAction(NotificationReceiver.ACTION_SHOW)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        pendingIntent?.cancel()
    }

    companion object {
        private const val KEY_CODES = "scheduled_request_codes"
    }
}
