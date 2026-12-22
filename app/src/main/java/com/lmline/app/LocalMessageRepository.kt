package com.lmline.app

import kotlinx.coroutines.flow.Flow

/**
 * Local persistence boundary. Network synchronization will be implemented
 * behind a separate data source and must not be reported as delivery here.
 */
interface LocalMessageRepository {
    fun observeMessages(chatId: String): Flow<List<LocalMessageEntity>>
    suspend fun saveText(chatId: String, text: String, replyToMessageId: Long? = null): Long
    suspend fun saveAttachment(chatId: String, uri: String): Long
    suspend fun forwardMessage(messageId: Long, targetChatId: String): Long
    suspend fun setPinned(messageId: Long, pinned: Boolean)
    suspend fun editText(messageId: Long, text: String)
    suspend fun deleteMessage(messageId: Long)
    suspend fun deleteConversationMessages(chatId: String)
}

class RoomLocalMessageRepository(
    private val dao: LocalMessageDao
) : LocalMessageRepository {
    override fun observeMessages(chatId: String): Flow<List<LocalMessageEntity>> =
        dao.observeForChat(chatId)

    override suspend fun saveText(chatId: String, text: String, replyToMessageId: Long?): Long {
        require(chatId.isNotBlank()) { "Conversation ID must not be blank" }
        val normalized = text.trim()
        require(normalized.isNotEmpty()) { "Message text must not be blank" }
        if (replyToMessageId != null) {
            require(dao.findById(replyToMessageId)?.chatId == chatId) {
                "Reply target must belong to the same conversation"
            }
        }
        return dao.insert(
            LocalMessageEntity(
                chatId = chatId,
                text = normalized,
                replyToMessageId = replyToMessageId
            )
        )
    }

    override suspend fun saveAttachment(chatId: String, uri: String): Long {
        require(chatId.isNotBlank()) { "Conversation ID must not be blank" }
        require(uri.isNotBlank()) { "Attachment URI must not be blank" }
        return dao.insert(
            LocalMessageEntity(chatId = chatId, text = "", attachmentUri = uri)
        )
    }

    override suspend fun forwardMessage(messageId: Long, targetChatId: String): Long {
        require(targetChatId.isNotBlank()) { "Target conversation must not be blank" }
        val source = requireNotNull(dao.findById(messageId)) { "Message does not exist" }
        require(targetChatId != source.chatId) { "Target conversation must differ from source" }
        return dao.insert(
            source.copy(
                id = 0,
                chatId = targetChatId,
                createdAt = System.currentTimeMillis(),
                deliveryState = "LOCAL_ONLY",
                replyToMessageId = null,
                forwardedFromMessageId = source.id,
                isPinned = false,
                editedAt = null
            )
        )
    }

    override suspend fun setPinned(messageId: Long, pinned: Boolean) {
        require(dao.setPinned(messageId, pinned) == 1) { "Message does not exist" }
    }

    override suspend fun editText(messageId: Long, text: String) {
        val normalized = text.trim()
        require(normalized.isNotEmpty()) { "Message text must not be blank" }
        val message = requireNotNull(dao.findById(messageId)) { "Message does not exist" }
        require(message.attachmentUri == null) { "Attachment messages cannot be edited as text" }
        require(dao.editText(messageId, normalized, System.currentTimeMillis()) == 1)
    }

    override suspend fun deleteMessage(messageId: Long) {
        require(dao.deleteMessage(messageId) == 1) { "Message does not exist" }
    }

    override suspend fun deleteConversationMessages(chatId: String) {
        dao.deleteForChat(chatId)
    }
}
