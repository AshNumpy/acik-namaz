package com.aciknamaz.app

import com.aciknamaz.app.data.remote.ApiJson
import com.aciknamaz.app.domain.Verse
import com.aciknamaz.app.domain.dailyVerseIndex
import com.aciknamaz.app.domain.nextVerseIndex
import kotlinx.serialization.builtins.ListSerializer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class VerseTest {
    private val verses: List<Verse> by lazy {
        val file = File("src/main/assets/verses.json")
        assertTrue("verses.json bulunamadı: ${file.absolutePath}", file.exists())
        ApiJson.decodeFromString(ListSerializer(Verse.serializer()), file.readText())
    }

    @Test
    fun `bundled asset has valid attributed verses`() {
        assertTrue("En az 30 ayet beklenir, gelen ${verses.size}", verses.size >= 30)
        assertTrue("En fazla 500 ayet beklenir, gelen ${verses.size}", verses.size <= 500)
        verses.forEach { verse ->
            assertTrue(verse.surahId > 0)
            assertTrue(verse.surahName.isNotBlank())
            assertTrue(verse.verseNumber > 0)
            assertTrue("Arapça boş: $verse", verse.arabic.isNotBlank())
            assertTrue("Meal boş: $verse", verse.translation.isNotBlank())
            assertEquals("Erhan Aktaş", verse.translator)
            assertTrue(verse.sourceUrl.startsWith("https://acikkuran.com/"))
            assertTrue(verse.sourceUrl.endsWith("-ayet-meali"))
        }
        val unique = verses.map { it.surahId to it.verseNumber }.toSet()
        assertEquals(verses.size, unique.size)
    }

    @Test
    fun `daily verse index is deterministic per day`() {
        val day = 20799L
        val first = dailyVerseIndex(day, verses.size)
        val second = dailyVerseIndex(day, verses.size)
        assertEquals(first, second)
        assertEquals(Math.floorMod(day, verses.size.toLong()).toInt(), first)
        val nextDay = dailyVerseIndex(day + 1, verses.size)
        assertNotEquals(first, nextDay)
        assertEquals(-1, dailyVerseIndex(day, 0))
    }

    @Test
    fun `next verse never repeats the current verse`() {
        for (randomReturn in listOf(0, 1, 7, 49, 1000, -3)) {
            for (current in verses.indices) {
                val next = nextVerseIndex(current, verses.size) { randomReturn }
                assertTrue(next in verses.indices)
                assertNotEquals(current, next)
            }
        }
        assertEquals(0, nextVerseIndex(0, 1) { 0 })
    }
}
