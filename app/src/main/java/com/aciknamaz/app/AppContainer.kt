package com.aciknamaz.app

import android.content.Context
import androidx.room.Room
import com.aciknamaz.app.data.local.NamazDatabase
import com.aciknamaz.app.data.remote.EzanVaktiSource
import com.aciknamaz.app.data.remote.HttpJsonClient
import com.aciknamaz.app.data.remote.MtopalSource
import com.aciknamaz.app.data.repository.LocationRepository
import com.aciknamaz.app.data.repository.PrayerRecordRepository
import com.aciknamaz.app.data.repository.PrayerTimesRepository
import com.aciknamaz.app.data.repository.SettingsRepository
import com.aciknamaz.app.data.repository.VerseRepository
import com.aciknamaz.app.notifications.AlarmScheduler
import com.aciknamaz.app.notifications.NotificationChannelManager
import com.aciknamaz.app.notifications.PrayerNotificationManager
import com.aciknamaz.app.qibla.LocationProvider
import com.aciknamaz.app.update.UpdateCenter
import com.aciknamaz.app.update.UpdateRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    private val http = HttpJsonClient()
    private val database = Room.databaseBuilder(appContext, NamazDatabase::class.java, "namaz.db").build()
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val settingsRepository = SettingsRepository(appContext)
    val locationRepository = LocationRepository(appContext, http, settingsRepository)
    val prayerTimesRepository = PrayerTimesRepository(
        context = appContext,
        primary = EzanVaktiSource(http),
        fallback = MtopalSource(http),
        settingsRepository = settingsRepository,
    )
    val prayerRecordRepository = PrayerRecordRepository(database.prayerRecordDao())
    val verseRepository = VerseRepository(appContext)
    val locationProvider = LocationProvider(appContext)
    val updateRepository = UpdateRepository(appContext)
    val updateCenter = UpdateCenter(appContext, updateRepository, applicationScope)
    val channelManager = NotificationChannelManager(appContext)
    val prayerNotificationManager = PrayerNotificationManager(
        context = appContext,
        settingsRepository = settingsRepository,
        prayerTimesRepository = prayerTimesRepository,
    )
    val alarmScheduler = AlarmScheduler(
        context = appContext,
        settingsRepository = settingsRepository,
        prayerTimesRepository = prayerTimesRepository,
        channelManager = channelManager,
    )
}
