package com.example.xavier.data

import android.content.Context
import com.example.xavier.data.local.ZenoDatabase
import com.example.xavier.data.repository.ConversationRepository
import com.example.xavier.data.repository.MemoryRepository

object RepositoryProvider {
    @Volatile
    private var conversationRepository: ConversationRepository? = null

    @Volatile
    private var memoryRepository: MemoryRepository? = null

    fun getConversationRepository(context: Context): ConversationRepository {
        return conversationRepository ?: synchronized(this) {
            conversationRepository ?: ConversationRepository(
                ZenoDatabase.getDatabase(context.applicationContext).conversationHistoryDao()
            ).also { conversationRepository = it }
        }
    }

    fun getMemoryRepository(context: Context): MemoryRepository {
        return memoryRepository ?: synchronized(this) {
            memoryRepository ?: MemoryRepository(
                ZenoDatabase.getDatabase(context.applicationContext).memoryDao()
            ).also { memoryRepository = it }
        }
    }
}
