package com.bazeengatech.newbornmonitor

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.LocalDateTime


@Entity(tableName = "newborn_sleeping_records")
data class SleepingRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    @ColumnInfo(name="startTime") val startTime: LocalDateTime,
    @ColumnInfo(name="stopTime") var stopTime: LocalDateTime,
    val notes: String? = null
)

data class BabyWithSleepingRecord(
    @Embedded val baby: Baby,
    @Relation(
        parentColumn = "id",
        entityColumn = "babyId"
    )
    val records: List<SleepingRecord>
)

@Dao
interface SleepingRecordDao{
    @Query("select * from newborn_sleeping_records where babyId =:babyId order by startTime desc")
    fun getByBabyID(babyId: Int): Flow<List<SleepingRecord>>
    @Query("select * from newborn_sleeping_records where id =:id limit 1")
    suspend fun getById(id: Int): SleepingRecord?
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(record: SleepingRecord): Long
    @Update
    suspend fun update(record: SleepingRecord)
    @Delete
    suspend fun delete(record: SleepingRecord)
    @Query("DELETE FROM newborn_sleeping_records WHERE id = :id")
    suspend fun deleteById(id: Int)
    @Query("DELETE FROM newborn_sleeping_records WHERE babyId = :babyId")
    suspend fun deleteByBabyId(babyId: Int)
    @Transaction
    @Query("select * from newborn_babies")
    fun getBabyWithSleepingRecords(): List<BabyWithSleepingRecord>
}
