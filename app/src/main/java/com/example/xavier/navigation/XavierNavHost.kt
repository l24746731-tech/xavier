package com.example.xavier.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.example.xavier.ui.components.XavierTopBar
import com.example.xavier.ui.screens.aihub.AiHubScreen
import com.example.xavier.ui.screens.chat.XavierChatScreen
import com.example.xavier.ui.screens.home.XavierHomeScreen
import com.example.xavier.ui.screens.memory.XavierMemoryScreen
import com.example.xavier.ui.screens.mind.MindScreen
import com.example.xavier.ui.screens.robot.XavierRobotControlScreen
import com.example.xavier.ui.screens.settings.XavierSettingsScreen
import com.example.xavier.ui.screens.tasks.XavierTasksScreen
import com.example.xavier.ui.screens.vision.XavierVisionScreen
import com.example.xavier.ui.theme.OledBlack

@Composable
fun XavierNavHost() {
    var currentRoute by rememberSaveable { mutableStateOf(XavierScreen.Home.route) }
    val currentScreen = XavierScreen.fromRoute(currentRoute)

    Scaffold(
        topBar = {
            XavierTopBar(
                currentScreen = currentScreen,
                onNavigateToRoute = { route -> currentRoute = route }
            )
        },
        bottomBar = {
            XavierBottomBar(
                currentScreen = currentScreen,
                onNavigateToRoute = { route -> currentRoute = route }
            )
        },
        containerColor = OledBlack
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(OledBlack)
                .padding(innerPadding)
        ) {
            Crossfade(
                targetState = currentRoute,
                label = "ScreenTransition"
            ) { route ->
                when (XavierScreen.fromRoute(route)) {
                    XavierScreen.Home -> XavierHomeScreen(
                        onNavigateToRoute = { currentRoute = it }
                    )
                    XavierScreen.Chat -> XavierChatScreen()
                    XavierScreen.Vision -> XavierVisionScreen()
                    XavierScreen.Tasks -> XavierTasksScreen()
                    XavierScreen.Memory -> XavierMemoryScreen()
                    XavierScreen.RobotControl -> XavierRobotControlScreen()
                    XavierScreen.Settings -> XavierSettingsScreen()
                    XavierScreen.AiHub -> AiHubScreen()
                    XavierScreen.Mind -> MindScreen()
                }
            }
        }
    }
}
