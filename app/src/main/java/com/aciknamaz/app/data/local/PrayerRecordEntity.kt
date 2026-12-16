package com.aciknamaz.app.data.local

import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RoomDatabase
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "prayer_records", primaryKeys = ["date", "prayer"])
data class PrayerRecordEntity(
    val date: String,
    val prayer: String,
    val completedAt: Long,
)

@Dao
interface PrayerRecordDao {
    @Query("SELECT * FROM prayer_records ORDER BY date, prayer")
    fun observeAll(): Flow<List<PrayerRecordEntity>>

    @Query("SELECT * FROM prayer_records WHERE date = :date")
    fun observeByDate(date: String): Flow<List<PrayerRecordEntity>>

    @Query("SELECT * FROM prayer_records WHERE date BETWEEN :start AND :end ORDER BY date, prayer")
    fun observeRange(start: String, end: String): Flow<List<PrayerRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: PrayerRecordEntity)

    @Query("DELETE FROM prayer_records WHERE date = :date AND prayer = :prayer")
    suspend fun delete(date: String, prayer: String)

    @Query("DELETE FROM prayer_records")
    suspend fun clear()

    @Query("SELECT COUNT(*) FROM prayer_records WHERE date = :date AND prayer = :prayer")
    suspend fun count(date: String, prayer: String): Int
}

@Database(entities = [PrayerRecordEntity::class], version = 1, exportSchema = false)
abstract class NamazDatabase : RoomDatabase() {
    abstract fun prayerRecordDao(): PrayerRecordDao
}
