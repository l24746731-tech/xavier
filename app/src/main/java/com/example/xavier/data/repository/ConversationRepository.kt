package com.example.xavier.data.repository

import com.example.xavier.data.local.ConversationHistoryDao
import com.example.xavier.data.models.ChatMessage
import kotlinx.coroutines.flow.Flow

class ConversationRepository(private val conversationHistoryDao: ConversationHistoryDao) {
    fun getAllMessages(): Flow<List<ChatMessage>> = conversationHistoryDao.getAllMessages()

    suspend fun insertMessage(message: ChatMessage) {
        conversationHistoryDao.insertMessage(message)
    }

    suspend fun clearAllMessages() {
        conversationHistoryDao.clearAllMessages()
    }
}