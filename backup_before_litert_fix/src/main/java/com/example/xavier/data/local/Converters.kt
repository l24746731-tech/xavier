package com.example.xavier.data.local

import androidx.room.TypeConverter
import com.example.xavier.data.models.ChecklistItem

class Converters {
    @TypeConverter
    fun fromChecklistItems(value: List<ChecklistItem>?): String {
        if (value.isNullOrEmpty()) return ""
        return value.joinToString(";") { "${it.id}|${it.title.replace("|", "")}|${it.isChecked}" }
    }

    @TypeConverter
    fun toChecklistItems(value: String?): List<ChecklistItem> {
        if (value.isNullOrBlank()) return emptyList()
        return value.split(";").mapNotNull { item ->
            val parts = item.split("|")
            if (parts.size >= 3) {
                ChecklistItem(id = parts[0], title = parts[1], isChecked = parts[2].toBoolean())
            } else null
        }
    }
}
