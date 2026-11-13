package com.example.xavier.ui.screens.vision

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.domain.camera.CameraManager
import com.example.xavier.domain.engine.TrackingState
import com.example.xavier.ui.components.CameraPreview
import com.example.xavier.ui.theme.*

@Composable
fun XavierVisionScreen(
    viewModel: VisionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCameraActive by CameraManager.isCameraActive.collectAsState()
    var isTrackingContinuous by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        // Camera Viewport Box with Live CameraPreview
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, SurfaceBorderDark, RoundedCornerShape(16.dp))
        ) {
            // Real Live Camera Feed
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                showControls = false
            )

            // Dynamic Bounding Boxes & Trajectory Canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasWidth = size.width
                val canvasHeight = size.height

                uiState.trackedObjects.forEach { track ->
                    val left = track.boundingBox.left * canvasWidth
                    val top = track.boundingBox.top * canvasHeight
                    val width = track.boundingBox.width() * canvasWidth
                    val height = track.boundingBox.height() * canvasHeight

                    val boxColor = when (track.trackingState) {
                        TrackingState.CONFIRMED -> if (track.isSelectedTarget) StatusSuccess else ElectricCyan
                        TrackingState.LOST -> StatusError
                        TrackingState.REACQUIRED -> Amber
                        TrackingState.TENTATIVE -> IceBlue
                        else -> TextMuted
                    }

                    // 1. Draw Trajectory History Trail
                    if (track.trajectory.size > 1) {
                        for (i in 0 until track.trajectory.size - 1) {
                            val p1 = track.trajectory[i]
                            val p2 = track.trajectory[i + 1]
                            drawLine(
                                color = boxColor.copy(alpha = (i + 1f) / track.trajectory.size),
                                start = Offset(p1.first * canvasWidth, p1.second * canvasHeight),
                                end = Offset(p2.first * canvasWidth, p2.second * canvasHeight),
                                strokeWidth = 2.dp.toPx()
                            )
                        }
                    }

                    // 2. Draw Bounding Box
                    drawRect(
                        color = boxColor,
                        topLeft = Offset(left, top),
                        size = Size(width, height),
                        style = Stroke(width = if (track.isSelectedTarget) 3.dp.toPx() else 1.5.dp.toPx())
                    )

                    // 3. Draw Corner Reticle Accents
                    val cornerLen = 14.dp.toPx()
                    // Top-Left
                    drawLine(boxColor, Offset(left, top), Offset(left + cornerLen, top), 3.dp.toPx())
                    drawLine(boxColor, Offset(left, top), Offset(left, top + cornerLen), 3.dp.toPx())
                    // Top-Right
                    drawLine(boxColor, Offset(left + width, top), Offset(left + width - cornerLen, top), 3.dp.toPx())
                    drawLine(boxColor, Offset(left + width, top), Offset(left + width, top + cornerLen), 3.dp.toPx())
                    // Bottom-Left
                    drawLine(boxColor, Offset(left, top + height), Offset(left + cornerLen, top + height), 3.dp.toPx())
                    drawLine(boxColor, Offset(left, top + height), Offset(left, top + height - cornerLen), 3.dp.toPx())
                    // Bottom-Right
                    drawLine(boxColor, Offset(left + width, top + height), Offset(left + width - cornerLen, top + height), 3.dp.toPx())
                    drawLine(boxColor, Offset(left + width, top + height), Offset(left + width, top + height - cornerLen), 3.dp.toPx())

                    // 4. Velocity Vector Indicator
                    if (track.velocityX != 0f || track.velocityY != 0f) {
                        val centerX = left + width / 2
                        val centerY = top + height / 2
                        val velScale = 120f
                        drawLine(
                            color = NeonYellow,
                            start = Offset(centerX, centerY),
                            end = Offset(centerX + track.velocityX * velScale, centerY + track.velocityY * velScale),
                            strokeWidth = 2.dp.toPx()
                        )
                    }
                }
            }

            // Top HUD Telemetry Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.TopCenter)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OledBlack.copy(alpha = 0.85f))
                    .border(1.dp, SurfaceBorderDark, RoundedCornerShape(10.dp))
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrackChanges,
                            contentDescription = null,
                            tint = if (isTrackingContinuous) StatusSuccess else IceBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isTrackingContinuous) "CONTINUOUS TRACKING" else "OPTICAL VISION",
                            style = Typography.labelMedium,
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        XavierStatusBadge(
                            statusText = "${uiState.frameRateFps} FPS",
                            badgeColor = if (uiState.frameRateFps >= 24) StatusSuccess else Amber
                        )
                        XavierStatusBadge(
                            statusText = "${uiState.trackedObjects.size} TRACKS",
                            badgeColor = ElectricCyan
                        )
                    }
                }
            }

            // Target Track Selector Carousel
            if (uiState.trackedObjects.isNotEmpty()) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp)
                        .padding(top = 56.dp)
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(uiState.trackedObjects) { track ->
                        val isSelected = track.isSelectedTarget
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelected) DeepBlueMetallic else OledBlack.copy(alpha = 0.8f))
                                .border(1.dp, if (isSelected) StatusSuccess else LayeredNavy, RoundedCornerShape(8.dp))
                                .clickable {
                                    viewModel.selectTargetTrack(if (isSelected) null else track.trackId)
                                }
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = track.trackId,
                                    style = Typography.labelSmall,
                                    color = if (isSelected) StatusSuccess else ElectricCyan,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = track.label.take(16),
                                    style = Typography.labelSmall,
                                    color = TextSecondary
                                )
                            }
                        }
                    }
                }
            }

            // Scene Understanding Summary Card (if active)
            AnimatedVisibility(
                visible = uiState.sceneUnderstanding != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.Center)
            ) {
                uiState.sceneUnderstanding?.let { scene ->
                    XavierCard(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = MidnightNavy.copy(alpha = 0.95f),
                        borderColor = NeonPurple
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.Psychology, contentDescription = null, tint = NeonPurple, modifier = Modifier.size(20.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("ENVIRONMENT UNDERSTANDING", style = Typography.labelMedium, color = NeonPurple, fontWeight = FontWeight.Bold)
                                }
                                XavierStatusBadge(statusText = "PROVENANCE: LOCAL", badgeColor = NeonPurple)
                            }
                            Text(scene.sceneDescription, style = Typography.bodySmall, color = TextPrimary)
                            Text(scene.spatialAnalysis, style = Typography.labelSmall, color = IceBlue)
                            if (scene.potentialProjectContext != null) {
                                Text("Project Association: ${scene.potentialProjectContext}", style = Typography.labelSmall, color = StatusSuccess)
                            }
                        }
                    }
                }
            }

            // Bottom Scan & Continuous Tracking Controls
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(12.dp))
                    .background(OledBlack.copy(alpha = 0.92f))
                    .border(1.dp, SurfaceBorderDark, RoundedCornerShape(12.dp))
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTrackingContinuous) "CONTINUOUS ENGINE ENGAGED" else "OPTICAL VISION STANDBY",
                            style = Typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isTrackingContinuous) "Associating bounding boxes across frames" else "Tap Track to engage multi-object tracking",
                            style = Typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        XavierGlowingButton(
                            text = if (isTrackingContinuous) "STOP TRACK" else "START TRACK",
                            onClick = {
                                isTrackingContinuous = !isTrackingContinuous
                                viewModel.toggleRealtimeAnalysis(isTrackingContinuous)
                            },
                            glowColor = if (isTrackingContinuous) StatusSuccess else ElectricCyan
                        )

                        XavierGlowingButton(
                            text = "INTERPRET",
                            onClick = { viewModel.requestSceneUnderstanding() },
                            glowColor = NeonPurple
                        )
                    }
                }
            }
        }
    }
}
