package com.lmline.app

import kotlinx.coroutines.flow.Flow

/**
 * Local persistence boundary. Network synchronization will be implemented
 * behind a separate data source and must not be reported as delivery here.
 */
interface LocalMessageRepository {
    fun observeMessages(chatId: String): Flow<List<LocalMessageEntity>>
    suspend fun saveText(chatId: String, text: String): Long
    suspend fun saveAttachment(chatId: String, uri: String): Long
    suspend fun deleteConversationMessages(chatId: String)
}

class RoomLocalMessageRepository(
    private val dao: LocalMessageDao
) : LocalMessageRepository {
    override fun observeMessages(chatId: String): Flow<List<LocalMessageEntity>> =
        dao.observeForChat(chatId)

    override suspend fun saveText(chatId: String, text: String): Long {
        val normalized = text.trim()
        require(normalized.isNotEmpty()) { "Message text must not be blank" }
        return dao.insert(
            LocalMessageEntity(chatId = chatId, text = normalized)
        )
    }

    override suspend fun saveAttachment(chatId: String, uri: String): Long {
        require(uri.isNotBlank()) { "Attachment URI must not be blank" }
        return dao.insert(
            LocalMessageEntity(chatId = chatId, text = "", attachmentUri = uri)
        )
    }

    override suspend fun deleteConversationMessages(chatId: String) {
        dao.deleteForChat(chatId)
    }
}
