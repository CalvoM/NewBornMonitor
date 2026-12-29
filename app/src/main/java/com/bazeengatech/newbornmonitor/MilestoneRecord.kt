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

@Entity(tableName = "newborn_milestone_records")
data class MilestoneRecord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val babyId: Int,
    val title: String,
    val description: String? = null,
    val imagePath: String? = null,
    @ColumnInfo(name = "recordedAt") val recordedAt: LocalDateTime
)

@Dao
interface MilestoneRecordDao {
    @Query("SELECT * FROM newborn_milestone_records WHERE babyId = :babyId ORDER BY recordedAt DESC")
    fun getByBabyID(babyId: Int): Flow<List<MilestoneRecord>>

    @Query("SELECT * FROM newborn_milestone_records WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): MilestoneRecord?

    @Query("DELETE FROM newborn_milestone_records WHERE id = :id")
    suspend fun deleteById(id: Int)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(record: MilestoneRecord)

    @Update
    suspend fun update(record: MilestoneRecord)

    @Delete
    suspend fun delete(record: MilestoneRecord)

    @Query("DELETE FROM newborn_milestone_records WHERE babyId = :babyId")
    suspend fun deleteByBabyId(babyId: Int)
}
