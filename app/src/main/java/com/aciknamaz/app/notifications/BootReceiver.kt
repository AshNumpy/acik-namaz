package com.aciknamaz.app.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.aciknamaz.app.App
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in HANDLED_ACTIONS) return
        val app = context.applicationContext as? App ?: return
        val pendingResult = goAsync()
        app.container.applicationScope.launch {
            runCatching { app.container.alarmScheduler.rescheduleAll() }
            pendingResult.finish()
        }
    }

    companion object {
        private val HANDLED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
