package com.aciknamaz.app.data.repository

import android.content.Context
import com.aciknamaz.app.data.remote.ApiJson
import com.aciknamaz.app.data.remote.PrayerTimeSource
import com.aciknamaz.app.domain.DayTimes
import com.aciknamaz.app.domain.LocationSelection
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import java.io.File
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter

@Serializable
private data class CachedDay(
    val date: String,
    val imsak: String,
    val gunes: String,
    val ogle: String,
    val ikindi: String,
    val aksam: String,
    val yatsi: String,
)

data class MonthLoad(
    val days: List<DayTimes>,
    val offline: Boolean,
    val errorMessage: String? = null,
)

data class HomeLoad(
    val today: DayTimes,
    val tomorrow: DayTimes?,
    val offline: Boolean,
    val errorMessage: String? = null,
)

class PrayerTimesRepository(
    context: Context,
    private val primary: PrayerTimeSource,
    private val fallback: PrayerTimeSource,
    private val settingsRepository: SettingsRepository,
) {
    private val cacheRoot = File(context.filesDir, "cache/times")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    suspend fun getMonth(
        location: LocationSelection,
        yearMonth: YearMonth,
        forceRefresh: Boolean = false,
    ): Result<MonthLoad> {
        val cached = readCache(location.districtId, yearMonth)
        val lastRefreshed = settingsRepository.current().lastRefreshedAt
        val fresh = cached != null && lastRefreshed != null &&
            System.currentTimeMillis() - lastRefreshed < STALE_AFTER_MS
        if (cached != null && fresh && !forceRefresh) {
            return Result.success(MonthLoad(cached, offline = false))
        }
        val fetched = runCatching { primary.fetchMonth(location, yearMonth) }
            .recoverCatching { fallback.fetchMonth(location, yearMonth) }
        return fetched.fold(
            onSuccess = { days ->
                writeCache(location.districtId, yearMonth, days)
                settingsRepository.update { it.copy(lastRefreshedAt = System.currentTimeMillis()) }
                Result.success(MonthLoad(days, offline = false))
            },
            onFailure = { error ->
                if (cached != null) {
                    Result.success(MonthLoad(cached, offline = true, errorMessage = error.message))
                } else {
                    Result.failure(error)
                }
            },
        )
    }

    suspend fun loadForHome(location: LocationSelection, today: LocalDate, forceRefresh: Boolean = false): Result<HomeLoad> {
        val thisMonth = YearMonth.from(today)
        val currentResult = getMonth(location, thisMonth, forceRefresh)
        if (currentResult.isFailure) return Result.failure(currentResult.exceptionOrNull()!!)
        val current = currentResult.getOrThrow()
        val todayTimes = current.days.firstOrNull { it.date == today }
            ?: return Result.failure(IllegalStateException("Bugünün vakitleri bulunamadı"))
        val tomorrowDate = today.plusDays(1)
        val tomorrowTimes: DayTimes?
        var offline = current.offline
        var errorMessage = current.errorMessage
        if (YearMonth.from(tomorrowDate) == thisMonth) {
            tomorrowTimes = current.days.firstOrNull { it.date == tomorrowDate }
        } else {
            val nextResult = getMonth(location, YearMonth.from(tomorrowDate))
            tomorrowTimes = nextResult.getOrNull()?.days?.firstOrNull { it.date == tomorrowDate }
            if (nextResult.isSuccess) {
                val next = nextResult.getOrThrow()
                offline = offline || next.offline
                errorMessage = errorMessage ?: next.errorMessage
            }
        }
        return Result.success(HomeLoad(todayTimes, tomorrowTimes, offline, errorMessage))
    }

    suspend fun loadCachedDays(location: LocationSelection, startDate: LocalDate, count: Int): List<DayTimes> {
        val endDate = startDate.plusDays((count - 1).toLong())
        val months = listOf(YearMonth.from(startDate), YearMonth.from(endDate)).distinct()
        val collected = mutableListOf<DayTimes>()
        for (month in months) {
            collected += readCache(location.districtId, month).orEmpty()
        }
        return collected.distinctBy { it.date }
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .sortedBy { it.date }
    }

    suspend fun loadDays(location: LocationSelection, startDate: LocalDate, count: Int): Result<List<DayTimes>> {
        val endDate = startDate.plusDays((count - 1).toLong())
        val months = listOf(YearMonth.from(startDate), YearMonth.from(endDate)).distinct()
        val collected = mutableListOf<DayTimes>()
        var lastError: Throwable? = null
        for (month in months) {
            val result = getMonth(location, month)
            result.onSuccess { collected += it.days }.onFailure { lastError = it }
        }
        val filtered = collected.distinctBy { it.date }
            .filter { !it.date.isBefore(startDate) && !it.date.isAfter(endDate) }
            .sortedBy { it.date }
        if (filtered.isEmpty()) {
            return Result.failure(lastError ?: IllegalStateException("Vakitler bulunamadı"))
        }
        return Result.success(filtered)
    }

    suspend fun prefetchNextMonth(location: LocationSelection, today: LocalDate) {
        val next = YearMonth.from(today).plusMonths(1)
        if (readCache(location.districtId, next) == null) {
            runCatching { getMonth(location, next) }
        }
    }

    private fun cacheFile(districtId: String, yearMonth: YearMonth): File =
        File(cacheRoot, "$districtId/$yearMonth.json")

    private suspend fun readCache(districtId: String, yearMonth: YearMonth): List<DayTimes>? = withContext(Dispatchers.IO) {
        val file = cacheFile(districtId, yearMonth)
        if (!file.exists()) return@withContext null
        runCatching {
            val cached = ApiJson.decodeFromString(ListSerializer(CachedDay.serializer()), file.readText())
            cached.map { day ->
                DayTimes(
                    date = LocalDate.parse(day.date),
                    imsak = LocalTime.parse(day.imsak, timeFormatter),
                    gunes = LocalTime.parse(day.gunes, timeFormatter),
                    ogle = LocalTime.parse(day.ogle, timeFormatter),
                    ikindi = LocalTime.parse(day.ikindi, timeFormatter),
                    aksam = LocalTime.parse(day.aksam, timeFormatter),
                    yatsi = LocalTime.parse(day.yatsi, timeFormatter),
                )
            }
        }.getOrNull()
    }

    private suspend fun writeCache(districtId: String, yearMonth: YearMonth, days: List<DayTimes>) = withContext(Dispatchers.IO) {
        val file = cacheFile(districtId, yearMonth)
        file.parentFile?.mkdirs()
        val cached = days.map { day ->
            CachedDay(
                date = day.date.toString(),
                imsak = day.imsak.format(timeFormatter),
                gunes = day.gunes.format(timeFormatter),
                ogle = day.ogle.format(timeFormatter),
                ikindi = day.ikindi.format(timeFormatter),
                aksam = day.aksam.format(timeFormatter),
                yatsi = day.yatsi.format(timeFormatter),
            )
        }
        file.writeText(ApiJson.encodeToString(ListSerializer(CachedDay.serializer()), cached))
    }

    companion object {
        private const val STALE_AFTER_MS = 6 * 60 * 60 * 1000L
    }
}
