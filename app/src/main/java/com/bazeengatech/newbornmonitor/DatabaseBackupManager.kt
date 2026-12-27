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
}
