package com.lmline.app

import kotlinx.coroutines.flow.Flow
import java.util.UUID

/**
 * Registry of conversations stored on this device.
 * Creating an entry does not create a remote account or invite another person.
 */
interface LocalConversationRepository {
    fun observeConversations(): Flow<List<LocalConversationEntity>>
    suspend fun createConversation(title: String, type: String = "DIRECT"): String
    suspend fun openDirectConversation(contactId: String, title: String): String
    suspend fun renameConversation(conversationId: String, title: String)
    suspend fun createGroup(title: String, contactIds: List<String>): String
    fun observeGroupContacts(conversationId: String): Flow<List<LocalContactEntity>>
    suspend fun addGroupMember(conversationId: String, contactId: String)
    suspend fun removeGroupMember(conversationId: String, contactId: String)
    suspend fun deleteConversation(conversationId: String)
}

class RoomLocalConversationRepository(
    private val dao: LocalConversationDao
) : LocalConversationRepository {
    override fun observeConversations(): Flow<List<LocalConversationEntity>> =
        dao.observeAll()

    override suspend fun createConversation(title: String, type: String): String {
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Conversation title must not be blank" }
        require(normalizedTitle.length <= 60) { "Conversation title is too long" }
        val normalizedType = type.trim().uppercase()
        require(normalizedType == "DIRECT" || normalizedType == "GROUP") {
            "Conversation type must be DIRECT or GROUP"
        }
        val now = System.currentTimeMillis()
        val id = "chat_${UUID.randomUUID()}"
        check(dao.insert(LocalConversationEntity(
            id = id,
            title = normalizedTitle,
            type = normalizedType,
            createdAt = now,
            updatedAt = now
        )) != -1L) { "Could not create conversation" }
        return id
    }


    override suspend fun openDirectConversation(contactId: String, title: String): String {
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Conversation title must not be blank" }
        require(normalizedTitle.length <= 60) { "Conversation title is too long" }
        val now = System.currentTimeMillis()
        val id = "chat_${UUID.randomUUID()}"
        val conversation = LocalConversationEntity(id, normalizedTitle, "DIRECT", now, now)
        val member = LocalConversationMemberEntity(id, contactId, addedAt = now)
        return dao.getOrCreateDirectConversation(conversation, member)
            ?: error("Contact does not exist or direct conversation could not be created")
    }

    override fun observeGroupContacts(conversationId: String): Flow<List<LocalContactEntity>> =
        dao.observeGroupContacts(conversationId)

    override suspend fun addGroupMember(conversationId: String, contactId: String) {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        check(dao.addGroupMember(conversationId, contactId, System.currentTimeMillis())) {
            "Conversation is not a group, contact is missing, or contact is already a member"
        }
    }

    override suspend fun removeGroupMember(conversationId: String, contactId: String) {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        require(contactId.isNotBlank()) { "Contact ID must not be blank" }
        check(dao.removeGroupMember(conversationId, contactId)) {
            "Conversation is not a group or member does not exist"
        }
    }

    override suspend fun createGroup(title: String, contactIds: List<String>): String {
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Group title must not be blank" }
        require(normalizedTitle.length <= 60) { "Group title is too long" }
        val ids = contactIds.distinct()
        require(ids.isNotEmpty()) { "Select at least one contact" }
        require(ids.all { it.isNotBlank() }) { "Contact IDs must not be blank" }
        val now = System.currentTimeMillis()
        val id = "chat_${UUID.randomUUID()}"
        val members = ids.map { LocalConversationMemberEntity(id, it, addedAt = now) }
        val created = dao.createGroup(
            LocalConversationEntity(id, normalizedTitle, "GROUP", now, now),
            members
        )
        check(created) { "One or more selected contacts no longer exist" }
        return id
    }

    override suspend fun deleteConversation(conversationId: String) {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        check(dao.deleteConversation(conversationId) == 1) {
            "Conversation does not exist"
        }
    }

    override suspend fun renameConversation(conversationId: String, title: String) {
        require(conversationId.isNotBlank()) { "Conversation ID must not be blank" }
        val normalizedTitle = title.trim()
        require(normalizedTitle.isNotEmpty()) { "Conversation title must not be blank" }
        require(normalizedTitle.length <= 60) { "Conversation title is too long" }
        check(dao.rename(conversationId, normalizedTitle, System.currentTimeMillis()) == 1) {
            "Conversation does not exist"
        }
    }
}
