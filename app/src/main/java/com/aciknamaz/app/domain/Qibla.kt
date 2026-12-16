package com.aciknamaz.app.domain

import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

const val KAABA_LATITUDE = 21.4225
const val KAABA_LONGITUDE = 39.8262

fun normalizeDegrees(degrees: Double): Double = ((degrees % 360.0) + 360.0) % 360.0

fun normalizeAngle(degrees: Float): Float = ((degrees % 360f) + 360f) % 360f

fun qiblaBearing(latitude: Double, longitude: Double): Double {
    val lat1 = Math.toRadians(latitude)
    val lat2 = Math.toRadians(KAABA_LATITUDE)
    val deltaLon = Math.toRadians(KAABA_LONGITUDE - longitude)
    val y = sin(deltaLon) * cos(lat2)
    val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(deltaLon)
    return normalizeDegrees(Math.toDegrees(atan2(y, x)))
}

fun trueAzimuth(magneticAzimuth: Float, declination: Float): Float =
    normalizeAngle(magneticAzimuth + declination)

fun qiblaDirection(bearing: Double, trueAzimuthDeg: Float): Float =
    normalizeAngle((bearing - trueAzimuthDeg).toFloat())

fun angularDistance(a: Float, b: Float): Float {
    val diff = ((a - b + 540f) % 360f) - 180f
    return kotlin.math.abs(diff)
}

fun smoothAngle(previous: Float?, next: Float, alpha: Float = 0.18f): Float {
    if (previous == null) return normalizeAngle(next)
    val diff = ((next - previous + 540f) % 360f) - 180f
    return normalizeAngle(previous + alpha * diff)
}

enum class TurnDirection { LEFT, RIGHT }

data class TurnGuidance(
    val degrees: Int,
    val direction: TurnDirection?,
    val aligned: Boolean,
)

fun turnGuidance(direction: Float, tolerance: Float = 3f): TurnGuidance {
    val normalized = normalizeAngle(direction)
    val signed = if (normalized > 180f) normalized - 360f else normalized
    if (kotlin.math.abs(signed) <= tolerance) return TurnGuidance(0, null, true)
    val degrees = kotlin.math.round(kotlin.math.abs(signed)).toInt().coerceIn(1, 180)
    return TurnGuidance(
        degrees = degrees,
        direction = if (signed > 0f) TurnDirection.RIGHT else TurnDirection.LEFT,
        aligned = false,
    )
}
