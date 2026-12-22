package com.lmline.app

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "local_messages",
    indices = [Index(value = ["chatId", "createdAt"])]
)
data class LocalMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val chatId: String,
    val text: String,
    val attachmentUri: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val deliveryState: String = "LOCAL_ONLY",
    val replyToMessageId: Long? = null,
    val forwardedFromMessageId: Long? = null,
    val isPinned: Boolean = false,
    val editedAt: Long? = null
)
