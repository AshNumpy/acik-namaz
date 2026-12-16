package com.aciknamaz.app

import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.TurnDirection
import com.aciknamaz.app.domain.TurnGuidance
import com.aciknamaz.app.domain.activeTimeKey
import com.aciknamaz.app.domain.formatWeekdayShort
import com.aciknamaz.app.domain.turnGuidance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class UiLogicTest {
    private val day = DayTimes(
        date = LocalDate.of(2026, 12, 16),
        imsak = LocalTime.of(6, 43),
        gunes = LocalTime.of(8, 15),
        ogle = LocalTime.of(13, 4),
        ikindi = LocalTime.of(15, 23),
        aksam = LocalTime.of(17, 44),
        yatsi = LocalTime.of(19, 10),
    )

    @Test
    fun `active time key picks current period and wraps before imsak`() {
        assertEquals(TimeKey.YATSI, activeTimeKey(day, LocalTime.of(3, 0)))
        assertEquals(TimeKey.IMSAK, activeTimeKey(day, LocalTime.of(6, 43)))
        assertEquals(TimeKey.GUNES, activeTimeKey(day, LocalTime.of(9, 0)))
        assertEquals(TimeKey.OGLE, activeTimeKey(day, LocalTime.of(13, 4)))
        assertEquals(TimeKey.IKINDI, activeTimeKey(day, LocalTime.of(16, 0)))
        assertEquals(TimeKey.AKSAM, activeTimeKey(day, LocalTime.of(18, 0)))
        assertEquals(TimeKey.YATSI, activeTimeKey(day, LocalTime.of(23, 59)))
    }

    @Test
    fun `turn guidance reports right left and aligned within tolerance`() {
        val aligned = turnGuidance(1f)
        assertTrue(aligned.aligned)
        assertNull(aligned.direction)
        assertEquals(0, aligned.degrees)

        assertEquals(TurnGuidance(30, TurnDirection.RIGHT, false), turnGuidance(30f))
        assertEquals(TurnGuidance(45, TurnDirection.LEFT, false), turnGuidance(315f))
        assertEquals(TurnGuidance(180, TurnDirection.RIGHT, false), turnGuidance(180f))
        val nearLeft = turnGuidance(356f)
        assertFalse(nearLeft.aligned)
        assertEquals(TurnDirection.LEFT, nearLeft.direction)
        assertEquals(4, nearLeft.degrees)
        assertTrue(turnGuidance(359f).aligned)
        assertTrue(turnGuidance(-2f).aligned)
    }

    @Test
    fun `weekday short names are Turkish`() {
        assertEquals("Pzt", formatWeekdayShort(LocalDate.of(2026, 12, 14)))
        assertEquals("Çar", formatWeekdayShort(LocalDate.of(2026, 12, 16)))
        assertEquals("Paz", formatWeekdayShort(LocalDate.of(2026, 12, 20)))
    }
}
