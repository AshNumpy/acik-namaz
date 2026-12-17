package com.aciknamaz.app

import com.aciknamaz.app.data.export.BackupJson
import com.aciknamaz.app.domain.AlertStyle
import com.aciknamaz.app.domain.AppSettings
import com.aciknamaz.app.domain.LocationSelection
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.PrayerRecord
import com.aciknamaz.app.domain.ThemeMode
import com.aciknamaz.app.domain.TimeKey
import com.aciknamaz.app.domain.defaultNotifications
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

class BackupJsonTest {
    private val settings = AppSettings(
        theme = ThemeMode.DARK,
        location = LocationSelection(
            stateId = "539",
            districtId = "9541",
            stateName = "İSTANBUL",
            districtName = "KADIKÖY",
            fallbackStateId = "539",
            fallbackDistrictId = "9541",
        ),
        notifications = defaultNotifications().let { map ->
            map + (TimeKey.OGLE to map.getValue(TimeKey.OGLE).copy(beforeEnabled = true, beforeMinutes = 20, soundUri = "silent", vibration = false))
        },
        onboardingDone = true,
        lastRefreshedAt = 123456L,
    )

    private val records = listOf(
        PrayerRecord(LocalDate.of(2026, 12, 16), Prayer.SABAH, 1797396600000L),
        PrayerRecord(LocalDate.of(2026, 12, 16), Prayer.YATSI, 1797444600000L),
    )

    @Test
    fun `export and import roundtrip preserves settings and records`() {
        val encoded = BackupJson.encode(
            settings = settings,
            records = records,
            appVersion = "1.0.0",
            exportedAt = OffsetDateTime.of(2026, 12, 16, 12, 0, 0, 0, ZoneOffset.ofHours(3)),
        )
        assertTrue(encoded.contains("\"schemaVersion\": 1"))
        assertTrue(encoded.contains("acik-namaz") || encoded.contains("prayerRecords"))
        assertTrue(encoded.contains("2026-12-16T"))

        val decoded = BackupJson.decode(encoded).getOrThrow()
        assertEquals(settings.theme, decoded.settings.theme)
        assertEquals(settings.location, decoded.settings.location)
        assertEquals(settings.notifications, decoded.settings.notifications)
        assertEquals(settings.onboardingDone, decoded.settings.onboardingDone)
        assertEquals(2, decoded.records.size)
        assertEquals(records[0].date, decoded.records[0].date)
        assertEquals(records[0].prayer, decoded.records[0].prayer)
        assertEquals(records[0].completedAt, decoded.records[0].completedAt)
        assertEquals(records[1].completedAt, decoded.records[1].completedAt)
    }

    @Test
    fun `corrupt json is rejected without throwing`() {
        val result = BackupJson.decode("{not valid json")
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("geçersiz JSON") == true)
    }

    @Test
    fun `unsupported schema version is rejected`() {
        val encoded = BackupJson.encode(settings, records, "1.0.0")
        val v2 = encoded.replace("\"schemaVersion\": 1", "\"schemaVersion\": 2")
        val result = BackupJson.decode(v2)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("sürüm") == true)
    }

    @Test
    fun `invalid prayer or date is rejected`() {
        val encoded = BackupJson.encode(settings, records, "1.0.0")
        val badPrayer = encoded.replace("\"prayer\": \"SABAH\"", "\"prayer\": \"CUMA\"")
        assertTrue(BackupJson.decode(badPrayer).isFailure)
        val badDate = encoded.replace("\"date\": \"2026-12-16\"", "\"date\": \"2026-13-99\"")
        assertTrue(BackupJson.decode(badDate).isFailure)
    }

    @Test
    fun `alarm style and custom sound name roundtrip and old backups default to notification`() {
        val custom = defaultNotifications().let { map ->
            map + (TimeKey.IMSAK to map.getValue(TimeKey.IMSAK).copy(
                alertStyle = AlertStyle.ALARM,
                soundUri = "content://media/external/audio/media/42",
                soundName = "Sabah sesi",
            ))
        }
        val encoded = BackupJson.encode(settings.copy(notifications = custom), records, "1.0.4")
        val decoded = BackupJson.decode(encoded).getOrThrow()
        val sabah = decoded.settings.notifications.getValue(TimeKey.IMSAK)
        assertEquals(AlertStyle.ALARM, sabah.alertStyle)
        assertEquals("content://media/external/audio/media/42", sabah.soundUri)
        assertEquals("Sabah sesi", sabah.soundName)

        val legacy = encoded.replace(Regex(",\\s*\"alertStyle\": \"NOTIFICATION\""), "")
        val legacyDecoded = BackupJson.decode(legacy).getOrThrow()
        assertEquals(AlertStyle.NOTIFICATION, legacyDecoded.settings.notifications.getValue(TimeKey.OGLE).alertStyle)
    }

    @Test
    fun `missing notification keys fall back to defaults`() {
        val encoded = BackupJson.encode(settings.copy(notifications = emptyMap()), records, "1.0.0")
        val decoded = BackupJson.decode(encoded).getOrThrow()
        assertEquals(TimeKey.entries.size, decoded.settings.notifications.size)
        assertFalse(decoded.settings.notifications.getValue(TimeKey.GUNES).enabled)
        assertTrue(decoded.settings.notifications.getValue(TimeKey.IMSAK).enabled)
        assertTrue(BackupJson.decode(encoded).getOrThrow().records.size == 2)
    }
}
