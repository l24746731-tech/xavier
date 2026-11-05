package com.example.xavier.ui.screens.vision

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CenterFocusStrong
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.xavier.domain.camera.CameraManager
import com.example.xavier.ui.components.CameraPreview
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceBorderDark
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.TextMuted
import com.example.xavier.ui.theme.TextPrimary
import com.example.xavier.ui.theme.Typography
import com.example.xavier.ui.theme.XavierGlowingButton

@Composable
fun XavierVisionScreen(
    viewModel: VisionViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val isCameraActive by CameraManager.isCameraActive.collectAsState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(OledBlack)
    ) {
        // Camera Viewport Box with Live CameraPreview
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(SurfaceDark)
                .border(1.dp, SurfaceBorderDark, RoundedCornerShape(16.dp))
        ) {
            // Real Live Camera Feed via shared CameraPreview
            CameraPreview(
                modifier = Modifier.fillMaxSize(),
                showControls = true
            )

            // Single Minimal Central Reticle
            Box(
                modifier = Modifier
                    .size(120.dp)
                    .align(Alignment.Center)
                    .border(1.dp, NeonCyan.copy(alpha = 0.5f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.CenterFocusStrong,
                    contentDescription = "Target Focus Reticle",
                    tint = NeonCyan,
                    modifier = Modifier.size(36.dp)
                )
            }

            // Bottom Scan Action Control Bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(12.dp))
                    .background(OledBlack.copy(alpha = 0.9f))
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
                            text = if (isCameraActive) "OPTICAL VISION READY" else "CAMERA INACTIVE",
                            style = Typography.titleMedium,
                            color = TextPrimary
                        )
                        Text(
                            text = if (isCameraActive) "Point reticle at target & tap Scan" else "Turn on camera feed to activate vision",
                            style = Typography.labelSmall,
                            color = TextMuted
                        )
                    }

                    if (isCameraActive) {
                        XavierGlowingButton(
                            text = if (uiState.isProcessing) "ANALYZING..." else "SCAN OBJECT",
                            onClick = { viewModel.captureAndAnalyzeFrame() },
                            glowColor = CyberpunkBlue
                        )
                    }
                }
            }
        }
    }
}
