package com.lmline.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalMessageDao {
    @Insert
    suspend fun insert(message: LocalMessageEntity): Long

    @Query("SELECT * FROM local_messages WHERE chatId = :chatId ORDER BY createdAt ASC, id ASC")
    fun observeForChat(chatId: String): Flow<List<LocalMessageEntity>>

    @Query("DELETE FROM local_messages WHERE chatId = :chatId")
    suspend fun deleteForChat(chatId: String)
}
