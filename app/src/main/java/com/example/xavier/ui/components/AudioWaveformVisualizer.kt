package com.example.xavier.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.DeepCyan
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.NeonPurple
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.glowingBorder
import kotlin.math.sin

/**
 * Animated Audio Waveform & Equalizer Visualizer Component in cyan / neon blue colors.
 */
@Composable
fun AudioWaveformVisualizer(
    isListening: Boolean = false,
    isSpeaking: Boolean = false,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "WaveformAnim")

    val phaseShift by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2 * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(if (isListening || isSpeaking) 1200 else 3000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "PhaseShift"
    )

    val wavePulse by infiniteTransition.animateFloat(
        initialValue = 0.5f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "WavePulse"
    )

    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(64.dp)
            .clip(shape)
            .background(SurfaceDark.copy(alpha = 0.6f))
            .glowingBorder(
                color = if (isListening) NeonCyan else DeepCyan,
                strokeWidth = 1.dp,
                glowRadius = if (isListening) 6.dp else 2.dp,
                shape = shape,
                glowAlpha = if (isListening) 0.5f else 0.2f
            )
            .padding(horizontal = 16.dp, vertical = 8.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxWidth().height(48.dp)) {
            val width = size.width
            val height = size.height
            val centerY = height / 2f

            // Equalizer Bar Mode (24 bars across screen)
            val barCount = 24
            val totalBarWidth = width * 0.95f
            val barSpacing = totalBarWidth / barCount
            val barWidth = barSpacing * 0.55f
            val startX = (width - totalBarWidth) / 2f

            for (i in 0 until barCount) {
                val x = startX + i * barSpacing + barWidth / 2f
                val normalizedIndex = i.toFloat() / barCount.toFloat()

                // Sine wave variation for bar heights
                val waveFactor = sin((normalizedIndex * 4 * Math.PI + phaseShift).toDouble()).toFloat()
                val baseAmp = if (isListening || isSpeaking) 0.85f else 0.35f
                val barHeightFactor = (0.2f + 0.8f * Math.abs(waveFactor)) * baseAmp * wavePulse

                val currentBarHeight = (height * 0.8f * barHeightFactor).coerceAtLeast(6.dp.toPx())
                val topY = centerY - currentBarHeight / 2f

                val barColor = when {
                    i % 3 == 0 -> NeonCyan
                    i % 3 == 1 -> CyberpunkBlue
                    else -> NeonPurple
                }

                val alpha = if (isListening) 0.9f else 0.5f

                // Outer soft glow
                drawRoundRect(
                    color = barColor.copy(alpha = alpha * 0.3f),
                    topLeft = Offset(x - barWidth / 2f - 2.dp.toPx(), topY - 2.dp.toPx()),
                    size = Size(barWidth + 4.dp.toPx(), currentBarHeight + 4.dp.toPx()),
                    cornerRadius = CornerRadius(4.dp.toPx())
                )

                // Core equalizer bar
                drawRoundRect(
                    color = barColor.copy(alpha = alpha),
                    topLeft = Offset(x - barWidth / 2f, topY),
                    size = Size(barWidth, currentBarHeight),
                    cornerRadius = CornerRadius(3.dp.toPx())
                )
            }

            // Smooth Overlay Sine Wave
            val path = Path()
            val amp = if (isListening) height * 0.38f else height * 0.15f

            for (px in 0..width.toInt() step 8) {
                val x = px.toFloat()
                val y = centerY + sin((x / width * 3 * Math.PI + phaseShift).toDouble()).toFloat() * amp * wavePulse

                if (px == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        NeonCyan.copy(alpha = if (isListening) 0.8f else 0.4f),
                        CyberpunkBlue.copy(alpha = if (isListening) 0.9f else 0.5f),
                        NeonPurple.copy(alpha = if (isListening) 0.8f else 0.4f)
                    )
                ),
                style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
            )
        }
    }
}
