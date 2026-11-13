package com.example.xavier.ui.screens.robot

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.CompassCalibration
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.domain.engine.ControlMode
import com.example.xavier.ui.components.CozmoVirtualJoystick
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonGreen
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.NeonRed
import com.example.xavier.ui.theme.NeonYellow
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceBorderDark
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import androidx.compose.runtime.remember
import com.example.xavier.data.DependencyProvider
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowCard
import com.example.xavier.ui.theme.XavierGlowingButton
import com.example.xavier.ui.theme.XavierStatusBadge
import java.util.Locale

@Composable
fun XavierRobotControlScreen(
    viewModel: RobotControlViewModel? = null
) {
    val actualViewModel: RobotControlViewModel = viewModel ?: viewModel(
        factory = remember {
            RobotControlViewModelFactory(
                robotConnector = DependencyProvider.getRobotCommunicationPipeline(),
                commandPipeline = DependencyProvider.getCentralRobotCommandPipeline()
            )
        }
    )
    val uiState by actualViewModel.uiState.collectAsState()
    val status = uiState.status
    val pipeStatus = uiState.pipelineStatus

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.PrecisionManufacturing,
                    contentDescription = null,
                    tint = NeonGreen,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Column {
                    Text(
                        text = "COZMO CONTROL CENTER",
                        style = Typography.titleLarge,
                        color = NeonGreen
                    )
                    Text(
                        text = "AUTHORITATIVE MOVEMENT PIPELINE",
                        style = Typography.labelSmall,
                        color = TextMuted
                    )
                }
            }
            XavierStatusBadge(
                statusText = status.connectionState,
                badgeColor = when (status.connectionState) {
                    "CONNECTED" -> NeonGreen
                    "SCANNING" -> NeonYellow
                    else -> NeonRed
                }
            )
        }

        // Prominent Segmented Operating Mode Control
        XavierGlowCard(
            modifier = Modifier.fillMaxWidth(),
            glowColor = NeonCyan
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("OPERATING MODE SELECTOR", style = Typography.labelSmall, color = NeonCyan, fontWeight = FontWeight.Bold)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val modes = listOf(
                        ControlMode.REMOTE_CONTROL to "REMOTE CONTROL",
                        ControlMode.AI_AUTOMATION to "AI AUTOMATION"
                    )

                    modes.forEach { (mode, label) ->
                        val isSelected = pipeStatus.activeMode == mode
                        val color = if (mode == ControlMode.REMOTE_CONTROL) NeonCyan else NeonPurple

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isSelected) color.copy(alpha = 0.25f) else SurfaceDark)
                                .border(1.dp, if (isSelected) color else SurfaceBorderDark, RoundedCornerShape(12.dp))
                                .clickable { actualViewModel.switchControlMode(mode) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = label,
                                style = Typography.labelSmall,
                                color = if (isSelected) color else TextMuted,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        // Prominent Emergency STOP Banner Button
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(if (pipeStatus.isEmergencyStopped) NeonRed else NeonRed.copy(alpha = 0.2f))
                .border(2.dp, NeonRed, RoundedCornerShape(14.dp))
                .clickable {
                    if (pipeStatus.isEmergencyStopped) {
                        actualViewModel.rearmSafety()
                    } else {
                        actualViewModel.emergencyStop()
                    }
                }
                .padding(vertical = 14.dp),
            contentAlignment = Alignment.Center
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = "EMERGENCY STOP",
                    tint = if (pipeStatus.isEmergencyStopped) OledBlack else NeonRed,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (pipeStatus.isEmergencyStopped) "RE-ARM SAFETY PIPELINE" else "EMERGENCY STOP OVERRIDE",
                    style = Typography.titleMedium,
                    color = if (pipeStatus.isEmergencyStopped) OledBlack else NeonRed,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (pipeStatus.activeMode == ControlMode.REMOTE_CONTROL) {
            // REMOTE CONTROL PANEL: Real Drag Joystick & Speed Slider
            XavierGlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = NeonCyan
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("MANUAL VIRTUAL JOYSTICK", style = Typography.labelSmall, color = NeonCyan)
                            Text("Direction: ${pipeStatus.lastDirection}", style = Typography.titleMedium, color = TextPrimary)
                        }
                        XavierStatusBadge(
                            statusText = "${(uiState.maxSpeedMultiplier * 100).toInt()}% SPEED",
                            badgeColor = NeonCyan
                        )
                    }

                    // Genuine Drag-Controlled Virtual Joystick
                    CozmoVirtualJoystick(
                        sizeDp = 220.dp,
                        thumbSizeDp = 64.dp,
                        onJoystickMoved = { direction, normX, normY ->
                            actualViewModel.onJoystickMoved(direction, normX, normY)
                        },
                        onJoystickReleased = {
                            actualViewModel.onJoystickReleased()
                        }
                    )

                    // Adjustable Speed Multiplier Slider
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Max Speed Cap", style = Typography.bodyMedium, color = TextPrimary)
                            Text("${(uiState.maxSpeedMultiplier * 100).toInt()}%", style = Typography.titleMedium, color = NeonCyan)
                        }
                        Slider(
                            value = uiState.maxSpeedMultiplier,
                            onValueChange = { actualViewModel.setMaxSpeedMultiplier(it) },
                            valueRange = 0.1f..1.0f,
                            colors = SliderDefaults.colors(thumbColor = NeonCyan, activeTrackColor = NeonCyan)
                        )
                    }
                }
            }
        } else {
            // AI AUTOMATION PANEL
            XavierGlowCard(
                modifier = Modifier.fillMaxWidth(),
                glowColor = NeonPurple
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("AI AUTOMATION PLANNER", style = Typography.labelSmall, color = NeonPurple, fontWeight = FontWeight.Bold)
                    Text("XAVIER constructs structured movement sequences requiring user approval before execution.", style = Typography.bodyMedium, color = TextMuted)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        XavierGlowingButton(
                            text = "APPROVE PLAN",
                            onClick = { },
                            glowColor = NeonGreen,
                            modifier = Modifier.weight(1f)
                        )
                        XavierGlowingButton(
                            text = "STOP PLAN",
                            onClick = { actualViewModel.onJoystickReleased() },
                            glowColor = NeonRed,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Live Telemetry Readout Cards
        Text("ROBOT HARDWARE TELEMETRY", style = Typography.titleMedium, color = NeonGreen)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TelemetryTile(
                icon = Icons.Rounded.BatteryFull,
                label = "BATTERY",
                value = "${status.batteryPercentage}%",
                color = NeonGreen,
                modifier = Modifier.weight(1f)
            )
            TelemetryTile(
                icon = Icons.Rounded.Wifi,
                label = "WIFI SIGNAL",
                value = "${status.wifiSignalDbm} dBm",
                color = CyberpunkBlue,
                modifier = Modifier.weight(1f)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TelemetryTile(
                icon = Icons.Rounded.Radar,
                label = "ULTRASONIC DIST",
                value = String.format(Locale.US, "%.1f cm", status.sensorDistanceCm),
                color = NeonYellow,
                modifier = Modifier.weight(1f)
            )
            TelemetryTile(
                icon = Icons.Rounded.Height,
                label = "LIFT HEIGHT",
                value = String.format(Locale.US, "%.0f mm", status.liftHeightMm),
                color = NeonPurple,
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

@Composable
fun TelemetryTile(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    XavierGlowCard(
        modifier = modifier,
        glowColor = color
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(label, style = Typography.labelSmall, color = TextMuted)
                Text(value, style = Typography.titleMedium, color = TextPrimary, fontWeight = FontWeight.Bold)
            }
        }
    }
}
