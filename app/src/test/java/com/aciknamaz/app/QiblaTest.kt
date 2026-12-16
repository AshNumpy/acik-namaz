package com.aciknamaz.app

import com.aciknamaz.app.domain.angularDistance
import com.aciknamaz.app.domain.normalizeAngle
import com.aciknamaz.app.domain.normalizeDegrees
import com.aciknamaz.app.domain.qiblaBearing
import com.aciknamaz.app.domain.qiblaDirection
import com.aciknamaz.app.domain.smoothAngle
import com.aciknamaz.app.domain.trueAzimuth
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QiblaTest {
    @Test
    fun `istanbul qibla bearing is about 151 to 152 degrees`() {
        val bearing = qiblaBearing(41.0082, 28.9784)
        assertTrue("Beklenen 151–152, gelen $bearing", bearing in 151.0..152.5)
    }

    @Test
    fun `london and new york bearings are in known ranges`() {
        val london = qiblaBearing(51.5074, -0.1278)
        assertTrue("London $london", london in 118.0..120.0)
        val newYork = qiblaBearing(40.7128, -74.0060)
        assertTrue("New York $newYork", newYork in 57.0..60.0)
        val ankara = qiblaBearing(39.9334, 32.8597)
        assertTrue("Ankara $ankara", ankara in 159.0..161.0)
    }

    @Test
    fun `qibla bearing normalizes angles`() {
        assertEquals(0.0, normalizeDegrees(360.0), 0.0001)
        assertEquals(10.0, normalizeDegrees(-350.0), 0.0001)
        assertEquals(359.0, normalizeDegrees(719.0), 0.0001)
        assertEquals(0f, normalizeAngle(720f), 0.0001f)
        assertEquals(355f, normalizeAngle(-5f), 0.0001f)
    }

    @Test
    fun `declination is added to magnetic azimuth and direction subtracts from bearing`() {
        val trueAz = trueAzimuth(10f, 5f)
        assertEquals(15f, trueAz, 0.001f)
        val direction = qiblaDirection(151.6, 15f)
        assertEquals(136.6f, direction, 0.01f)
        val wrapped = qiblaDirection(10.0, 350f)
        assertEquals(20f, wrapped, 0.001f)
    }

    @Test
    fun `smoothing handles wrap around and converges`() {
        val first = smoothAngle(null, 350f, 0.5f)
        assertEquals(350f, first, 0.001f)
        val second = smoothAngle(350f, 10f, 0.5f)
        assertEquals(0f, second, 0.001f)
        var value: Float? = null
        repeat(60) { value = smoothAngle(value, 120f, 0.2f) }
        assertTrue(angularDistance(value!!, 120f) < 0.5f)
    }
}
