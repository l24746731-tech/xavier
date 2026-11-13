package com.example.xavier.ui.screens.home

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Adjust
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.PrecisionManufacturing
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.ui.components.AudioWaveformVisualizer
import com.example.xavier.ui.components.CameraPreview
import com.example.xavier.ui.theme.AccentCyan
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.DeepCyan
import com.example.xavier.ui.theme.NeonCyan
import androidx.compose.ui.platform.LocalContext
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.xavier.data.DependencyProvider
import com.example.xavier.ui.theme.NeonGreen
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceBorderDark
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.SurfaceVariantDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import com.example.xavier.ui.theme.TextSecondary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowCard
import com.example.xavier.ui.theme.XavierStatusBadge

@Composable
fun XavierHomeScreen(
    onNavigateToRoute: (String) -> Unit,
    viewModel: HomeViewModel? = null
) {
    val context = LocalContext.current
    val actualViewModel: HomeViewModel = viewModel ?: viewModel(
        factory = remember(context) {
            HomeViewModelFactory(
                xavierCore = DependencyProvider.getXavierCore(context),
                memoryStore = DependencyProvider.getMemoryStore(context)
            )
        }
    )
    val uiState by actualViewModel.uiState.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
            .padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Top Header Row: Futuristic Title "XAVIER" & Glowing Settings Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "XAVIER",
                    style = Typography.displayLarge,
                    color = com.example.xavier.ui.theme.ElectricCyan,
                    letterSpacing = 2.sp
                )
                Text(
                    text = "AUTONOMOUS AGENT & ROBOTIC HUB",
                    style = Typography.labelSmall,
                    color = TextSecondary
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                XavierStatusBadge(
                    statusText = if (uiState.isListening) "LISTENING" else "ONLINE",
                    badgeColor = if (uiState.isListening) com.example.xavier.ui.theme.ElectricCyan else com.example.xavier.ui.theme.StatusSuccess
                )
                Spacer(modifier = Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(com.example.xavier.ui.theme.DeepBlueMetallic)
                        .border(1.dp, com.example.xavier.ui.theme.IceBlue, CircleShape)
                        .clickable { onNavigateToRoute("settings") },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = com.example.xavier.ui.theme.IceBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }

        // 2. UPPER HALF — Free Floating Holographic Core or MA Robot Companion Face
        var isRobotFaceMode by remember { androidx.compose.runtime.mutableStateOf(false) }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(280.dp)
                .clip(RoundedCornerShape(16.dp))
        ) {
            if (isRobotFaceMode) {
                com.example.xavier.ui.components.MARobotFace(
                    state = uiState.operationalState,
                    latestReply = uiState.greetingSubtext,
                    modifier = Modifier.fillMaxSize(),
                    onFaceTap = { isRobotFaceMode = false }
                )
            } else {
                com.example.xavier.ui.components.XavierHolographicCore(
                    operationalState = uiState.operationalState,
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable { isRobotFaceMode = true }
                )
            }
        }

        // 3. Operational State Bar (Debug/Override)
        OperationalStatePillsBar(
            currentOperationalState = uiState.operationalState,
            onStateSelected = { actualViewModel.setOperationalState(it) }
        )

        // 4. LOWER HALF — Real Phone Camera Preview Section
        Text(
            text = "OPTICAL FEED & REAL-TIME CAMERA",
            style = Typography.titleLarge,
            color = NeonCyan,
            modifier = Modifier.padding(top = 4.dp)
        )

        CameraPreview(
            modifier = Modifier
                .fillMaxWidth()
                .height(240.dp),
            showControls = true
        )

        // 5. Greeting & Prompt Section
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = uiState.greetingText,
                style = Typography.headlineMedium,
                color = TextPrimary,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = uiState.greetingSubtext,
                style = Typography.bodyLarge,
                color = NeonCyan
            )
        }

        // 6. Animated Audio Waveform Visualizer
        AudioWaveformVisualizer(
            isListening = uiState.isListening,
            isSpeaking = uiState.isSpeaking,
            modifier = Modifier.fillMaxWidth()
        )

        // 7. Quick Action Controls Bar
        QuickControlsBar(
            isListening = uiState.isListening,
            onMicClick = { actualViewModel.onMicClicked() },
            onKeyboardClick = { actualViewModel.onKeyboardClicked(onNavigateToRoute) },
            onCameraClick = { actualViewModel.onCameraClicked(onNavigateToRoute) }
        )

        // 8. System Telemetry Metric Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            XavierGlowCard(
                modifier = Modifier.weight(1f),
                glowColor = CyberpunkBlue
            ) {
                Column {
                    Text("ACTIVE TASKS", style = Typography.labelSmall, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${uiState.activeTasksCount} RUNNING", style = Typography.titleLarge, color = CyberpunkBlue)
                    Text("Autonomous Queue", style = Typography.bodySmall, color = TextSecondary)
                }
            }

            XavierGlowCard(
                modifier = Modifier.weight(1f),
                glowColor = NeonPurple
            ) {
                Column {
                    Text("MEMORY VECTOR", style = Typography.labelSmall, color = TextMuted)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("${uiState.totalMemoriesCount} NODES", style = Typography.titleLarge, color = NeonPurple)
                    Text("Knowledge Store", style = Typography.bodySmall, color = TextSecondary)
                }
            }
        }

        // 9. Module Access Quick Navigation Cards
        Text(
            text = "MODULE ACCESS",
            style = Typography.titleLarge,
            color = NeonCyan,
            modifier = Modifier.padding(top = 8.dp)
        )

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickModuleCard(
                    title = "AI CHAT",
                    subtitle = "LLM & Voice Control",
                    icon = Icons.Rounded.ChatBubble,
                    glowColor = NeonCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("chat") }
                )
                QuickModuleCard(
                    title = "VISION AI",
                    subtitle = "Object Detection & Camera",
                    icon = Icons.Rounded.Visibility,
                    glowColor = CyberpunkBlue,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("vision") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickModuleCard(
                    title = "TASKS",
                    subtitle = "Agent Execution Pipeline",
                    icon = Icons.Rounded.TaskAlt,
                    glowColor = AccentCyan,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("tasks") }
                )
                QuickModuleCard(
                    title = "MEMORY",
                    subtitle = "Vector Store & Context",
                    icon = Icons.Rounded.Psychology,
                    glowColor = NeonPurple,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("memory") }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                QuickModuleCard(
                    title = "ROBOT CONTROL",
                    subtitle = "ESP32 Manual Drive",
                    icon = Icons.Rounded.PrecisionManufacturing,
                    glowColor = NeonGreen,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("robot_control") }
                )
                QuickModuleCard(
                    title = "SETTINGS",
                    subtitle = "System & Hardware Config",
                    icon = Icons.Rounded.Settings,
                    glowColor = TextSecondary,
                    modifier = Modifier.weight(1f),
                    onClick = { onNavigateToRoute("settings") }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))
    }
}

/**
 * Expression selector pill bar composable handling all 12 expression states.
 */
@Composable
fun OperationalStatePillsBar(
    currentOperationalState: com.example.xavier.data.models.OperationalState,
    onStateSelected: (com.example.xavier.data.models.OperationalState) -> Unit
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        items(com.example.xavier.data.models.OperationalState.entries.toTypedArray()) { state ->
            val isSelected = currentOperationalState == state

            val icon = when (state) {
                com.example.xavier.data.models.OperationalState.IDLE -> Icons.Rounded.Adjust
                com.example.xavier.data.models.OperationalState.LISTENING -> Icons.Rounded.Hearing
                com.example.xavier.data.models.OperationalState.THINKING -> Icons.Rounded.Psychology
                com.example.xavier.data.models.OperationalState.SPEAKING -> Icons.Rounded.ChatBubble
                com.example.xavier.data.models.OperationalState.OBSERVING -> Icons.Rounded.Visibility
                com.example.xavier.data.models.OperationalState.TRACKING -> Icons.Rounded.TrackChanges
                com.example.xavier.data.models.OperationalState.EXECUTING -> Icons.Rounded.TaskAlt
                com.example.xavier.data.models.OperationalState.WAITING_FOR_PERMISSION -> Icons.Rounded.Lock
                com.example.xavier.data.models.OperationalState.DOWNLOADING_MODEL -> Icons.Rounded.Download
                com.example.xavier.data.models.OperationalState.LOADING_MODEL -> Icons.Rounded.Memory
                com.example.xavier.data.models.OperationalState.OFFLINE -> Icons.Rounded.Bedtime
                com.example.xavier.data.models.OperationalState.ERROR -> Icons.Rounded.Warning
            }
            
            val label = state.name

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        if (isSelected) com.example.xavier.ui.theme.DeepBlueMetallic else com.example.xavier.ui.theme.DeepBlack
                    )
                    .border(
                        width = 1.dp,
                        color = if (isSelected) com.example.xavier.ui.theme.ElectricCyan else com.example.xavier.ui.theme.LayeredNavy,
                        shape = RoundedCornerShape(20.dp)
                    )
                    .clickable { onStateSelected(state) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = if (isSelected) com.example.xavier.ui.theme.ElectricCyan else com.example.xavier.ui.theme.TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = label,
                        style = com.example.xavier.ui.theme.Typography.labelSmall,
                        color = if (isSelected) com.example.xavier.ui.theme.ElectricCyan else com.example.xavier.ui.theme.TextSecondary
                    )
                }
            }
        }
    }
}

/**
 * Quick Action Controls Bar (Keyboard | Main Button | Quick Camera).
 */
@Composable
fun QuickControlsBar(
    isListening: Boolean,
    onMicClick: () -> Unit,
    onKeyboardClick: () -> Unit,
    onCameraClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "MicPulseTransition")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "PulseScale"
    )

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Left Keyboard Button
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(com.example.xavier.ui.theme.DarkSpaceBlue)
                .border(1.5.dp, com.example.xavier.ui.theme.IceBlue, CircleShape)
                .clickable(onClick = onKeyboardClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Keyboard,
                contentDescription = "Chat Input",
                tint = com.example.xavier.ui.theme.IceBlue,
                modifier = Modifier.size(24.dp)
            )
        }

        // Center Large Main Microphone Button
        Box(
            modifier = Modifier
                .size(72.dp)
                .scale(if (isListening) pulseScale else 1.0f)
                .clip(CircleShape)
                .background(
                    if (isListening) com.example.xavier.ui.theme.ElectricCyan else com.example.xavier.ui.theme.DarkSpaceBlue
                )
                .border(2.dp, com.example.xavier.ui.theme.ElectricCyan, CircleShape)
                .clickable(onClick = onMicClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (isListening) Icons.Rounded.Mic else Icons.Rounded.MicOff,
                contentDescription = "Microphone Toggle",
                tint = if (isListening) com.example.xavier.ui.theme.DeepBlack else com.example.xavier.ui.theme.ElectricCyan,
                modifier = Modifier.size(34.dp)
            )
        }

        // Right Quick Camera Button
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(com.example.xavier.ui.theme.DarkSpaceBlue)
                .border(1.5.dp, com.example.xavier.ui.theme.IceBlue, CircleShape)
                .clickable(onClick = onCameraClick),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.CameraAlt,
                contentDescription = "Camera Vision",
                tint = com.example.xavier.ui.theme.IceBlue,
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

@Composable
fun MetricMiniBadge(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = Typography.labelSmall, color = TextMuted)
        Text(text = value, style = Typography.titleMedium, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun QuickModuleCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    glowColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    com.example.xavier.ui.theme.XavierCard(
        modifier = modifier,
        backgroundColor = com.example.xavier.ui.theme.DeepBlueMetallic,
        borderColor = glowColor.copy(alpha = 0.5f),
        onClick = onClick
    ) {
        Column {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = glowColor,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = Typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = subtitle,
                style = Typography.labelSmall,
                color = TextMuted
            )
        }
    }
}
