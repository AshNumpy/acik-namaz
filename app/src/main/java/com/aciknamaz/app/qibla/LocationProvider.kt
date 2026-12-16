package com.aciknamaz.app.qibla

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Handler
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.core.os.CancellationSignal
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

fun hasLocationPermission(context: Context): Boolean {
    val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
    val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
    return fine || coarse
}

class LocationProvider(private val context: Context) {
    private val locationManager = context.getSystemService(LocationManager::class.java)
    @Volatile
    private var cachedLocation: Location? = null
    @Volatile
    private var cachedAt: Long = 0L

    fun getCachedLocation(maxAgeMillis: Long = CACHE_MAX_AGE_MS): Location? {
        val location = cachedLocation ?: return null
        return location.takeIf { System.currentTimeMillis() - cachedAt <= maxAgeMillis }
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(timeoutMillis: Long = 4_000L): Location? = withContext(Dispatchers.Main) {
        if (!hasLocationPermission(context)) return@withContext null
        getCachedLocation()?.let { return@withContext it }

        val providers = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
            .filter { provider -> runCatching { locationManager.isProviderEnabled(provider) }.getOrDefault(false) }
        val lastKnown = providers.mapNotNull { provider ->
            runCatching { locationManager.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }
        if (lastKnown != null && System.currentTimeMillis() - lastKnown.time <= LAST_KNOWN_FRESH_MS) {
            remember(lastKnown)
            return@withContext lastKnown
        }
        if (providers.isEmpty()) {
            lastKnown?.let(::remember)
            return@withContext lastKnown
        }

        val provider = providers.first()
        val fetched = suspendCancellableCoroutine { continuation ->
            val cancellationSignal = CancellationSignal()
            val handler = Handler(Looper.getMainLooper())
            var completed = false
            fun finish(location: Location?) {
                if (completed) return
                completed = true
                handler.removeCallbacksAndMessages(null)
                if (continuation.isActive) continuation.resume(location ?: lastKnown)
            }
            val timeoutRunnable = Runnable {
                cancellationSignal.cancel()
                finish(lastKnown)
            }
            handler.postDelayed(timeoutRunnable, timeoutMillis)
            try {
                LocationManagerCompat.getCurrentLocation(
                    locationManager,
                    provider,
                    cancellationSignal,
                    ContextCompat.getMainExecutor(context),
                ) { location -> finish(location ?: lastKnown) }
            } catch (e: SecurityException) {
                finish(lastKnown)
            }
            continuation.invokeOnCancellation {
                handler.removeCallbacksAndMessages(null)
                cancellationSignal.cancel()
            }
        }
        val result = fetched ?: lastKnown
        result?.let(::remember)
        result
    }

    private fun remember(location: Location) {
        cachedLocation = location
        cachedAt = System.currentTimeMillis()
    }

    companion object {
        private const val CACHE_MAX_AGE_MS = 10 * 60 * 1000L
        private const val LAST_KNOWN_FRESH_MS = 2 * 60 * 1000L
    }
}
