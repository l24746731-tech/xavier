package com.example.xavier.data.repository

import com.example.xavier.data.local.MemoryDao
import com.example.xavier.data.models.MemoryItem
import kotlinx.coroutines.flow.Flow

class MemoryRepository(private val memoryDao: MemoryDao) {
    fun getAllMemories(): Flow<List<MemoryItem>> = memoryDao.getAllMemories()

    suspend fun saveMemory(key: String, value: String, category: String = "KNOWLEDGE"): MemoryItem {
        val newItem = MemoryItem(key = key, value = value, category = category)
        memoryDao.insertMemory(newItem)
        return newItem
    }

    suspend fun searchMemories(query: String): List<MemoryItem> {
        return memoryDao.searchMemories(query)
    }

    suspend fun deleteMemory(id: String) {
        memoryDao.deleteMemory(id)
    }

    suspend fun clearAllMemories() {
        memoryDao.clearAllMemories()
    }
}