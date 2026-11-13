package com.example.xavier.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.xavier.navigation.XavierScreen
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonGreen
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceBorderDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextSecondary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierStatusBadge

@Composable
fun XavierTopBar(
    currentScreen: XavierScreen,
    onNavigateToRoute: (String) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(56.dp)
            .background(OledBlack)
            .border(
                width = 1.dp,
                color = SurfaceBorderDark
            )
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "XAVIER",
                style = Typography.displayMedium,
                color = NeonCyan
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "// ${currentScreen.title.uppercase()}",
                style = Typography.labelSmall,
                color = TextMuted
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            XavierStatusBadge(
                statusText = "SYSTEM OK",
                badgeColor = NeonGreen
            )

            Spacer(modifier = Modifier.width(8.dp))

            IconButton(onClick = { onNavigateToRoute(XavierScreen.RobotControl.route) }) {
                Icon(
                    imageVector = Icons.Rounded.PrecisionManufacturing,
                    contentDescription = "Robot Control",
                    tint = if (currentScreen == XavierScreen.RobotControl) NeonGreen else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }

            IconButton(onClick = { onNavigateToRoute(XavierScreen.Settings.route) }) {
                Icon(
                    imageVector = Icons.Rounded.Settings,
                    contentDescription = "Settings",
                    tint = if (currentScreen == XavierScreen.Settings) CyberpunkBlue else TextSecondary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
