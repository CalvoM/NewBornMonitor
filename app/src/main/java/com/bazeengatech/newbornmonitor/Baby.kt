package com.bazeengatech.newbornmonitor

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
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

@Database(entities = [Baby::class, SleepingRecord::class], version=1)
@TypeConverters(Converters::class)
abstract class NewBornDatabase : RoomDatabase() {
    abstract fun babyDao(): BabyDao
    abstract fun sleepingRecordDao(): SleepingRecordDao
   companion object{
       @Volatile
       private var Instance: NewBornDatabase? = null
       fun getDB(context: Context): NewBornDatabase{
           return Instance?:synchronized(this){
               Room.databaseBuilder(
                          context.applicationContext,
                          NewBornDatabase::class.java, "newborn_database"
                  ).fallbackToDestructiveMigration(true)
                   .build()
                   .also{Instance = it}
           }
       }
   }
}