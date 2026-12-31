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
import java.time.LocalDateTime

enum class BreastSide{
    LEFT,
    RIGHT,
    BOTH,
    BOTTLE
}

@Entity(tableName = "newborn_breastfeeding_records")
data class BreastFeedingRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    @ColumnInfo(name="startTime") val startTime: LocalDateTime,
    @ColumnInfo(name="stopTime") var stopTime: LocalDateTime,
    @ColumnInfo(name="side") val side: BreastSide,
    val notes: String? = null
)

@Dao
interface BreastFeedingRecordDao{
    @Query("select * from newborn_breastfeeding_records where babyId=:babyId order by startTime desc")
    fun getByBabyID(babyId: Int): Flow<List<BreastFeedingRecord>>
    @Query("select * from newborn_breastfeeding_records where id=:id limit 1")
    suspend fun getById(id: Int): BreastFeedingRecord?
    @Query("select * from newborn_breastfeeding_records where babyId=:babyId order by startTime desc limit 1")
    suspend fun getLatestForBaby(babyId: Int): BreastFeedingRecord?
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(record: BreastFeedingRecord): Long
    @Update
    suspend fun update(record: BreastFeedingRecord)
    @Delete
    suspend fun delete(record: BreastFeedingRecord)
    @Query("DELETE FROM newborn_breastfeeding_records WHERE id = :id")
    suspend fun deleteById(id: Int)
    @Query("DELETE FROM newborn_breastfeeding_records WHERE babyId = :babyId")
    suspend fun deleteByBabyId(babyId: Int)
}
