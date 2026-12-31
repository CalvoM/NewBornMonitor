package com.bazeengatech.newbornmonitor

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class DatabaseMigration5To6Test {
    @Test
    fun migrationPreservesRecordsAndAddsNotesAndBottleTable() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-${UUID.randomUUID()}.db"
        val helper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(name)
                .callback(object : SupportSQLiteOpenHelper.Callback(5) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL("CREATE TABLE newborn_breastfeeding_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, babyId INTEGER NOT NULL, startTime TEXT NOT NULL, stopTime TEXT NOT NULL, side TEXT NOT NULL)")
                        db.execSQL("CREATE TABLE newborn_sleeping_records (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, babyId INTEGER NOT NULL, startTime TEXT NOT NULL, stopTime TEXT NOT NULL)")
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )

        try {
            val db = helper.writableDatabase
            db.execSQL("INSERT INTO newborn_breastfeeding_records (id, babyId, startTime, stopTime, side) VALUES (11, 3, '2026-12-31T10:00:00', '2026-12-31T10:20:00', 'LEFT')")
            db.execSQL("INSERT INTO newborn_sleeping_records (id, babyId, startTime, stopTime) VALUES (12, 3, '2026-12-31T11:00:00', '2026-12-31T12:00:00')")

            NewBornDatabase.MIGRATION_5_6.migrate(db)

            db.query("SELECT id, babyId, side, notes FROM newborn_breastfeeding_records WHERE id = 11").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3, cursor.getInt(1))
                assertEquals("LEFT", cursor.getString(2))
                assertTrue(cursor.isNull(3))
            }
            db.query("SELECT id, babyId, notes FROM newborn_sleeping_records WHERE id = 12").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(3, cursor.getInt(1))
                assertTrue(cursor.isNull(2))
            }
            db.query("SELECT name FROM sqlite_master WHERE type = 'table' AND name = 'newborn_bottle_feeding_records'").use { cursor ->
                assertTrue(cursor.moveToFirst())
            }
        } finally {
            helper.close()
            context.deleteDatabase(name)
        }
    }
}
