package com.aciknamaz.app.notifications

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.Ringtone
import android.net.Uri
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aciknamaz.app.R
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.prayer

internal const val EXTRA_ALARM_TITLE = "title"
internal const val EXTRA_ALARM_SOUND_URI = "sound_uri"
internal const val EXTRA_ALARM_VIBRATION = "vibration"
internal const val EXTRA_ALARM_NOTIFICATION_ID = "notification_id"
internal const val EXTRA_ALARM_CHANNEL_ID = "channel_id"
internal const val EXTRA_ALARM_TIME_KEY = "time_key"
internal const val EXTRA_ALARM_DATE = "date"

internal data class AlarmSpec(
    val title: String,
    val soundUri: String?,
    val vibration: Boolean,
    val notificationId: Int,
    val channelId: String?,
    val timeKey: TimeKey? = null,
    val date: String? = null,
)

class AlarmService : Service() {
    private lateinit var soundPlayer: AlarmSoundPlayer
    private var currentSpec: AlarmSpec? = null
    private var currentId: Int = -1

    override fun onCreate() {
        super.onCreate()
        soundPlayer = AlarmSoundPlayer(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val spec = parseSpec(intent) ?: run {
                    stopSelf()
                    return START_NOT_STICKY
                }
                startAlarm(spec)
            }
            ACTION_STOP -> stopAlarm()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        if (::soundPlayer.isInitialized) soundPlayer.stop()
        isRunning = false
        super.onDestroy()
    }

    private fun startAlarm(spec: AlarmSpec) {
        val channelId = spec.channelId ?: run {
            stopSelf()
            return
        }
        if (isRunning && currentSpec == spec) {
            return
        }
        if (currentId >= 0 && currentId != spec.notificationId) {
            NotificationManagerCompat.from(this).cancel(currentId)
        }
        currentSpec = spec
        currentId = spec.notificationId
        val notification = buildNotification(spec, channelId)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(spec.notificationId, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(spec.notificationId, notification)
        }
        isRunning = true
        soundPlayer.start(spec.soundUri, spec.vibration)
    }

    private fun stopAlarm() {
        if (::soundPlayer.isInitialized) soundPlayer.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        if (currentId >= 0) {
            NotificationManagerCompat.from(this).cancel(currentId)
        }
        currentSpec = null
        currentId = -1
        isRunning = false
        stopSelf()
    }

    private fun buildNotification(spec: AlarmSpec, channelId: String): Notification {
        val activityIntent = AlarmActivity.intentFor(
            context = this,
            title = spec.title,
            soundUri = spec.soundUri,
            vibration = spec.vibration,
            notificationId = spec.notificationId,
            channelId = channelId,
            timeKey = spec.timeKey,
            date = spec.date,
        )
        val contentIntent = PendingIntent.getActivity(
            this,
            spec.notificationId,
            activityIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stopIntent = PendingIntent.getService(
            this,
            spec.notificationId,
            Intent(this, AlarmService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val builder = NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_stat_notify)
            .setContentTitle(spec.title)
            .setContentText("Durdurmak için dokun")
            .setContentIntent(contentIntent)
            .setFullScreenIntent(contentIntent, true)
            .setAutoCancel(false)
            .setOngoing(true)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setPriority(NotificationCompat.PRIORITY_MAX)
        if (spec.timeKey?.prayer != null) {
            builder.addAction(
                R.drawable.ic_action_done,
                "Kıldım",
                NotificationActionReceiver.markPendingIntent(
                    context = this,
                    requestCode = spec.notificationId,
                    notificationId = spec.notificationId,
                    timeKey = spec.timeKey,
                    date = spec.date,
                    stopAlarm = true,
                ),
            )
        }
        builder.addAction(R.drawable.ic_stat_notify, "Kapat", stopIntent)
        return builder.build()
    }

    private fun parseSpec(intent: Intent): AlarmSpec? {
        val title = intent.getStringExtra(EXTRA_ALARM_TITLE) ?: return null
        val channelId = intent.getStringExtra(EXTRA_ALARM_CHANNEL_ID) ?: return null
        return AlarmSpec(
            title = title,
            soundUri = intent.getStringExtra(EXTRA_ALARM_SOUND_URI),
            vibration = intent.getBooleanExtra(EXTRA_ALARM_VIBRATION, true),
            notificationId = intent.getIntExtra(EXTRA_ALARM_NOTIFICATION_ID, -1),
            channelId = channelId,
            timeKey = intent.getStringExtra(EXTRA_ALARM_TIME_KEY)
                ?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() },
            date = intent.getStringExtra(EXTRA_ALARM_DATE),
        )
    }

    companion object {
        private const val ACTION_START = "com.aciknamaz.app.action.START_ALARM"
        private const val ACTION_STOP = "com.aciknamaz.app.action.STOP_ALARM"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun startIntent(
            context: Context,
            title: String,
            soundUri: String?,
            vibration: Boolean,
            notificationId: Int,
            channelId: String,
            timeKey: TimeKey? = null,
            date: String? = null,
        ): Intent = Intent(context, AlarmService::class.java)
            .setAction(ACTION_START)
            .putExtra(EXTRA_ALARM_TITLE, title)
            .putExtra(EXTRA_ALARM_SOUND_URI, soundUri)
            .putExtra(EXTRA_ALARM_VIBRATION, vibration)
            .putExtra(EXTRA_ALARM_NOTIFICATION_ID, notificationId)
            .putExtra(EXTRA_ALARM_CHANNEL_ID, channelId)
            .apply {
                if (timeKey != null) putExtra(EXTRA_ALARM_TIME_KEY, timeKey.name)
                if (date != null) putExtra(EXTRA_ALARM_DATE, date)
            }

        internal fun start(context: Context, spec: AlarmSpec): Boolean {
            val channelId = spec.channelId ?: return false
            return runCatching {
                ContextCompat.startForegroundService(
                    context,
                    startIntent(
                        context = context,
                        title = spec.title,
                        soundUri = spec.soundUri,
                        vibration = spec.vibration,
                        notificationId = spec.notificationId,
                        channelId = channelId,
                        timeKey = spec.timeKey,
                        date = spec.date,
                    ),
                )
            }.isSuccess
        }
    }
}

internal class AlarmSoundPlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var ringtone: Ringtone? = null
    private var vibrator: Vibrator? = null

    fun start(soundUri: String?, vibration: Boolean) {
        stop()
        if (soundUri != "silent") {
            val custom = soundUri?.let { runCatching { Uri.parse(it) }.getOrNull() }
            val started = custom?.let { startMediaPlayer(it) } ?: false
            if (!started) {
                runCatching { startMediaPlayer(Settings.System.DEFAULT_ALARM_ALERT_URI) }
            }
        }
        if (vibration) startVibration()
    }

    fun stop() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        vibrator = null
    }

    private fun startMediaPlayer(uri: Uri): Boolean {
        val mp = MediaPlayer()
        return try {
            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            mp.setWakeMode(context, PowerManager.PARTIAL_WAKE_LOCK)
            mp.setAudioAttributes(attrs)
            mp.setDataSource(context, uri)
            mp.isLooping = true
            mp.setOnErrorListener { _, _, _ ->
                runCatching { mp.release() }
                if (player === mp) player = null
                true
            }
            mp.prepare()
            mp.start()
            player = mp
            true
        } catch (t: Throwable) {
            runCatching { mp.release() }
            false
        }
    }

    private fun startVibration() {
        runCatching {
            val vib = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Vibrator::class.java)
            } ?: return
            vibrator = vib
            val pattern = longArrayOf(0, 700, 400, 700, 400)
            vib.vibrate(VibrationEffect.createWaveform(pattern, 0))
        }
    }
}
