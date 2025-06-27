package com.bazeengatech.newbornmonitor

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "newborn_babies", indices = [Index(value = ["name"], unique = true)])
data class Baby(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name="name") val name: String
)

@Dao
interface BabyDao{
    @Query("select * from  newborn_babies")
    fun getAll(): Flow<List<Baby>>
    @Query("select * from newborn_babies where id = :babyID")
    suspend fun getByID(babyID: Int): Baby?
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(baby: Baby)
    @Delete
    suspend fun delete(baby:Baby)
    @Update
    suspend fun update(baby:Baby)
}
