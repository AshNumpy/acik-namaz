package com.aciknamaz.app.ui.qibla

import android.hardware.GeomagneticField
import android.hardware.SensorManager
import android.location.Location
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.aciknamaz.app.AppContainer
import com.aciknamaz.app.domain.angularDistance
import com.aciknamaz.app.domain.qiblaBearing
import com.aciknamaz.app.domain.qiblaDirection
import com.aciknamaz.app.domain.smoothAngle
import com.aciknamaz.app.domain.trueAzimuth
import com.aciknamaz.app.qibla.CompassSensor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class QiblaUiState(
    val loadingLocation: Boolean = false,
    val locationError: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val qiblaBearing: Double? = null,
    val magneticAzimuth: Float? = null,
    val deltaDeclination: Float = 0f,
    val trueAzimuth: Float? = null,
    val direction: Float? = null,
    val accuracy: Int = SensorManager.SENSOR_STATUS_UNRELIABLE,
    val sensorAvailable: Boolean = true,
    val aligned: Boolean = false,
)

class QiblaViewModel(private val container: AppContainer) : ViewModel() {
    private val compassSensor = CompassSensor(container.appContext)
    private val locationProvider = container.locationProvider
    private val _uiState = MutableStateFlow(QiblaUiState(sensorAvailable = compassSensor.isAvailable))
    val uiState: StateFlow<QiblaUiState> = _uiState.asStateFlow()
    private var smoothedAzimuth: Float? = null

    fun loadLocation() {
        loadLocation(force = false)
    }

    fun retryLocation() {
        loadLocation(force = true)
    }

    private fun loadLocation(force: Boolean) {
        val state = _uiState.value
        if (state.loadingLocation) return
        if (!force && state.qiblaBearing != null) return
        if (!force) {
            val cached = locationProvider.getCachedLocation()
            if (cached != null) {
                applyLocation(cached)
                return
            }
        }
        viewModelScope.launch {
            _uiState.update { it.copy(loadingLocation = true, locationError = null) }
            val location = runCatching { locationProvider.getCurrentLocation() }.getOrNull()
            if (location == null) {
                _uiState.update {
                    it.copy(
                        loadingLocation = false,
                        locationError = "Konum alınamadı. Konum servislerini açıp tekrar dene.",
                    )
                }
            } else {
                applyLocation(location)
            }
        }
    }

    private fun applyLocation(location: Location) {
        val bearing = qiblaBearing(location.latitude, location.longitude)
        val declination = runCatching {
            GeomagneticField(
                location.latitude.toFloat(),
                location.longitude.toFloat(),
                location.altitude.toFloat(),
                System.currentTimeMillis(),
            ).declination
        }.getOrDefault(0f)
        _uiState.update {
            it.copy(
                loadingLocation = false,
                locationError = null,
                latitude = location.latitude,
                longitude = location.longitude,
                qiblaBearing = bearing,
                deltaDeclination = declination,
            )
        }
        recomputeDirection()
    }

    fun startCompass() {
        if (!compassSensor.isAvailable) {
            _uiState.update { it.copy(sensorAvailable = false) }
            return
        }
        compassSensor.start { azimuth, accuracy ->
            val filtered = smoothAngle(smoothedAzimuth, azimuth)
            smoothedAzimuth = filtered
            _uiState.update { it.copy(magneticAzimuth = filtered, accuracy = accuracy) }
            recomputeDirection()
        }
    }

    fun stopCompass() {
        compassSensor.stop()
        smoothedAzimuth = null
    }

    private fun recomputeDirection() {
        val state = _uiState.value
        val magnetic = state.magneticAzimuth
        if (magnetic == null) {
            _uiState.update { it.copy(trueAzimuth = null, direction = null, aligned = false) }
            return
        }
        val trueAz = trueAzimuth(magnetic, state.deltaDeclination)
        val bearing = state.qiblaBearing
        val direction = if (bearing != null) qiblaDirection(bearing, trueAz) else null
        _uiState.update {
            it.copy(
                trueAzimuth = trueAz,
                direction = direction,
                aligned = direction != null && angularDistance(direction, 0f) <= ALIGN_TOLERANCE_DEGREES,
            )
        }
    }

    override fun onCleared() {
        compassSensor.stop()
        super.onCleared()
    }

    companion object {
        const val ALIGN_TOLERANCE_DEGREES = 3f
    }
}
