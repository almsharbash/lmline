package com.lmline.app

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import android.content.Context
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28])
class LMLineDatabaseTest {
    private lateinit var database: LMLineDatabase
    private lateinit var dao: LocalMessageDao

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(
            context,
            LMLineDatabase::class.java
        ).allowMainThreadQueries().build()
        dao = database.messageDao()
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun insertedMessagesArePersistedAndOrderedPerChat() = runBlocking {
        dao.insert(LocalMessageEntity(chatId = "chat-a", text = "second", createdAt = 200))
        dao.insert(LocalMessageEntity(chatId = "chat-a", text = "first", createdAt = 100))
        dao.insert(LocalMessageEntity(chatId = "chat-b", text = "other", createdAt = 150))

        val messages = dao.observeForChat("chat-a").first()

        assertEquals(listOf("first", "second"), messages.map { it.text })
        assertTrue(messages.all { it.chatId == "chat-a" })
        assertTrue(messages.all { it.deliveryState == "LOCAL_ONLY" })
    }

    @Test
    fun deletingChatMessagesDoesNotDeleteOtherChats() = runBlocking {
        dao.insert(LocalMessageEntity(chatId = "chat-a", text = "remove me"))
        dao.insert(LocalMessageEntity(chatId = "chat-b", text = "keep me"))

        dao.deleteForChat("chat-a")

        assertTrue(dao.observeForChat("chat-a").first().isEmpty())
        assertEquals(
            listOf("keep me"),
            dao.observeForChat("chat-b").first().map { it.text }
        )
    }
}
