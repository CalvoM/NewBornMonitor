package com.bazeengatech.newbornmonitor

import android.annotation.SuppressLint
import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class Converters {
    private val formatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME

    @TypeConverter
    fun fromTimestamp(value: String?): LocalDateTime? {
        return value?.let { LocalDateTime.parse(it, formatter) }
    }

    @TypeConverter
    fun dateToTimestamp(date: LocalDateTime?): String? {
        return date?.format(formatter)
    }
}
@SuppressLint("DefaultLocale")
fun Long.formatTime(): String {
    val hours = this / 3600
    val minutes = (this % 3600) / 60
    val remainingSeconds = this % 60
    return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds)
}
@SuppressLint("DefaultLocale")
fun Long.formatDuration(): String{
    val totalSeconds = this/1000
    val hours = totalSeconds/3600
    val minutes = (totalSeconds%3600)/60
    val seconds = totalSeconds%60
    return String.format("%02dh %02dm %02ds",hours, minutes, seconds)
}


@Database(entities = [Baby::class, SleepingRecord::class, BreastFeedingRecord::class, MilestoneRecord::class], version = 2)
@TypeConverters(Converters::class)
abstract class NewBornDatabase : RoomDatabase() {
    abstract fun babyDao(): BabyDao
    abstract fun sleepingRecordDao(): SleepingRecordDao
    abstract fun breastFeedingRecordDao(): BreastFeedingRecordDao
    abstract fun milestoneRecordDao(): MilestoneRecordDao

    companion object {
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `newborn_milestone_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `babyId` INTEGER NOT NULL,
                        `title` TEXT NOT NULL,
                        `description` TEXT,
                        `imagePath` TEXT,
                        `recordedAt` TEXT NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var Instance: NewBornDatabase? = null

        fun getDB(context: Context): NewBornDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    NewBornDatabase::class.java, "newborn_database"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { Instance = it }
            }
        }

        fun closeAndClearInstance() {
            synchronized(this) {
                Instance?.close()
                Instance = null
            }
        }
    }
}

fun formatDateTime(d: LocalDateTime, pattern: String = "d MMM uuuu, hh:mma"): String{
    val formatter = DateTimeFormatter.ofPattern(pattern)
    return d.format(formatter)
}
fun formatDate(d: LocalDate, pattern: String = "d MMM uuuu"): String{
    val formatter = DateTimeFormatter.ofPattern(pattern)
    return d.format(formatter)
}
