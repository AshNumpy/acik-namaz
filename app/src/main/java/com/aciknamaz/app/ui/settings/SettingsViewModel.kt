package com.aciknamaz.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.BuildConfig
import com.aciknamaz.app.data.export.BackupData
import com.aciknamaz.app.data.export.BackupJson
import com.aciknamaz.app.domain.AppSettings
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.ThemeMode
import com.aciknamaz.app.update.UpdateUiState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.OffsetDateTime

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _pendingImport = MutableStateFlow<BackupData?>(null)
    val pendingImport: StateFlow<BackupData?> = _pendingImport.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    val updateState: StateFlow<UpdateUiState> = container.updateCenter.state

    fun setTheme(mode: ThemeMode) {
        viewModelScope.launch {
            container.settingsRepository.update { it.copy(theme = mode) }
        }
    }

    suspend fun buildBackupText(): Result<String> = runCatching {
        val settings = container.settingsRepository.current()
        val records = container.prayerRecordRepository.observeAll().first()
        BackupJson.encode(
            settings = settings,
            records = records,
            appVersion = BuildConfig.VERSION_NAME,
            exportedAt = OffsetDateTime.now(TR_ZONE),
        )
    }

    fun importFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = runCatching {
                val text = withContext(Dispatchers.IO) {
                    container.appContext.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                        ?: throw IllegalArgumentException("Dosya okunamadı")
                }
                BackupJson.decode(text).getOrThrow()
            }
            result.fold(
                onSuccess = { _pendingImport.value = it },
                onFailure = { error -> _messages.emit("İçe aktarılamadı: ${error.message ?: "geçersiz dosya"}") },
            )
        }
    }

    fun confirmImport() {
        val data = _pendingImport.value ?: return
        viewModelScope.launch {
            val result = runCatching {
                container.settingsRepository.replace(data.settings)
                container.prayerRecordRepository.replaceAll(data.records)
                container.alarmScheduler.rescheduleAll()
            }
            _pendingImport.value = null
            result.fold(
                onSuccess = { _messages.emit("Yedek içe aktarıldı: ${data.records.size} kayıt") },
                onFailure = { error -> _messages.emit("İçe aktarma başarısız: ${error.message ?: "bilinmeyen hata"}") },
            )
        }
    }

    fun cancelImport() {
        _pendingImport.value = null
    }

    fun checkForUpdate() = container.updateCenter.checkManually()

    fun startUpdateDownload() = container.updateCenter.startDownload()

    fun cancelUpdate() = container.updateCenter.cancelDownload()
}
