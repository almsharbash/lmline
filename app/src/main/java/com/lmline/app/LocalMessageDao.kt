package com.lmline.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalMessageDao {
    @Insert
    suspend fun insert(message: LocalMessageEntity): Long

    @Query("SELECT * FROM local_messages WHERE id = :messageId AND ownerScopeId = 'local:device' LIMIT 1")
    suspend fun findById(messageId: Long): LocalMessageEntity?

    @Query("SELECT * FROM local_messages WHERE chatId = :chatId AND ownerScopeId = 'local:device' ORDER BY createdAt ASC, id ASC")
    fun observeForChat(chatId: String): Flow<List<LocalMessageEntity>>

    @Query("""
        SELECT * FROM local_messages
         WHERE chatId = :chatId
           AND ownerScopeId = 'local:device'
           AND deliveryState = 'LOCAL_ONLY'
           AND attachmentUri IS NULL
           AND text != ''
         ORDER BY createdAt ASC, id ASC
    """)
    suspend fun getPendingTextMessages(chatId: String): List<LocalMessageEntity>

    @Query("""
        UPDATE local_messages
           SET deliveryState = 'SENT'
         WHERE id = :messageId
           AND ownerScopeId = 'local:device'
           AND deliveryState = 'LOCAL_ONLY'
    """)
    suspend fun markSent(messageId: Long): Int

    @Query("UPDATE local_messages SET isPinned = :pinned WHERE id = :messageId AND ownerScopeId = 'local:device'")
    suspend fun setPinned(messageId: Long, pinned: Boolean): Int

    @Query("UPDATE local_messages SET text = :text, editedAt = :editedAt WHERE id = :messageId AND ownerScopeId = 'local:device'")
    suspend fun editText(messageId: Long, text: String, editedAt: Long): Int

    @Query("DELETE FROM local_messages WHERE id = :messageId AND ownerScopeId = 'local:device'")
    suspend fun deleteMessage(messageId: Long): Int

    @Query("DELETE FROM local_messages WHERE chatId = :chatId AND ownerScopeId = 'local:device'")
    suspend fun deleteForChat(chatId: String)
}
