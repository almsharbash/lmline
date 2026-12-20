package com.lmline.app

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LocalMessageRepositoryTest {
    private class FakeMessageDao : LocalMessageDao {
        private val state = MutableStateFlow<List<LocalMessageEntity>>(emptyList())
        private var nextId = 1L

        override suspend fun insert(message: LocalMessageEntity): Long {
            val id = nextId++
            state.value = state.value + message.copy(id = id)
            return id
        }

        override fun observeForChat(chatId: String): Flow<List<LocalMessageEntity>> =
            state.map { messages -> messages.filter { it.chatId == chatId } }

        override suspend fun deleteForChat(chatId: String) {
            state.value = state.value.filterNot { it.chatId == chatId }
        }

        fun allMessages(): List<LocalMessageEntity> = state.value
    }

    @Test
    fun saveTextTrimsTextAndMarksMessageLocalOnly() = runBlocking {
        val dao = FakeMessageDao()
        val repository = RoomLocalMessageRepository(dao)

        val id = repository.saveText("chat-1", "  مرحباً  ")

        assertEquals(1L, id)
        assertEquals("مرحباً", dao.allMessages().single().text)
        assertEquals("LOCAL_ONLY", dao.allMessages().single().deliveryState)
    }

    @Test
    fun saveTextRejectsBlankInput() = runBlocking {
        val repository = RoomLocalMessageRepository(FakeMessageDao())

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { repository.saveText("chat-1", "   ") }
        }
        Unit
    }

    @Test
    fun saveAttachmentStoresUriWithoutClaimingDelivery() = runBlocking {
        val dao = FakeMessageDao()
        val repository = RoomLocalMessageRepository(dao)

        repository.saveAttachment("chat-1", "content://media/image/7")

        val saved = dao.allMessages().single()
        assertEquals("content://media/image/7", saved.attachmentUri)
        assertEquals("LOCAL_ONLY", saved.deliveryState)
    }

    @Test
    fun deleteConversationMessagesKeepsOtherChats() = runBlocking {
        val dao = FakeMessageDao()
        val repository = RoomLocalMessageRepository(dao)
        repository.saveText("chat-1", "one")
        repository.saveText("chat-2", "two")

        repository.deleteConversationMessages("chat-1")

        assertEquals(listOf("chat-2"), dao.allMessages().map { it.chatId })
        assertNull(dao.allMessages().firstOrNull { it.chatId == "chat-1" })
    }
    @Test
    fun observeMessagesIsScopedToRequestedChat() = runBlocking {
        val dao = FakeMessageDao()
        val repository = RoomLocalMessageRepository(dao)
        repository.saveText("chat-1", "first")
        repository.saveText("chat-2", "second")

        val observed = repository.observeMessages("chat-1").first()

        assertEquals(listOf("first"), observed.map { it.text })
    }

}
