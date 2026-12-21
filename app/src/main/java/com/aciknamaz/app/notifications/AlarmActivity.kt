package com.aciknamaz.app.notifications

import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Alarm
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import com.aciknamaz.app.App
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.prayer
import com.aciknamaz.app.domain.formatTime
import com.aciknamaz.app.ui.components.PrimaryActionButton
import com.aciknamaz.app.ui.theme.AcikNamazTheme
import com.aciknamaz.app.ui.theme.NamazTheme
import com.aciknamaz.app.ui.theme.Radius
import com.aciknamaz.app.ui.theme.Sizes
import com.aciknamaz.app.ui.theme.Spacing
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class AlarmActivity : ComponentActivity() {
    private val specState = mutableStateOf<AlarmSpec?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        showOverLockscreen()
        volumeControlStream = AudioManager.STREAM_ALARM
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        applySpec(parseSpec(intent))

        setContent {
            val spec = specState.value ?: return@setContent
            AcikNamazTheme(darkTheme = isSystemInDarkTheme()) {
                AlarmScreen(
                    spec = spec,
                    onDismiss = ::dismissAlarm,
                    onMarkPrayed = ::markPrayedAndDismiss,
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applySpec(parseSpec(intent))
    }

    private fun applySpec(spec: AlarmSpec?) {
        if (spec == null) {
            finish()
            return
        }
        val previous = specState.value
        if (previous != null && previous.notificationId >= 0 && previous.notificationId != spec.notificationId) {
            NotificationManagerCompat.from(this).cancel(previous.notificationId)
        }
        specState.value = spec
        if (!AlarmService.isRunning) {
            AlarmService.start(this, spec)
        }
    }

    private fun markPrayedAndDismiss() {
        val spec = specState.value
        val prayer = spec?.timeKey?.prayer
        if (prayer != null) {
            val date = spec.date?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now(TR_ZONE)
            val app = application as? App
            if (app != null) {
                app.container.applicationScope.launch {
                    runCatching { app.container.prayerRecordRepository.setCompleted(date, prayer, true) }
                }
            }
        }
        dismissAlarm()
    }

    private fun dismissAlarm() {
        stopService(Intent(this, AlarmService::class.java))
        val notificationId = specState.value?.notificationId
        if (notificationId != null && notificationId >= 0) {
            NotificationManagerCompat.from(this).cancel(notificationId)
        }
        finish()
    }

    private fun parseSpec(intent: Intent?): AlarmSpec? {
        if (intent == null) return null
        return AlarmSpec(
            title = intent.getStringExtra(EXTRA_ALARM_TITLE) ?: "Namaz vakti",
            soundUri = intent.getStringExtra(EXTRA_ALARM_SOUND_URI),
            vibration = intent.getBooleanExtra(EXTRA_ALARM_VIBRATION, true),
            notificationId = intent.getIntExtra(EXTRA_ALARM_NOTIFICATION_ID, -1),
            channelId = intent.getStringExtra(EXTRA_ALARM_CHANNEL_ID),
            timeKey = intent.getStringExtra(EXTRA_ALARM_TIME_KEY)
                ?.let { runCatching { TimeKey.valueOf(it) }.getOrNull() },
            date = intent.getStringExtra(EXTRA_ALARM_DATE),
        )
    }

    private fun showOverLockscreen() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD,
            )
        }
    }

    companion object {
        private const val ACTION_SHOW = "com.aciknamaz.app.action.SHOW_ALARM"

        fun intentFor(
            context: Context,
            title: String,
            soundUri: String?,
            vibration: Boolean,
            notificationId: Int,
            channelId: String?,
            timeKey: TimeKey? = null,
            date: String? = null,
        ): Intent = Intent(context, AlarmActivity::class.java)
            .setAction(ACTION_SHOW)
            .putExtra(EXTRA_ALARM_TITLE, title)
            .putExtra(EXTRA_ALARM_SOUND_URI, soundUri)
            .putExtra(EXTRA_ALARM_VIBRATION, vibration)
            .putExtra(EXTRA_ALARM_NOTIFICATION_ID, notificationId)
            .apply {
                if (channelId != null) putExtra(EXTRA_ALARM_CHANNEL_ID, channelId)
                if (timeKey != null) putExtra(EXTRA_ALARM_TIME_KEY, timeKey.name)
                if (date != null) putExtra(EXTRA_ALARM_DATE, date)
            }
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        fun previewIntent(context: Context, config: NotificationConfig, channelId: String): Intent = intentFor(
            context = context,
            title = "Test alarmı",
            soundUri = config.soundUri,
            vibration = config.vibration,
            notificationId = NotificationTester.TEST_ALARM_NOTIFICATION_ID,
            channelId = channelId,
            timeKey = config.timeKey,
            date = LocalDate.now(TR_ZONE).toString(),
        )
    }
}

@androidx.compose.runtime.Composable
private fun AlarmScreen(spec: AlarmSpec, onDismiss: () -> Unit, onMarkPrayed: () -> Unit) {
    BackHandler(enabled = true) { }
    val canMark = spec.timeKey?.prayer != null
    var now by remember { mutableStateOf(LocalTime.now(TR_ZONE)) }
    LaunchedEffect(Unit) {
        while (true) {
            now = LocalTime.now(TR_ZONE)
            delay(1000)
        }
    }
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = Spacing.xxl, vertical = Spacing.xxl),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(0.7f))
            Icon(
                Icons.Outlined.Alarm,
                contentDescription = null,
                tint = NamazTheme.colors.accent,
                modifier = Modifier.size(40.dp),
            )
            Spacer(Modifier.height(Spacing.md))
            Text(
                "AÇIK NAMAZ",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(Spacing.xxl))
            Text(
                formatTime(now),
                style = MaterialTheme.typography.displayMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(Spacing.lg))
            Text(
                spec.title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.weight(1f))
            Text(
                if (canMark) "Kıldıysan işaretle; alarm durur." else "Alarmı durdurmak için Kapat'a bas",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(Spacing.lg))
            if (canMark) {
                PrimaryActionButton(
                    text = "Kıldım",
                    onClick = onMarkPrayed,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(Spacing.sm))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(Sizes.touch),
                    shape = Radius.inner,
                    border = BorderStroke(Sizes.border, MaterialTheme.colorScheme.outline),
                ) {
                    Text("Kapat", style = MaterialTheme.typography.labelLarge)
                }
            } else {
                PrimaryActionButton(
                    text = "Kapat",
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.height(Spacing.sm))
        }
    }
}
