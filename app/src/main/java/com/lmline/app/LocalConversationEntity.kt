package com.lmline.app

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "local_conversations")
data class LocalConversationEntity(
    @PrimaryKey val id: String,
    val title: String,
    val type: String = "DIRECT",
    val ownerScopeId: String = LocalDataScope.DEVICE_LOCAL,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
