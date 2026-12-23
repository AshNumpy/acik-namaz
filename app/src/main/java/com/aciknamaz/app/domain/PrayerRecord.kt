package com.aciknamaz.app.domain

import java.time.LocalDate

data class PrayerRecord(
    val date: LocalDate,
    val prayer: Prayer,
    val completedAt: Long,
)

fun allPrayersCompleted(records: Set<Prayer>): Boolean =
    Prayer.entries.all { it in records }
