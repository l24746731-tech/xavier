package com.example.xavier.data.local

import androidx.room.*
import com.example.xavier.data.models.MemoryItem
import kotlinx.coroutines.flow.Flow

@Dao
interface MemoryDao {
    @Query("SELECT * FROM memory_items ORDER BY timestamp DESC")
    fun getAllMemories(): Flow<List<MemoryItem>>

    @Query("SELECT * FROM memory_items WHERE key LIKE :query OR value LIKE :query OR category LIKE :query")
    suspend fun searchMemories(query: String): List<MemoryItem>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memoryItem: MemoryItem): Long

    @Query("DELETE FROM memory_items WHERE id = :id")
    suspend fun deleteMemory(id: String)

    @Query("DELETE FROM memory_items")
    suspend fun clearAllMemories()
}