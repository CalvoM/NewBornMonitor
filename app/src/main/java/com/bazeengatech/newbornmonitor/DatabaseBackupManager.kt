package com.bazeengatech.newbornmonitor

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class DatabaseBackupManager(private val context: Context) {

    suspend fun backup(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val db = NewBornDatabase.getDB(context)
            val openHelper = db.openHelper
            val sqliteDb = openHelper.writableDatabase
            val cursor = sqliteDb.query("PRAGMA wal_checkpoint(FULL);")
            cursor.close()

            NewBornDatabase.closeAndClearInstance()

            val dbFile = context.getDatabasePath("newborn_database")
            if (!dbFile.exists()) {
                return@withContext Result.failure(Exception("Database file does not exist"))
            }

            context.contentResolver.openOutputStream(uri)?.use { outputStream ->
                FileInputStream(dbFile).use { inputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: return@withContext Result.failure(Exception("Unable to open output stream"))

            NewBornDatabase.getDB(context)
            Result.success(Unit)
        } catch (e: Exception) {
            NewBornDatabase.getDB(context)
            Result.failure(e)
        }
    }

    suspend fun restore(uri: Uri): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            NewBornDatabase.closeAndClearInstance()

            val dbFile = context.getDatabasePath("newborn_database")
            val dbParent = dbFile.parentFile
            if (dbParent != null && !dbParent.exists()) {
                dbParent.mkdirs()
            }

            context.contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(dbFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            } ?: return@withContext Result.failure(Exception("Unable to open input stream"))

            // Clean up auxiliary WAL/SHM files if present
            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()

            NewBornDatabase.getDB(context)
            Result.success(Unit)
        } catch (e: Exception) {
            NewBornDatabase.getDB(context)
            Result.failure(e)
        }
    }

    suspend fun createSnapshotFile(destination: File): Result<File> = withContext(Dispatchers.IO) {
        try {
            destination.parentFile?.mkdirs()
            if (destination.exists()) {
                destination.delete()
            }

            // VACUUM INTO creates a consistent single-file SQLite snapshot (including WAL)
            // without closing the active Room database.
            val db = NewBornDatabase.getDB(context)
            val escapedPath = destination.absolutePath.replace("'", "''")
            db.openHelper.writableDatabase.execSQL("VACUUM INTO '$escapedPath';")

            if (!destination.exists() || !isValidSqliteDatabase(destination)) {
                return@withContext Result.failure(Exception("Failed to create valid database snapshot"))
            }

            Result.success(destination)
        } catch (e: Exception) {
            destination.delete()
            Result.failure(e)
        }
    }

    suspend fun replaceDatabaseFromFile(source: File): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isValidSqliteDatabase(source)) {
            return@withContext Result.failure(
                Exception("Downloaded backup is not a valid SQLite database")
            )
        }
        try {
            NewBornDatabase.closeAndClearInstance()

            val dbFile = context.getDatabasePath(DATABASE_NAME)
            dbFile.parentFile?.mkdirs()

            FileInputStream(source).use { inputStream ->
                FileOutputStream(dbFile).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }

            File(dbFile.path + "-wal").delete()
            File(dbFile.path + "-shm").delete()

            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            NewBornDatabase.getDB(context)
        }
    }

    companion object {
        const val DATABASE_NAME = "newborn_database"
        private val SQLITE_MAGIC_HEADER = "SQLite format 3\u0000".toByteArray(Charsets.US_ASCII)

        fun isValidSqliteDatabase(file: File): Boolean {
            if (!file.exists() || file.length() < SQLITE_MAGIC_HEADER.size) return false
            return runCatching {
                val header = ByteArray(SQLITE_MAGIC_HEADER.size)
                val bytesRead = FileInputStream(file).use { it.read(header) }
                bytesRead == SQLITE_MAGIC_HEADER.size && header.contentEquals(SQLITE_MAGIC_HEADER)
            }.getOrDefault(false)
        }
    }
}
