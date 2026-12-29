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

@Entity(tableName = "newborn_babies")
data class Baby(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    @ColumnInfo(name = "name") val name: String,
    @ColumnInfo(name = "cloudFamilyName") val cloudFamilyName: String? = null
) {
    val displayName: String
        get() = cloudFamilyName?.let { "$name · $it" } ?: name
}

fun resolveActiveBaby(babies: List<Baby>, preferredBabyId: Int?): Baby? {
    if (babies.isEmpty()) return null
    return babies.firstOrNull { it.id == preferredBabyId } ?: babies.first()
}

fun hasDuplicateBabyName(
    babies: List<Baby>,
    candidateName: String,
    excludeBabyId: Int? = null,
    familyName: String? = null
): Boolean {
    val normalized = candidateName.trim()
    if (normalized.isEmpty()) return false
    return babies.any {
        it.id != excludeBabyId && it.cloudFamilyName == familyName && it.name.trim().equals(normalized, ignoreCase = true)
    }
}

@Dao
interface BabyDao {
    @Query("SELECT * FROM newborn_babies ORDER BY id ASC")
    fun getAll(): Flow<List<Baby>>

    @Query("SELECT * FROM newborn_babies WHERE id = :babyID")
    suspend fun getByID(babyID: Int): Baby?

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun add(baby: Baby): Long

    @Delete
    suspend fun delete(baby: Baby)

    @Update(onConflict = OnConflictStrategy.IGNORE)
    suspend fun update(baby: Baby): Int
}
