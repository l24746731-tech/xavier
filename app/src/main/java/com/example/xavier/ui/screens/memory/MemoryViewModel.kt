package com.example.xavier.ui.screens.memory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.xavier.data.models.MemoryItem
import com.example.xavier.domain.engine.DefaultMemoryStore
import com.example.xavier.domain.engine.MemoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class MemoryUiState(
    val memories: List<MemoryItem> = emptyList(),
    val filteredMemories: List<MemoryItem> = emptyList(),
    val searchQuery: String = "",
    val selectedCategory: String = "ALL",
    val showAddDialog: Boolean = false,
    val showClearConfirmDialog: Boolean = false
)

/**
 * ViewModel for the Memory screen.
 * Displays persisted memories from Room database via MemoryStore.
 * Uses DefaultMemoryStore for test compatibility; production should provide RoomMemoryStore.
 */
class MemoryViewModel(
    private val memoryStore: MemoryStore = DefaultMemoryStore()
) : ViewModel() {

    companion object {
        val CATEGORIES = listOf("ALL", "USER_PROFILE", "PREFERENCES", "KNOWLEDGE", "HARDWARE")
    }

    private val _uiState = MutableStateFlow(MemoryUiState())
    val uiState: StateFlow<MemoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            memoryStore.memories.collect { list ->
                _uiState.value = _uiState.value.copy(
                    memories = list,
                    filteredMemories = filterList(list, _uiState.value.searchQuery, _uiState.value.selectedCategory)
                )
            }
        }
    }

    fun onSearchQueryChanged(query: String) {
        _uiState.value = _uiState.value.copy(
            searchQuery = query,
            filteredMemories = filterList(_uiState.value.memories, query, _uiState.value.selectedCategory)
        )
    }

    fun onCategorySelected(category: String) {
        _uiState.value = _uiState.value.copy(
            selectedCategory = category,
            filteredMemories = filterList(_uiState.value.memories, _uiState.value.searchQuery, category)
        )
    }

    fun setAddDialogVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showAddDialog = visible)
    }

    fun setClearConfirmDialogVisible(visible: Boolean) {
        _uiState.value = _uiState.value.copy(showClearConfirmDialog = visible)
    }

    fun addMemory(key: String, value: String, category: String) {
        if (key.isBlank()) return
        viewModelScope.launch {
            memoryStore.saveMemory(key, value, category)
            setAddDialogVisible(false)
        }
    }

    fun deleteMemory(id: String) {
        viewModelScope.launch {
            memoryStore.deleteMemory(id)
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            memoryStore.clearAllMemories()
            setClearConfirmDialogVisible(false)
        }
    }

    private fun filterList(
        list: List<MemoryItem>,
        query: String,
        category: String
    ): List<MemoryItem> {
        return list.filter { item ->
            val matchesCategory = (category == "ALL" || item.category.equals(category, ignoreCase = true))
            val matchesQuery = query.isBlank() ||
                    item.key.contains(query, ignoreCase = true) ||
                    item.value.contains(query, ignoreCase = true) ||
                    item.category.contains(query, ignoreCase = true)
            matchesCategory && matchesQuery
        }
    }
}
