package com.aciknamaz.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.defaultNotifications
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class NotificationDetailViewModel(
    private val container: AppContainer,
    val timeKey: TimeKey,
) : ViewModel() {
    private val fallback = defaultNotifications().getValue(timeKey)
    private var rescheduleJob: Job? = null

    val config: StateFlow<NotificationConfig> = container.settingsRepository.settings
        .map { it.notifications[timeKey] ?: fallback }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), fallback)

    fun update(transform: (NotificationConfig) -> NotificationConfig) {
        viewModelScope.launch {
            container.settingsRepository.update { settings ->
                val current = settings.notifications[timeKey] ?: fallback
                settings.copy(notifications = settings.notifications + (timeKey to transform(current)))
            }
            rescheduleJob?.cancel()
            rescheduleJob = viewModelScope.launch {
                delay(250)
                runCatching { container.alarmScheduler.rescheduleAll() }
            }
        }
    }
}
