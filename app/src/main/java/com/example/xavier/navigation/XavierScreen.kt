package com.example.xavier.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.ui.graphics.vector.ImageVector

sealed class XavierScreen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : XavierScreen("home", "Home", Icons.Default.Home)
    object Chat : XavierScreen("chat", "Chat", Icons.Default.Chat)
    object Vision : XavierScreen("vision", "Vision", Icons.Default.Visibility)
    object Tasks : XavierScreen("tasks", "Tasks", Icons.Default.List)
    object Memory : XavierScreen("memory", "Memory", Icons.Default.Memory)
    object RobotControl : XavierScreen("robot_control", "Robot", Icons.Default.Android)
    object Settings : XavierScreen("settings", "Settings", Icons.Default.Settings)
    object AiHub : XavierScreen("ai_hub", "AI Hub", Icons.Default.Cloud)
    object Mind : XavierScreen("mind", "Mind", Icons.Default.Psychology)

    companion object {
        val bottomBarScreens get() = listOf(Home, Chat, Vision, Tasks, Memory, AiHub, Mind)
        val allScreens get() = listOf(Home, Chat, Vision, Tasks, Memory, RobotControl, Settings, AiHub, Mind)

        fun fromRoute(route: String?): XavierScreen {
            return when (route?.lowercase()?.trim()) {
                "home" -> Home
                "chat" -> Chat
                "vision" -> Vision
                "tasks" -> Tasks
                "memory" -> Memory
                "robot_control" -> RobotControl
                "settings" -> Settings
                "ai_hub" -> AiHub
                "mind" -> Mind
                else -> Home
            }
        }
    }
}
