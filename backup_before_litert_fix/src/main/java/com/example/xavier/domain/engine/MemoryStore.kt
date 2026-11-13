package com.example.xavier.domain.engine

import com.example.xavier.data.models.MemoryItem
import com.example.xavier.data.repository.MemoryRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn

/**
 * Interface for Vector Context & Long-Term Knowledge Memory Store.
 */
interface MemoryStore {
    val memories: StateFlow<List<MemoryItem>>
    suspend fun saveMemory(key: String, value: String, category: String = "KNOWLEDGE"): MemoryItem
    suspend fun searchMemories(query: String): List<MemoryItem>
    suspend fun deleteMemory(id: String)
    suspend fun clearAllMemories()
}

/**
 * Room-backed implementation of [MemoryStore].
 */
class RoomMemoryStore(
    private val repository: MemoryRepository,
    scope: CoroutineScope
) : MemoryStore {
    override val memories: StateFlow<List<MemoryItem>> =
        repository.getAllMemories().stateIn(scope, SharingStarted.WhileSubscribed(5000), emptyList())

    override suspend fun saveMemory(key: String, value: String, category: String): MemoryItem {
        return repository.saveMemory(key, value, category)
    }

    override suspend fun searchMemories(query: String): List<MemoryItem> {
        return repository.searchMemories(query)
    }

    override suspend fun deleteMemory(id: String) {
        repository.deleteMemory(id)
    }

    override suspend fun clearAllMemories() {
        repository.clearAllMemories()
    }
}

/**
 * Placeholder default implementation of [MemoryStore].
 * To be replaced by [RoomMemoryStore] in production.
 */
class DefaultMemoryStore : MemoryStore {
    private val initialMemories = listOf(
        MemoryItem(key = "Owner Alias", value = "Commander Amith", category = "USER_PROFILE", relevanceScore = 0.99f),
        MemoryItem(key = "Visual Theme Mode", value = "Cyberpunk OLED True Black", category = "PREFERENCES", relevanceScore = 0.96f),
        MemoryItem(key = "Quantum Dynamics Note", value = "Schrödinger wave equation & quantum state entanglement", category = "KNOWLEDGE", relevanceScore = 0.92f),
        MemoryItem(key = "ESP32 Controller IP", value = "192.168.4.1", category = "HARDWARE", relevanceScore = 0.98f),
        MemoryItem(key = "Voice Synthesis Rate", value = "1.1x Pitch, Male Neural Voice Engine", category = "PREFERENCES", relevanceScore = 0.94f),
        MemoryItem(key = "Routine Patrol Schedule", value = "Scan room perimeter every 30 minutes in low power mode", category = "HARDWARE", relevanceScore = 0.91f)
    )

    private val _memories = MutableStateFlow(initialMemories)
    override val memories: StateFlow<List<MemoryItem>> = _memories.asStateFlow()

    override suspend fun saveMemory(key: String, value: String, category: String): MemoryItem {
        val newItem = MemoryItem(key = key, value = value, category = category)
        _memories.value += newItem
        return newItem
    }

    override suspend fun searchMemories(query: String): List<MemoryItem> {
        if (query.isBlank()) return _memories.value
        return _memories.value.filter {
            it.key.contains(query, ignoreCase = true) ||
                    it.value.contains(query, ignoreCase = true) ||
                    it.category.contains(query, ignoreCase = true)
        }
    }

    override suspend fun deleteMemory(id: String) {
        _memories.value = _memories.value.filterNot { it.id == id }
    }

    override suspend fun clearAllMemories() {
        _memories.value = emptyList()
    }
}
