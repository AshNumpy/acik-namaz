package com.aciknamaz.app

import android.app.Application
import kotlinx.coroutines.launch

class App : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.applicationScope.launch {
            runCatching { container.alarmScheduler.rescheduleAll() }
        }
    }
}
