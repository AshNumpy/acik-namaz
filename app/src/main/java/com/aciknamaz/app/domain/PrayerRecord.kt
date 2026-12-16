package com.aciknamaz.app.domain

import java.time.LocalDate

data class PrayerRecord(
    val date: LocalDate,
    val prayer: Prayer,
    val completedAt: Long,
)
