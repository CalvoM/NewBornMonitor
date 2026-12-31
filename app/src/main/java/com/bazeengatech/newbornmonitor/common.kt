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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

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

    @TypeConverter
    fun bottleContentFromString(value: String?): BottleContent? =
        value?.let { runCatching { BottleContent.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun bottleContentToString(value: BottleContent?): String? = value?.name

    @TypeConverter
    fun bottleAmountUnitFromString(value: String?): BottleAmountUnit? =
        value?.let { runCatching { BottleAmountUnit.valueOf(it) }.getOrNull() }

    @TypeConverter
    fun bottleAmountUnitToString(value: BottleAmountUnit?): String? = value?.name
}

@SuppressLint("DefaultLocale")
fun Long.formatTime(): String {
    val hours = this / 3600
    val minutes = (this % 3600) / 60
    val remainingSeconds = this % 60
    return String.format("%02d:%02d:%02d", hours, minutes, remainingSeconds)
}

@SuppressLint("DefaultLocale")
fun Long.formatDuration(): String {
    val totalSeconds = this / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return String.format("%02dh %02dm %02ds", hours, minutes, seconds)
}

fun formatCompactDuration(duration: Duration): String {
    val totalSeconds = duration.seconds.coerceAtLeast(0L)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return when {
        hours > 0 && minutes > 0 -> "${hours}h ${minutes}m"
        hours > 0 -> "${hours}h"
        minutes > 0 && seconds > 0 -> "${minutes}m ${seconds}s"
        minutes > 0 -> "${minutes}m"
        else -> "${seconds}s"
    }
}

fun formatDateTime(d: LocalDateTime, pattern: String = "d MMM uuuu, h:mm a"): String {
    val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    return d.format(formatter)
}

fun formatDate(d: LocalDate, pattern: String = "d MMM uuuu"): String {
    val formatter = DateTimeFormatter.ofPattern(pattern, Locale.getDefault())
    return d.format(formatter)
}

fun formatRelativeDate(date: LocalDate, today: LocalDate = LocalDate.now()): String {
    return when (date) {
        today -> "Today"
        today.minusDays(1) -> "Yesterday"
        else -> formatDate(date)
    }
}

fun formatClockTime(d: LocalDateTime): String {
    val formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())
    return d.format(formatter)
}

fun formatTimeRange(start: LocalDateTime, stop: LocalDateTime): String {
    return if (start.toLocalDate() == stop.toLocalDate()) {
        "${formatClockTime(start)} – ${formatClockTime(stop)}"
    } else {
        "${formatDateTime(start, "d MMM, h:mm a")} – ${formatDateTime(stop, "d MMM, h:mm a")}"
    }
}

fun formatTimeAgo(dateTime: LocalDateTime, now: LocalDateTime = LocalDateTime.now()): String {
    val minutes = Duration.between(dateTime, now).toMinutes().coerceAtLeast(0L)
    val hours = minutes / 60
    val remainingMinutes = minutes % 60
    val days = hours / 24
    return when {
        minutes < 1 -> "Just now"
        minutes < 60 -> "${minutes}m ago"
        hours < 24 && remainingMinutes == 0L -> "${hours}h ago"
        hours < 24 -> "${hours}h ${remainingMinutes}m ago"
        days == 1L -> "Yesterday"
        else -> "${days}d ago"
    }
}

fun greetingForHour(hour: Int): String = when (hour) {
    in 0..4 -> "Up in the quiet hours? You've got this."
    in 5..11 -> "Good morning, parents."
    in 12..16 -> "Good afternoon, parents."
    in 17..20 -> "Good evening, parents."
    else -> "Winding down for the night."
}

@Database(
    entities = [
        Baby::class,
        SleepingRecord::class,
        BreastFeedingRecord::class,
        MilestoneRecord::class,
        DiaperChangeRecord::class,
        BottleFeedingRecord::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class NewBornDatabase : RoomDatabase() {
    abstract fun babyDao(): BabyDao
    abstract fun sleepingRecordDao(): SleepingRecordDao
    abstract fun breastFeedingRecordDao(): BreastFeedingRecordDao
    abstract fun milestoneRecordDao(): MilestoneRecordDao
    abstract fun diaperChangeRecordDao(): DiaperChangeRecordDao
    abstract fun bottleFeedingRecordDao(): BottleFeedingRecordDao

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

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `newborn_diaper_change_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `babyId` INTEGER NOT NULL,
                        `recordedAt` TEXT NOT NULL,
                        `notes` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE newborn_diaper_change_records ADD COLUMN kind TEXT NOT NULL DEFAULT 'wet'")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS index_newborn_babies_name")
                db.execSQL("ALTER TABLE newborn_babies ADD COLUMN cloudFamilyName TEXT")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE newborn_breastfeeding_records ADD COLUMN notes TEXT")
                db.execSQL("ALTER TABLE newborn_sleeping_records ADD COLUMN notes TEXT")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `newborn_bottle_feeding_records` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `babyId` INTEGER NOT NULL,
                        `content` TEXT NOT NULL,
                        `amount` REAL NOT NULL,
                        `unit` TEXT NOT NULL,
                        `recordedAt` TEXT NOT NULL,
                        `pumpedAt` TEXT,
                        `notes` TEXT
                    )
                    """.trimIndent()
                )
            }
        }

        @Volatile
        private var Instance: NewBornDatabase? = null

        private val _dbGeneration = MutableStateFlow(0)
        val dbGeneration: StateFlow<Int> = _dbGeneration.asStateFlow()

        fun getDB(context: Context): NewBornDatabase {
            return Instance ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    NewBornDatabase::class.java, "newborn_database"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigrationOnDowngrade(true)
                    .build()
                    .also { Instance = it }
            }
        }

        fun closeAndClearInstance() {
            synchronized(this) {
                Instance?.close()
                Instance = null
                _dbGeneration.value += 1
            }
        }
    }
}
