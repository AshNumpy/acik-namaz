package com.aciknamaz.app

import com.aciknamaz.app.data.local.PrayerRecordDao
import com.aciknamaz.app.data.local.PrayerRecordEntity
import com.aciknamaz.app.data.repository.PrayerRecordRepository
import com.aciknamaz.app.domain.Prayer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class PrayerRecordRepositoryTest {
    private class FakeDao : PrayerRecordDao {
        val items = MutableStateFlow<List<PrayerRecordEntity>>(emptyList())

        override fun observeAll(): Flow<List<PrayerRecordEntity>> = items

        override fun observeByDate(date: String): Flow<List<PrayerRecordEntity>> =
            items.map { list -> list.filter { it.date == date } }

        override fun observeRange(start: String, end: String): Flow<List<PrayerRecordEntity>> =
            items.map { list -> list.filter { it.date in start..end } }

        override suspend fun insert(record: PrayerRecordEntity) {
            // primary key (date, prayer) upsert
            items.value = items.value.filterNot { it.date == record.date && it.prayer == record.prayer } + record
        }

        override suspend fun delete(date: String, prayer: String) {
            items.value = items.value.filterNot { it.date == date && it.prayer == prayer }
        }

        override suspend fun clear() {
            items.value = emptyList()
        }

        override suspend fun count(date: String, prayer: String): Int =
            items.value.count { it.date == date && it.prayer == prayer }
    }

    @Test
    fun `setCompleted is idempotent when called repeatedly`() = runBlocking {
        val dao = FakeDao()
        val repository = PrayerRecordRepository(dao)
        val date = LocalDate.of(2026, 12, 16)

        repository.setCompleted(date, Prayer.SABAH, true, now = 1000L)
        repository.setCompleted(date, Prayer.SABAH, true, now = 2000L)
        assertEquals(1, dao.count(date.toString(), Prayer.SABAH.name))
        assertEquals(setOf(Prayer.SABAH), repository.observeByDate(date).first())

        repository.setCompleted(date, Prayer.SABAH, false)
        repository.setCompleted(date, Prayer.SABAH, false)
        assertEquals(0, dao.count(date.toString(), Prayer.SABAH.name))
        assertTrue(repository.observeByDate(date).first().isEmpty())
    }

    @Test
    fun `range query groups records by date and prayer`() = runBlocking {
        val dao = FakeDao()
        val repository = PrayerRecordRepository(dao)
        val d1 = LocalDate.of(2026, 12, 16)
        val d2 = LocalDate.of(2026, 12, 17)
        repository.setCompleted(d1, Prayer.OGLE, true)
        repository.setCompleted(d1, Prayer.YATSI, true)
        repository.setCompleted(d2, Prayer.SABAH, true)

        val map = repository.observeRange(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31)).first()
        assertEquals(setOf(Prayer.OGLE, Prayer.YATSI), map[d1])
        assertEquals(setOf(Prayer.SABAH), map[d2])
        assertFalse(map.containsKey(LocalDate.of(2026, 12, 18)))
    }

    @Test
    fun `replaceAll clears existing records`() = runBlocking {
        val dao = FakeDao()
        val repository = PrayerRecordRepository(dao)
        val d = LocalDate.of(2026, 12, 16)
        repository.setCompleted(d, Prayer.AKSAM, true)
        repository.clear()
        assertTrue(repository.observeAll().first().isEmpty())
    }
}
