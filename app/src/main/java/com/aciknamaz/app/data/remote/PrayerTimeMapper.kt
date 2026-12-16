package com.aciknamaz.app.data.remote

import com.aciknamaz.app.domain.DayTimes
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object PrayerTimeMapper {
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val mtopalDateFormatter = DateTimeFormatter.ofPattern("dd.MM.yyyy")

    fun parsePrimary(body: String, yearMonth: YearMonth): List<DayTimes> {
        val response = try {
            ApiJson.decodeFromString<PrimaryResponseDto>(body)
        } catch (e: Exception) {
            throw IllegalArgumentException("Birincil kaynak yanıtı okunamadı", e)
        }
        if (!response.success) throw IllegalArgumentException("Birincil kaynak başarısız yanıt döndü")
        if (response.data.isEmpty()) throw IllegalArgumentException("Birincil kaynak boş liste döndü")
        val days = response.data.map { dto ->
            val dateText = dto.date?.take(10) ?: throw IllegalArgumentException("Tarih eksik")
            val date = try {
                LocalDate.parse(dateText)
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("Tarih bozuk: ${dto.date}", e)
            }
            val times = dto.times ?: throw IllegalArgumentException("Vakitler eksik")
            DayTimes(
                date = date,
                imsak = parseTime(times.imsak, "imsak"),
                gunes = parseTime(times.gunes, "gunes"),
                ogle = parseTime(times.ogle, "ogle"),
                ikindi = parseTime(times.ikindi, "ikindi"),
                aksam = parseTime(times.aksam, "aksam"),
                yatsi = parseTime(times.yatsi, "yatsi"),
            )
        }.filter { YearMonth.from(it.date) == yearMonth }
        if (days.isEmpty()) throw IllegalArgumentException("Ay için vakit bulunamadı")
        return days.sortedBy { it.date }
    }

    fun parseMtopal(body: String, yearMonth: YearMonth): List<DayTimes> {
        val list = try {
            ApiJson.decodeFromString<List<MtopalDayDto>>(body)
        } catch (e: Exception) {
            throw IllegalArgumentException("Yedek kaynak yanıtı okunamadı", e)
        }
        val days = list.mapNotNull { dto ->
            val dateText = dto.date?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            val date = try {
                LocalDate.parse(dateText, mtopalDateFormatter)
            } catch (e: DateTimeParseException) {
                throw IllegalArgumentException("Yedek tarih bozuk: ${dto.date}", e)
            }
            if (YearMonth.from(date) != yearMonth) return@mapNotNull null
            DayTimes(
                date = date,
                imsak = parseTime(dto.imsak, "Imsak"),
                gunes = parseTime(dto.gunes, "Gunes"),
                ogle = parseTime(dto.ogle, "Ogle"),
                ikindi = parseTime(dto.ikindi, "Ikindi"),
                aksam = parseTime(dto.aksam, "Aksam"),
                yatsi = parseTime(dto.yatsi, "Yatsi"),
            )
        }
        if (days.isEmpty()) throw IllegalArgumentException("Ay için yedek vakit bulunamadı")
        return days.sortedBy { it.date }
    }

    private fun parseTime(value: String?, field: String): LocalTime {
        val text = value?.trim().orEmpty()
        if (text.isEmpty()) throw IllegalArgumentException("$field saati eksik")
        return try {
            LocalTime.parse(text, timeFormatter)
        } catch (e: DateTimeParseException) {
            throw IllegalArgumentException("$field saati bozuk: $value", e)
        }
    }
}
