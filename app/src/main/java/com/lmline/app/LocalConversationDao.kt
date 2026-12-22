package com.lmline.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalConversationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(conversation: LocalConversationEntity): Long

    @Query("SELECT * FROM local_conversations ORDER BY updatedAt DESC, title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations WHERE id = :conversationId LIMIT 1")
    suspend fun findById(conversationId: String): LocalConversationEntity?

    @Query("UPDATE local_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :conversationId")
    suspend fun rename(conversationId: String, title: String, updatedAt: Long): Int

    @Query("DELETE FROM local_conversations WHERE id = :conversationId")
    suspend fun deleteById(conversationId: String): Int
}
