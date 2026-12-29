package com.bazeengatech.newbornmonitor

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

@Entity(tableName = "newborn_diaper_change_records")
data class DiaperChangeRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    @ColumnInfo(name = "recordedAt") val recordedAt: LocalDateTime,
    val notes: String? = null,
    @ColumnInfo(defaultValue = "'wet'") val kind: String = "wet"
)

fun normalizeDiaperNotes(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() }

fun countDiaperChangesOnDate(records: List<DiaperChangeRecord>, date: LocalDate): Int =
    records.count { it.recordedAt.toLocalDate() == date }

fun formatDiaperWidgetSummary(
    latestRecord: DiaperChangeRecord?,
    todayCount: Int,
    now: LocalDateTime = LocalDateTime.now()
): String {
    if (latestRecord == null) return "No diaper changes yet"
    val lastText = formatClockTime(latestRecord.recordedAt)
    val countText = when (todayCount) {
        0 -> "None today"
        1 -> "1 today"
        else -> "$todayCount today"
    }
    return "Last: $lastText • $countText"
}

@Dao
interface DiaperChangeRecordDao {
    @Query("SELECT * FROM newborn_diaper_change_records WHERE babyId = :babyId ORDER BY recordedAt DESC")
    fun getByBabyID(babyId: Int): Flow<List<DiaperChangeRecord>>

    @Query("SELECT * FROM newborn_diaper_change_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): DiaperChangeRecord?

    @Query("DELETE FROM newborn_diaper_change_records WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("SELECT * FROM newborn_diaper_change_records WHERE babyId = :babyId ORDER BY recordedAt DESC LIMIT 1")
    suspend fun getLatestForBaby(babyId: Int): DiaperChangeRecord?

    @Query("SELECT COUNT(*) FROM newborn_diaper_change_records WHERE babyId = :babyId AND recordedAt >= :startOfDay")
    suspend fun countSince(babyId: Int, startOfDay: LocalDateTime): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(record: DiaperChangeRecord): Long

    @Update
    suspend fun update(record: DiaperChangeRecord)

    @Delete
    suspend fun delete(record: DiaperChangeRecord)

    @Query("DELETE FROM newborn_diaper_change_records WHERE babyId = :babyId")
    suspend fun deleteByBabyId(babyId: Int)
}
