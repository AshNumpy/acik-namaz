package com.aciknamaz.app.domain

import kotlinx.serialization.Serializable
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

val TR_ZONE: ZoneId = ZoneId.of("Europe/Istanbul")
val TR_LOCALE: Locale = Locale.forLanguageTag("tr-TR")

enum class TimeKey(val label: String) {
    IMSAK("İmsak"),
    GUNES("Güneş"),
    OGLE("Öğle"),
    IKINDI("İkindi"),
    AKSAM("Akşam"),
    YATSI("Yatsı"),
}

enum class Prayer(val label: String, val timeKey: TimeKey) {
    SABAH("Sabah", TimeKey.IMSAK),
    OGLE("Öğle", TimeKey.OGLE),
    IKINDI("İkindi", TimeKey.IKINDI),
    AKSAM("Akşam", TimeKey.AKSAM),
    YATSI("Yatsı", TimeKey.YATSI),
}

val TimeKey.prayer: Prayer?
    get() = Prayer.entries.firstOrNull { it.timeKey == this }

data class DayTimes(
    val date: LocalDate,
    val imsak: LocalTime,
    val gunes: LocalTime,
    val ogle: LocalTime,
    val ikindi: LocalTime,
    val aksam: LocalTime,
    val yatsi: LocalTime,
) {
    fun timeOf(key: TimeKey): LocalTime = when (key) {
        TimeKey.IMSAK -> imsak
        TimeKey.GUNES -> gunes
        TimeKey.OGLE -> ogle
        TimeKey.IKINDI -> ikindi
        TimeKey.AKSAM -> aksam
        TimeKey.YATSI -> yatsi
    }
}

@Serializable
enum class ThemeMode { SYSTEM, LIGHT, DARK }

@Serializable
data class LocationSelection(
    val countryId: String = "2",
    val stateId: String,
    val districtId: String,
    val stateName: String,
    val districtName: String,
    val fallbackStateId: String? = null,
    val fallbackDistrictId: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
)

@Serializable
data class StateItem(val id: String, val name: String)

@Serializable
data class DistrictItem(val id: String, val name: String)

@Serializable
enum class AlertStyle { NOTIFICATION, ALARM }

@Serializable
data class NotificationConfig(
    val timeKey: TimeKey,
    val enabled: Boolean,
    val atTime: Boolean,
    val beforeEnabled: Boolean,
    val beforeMinutes: Int,
    val soundUri: String? = null,
    val vibration: Boolean,
    val alertStyle: AlertStyle = AlertStyle.NOTIFICATION,
    val soundName: String? = null,
)

@Serializable
data class AppSettings(
    val theme: ThemeMode = ThemeMode.SYSTEM,
    val location: LocationSelection? = null,
    val notifications: Map<TimeKey, NotificationConfig> = defaultNotifications(),
    val onboardingDone: Boolean = false,
    val verseIndex: Int? = null,
    val lastRefreshedAt: Long? = null,
)

fun defaultNotifications(): Map<TimeKey, NotificationConfig> = TimeKey.entries.associateWith { key ->
    val isPrayer = key.prayer != null
    NotificationConfig(
        timeKey = key,
        enabled = isPrayer,
        atTime = true,
        beforeEnabled = false,
        beforeMinutes = 15,
        soundUri = null,
        vibration = true,
    )
}

data class UpcomingTime(
    val timeKey: TimeKey,
    val date: LocalDate,
    val time: LocalTime,
) {
    val dateTime: LocalDateTime get() = LocalDateTime.of(date, time)

    fun epochMillis(zone: ZoneId = TR_ZONE): Long =
        dateTime.atZone(zone).toInstant().toEpochMilli()

    companion object {
        fun fromEpochMillis(epochMillis: Long, timeKey: TimeKey): UpcomingTime {
            val local = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMillis), TR_ZONE)
            return UpcomingTime(timeKey, local.toLocalDate(), local.toLocalTime())
        }
    }
}

fun findNextTime(now: LocalDateTime, today: DayTimes, tomorrow: DayTimes?): UpcomingTime? {
    for (key in TimeKey.entries) {
        val t = today.timeOf(key)
        val dt = LocalDateTime.of(today.date, t)
        if (dt.isAfter(now)) return UpcomingTime(key, today.date, t)
    }
    val next = tomorrow ?: return null
    return UpcomingTime(TimeKey.IMSAK, next.date, next.imsak).takeIf { it.dateTime.isAfter(now) }
}

fun findNextTimeAfter(now: LocalDateTime, days: List<DayTimes>): UpcomingTime? {
    for (day in days.sortedBy { it.date }) {
        for (key in TimeKey.entries) {
            val time = day.timeOf(key)
            if (LocalDateTime.of(day.date, time).isAfter(now)) {
                return UpcomingTime(key, day.date, time)
            }
        }
    }
    return null
}

fun nextPrayerText(next: UpcomingTime): String =
    "Sonraki vakit: ${next.timeKey.label} ${formatTime(next.time)}"

fun countdownSeconds(now: LocalDateTime, target: UpcomingTime): Long =
    java.time.Duration.between(now, target.dateTime).seconds.coerceAtLeast(0)

fun formatCountdown(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0)
    val h = s / 3600
    val m = (s % 3600) / 60
    val sec = s % 60
    return String.format(Locale.US, "%02d:%02d:%02d", h, m, sec)
}

fun formatTime(time: LocalTime): String = time.format(DateTimeFormatter.ofPattern("HH:mm"))

fun formatTurkishDate(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", TR_LOCALE))

fun formatTurkishDateShort(date: LocalDate): String =
    date.format(DateTimeFormatter.ofPattern("d MMMM", TR_LOCALE))

fun formatMonthTitle(month: YearMonth): String =
    month.format(DateTimeFormatter.ofPattern("MMMM yyyy", TR_LOCALE))

fun formatTurkishDateTime(epochMillis: Long): String =
    LocalDateTime.ofInstant(java.time.Instant.ofEpochMilli(epochMillis), TR_ZONE)
        .format(DateTimeFormatter.ofPattern("d MMMM HH:mm", TR_LOCALE))

fun formatDayHeader(date: LocalDate): String {
    val dayName = when (date.dayOfWeek) {
        DayOfWeek.MONDAY -> "Pazartesi"
        DayOfWeek.TUESDAY -> "Salı"
        DayOfWeek.WEDNESDAY -> "Çarşamba"
        DayOfWeek.THURSDAY -> "Perşembe"
        DayOfWeek.FRIDAY -> "Cuma"
        DayOfWeek.SATURDAY -> "Cumartesi"
        DayOfWeek.SUNDAY -> "Pazar"
    }
    return "${date.format(DateTimeFormatter.ofPattern("d MMMM yyyy", TR_LOCALE))} $dayName"
}

fun formatWeekdayShort(date: LocalDate): String = when (date.dayOfWeek) {
    DayOfWeek.MONDAY -> "Pzt"
    DayOfWeek.TUESDAY -> "Sal"
    DayOfWeek.WEDNESDAY -> "Çar"
    DayOfWeek.THURSDAY -> "Per"
    DayOfWeek.FRIDAY -> "Cum"
    DayOfWeek.SATURDAY -> "Cmt"
    DayOfWeek.SUNDAY -> "Paz"
}

fun activeTimeKey(day: DayTimes, now: LocalTime): TimeKey {
    var active = TimeKey.YATSI
    for (key in TimeKey.entries) {
        if (day.timeOf(key).isAfter(now)) break
        active = key
    }
    return active
}

fun displayName(raw: String): String {
    val lower = raw.trim().lowercase(TR_LOCALE)
    return lower.replaceFirstChar { if (it.isLowerCase()) it.titlecase(TR_LOCALE) else it.toString() }
}

fun normalizeName(raw: String): String =
    raw.trim().uppercase(TR_LOCALE).replace(Regex("\\s+"), " ")
