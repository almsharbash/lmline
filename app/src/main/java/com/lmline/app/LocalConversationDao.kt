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

    @Query("SELECT * FROM local_conversations WHERE ownerScopeId = 'local:device' ORDER BY updatedAt DESC, title COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<LocalConversationEntity>>

    @Query("SELECT * FROM local_conversations WHERE id = :conversationId AND ownerScopeId = 'local:device' LIMIT 1")
    suspend fun findById(conversationId: String): LocalConversationEntity?


    @Query("SELECT COUNT(*) FROM local_contacts WHERE ownerScopeId = 'local:device' AND id IN (:contactIds)")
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

    @Query("SELECT local_contacts.* FROM local_contacts INNER JOIN local_conversation_members ON local_contacts.id = local_conversation_members.contactId WHERE local_conversation_members.conversationId = :conversationId AND local_conversation_members.ownerScopeId = 'local:device' AND local_contacts.ownerScopeId = 'local:device' ORDER BY local_contacts.displayName COLLATE NOCASE ASC")
    fun observeGroupContacts(conversationId: String): Flow<List<LocalContactEntity>>

    @Query("SELECT local_conversations.id FROM local_conversations INNER JOIN local_conversation_members ON local_conversations.id = local_conversation_members.conversationId WHERE local_conversations.ownerScopeId = 'local:device' AND local_conversation_members.ownerScopeId = 'local:device' AND local_conversations.type = 'DIRECT' AND local_conversation_members.contactId = :contactId ORDER BY local_conversations.createdAt ASC LIMIT 1")
    suspend fun findDirectConversationId(contactId: String): String?

    @Transaction
    suspend fun getOrCreateDirectConversation(
        conversation: LocalConversationEntity,
        member: LocalConversationMemberEntity
    ): String? {
        if (countContact(member.contactId) != 1) return null
        findDirectConversationId(member.contactId)?.let { return it }
        if (conversation.type != "DIRECT" || conversation.id != member.conversationId) return null
        if (insert(conversation) == -1L) return null
        insertMember(member)
        return conversation.id
    }

    @Query("SELECT type FROM local_conversations WHERE id = :conversationId AND ownerScopeId = 'local:device' LIMIT 1")
    suspend fun conversationType(conversationId: String): String?

    @Query("SELECT COUNT(*) FROM local_contacts WHERE id = :contactId AND ownerScopeId = 'local:device'")
    suspend fun countContact(contactId: String): Int

    @Query("SELECT COUNT(*) FROM local_conversation_members WHERE conversationId = :conversationId AND contactId = :contactId AND ownerScopeId = 'local:device'")
    suspend fun countMembership(conversationId: String, contactId: String): Int

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertMember(member: LocalConversationMemberEntity)

    @Transaction
    suspend fun addGroupMember(conversationId: String, contactId: String, addedAt: Long): Boolean {
        if (conversationType(conversationId) != "GROUP") return false
        if (countContact(contactId) != 1) return false
        if (countMembership(conversationId, contactId) != 0) return false
        insertMember(LocalConversationMemberEntity(conversationId, contactId, addedAt = addedAt))
        return true
    }

    @Query("DELETE FROM local_conversation_members WHERE conversationId = :conversationId AND contactId = :contactId AND ownerScopeId = 'local:device'")
    suspend fun deleteMember(conversationId: String, contactId: String): Int

    @Transaction
    suspend fun removeGroupMember(conversationId: String, contactId: String): Boolean {
        if (conversationType(conversationId) != "GROUP") return false
        return deleteMember(conversationId, contactId) == 1
    }

    @Query("UPDATE local_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :conversationId AND ownerScopeId = 'local:device'")
    suspend fun rename(conversationId: String, title: String, updatedAt: Long): Int

    @Query("DELETE FROM local_messages WHERE chatId = :conversationId AND ownerScopeId = 'local:device'")
    suspend fun deleteMessagesForConversation(conversationId: String): Int

    @Query("DELETE FROM local_conversations WHERE id = :conversationId AND ownerScopeId = 'local:device'")
    suspend fun deleteById(conversationId: String): Int

    /** Deletes a conversation and its local messages atomically. */
    @Transaction
    suspend fun deleteConversation(conversationId: String): Int {
        deleteMessagesForConversation(conversationId)
        return deleteById(conversationId)
    }
}
