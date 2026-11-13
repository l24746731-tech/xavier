package com.example.xavier.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.example.xavier.data.models.ChatMessage
import com.example.xavier.data.models.CognitiveMemoryEntity
import com.example.xavier.data.models.CognitiveMemoryFts
import com.example.xavier.data.models.GoalProjectEntity
import com.example.xavier.data.models.MemoryItem

@Database(
    entities = [
        ChatMessage::class,
        MemoryItem::class,
        CognitiveMemoryEntity::class,
        CognitiveMemoryFts::class,
        GoalProjectEntity::class
    ],
    version = 3, // Bumped version for ChatMessage attachment schema change
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class ZenoDatabase : RoomDatabase() {
    abstract fun memoryDao(): MemoryDao
    abstract fun conversationHistoryDao(): ConversationHistoryDao
    abstract fun cognitiveMemoryDao(): CognitiveMemoryDao

    companion object {
        @Volatile
        private var INSTANCE: ZenoDatabase? = null

        fun getDatabase(context: Context): ZenoDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    ZenoDatabase::class.java,
                    "zeno_database"
                )
                .fallbackToDestructiveMigration() // Simple for development
                .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
