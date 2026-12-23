package com.aciknamaz.app.update

import android.content.Context
import com.aciknamaz.app.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

sealed interface UpdateUiState {
    data object Idle : UpdateUiState
    data object Checking : UpdateUiState
    data class Available(val update: AvailableUpdate) : UpdateUiState
    data class Downloading(val update: AvailableUpdate, val progress: Float) : UpdateUiState
}

class UpdateCenter(
    private val context: Context,
    private val repository: UpdateRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow<UpdateUiState>(UpdateUiState.Idle)
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()
    private var checkJob: Job? = null
    private var downloadJob: Job? = null

    fun checkSilently() {
        val current = _state.value
        if (current is UpdateUiState.Checking ||
            current is UpdateUiState.Downloading ||
            current is UpdateUiState.Available
        ) return
        if (checkJob?.isActive == true) return
        checkJob = scope.launch {
            repository.checkForUpdate().fold(
                onSuccess = { update ->
                    if (update != null) _state.value = UpdateUiState.Available(update)
                },
                onFailure = { /* Sessiz kontrol: hata kullanıcıya gösterilmez. */ },
            )
        }
    }

    fun checkManually() {
        val current = _state.value
        if (current is UpdateUiState.Checking || current is UpdateUiState.Downloading) return
        checkJob?.cancel()
        checkJob = scope.launch {
            _state.value = UpdateUiState.Checking
            repository.checkForUpdate().fold(
                onSuccess = { update ->
                    if (update == null) {
                        _state.value = UpdateUiState.Idle
                        UpdateEvents.emit("Uygulama güncel (v${BuildConfig.VERSION_NAME})")
                    } else {
                        _state.value = UpdateUiState.Available(update)
                    }
                },
                onFailure = { error ->
                    _state.value = UpdateUiState.Idle
                    UpdateEvents.emit("Güncelleme kontrol edilemedi: ${error.message ?: "bilinmeyen hata"}")
                },
            )
        }
    }

    fun startDownload() {
        val available = _state.value as? UpdateUiState.Available ?: return
        if (downloadJob?.isActive == true) return
        val update = available.update
        _state.value = UpdateUiState.Downloading(update, 0f)
        downloadJob = scope.launch {
            val result = try {
                repository.downloadApk(update) { progress ->
                    val current = _state.value
                    if (current is UpdateUiState.Downloading && current.update == update) {
                        _state.value = current.copy(progress = progress.coerceIn(0f, 1f))
                    }
                }
            } catch (e: CancellationException) {
                throw e
            }
            result.fold(
                onSuccess = { file ->
                    val error = repository.verifyUpdateApk(file)
                    if (error != null) {
                        file.delete()
                        _state.value = UpdateUiState.Idle
                        UpdateEvents.emit("Güncelleme doğrulanamadı: $error")
                    } else {
                        installApk(file)
                    }
                },
                onFailure = { error ->
                    _state.value = UpdateUiState.Idle
                    UpdateEvents.emit("Güncelleme indirilemedi: ${error.message ?: "bilinmeyen hata"}")
                },
            )
        }
    }

    fun cancelDownload() {
        val downloading = _state.value as? UpdateUiState.Downloading ?: return
        downloadJob?.cancel()
        downloadJob = null
        _state.value = UpdateUiState.Available(downloading.update)
    }

    private suspend fun installApk(file: File) {
        val result = withContext(Dispatchers.IO) {
            runCatching { ApkInstaller.install(context, file) }
        }
        _state.value = UpdateUiState.Idle
        result.onFailure { error ->
            UpdateEvents.emit("Kurulum başlatılamadı: ${error.message ?: "bilinmeyen hata"}")
        }
    }
}
