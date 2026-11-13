package com.example.xavier.data.local

import androidx.room.*
import com.example.xavier.data.models.CognitiveMemoryEntity
import com.example.xavier.data.models.GoalProjectEntity
import com.example.xavier.data.models.MemoryLayer
import kotlinx.coroutines.flow.Flow

@Dao
interface CognitiveMemoryDao {
    @Query("SELECT * FROM cognitive_memory_store WHERE layerType = :layer ORDER BY timestamp DESC")
    fun getMemoriesByLayer(layer: MemoryLayer): Flow<List<CognitiveMemoryEntity>>

    // Query utilizing FTS for fast text retrieval
    @Query("""
        SELECT cognitive_memory_store.* 
        FROM cognitive_memory_store 
        JOIN cognitive_memory_store_fts ON cognitive_memory_store.id = cognitive_memory_store_fts.docid 
        WHERE cognitive_memory_store_fts MATCH :query
        ORDER BY confidenceScore DESC
    """)
    suspend fun searchCognitiveMemories(query: String): List<CognitiveMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: CognitiveMemoryEntity)

    @Query("DELETE FROM cognitive_memory_store WHERE id = :id")
    suspend fun deleteMemory(id: String)

    @Query("SELECT * FROM goals_and_projects ORDER BY timestamp DESC")
    fun getAllGoalsAndProjects(): Flow<List<GoalProjectEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoalOrProject(item: GoalProjectEntity)
}
