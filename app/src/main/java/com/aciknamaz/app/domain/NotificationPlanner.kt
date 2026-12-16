package com.aciknamaz.app.domain

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId

enum class NotificationVariant { AT_TIME, BEFORE }

data class NotificationEvent(
    val timeKey: TimeKey,
    val variant: NotificationVariant,
    val date: LocalDate,
    val triggerAt: Instant,
    val beforeMinutes: Int,
    val requestCode: Int,
)

object NotificationPlanner {
    fun requestCode(date: LocalDate, timeKey: TimeKey, variant: NotificationVariant): Int {
        val day = Math.floorMod(date.toEpochDay(), 20000L).toInt()
        return day * 100 + timeKey.ordinal * 2 + variant.ordinal
    }

    fun plan(
        now: LocalDateTime,
        days: List<DayTimes>,
        configs: Map<TimeKey, NotificationConfig>,
        horizonDays: Int = 7,
        zone: ZoneId = TR_ZONE,
    ): List<NotificationEvent> {
        val startDate = now.toLocalDate()
        val endDate = startDate.plusDays((horizonDays - 1).toLong())
        val byDate = days.associateBy { it.date }
        val events = mutableListOf<NotificationEvent>()
        var date = startDate
        while (!date.isAfter(endDate)) {
            val day = byDate[date]
            if (day != null) {
                for (key in TimeKey.entries) {
                    val config = configs[key] ?: continue
                    if (!config.enabled) continue
                    val base = LocalDateTime.of(date, day.timeOf(key))
                    if (config.atTime) {
                        addIfFuture(events, now, base, key, NotificationVariant.AT_TIME, date, 0, zone)
                    }
                    if (config.beforeEnabled && config.beforeMinutes > 0) {
                        val trigger = base.minusMinutes(config.beforeMinutes.toLong())
                        addIfFuture(events, now, trigger, key, NotificationVariant.BEFORE, date, config.beforeMinutes, zone)
                    }
                }
            }
            date = date.plusDays(1)
        }
        return events.sortedWith(compareBy({ it.triggerAt }, { it.requestCode }))
    }

    private fun addIfFuture(
        events: MutableList<NotificationEvent>,
        now: LocalDateTime,
        trigger: LocalDateTime,
        key: TimeKey,
        variant: NotificationVariant,
        date: LocalDate,
        beforeMinutes: Int,
        zone: ZoneId,
    ) {
        if (!trigger.isAfter(now)) return
        events += NotificationEvent(
            timeKey = key,
            variant = variant,
            date = date,
            triggerAt = trigger.atZone(zone).toInstant(),
            beforeMinutes = beforeMinutes,
            requestCode = requestCode(date, key, variant),
        )
    }

    fun title(timeKey: TimeKey, variant: NotificationVariant, beforeMinutes: Int): String = when (variant) {
        NotificationVariant.AT_TIME -> "${timeKey.label} vakti girdi"
        NotificationVariant.BEFORE -> "${timeKey.label} vaktine $beforeMinutes dakika kaldı"
    }

    fun monthsNeeded(today: LocalDate, horizonDays: Int = 7): List<YearMonth> =
        listOf(YearMonth.from(today), YearMonth.from(today.plusDays((horizonDays - 1).toLong()))).distinct()
}
