package com.aciknamaz.app

import com.aciknamaz.app.data.remote.PrayerTimeMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth

class PrayerTimeMapperTest {
    private val primarySample = """
        {"success":true,"code":200,"message":"ok","data":[
          {"date":"2026-12-16T00:00:00.000Z",
           "times":{"imsak":"06:43","gunes":"08:15","ogle":"13:04","ikindi":"15:23","aksam":"17:44","yatsi":"19:10"},
           "hijri_date":{"day":7,"month":7,"month_name":"Recep","year":1448,"full_date":"7 Recep 1448"},
           "meta":{"source":"Diyanet İşleri Başkanlığı"}}
        ]}
    """.trimIndent()

    @Test
    fun `primary response maps to domain day`() {
        val days = PrayerTimeMapper.parsePrimary(primarySample, YearMonth.of(2026, 12))
        assertEquals(1, days.size)
        val day = days[0]
        assertEquals(LocalDate.of(2026, 12, 16), day.date)
        assertEquals(LocalTime.of(6, 43), day.imsak)
        assertEquals(LocalTime.of(8, 15), day.gunes)
        assertEquals(LocalTime.of(13, 4), day.ogle)
        assertEquals(LocalTime.of(15, 23), day.ikindi)
        assertEquals(LocalTime.of(17, 44), day.aksam)
        assertEquals(LocalTime.of(19, 10), day.yatsi)
    }

    @Test
    fun `primary response with bad time is rejected`() {
        val bad = primarySample.replace("\"imsak\":\"06:43\"", "\"imsak\":\"6:43\"")
        assertThrows(IllegalArgumentException::class.java) {
            PrayerTimeMapper.parsePrimary(bad, YearMonth.of(2026, 12))
        }
    }

    @Test
    fun `primary response missing times is rejected`() {
        val bad = """{"success":true,"data":[{"date":"2026-12-16T00:00:00.000Z"}]}"""
        assertThrows(IllegalArgumentException::class.java) {
            PrayerTimeMapper.parsePrimary(bad, YearMonth.of(2026, 12))
        }
    }

    @Test
    fun `primary unsuccessful response is rejected`() {
        assertThrows(IllegalArgumentException::class.java) {
            PrayerTimeMapper.parsePrimary("""{"success":false,"data":[]}""", YearMonth.of(2026, 12))
        }
    }

    @Test
    fun `mtopal response filters month and maps fields`() {
        val body = """
          [{"Imsak":"06:43","Gunes":"08:15","Ogle":"13:04","Ikindi":"15:23","Aksam":"17:44","Yatsi":"19:10","MiladiTarihKisa":"16.12.2026"},
           {"Imsak":"06:45","Gunes":"08:16","Ogle":"13:05","Ikindi":"15:24","Aksam":"17:45","Yatsi":"19:11","MiladiTarihKisa":"01.01.2027"}]
        """.trimIndent()
        val days = PrayerTimeMapper.parseMtopal(body, YearMonth.of(2026, 12))
        assertEquals(1, days.size)
        assertEquals(LocalDate.of(2026, 12, 16), days[0].date)
        assertEquals(LocalTime.of(17, 44), days[0].aksam)
    }

    @Test
    fun `mtopal response with no matching month is rejected`() {
        val body = """[{"Imsak":"06:43","Gunes":"08:15","Ogle":"13:04","Ikindi":"15:23","Aksam":"17:44","Yatsi":"19:10","MiladiTarihKisa":"01.01.2027"}]"""
        assertThrows(IllegalArgumentException::class.java) {
            PrayerTimeMapper.parseMtopal(body, YearMonth.of(2026, 12))
        }
    }
}
