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
import com.aciknamaz.app.update.ApkInstaller
import com.aciknamaz.app.update.AvailableUpdate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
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
import java.io.File
import java.time.OffsetDateTime

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val update: AvailableUpdate) : UpdateUiState
    data class Downloading(val update: AvailableUpdate, val progress: Float) : UpdateUiState
}

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    val settings: StateFlow<AppSettings> = container.settingsRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppSettings())

    private val _pendingImport = MutableStateFlow<BackupData?>(null)
    val pendingImport: StateFlow<BackupData?> = _pendingImport.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _updateState = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val updateState: StateFlow<UpdateUiState> = _updateState.asStateFlow()
    private var downloadJob: Job? = null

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

    fun checkForUpdate() {
        val state = _updateState.value
        if (state is UpdateUiState.Checking || state is UpdateUiState.Downloading) return
        _updateState.value = UpdateUiState.Checking
        viewModelScope.launch {
            val result = container.updateRepository.checkForUpdate()
            result.fold(
                onSuccess = { update ->
                    if (update == null) {
                        _updateState.value = UpdateUiState.Idle
                        _messages.emit("Uygulama güncel (v${BuildConfig.VERSION_NAME})")
                    } else {
                        _updateState.value = UpdateUiState.Available(update)
                    }
                },
                onFailure = { error ->
                    _updateState.value = UpdateUiState.Idle
                    _messages.emit("Güncelleme kontrol edilemedi: ${error.message ?: "bilinmeyen hata"}")
                },
            )
        }
    }

    fun dismissUpdate() {
        if (_updateState.value is UpdateUiState.Available) {
            _updateState.value = UpdateUiState.Idle
        }
    }

    fun startUpdateDownload() {
        val state = _updateState.value as? UpdateUiState.Available ?: return
        val update = state.update
        _updateState.value = UpdateUiState.Downloading(update, 0f)
        downloadJob = viewModelScope.launch {
            val result = container.updateRepository.downloadApk(update) { progress ->
                val current = _updateState.value
                if (current is UpdateUiState.Downloading) {
                    _updateState.value = current.copy(progress = progress)
                }
            }
            result.fold(
                onSuccess = { file ->
                    val error = container.updateRepository.verifyUpdateApk(file)
                    if (error != null) {
                        file.delete()
                        _updateState.value = UpdateUiState.Idle
                        _messages.emit("Güncelleme doğrulanamadı: $error")
                    } else {
                        installApk(file)
                    }
                },
                onFailure = { error ->
                    _updateState.value = UpdateUiState.Idle
                    _messages.emit("Güncelleme indirilemedi: ${error.message ?: "bilinmeyen hata"}")
                },
            )
        }
    }

    fun cancelUpdate() {
        downloadJob?.cancel()
        downloadJob = null
        _updateState.value = UpdateUiState.Idle
    }

    private suspend fun installApk(file: File) {
        val result = withContext(Dispatchers.IO) {
            runCatching { ApkInstaller.install(container.appContext, file) }
        }
        _updateState.value = UpdateUiState.Idle
        result.onFailure { error ->
            _messages.emit("Kurulum başlatılamadı: ${error.message ?: "bilinmeyen hata"}")
        }
    }
}
