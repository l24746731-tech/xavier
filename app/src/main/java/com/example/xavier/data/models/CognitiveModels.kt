package com.example.xavier.data.models

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.PrimaryKey
import java.util.UUID

enum class MemoryLayer {
    WORKING,
    EPISODIC,
    SEMANTIC,
    PERSONAL,
    PROCEDURAL,
    PROSPECTIVE
}

@Entity(tableName = "cognitive_memory_store")
data class CognitiveMemoryEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val layerType: MemoryLayer,
    val key: String,
    val value: String,
    val category: String = "GENERAL",
    val confidenceScore: Float = 1.0f,
    val source: String = "USER_CONFIRMED",
    val timestamp: Long = System.currentTimeMillis(),
    val expirationTimestamp: Long? = null
)

@Fts4(contentEntity = CognitiveMemoryEntity::class)
@Entity(tableName = "cognitive_memory_store_fts")
data class CognitiveMemoryFts(
    val key: String,
    val value: String,
    val category: String
)

enum class GoalStatus {
    PENDING,
    IN_PROGRESS,
    COMPLETED,
    BLOCKED
}

@Entity(tableName = "goals_and_projects")
data class GoalProjectEntity(
    @PrimaryKey val id: String = UUID.randomUUID().toString(),
    val title: String,
    val description: String = "",
    val type: String = "GOAL", // "GOAL", "PROJECT", "MILESTONE"
    val status: GoalStatus = GoalStatus.PENDING,
    val progressFraction: Float = 0.0f,
    val parentId: String? = null,
    val deadlineTimestamp: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)
