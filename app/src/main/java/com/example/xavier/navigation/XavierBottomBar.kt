package com.example.xavier.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceBorderDark
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.glowingBorder

@Composable
fun XavierBottomBar(
    currentScreen: XavierScreen,
    onNavigateToRoute: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(OledBlack)
            .border(
                width = 1.dp,
                color = SurfaceBorderDark
            )
            .navigationBarsPadding()
            .height(56.dp)
            .padding(horizontal = 8.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        XavierScreen.bottomBarScreens.forEach { screen ->
            val isSelected = currentScreen.route == screen.route

            val tintColor by animateColorAsState(
                targetValue = if (isSelected) NeonCyan else TextMuted,
                label = "navItemTint"
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(12.dp))
                    .then(
                        if (isSelected) {
                            Modifier
                                .glowingBorder(
                                    color = NeonCyan,
                                    strokeWidth = 1.dp,
                                    glowRadius = 4.dp,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .background(SurfaceDark)
                        } else {
                            Modifier
                        }
                    )
                    .clickable { onNavigateToRoute(screen.route) }
                    .padding(vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = screen.icon,
                        contentDescription = screen.title,
                        tint = tintColor,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = screen.title.uppercase(),
                        style = Typography.labelSmall,
                        color = tintColor
                    )
                }
            }
        }
    }
}
