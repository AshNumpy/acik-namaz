package com.aciknamaz.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.defaultNotifications
import com.aciknamaz.app.util.CustomSoundStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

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
            var replacedSound: String? = null
            container.settingsRepository.update { settings ->
                val current = settings.notifications[timeKey] ?: fallback
                val next = transform(current)
                if (current.soundUri != null && current.soundUri != next.soundUri) {
                    replacedSound = current.soundUri
                }
                settings.copy(notifications = settings.notifications + (timeKey to next))
            }
            replacedSound?.let { old ->
                val stillUsed = container.settingsRepository.current().notifications.values.any { it.soundUri == old }
                if (!stillUsed) {
                    withContext(Dispatchers.IO) {
                        CustomSoundStore.deleteIfOwned(container.appContext, old)
                    }
                }
            }
            rescheduleJob?.cancel()
            rescheduleJob = viewModelScope.launch {
                delay(250)
                runCatching { container.alarmScheduler.rescheduleAll() }
            }
        }
    }

    fun setCustomSound(uri: String, name: String) {
        update { it.copy(soundUri = uri, soundName = name) }
    }
}
