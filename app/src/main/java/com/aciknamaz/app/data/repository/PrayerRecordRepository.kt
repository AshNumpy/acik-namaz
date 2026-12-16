package com.aciknamaz.app.data.repository

import com.aciknamaz.app.data.local.PrayerRecordDao
import com.aciknamaz.app.data.local.PrayerRecordEntity
import com.aciknamaz.app.domain.Prayer
import com.aciknamaz.app.domain.PrayerRecord
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.LocalDate

class PrayerRecordRepository(private val dao: PrayerRecordDao) {
    fun observeByDate(date: LocalDate): Flow<Set<Prayer>> =
        dao.observeByDate(date.toString()).map { list -> list.mapNotNull { Prayer.entries.firstOrNull { p -> p.name == it.prayer } }.toSet() }

    fun observeRange(start: LocalDate, end: LocalDate): Flow<Map<LocalDate, Set<Prayer>>> =
        dao.observeRange(start.toString(), end.toString()).map { list ->
            list.groupBy({ LocalDate.parse(it.date) }, { entity ->
                Prayer.entries.firstOrNull { it.name == entity.prayer }
            }).mapValues { (_, set) -> set.filterNotNull().toSet() }
        }

    fun observeAll(): Flow<List<PrayerRecord>> = dao.observeAll().map { list ->
        list.mapNotNull { entity ->
            val prayer = Prayer.entries.firstOrNull { it.name == entity.prayer } ?: return@mapNotNull null
            PrayerRecord(LocalDate.parse(entity.date), prayer, entity.completedAt)
        }
    }

    suspend fun setCompleted(date: LocalDate, prayer: Prayer, completed: Boolean, now: Long = System.currentTimeMillis()) {
        if (completed) {
            dao.insert(PrayerRecordEntity(date.toString(), prayer.name, now))
        } else {
            dao.delete(date.toString(), prayer.name)
        }
    }

    suspend fun replaceAll(records: List<PrayerRecord>) {
        dao.clear()
        records.forEach { dao.insert(PrayerRecordEntity(it.date.toString(), it.prayer.name, it.completedAt)) }
    }

    suspend fun clear() = dao.clear()
}
