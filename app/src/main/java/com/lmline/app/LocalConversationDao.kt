package com.lmline.app

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface LocalConversationDao {
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insert(conversation: LocalConversationEntity): Long

    @Query("SELECT * FROM local_conversations ORDER BY updatedAt DESC, title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations WHERE id = :conversationId LIMIT 1")
    suspend fun findById(conversationId: String): LocalConversationEntity?


    @Query("SELECT COUNT(*) FROM local_contacts WHERE id IN (:contactIds)")
    suspend fun countExistingContacts(contactIds: List<String>): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMembers(members: List<LocalConversationMemberEntity>)

    @Transaction
    suspend fun createGroup(
        conversation: LocalConversationEntity,
        members: List<LocalConversationMemberEntity>
    ): Boolean {
        if (members.isEmpty()) return false
        val ids = members.map { it.contactId }.distinct()
        if (ids.size != members.size || countExistingContacts(ids) != ids.size) return false
        if (insert(conversation) == -1L) return false
        insertMembers(members)
        return true
    }

    @Query("SELECT local_contacts.* FROM local_contacts INNER JOIN local_conversation_members ON local_contacts.id = local_conversation_members.contactId WHERE local_conversation_members.conversationId = :conversationId ORDER BY local_contacts.displayName COLLATE NOCASE ASC")
    fun observeGroupContacts(conversationId: String): Flow<List<LocalContactEntity>>

    @Query("UPDATE local_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :conversationId")
    suspend fun rename(conversationId: String, title: String, updatedAt: Long): Int

    @Query("DELETE FROM local_messages WHERE chatId = :conversationId")
    suspend fun deleteMessagesForConversation(conversationId: String): Int

    @Query("DELETE FROM local_conversations WHERE id = :conversationId")
    suspend fun deleteById(conversationId: String): Int

    /** Deletes a conversation and its local messages atomically. */
    @Transaction
    suspend fun deleteConversation(conversationId: String): Int {
        deleteMessagesForConversation(conversationId)
        return deleteById(conversationId)
    }
}
