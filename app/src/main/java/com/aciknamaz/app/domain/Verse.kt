package com.aciknamaz.app.domain

import kotlinx.serialization.Serializable

@Serializable
data class Verse(
    val surahId: Int,
    val surahName: String,
    val verseNumber: Int,
    val arabic: String,
    val translation: String,
    val translator: String,
    val sourceUrl: String,
) {
    val reference: String get() = "$surahName Suresi, $verseNumber. ayet"
}

fun dailyVerseIndex(epochDay: Long, size: Int): Int {
    if (size <= 0) return -1
    return Math.floorMod(epochDay, size.toLong()).toInt()
}

fun nextVerseIndex(current: Int, size: Int, randomOffset: (Int) -> Int): Int {
    if (size <= 1) return 0
    val safeCurrent = Math.floorMod(current, size)
    val offset = 1 + Math.floorMod(randomOffset(size - 1), size - 1)
    return (safeCurrent + offset) % size
}
