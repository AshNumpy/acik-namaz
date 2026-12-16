package com.aciknamaz.app.data.export

import com.aciknamaz.app.domain.AppSettings
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.PrayerRecord
import com.aciknamaz.app.domain.TR_ZONE
import com.aciknamaz.app.domain.defaultNotifications
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.format.DateTimeFormatter

@Serializable
data class BackupRecord(
    val date: String,
    val prayer: String,
    val completedAt: String,
)

@Serializable
data class BackupFile(
    val schemaVersion: Int,
    val exportedAt: String,
    val appVersion: String,
    val settings: AppSettings,
    val prayerRecords: List<BackupRecord>,
)

data class BackupData(
    val settings: AppSettings,
    val records: List<PrayerRecord>,
)

object BackupJson {
    const val SCHEMA_VERSION = 1
    private val json = Json {
        prettyPrint = true
        encodeDefaults = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun encode(
        settings: AppSettings,
        records: List<PrayerRecord>,
        appVersion: String,
        exportedAt: OffsetDateTime = OffsetDateTime.now(TR_ZONE),
    ): String {
        val file = BackupFile(
            schemaVersion = SCHEMA_VERSION,
            exportedAt = exportedAt.format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            appVersion = appVersion,
            settings = settings,
            prayerRecords = records
                .sortedWith(compareBy({ it.date }, { it.prayer.ordinal }))
                .map { record ->
                    BackupRecord(
                        date = record.date.toString(),
                        prayer = record.prayer.name,
                        completedAt = Instant.ofEpochMilli(record.completedAt)
                            .atZone(TR_ZONE)
                            .toOffsetDateTime()
                            .format(DateTimeFormatter.ISO_OFFSET_DATE_TIME),
                    )
                },
        )
        return json.encodeToString(BackupFile.serializer(), file)
    }

    fun decode(text: String): Result<BackupData> = runCatching {
        val file = try {
            json.decodeFromString(BackupFile.serializer(), text)
        } catch (e: Exception) {
            throw IllegalArgumentException("Yedek dosyası okunamadı: geçersiz JSON", e)
        }
        if (file.schemaVersion != SCHEMA_VERSION) {
            throw IllegalArgumentException("Desteklenmeyen yedek sürümü: ${file.schemaVersion}")
        }
        val location = file.settings.location
        if (location != null) {
            if (location.stateId.isBlank() || location.districtId.isBlank() ||
                location.stateName.isBlank() || location.districtName.isBlank()
            ) {
                throw IllegalArgumentException("Yedekteki konum bilgisi eksik")
            }
        }
        val records = file.prayerRecords.map { record ->
            val date = try {
                LocalDate.parse(record.date)
            } catch (e: Exception) {
                throw IllegalArgumentException("Geçersiz kayıt tarihi: ${record.date}", e)
            }
            val prayer = Prayer.entries.firstOrNull { it.name == record.prayer }
                ?: throw IllegalArgumentException("Geçersiz vakit: ${record.prayer}")
            val completedAt = try {
                OffsetDateTime.parse(record.completedAt).toInstant().toEpochMilli()
            } catch (e: Exception) {
                throw IllegalArgumentException("Geçersiz tamamlanma zamanı: ${record.completedAt}", e)
            }
            PrayerRecord(date, prayer, completedAt)
        }.distinctBy { it.date to it.prayer }

        val defaults = defaultNotifications()
        val merged = defaults + file.settings.notifications
        val normalized = com.aciknamaz.app.domain.TimeKey.entries.associateWith { key ->
            val config = merged[key] ?: defaults.getValue(key)
            if (config.beforeMinutes !in 1..180) {
                throw IllegalArgumentException("Geçersiz dakika değeri: ${config.beforeMinutes}")
            }
            config.copy(timeKey = key)
        }
        BackupData(file.settings.copy(notifications = normalized), records)
    }
}
