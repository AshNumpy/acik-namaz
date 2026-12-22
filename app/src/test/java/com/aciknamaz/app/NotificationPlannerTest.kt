package com.aciknamaz.app

import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.NotificationConfig
import com.aciknamaz.app.domain.NotificationPlanner
import com.aciknamaz.app.domain.NotificationVariant
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.UpcomingTime
import com.aciknamaz.app.domain.defaultNotifications
import com.aciknamaz.app.domain.findNextTimeAfter
import com.aciknamaz.app.domain.nextPrayerText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

class NotificationPlannerTest {
    private val baseDate = LocalDate.of(2026, 12, 16)

    private fun day(date: LocalDate): DayTimes = DayTimes(
        date = date,
        imsak = LocalTime.of(6, 43),
        gunes = LocalTime.of(8, 15),
        ogle = LocalTime.of(13, 4),
        ikindi = LocalTime.of(15, 23),
        aksam = LocalTime.of(17, 44),
        yatsi = LocalTime.of(19, 10),
    )

    private fun configs(transform: (Map<TimeKey, NotificationConfig>) -> Map<TimeKey, NotificationConfig> = { it }) =
        transform(defaultNotifications())

    @Test
    fun `default config plans at-time events for five prayers only`() {
        val days = (0L..6L).map { day(baseDate.plusDays(it)) }
        val now = LocalDateTime.of(baseDate, LocalTime.of(0, 0))
        val events = NotificationPlanner.plan(now, days, defaultNotifications())
        assertEquals(5 * 7, events.size)
        assertTrue(events.none { it.timeKey == TimeKey.GUNES })
        assertTrue(events.all { it.variant == NotificationVariant.AT_TIME })
        assertTrue(events.all { it.requestCode == NotificationPlanner.requestCode(it.date, it.timeKey, it.variant) })
    }

    @Test
    fun `both timing modes produce two events and horizon max is 84`() {
        val days = (0L..6L).map { day(baseDate.plusDays(it)) }
        val now = LocalDateTime.of(baseDate, LocalTime.of(0, 0))
        val configs = configs { map ->
            map.mapValues { (_, c) -> c.copy(enabled = true, atTime = true, beforeEnabled = true, beforeMinutes = 15) }
        }
        val events = NotificationPlanner.plan(now, days, configs)
        assertEquals(84, events.size)
        val ogle = events.filter { it.timeKey == TimeKey.OGLE && it.date == baseDate }
        assertEquals(2, ogle.size)
        assertEquals(NotificationVariant.BEFORE, ogle[0].variant)
        assertEquals(LocalDateTime.of(baseDate, LocalTime.of(12, 49)).toString(), ogle[0].let { it.triggerAt.atZone(java.time.ZoneId.of("Europe/Istanbul")).toLocalDateTime().toString() })
        assertEquals(NotificationVariant.AT_TIME, ogle[1].variant)
    }

    @Test
    fun `past events are skipped`() {
        val days = listOf(day(baseDate))
        val now = LocalDateTime.of(baseDate, LocalTime.of(14, 0))
        val events = NotificationPlanner.plan(now, days, defaultNotifications())
        // only ikindi, aksam, yatsi remain today
        assertEquals(listOf(TimeKey.IKINDI, TimeKey.AKSAM, TimeKey.YATSI), events.map { it.timeKey })
    }

    @Test
    fun `before event crossing midnight is scheduled on previous day`() {
        val lateImsakDay = DayTimes(
            date = LocalDate.of(2026, 12, 17),
            imsak = LocalTime.of(0, 5),
            gunes = LocalTime.of(8, 15),
            ogle = LocalTime.of(13, 4),
            ikindi = LocalTime.of(15, 23),
            aksam = LocalTime.of(17, 44),
            yatsi = LocalTime.of(19, 10),
        )
        val configs = mapOf(
            TimeKey.IMSAK to NotificationConfig(TimeKey.IMSAK, true, atTime = false, beforeEnabled = true, beforeMinutes = 15, vibration = true),
        )
        val now = LocalDateTime.of(LocalDate.of(2026, 12, 16), LocalTime.of(23, 0))
        val events = NotificationPlanner.plan(now, listOf(lateImsakDay), configs)
        assertEquals(1, events.size)
        assertEquals(NotificationVariant.BEFORE, events[0].variant)
        val local = events[0].triggerAt.atZone(java.time.ZoneId.of("Europe/Istanbul")).toLocalDateTime()
        assertEquals(LocalDateTime.of(2026, 12, 16, 23, 50), local)
    }

    @Test
    fun `disabled config and both timings off produce no events`() {
        val days = listOf(day(baseDate))
        val now = LocalDateTime.of(baseDate, LocalTime.of(0, 0))
        val configs = mapOf(
            TimeKey.IMSAK to NotificationConfig(TimeKey.IMSAK, enabled = false, atTime = true, beforeEnabled = true, beforeMinutes = 10, vibration = true),
            TimeKey.OGLE to NotificationConfig(TimeKey.OGLE, enabled = true, atTime = false, beforeEnabled = false, beforeMinutes = 10, vibration = true),
        )
        assertTrue(NotificationPlanner.plan(now, days, configs).isEmpty())
    }

    @Test
    fun `request codes are stable and unique per date key and variant`() {
        val a = NotificationPlanner.requestCode(baseDate, TimeKey.IMSAK, NotificationVariant.AT_TIME)
        val b = NotificationPlanner.requestCode(baseDate, TimeKey.IMSAK, NotificationVariant.AT_TIME)
        assertEquals(a, b)
        val codes = TimeKey.entries.flatMap { key ->
            NotificationVariant.entries.map { variant -> NotificationPlanner.requestCode(baseDate, key, variant) }
        }
        assertEquals(12, codes.toSet().size)
        assertNotEquals(a, NotificationPlanner.requestCode(baseDate.plusDays(1), TimeKey.IMSAK, NotificationVariant.AT_TIME))
    }

    @Test
    fun `title matches specification`() {
        assertEquals("Öğle vakti girdi", NotificationPlanner.title(TimeKey.OGLE, NotificationVariant.AT_TIME, 0))
        assertEquals("Öğle vaktine 15 dakika kaldı", NotificationPlanner.title(TimeKey.OGLE, NotificationVariant.BEFORE, 15))
    }

    @Test
    fun `next time after finds next vakit across days`() {
        val days = listOf(day(baseDate), day(baseDate.plusDays(1)))
        val beforeAksam = LocalDateTime.of(baseDate, LocalTime.of(17, 0))
        assertEquals(TimeKey.AKSAM, findNextTimeAfter(beforeAksam, days)?.timeKey)
        val exactAksam = LocalDateTime.of(baseDate, LocalTime.of(17, 44))
        assertEquals(TimeKey.YATSI, findNextTimeAfter(exactAksam, days)?.timeKey)
        val afterYatsi = LocalDateTime.of(baseDate, LocalTime.of(21, 0))
        val next = findNextTimeAfter(afterYatsi, days)!!
        assertEquals(TimeKey.IMSAK, next.timeKey)
        assertEquals(baseDate.plusDays(1), next.date)
    }

    @Test
    fun `next time text and epoch round trip`() {
        val next = UpcomingTime(TimeKey.YATSI, baseDate, LocalTime.of(19, 10))
        assertEquals("Sonraki vakit: Yatsı 19:10", nextPrayerText(next))
        val restored = UpcomingTime.fromEpochMillis(next.epochMillis(), TimeKey.YATSI)
        assertEquals(next, restored)
    }
}
