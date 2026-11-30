package com.apnasahara.app.data.repository

import com.apnasahara.app.data.local.dao.ChatMessageDao
import com.apnasahara.app.data.local.entity.ChatMessageEntity
import com.apnasahara.app.domain.model.ChatMessage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ChatRepository(
    private val chatMessageDao: ChatMessageDao
) {

    fun getRecentMessages(limit: Int = 50): Flow<List<ChatMessage>> {
        return chatMessageDao.getRecentMessages(limit).map { entities ->
            entities.map { it.toDomain() }.sortedBy { it.timestamp }
        }
    }

    suspend fun insertMessage(message: ChatMessage): Long {
        return chatMessageDao.insert(message.toEntity())
    }

    suspend fun deleteAllMessages() {
        chatMessageDao.deleteAll()
    }

    companion object {
        fun ChatMessageEntity.toDomain(): ChatMessage {
            return ChatMessage(
                id = id,
                text = text,
                isUser = isUser,
                timestamp = timestamp,
                language = language
            )
        }

        fun ChatMessage.toEntity(): ChatMessageEntity {
            return ChatMessageEntity(
                id = id,
                text = text,
                isUser = isUser,
                timestamp = timestamp,
                language = language
            )
        }
    }
}
