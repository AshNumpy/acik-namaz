package com.aciknamaz.app

import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.allPrayersCompleted
import com.aciknamaz.app.domain.countdownSeconds
import com.aciknamaz.app.domain.defaultNotifications
import com.aciknamaz.app.domain.findNextTime
import com.aciknamaz.app.domain.formatCountdown
import com.aciknamaz.app.domain.prayer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NextTimeTest {
    private fun day(date: LocalDate, offsetMinutes: Int = 0) = DayTimes(
        date = date,
        imsak = LocalTime.of(6, 43).plusMinutes(offsetMinutes.toLong()),
        gunes = LocalTime.of(8, 15).plusMinutes(offsetMinutes.toLong()),
        ogle = LocalTime.of(13, 4).plusMinutes(offsetMinutes.toLong()),
        ikindi = LocalTime.of(15, 23).plusMinutes(offsetMinutes.toLong()),
        aksam = LocalTime.of(17, 44).plusMinutes(offsetMinutes.toLong()),
        yatsi = LocalTime.of(19, 10).plusMinutes(offsetMinutes.toLong()),
    )

    private val today = LocalDate.of(2026, 12, 16)
    private val tomorrow = today.plusDays(1)

    @Test
    fun `before imsak returns imsak today`() {
        val now = LocalDateTime.of(today, LocalTime.of(5, 0))
        val next = findNextTime(now, day(today), day(tomorrow, 1))!!
        assertEquals(TimeKey.IMSAK, next.timeKey)
        assertEquals(today, next.date)
    }

    @Test
    fun `exact prayer time advances to next prayer`() {
        val now = LocalDateTime.of(today, LocalTime.of(13, 4, 0))
        val next = findNextTime(now, day(today), day(tomorrow, 1))!!
        assertEquals(TimeKey.IKINDI, next.timeKey)
    }

    @Test
    fun `between prayers returns next key`() {
        val now = LocalDateTime.of(today, LocalTime.of(14, 0))
        val next = findNextTime(now, day(today), day(tomorrow, 1))!!
        assertEquals(TimeKey.IKINDI, next.timeKey)
    }

    @Test
    fun `after yatsi rolls over to tomorrow imsak`() {
        val now = LocalDateTime.of(today, LocalTime.of(21, 30))
        val tomorrowDay = day(tomorrow, 1)
        val next = findNextTime(now, day(today), tomorrowDay)!!
        assertEquals(TimeKey.IMSAK, next.timeKey)
        assertEquals(tomorrow, next.date)
        assertEquals(tomorrowDay.imsak, next.time)
    }

    @Test
    fun `after yatsi without tomorrow data returns null`() {
        val now = LocalDateTime.of(today, LocalTime.of(21, 30))
        assertNull(findNextTime(now, day(today), null))
    }

    @Test
    fun `sabah record maps to imsak row and sun has no prayer record`() {
        assertEquals(TimeKey.IMSAK, Prayer.SABAH.timeKey)
        assertEquals(Prayer.SABAH, TimeKey.IMSAK.prayer)
        assertNull(TimeKey.GUNES.prayer)
        assertEquals(5, Prayer.entries.size)
        assertEquals(6, TimeKey.entries.size)
    }

    @Test
    fun `default notification configs follow plan`() {
        val defaults = defaultNotifications()
        assertEquals(6, defaults.size)
        assertTrue(defaults.getValue(TimeKey.GUNES).enabled.not())
        Prayer.entries.forEach { prayer ->
            val config = defaults.getValue(prayer.timeKey)
            assertTrue(config.enabled)
            assertTrue(config.atTime)
            assertFalse(config.beforeEnabled)
            assertEquals(15, config.beforeMinutes)
            assertTrue(config.vibration)
            assertNull(config.soundUri)
        }
    }

    @Test
    fun `countdown is clamped and formatted`() {
        val now = LocalDateTime.of(today, LocalTime.of(12, 0))
        val next = findNextTime(now, day(today), day(tomorrow))!!
        assertEquals(3840L, countdownSeconds(now, next))
        assertEquals("01:04:00", formatCountdown(3840))
        assertEquals("00:00:00", formatCountdown(-5))
    }

    @Test
    fun `all prayers completed requires all five prayers`() {
        assertTrue(allPrayersCompleted(Prayer.entries.toSet()))
        assertFalse(allPrayersCompleted(Prayer.entries.drop(1).toSet()))
        assertFalse(allPrayersCompleted(emptySet()))
    }
}
