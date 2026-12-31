package com.bazeengatech.newbornmonitor

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime

enum class BottleContent {
    FORMULA,
    PUMPED_MILK
}

enum class BottleAmountUnit {
    ML,
    OZ
}

@Entity(tableName = "newborn_bottle_feeding_records")
data class BottleFeedingRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    val content: BottleContent,
    val amount: Double,
    val unit: BottleAmountUnit,
    val recordedAt: LocalDateTime,
    val pumpedAt: LocalDateTime? = null,
    val notes: String? = null
)

fun normalizeActivityNotes(raw: String?): String? =
    raw?.trim()?.takeIf(String::isNotEmpty)

fun isValidBottleAmount(amount: Double): Boolean = amount.isFinite() && amount > 0.0

@Dao
interface BottleFeedingRecordDao {
    @Query("SELECT * FROM newborn_bottle_feeding_records WHERE babyId = :babyId ORDER BY recordedAt DESC")
    fun getByBabyId(babyId: Int): Flow<List<BottleFeedingRecord>>

    @Query("SELECT * FROM newborn_bottle_feeding_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): BottleFeedingRecord?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(record: BottleFeedingRecord): Long

    @Update
    suspend fun update(record: BottleFeedingRecord)

    @Delete
    suspend fun delete(record: BottleFeedingRecord)

    @Query("DELETE FROM newborn_bottle_feeding_records WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Query("DELETE FROM newborn_bottle_feeding_records WHERE babyId = :babyId")
    suspend fun deleteByBabyId(babyId: Int)
}
