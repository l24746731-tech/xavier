package com.example.xavier.data.local

import androidx.room.*
import com.example.xavier.data.models.ChatMessage
import kotlinx.coroutines.flow.Flow

@Dao
interface ConversationHistoryDao {
    @Query("SELECT * FROM conversation_history ORDER BY timestamp ASC")
    fun getAllMessages(): Flow<List<ChatMessage>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessage)
    
    @Query("DELETE FROM conversation_history")
    suspend fun clearAllMessages()
}