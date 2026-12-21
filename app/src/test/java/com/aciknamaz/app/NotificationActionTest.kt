package com.aciknamaz.app

import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.notifications.NotificationActionReceiver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class NotificationActionTest {
    @Test
    fun `each prayer time maps to its prayer and uses notification date`() {
        val date = "2026-12-21"
        val expected = mapOf(
            TimeKey.IMSAK to Prayer.SABAH,
            TimeKey.OGLE to Prayer.OGLE,
            TimeKey.IKINDI to Prayer.IKINDI,
            TimeKey.AKSAM to Prayer.AKSAM,
            TimeKey.YATSI to Prayer.YATSI,
        )
        expected.forEach { (timeKey, prayer) ->
            val target = NotificationActionReceiver.markTarget(timeKey, date)
            assertEquals(LocalDate.of(2026, 12, 21), target?.first)
            assertEquals(prayer, target?.second)
        }
        assertNull(NotificationActionReceiver.markTarget(TimeKey.GUNES, date))
    }

    @Test
    fun `invalid notification date falls back to today`() {
        val target = NotificationActionReceiver.markTarget(TimeKey.OGLE, "bozuk-tarih")
        assertEquals(LocalDate.now(), target?.first)
        assertEquals(Prayer.OGLE, target?.second)
    }
}
