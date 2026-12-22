package com.lmline.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalContactDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(contact: LocalContactEntity): Long

    @Query("SELECT * FROM local_contacts ORDER BY displayName COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalContactEntity>>

    @Query("SELECT * FROM local_contacts WHERE id = :contactId LIMIT 1")
    suspend fun findById(contactId: String): LocalContactEntity?

    @Query("UPDATE local_contacts SET displayName = :displayName, phoneNumber = :phoneNumber, note = :note, updatedAt = :updatedAt WHERE id = :contactId")
    suspend fun update(contactId: String, displayName: String, phoneNumber: String?, note: String?, updatedAt: Long): Int

    @Query("DELETE FROM local_contacts WHERE id = :contactId")
    suspend fun delete(contactId: String): Int
}
