package com.example.zeno.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.zeno.core.MAState
import kotlinx.coroutines.delay
import kotlin.random.Random

/**
 * Animated Cybernetic Robotic Companion Face for MA / ZENO.
 *
 * Designed for docked mode when the phone is mounted into the
 * physical MA Monkey Companion robot head.
 */
@Composable
fun MARobotFace(
    state: MAState,
    latestReply: String = "",
    modifier: Modifier = Modifier,
    onFaceTap: () -> Unit = {}
) {
    // ----------------------------------------------------
    // EYE COLOR PALETTE BASED ON MA STATE
    // ----------------------------------------------------
    val targetEyeColor = when (state) {
        MAState.IDLE -> Color(0xFF4F8CFF)      // Electric Blue
        MAState.LISTENING -> Color(0xFF66D17A) // Emerald Green
        MAState.THINKING -> Color(0xFFB07CFF)  // Mystic Violet
        MAState.WORKING -> Color(0xFF40E0D0)   // Cyber Turquoise
        MAState.COMPLETE -> Color(0xFF50E3C2)  // Mint Emerald
        MAState.ERROR -> Color(0xFFFF5252)     // Crimson Alert
    }

    val eyeColor by animateColorAsState(
        targetValue = targetEyeColor,
        animationSpec = tween(durationMillis = 400),
        label = "eye_color"
    )

    // ----------------------------------------------------
    // BLINK ANIMATION ENGINE (NATURAL INTERVALS)
    // ----------------------------------------------------
    val blinkScaleY = remember { Animatable(1.0f) }

    LaunchedEffect(Unit) {
        while (true) {
            // Natural random delay between blinks: 2.5s - 5.5s
            val waitTime = Random.nextLong(2500, 5500)
            delay(waitTime)

            // Rapid, crisp blink (close & open)
            blinkScaleY.animateTo(
                targetValue = 0.08f,
                animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing)
            )
            blinkScaleY.animateTo(
                targetValue = 1.0f,
                animationSpec = tween(durationMillis = 140, easing = FastOutSlowInEasing)
            )

            // Occasional double blink (30% probability)
            if (Random.nextFloat() < 0.30f) {
                delay(120)
                blinkScaleY.animateTo(0.08f, tween(100))
                blinkScaleY.animateTo(1.0f, tween(120))
            }
        }
    }

    // ----------------------------------------------------
    // AMBIENT GAZE & SCANNING DRIFT
    // ----------------------------------------------------
    val infiniteTransition = rememberInfiniteTransition(label = "face_dynamics")

    val gazeDriftX by infiniteTransition.animateFloat(
        initialValue = -12f,
        targetValue = 12f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "gaze_drift_x"
    )

    val breathingScale by infiniteTransition.animateFloat(
        initialValue = 0.98f,
        targetValue = 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "breathing"
    )

    val scanPulse by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "scan_pulse"
    )

    // ----------------------------------------------------
    // COMPANION FACE CANVAS
    // ----------------------------------------------------
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF03060C))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {
                onFaceTap()
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            // EYES CONTAINER
            Row(
                horizontalArrangement = Arrangement.spacedBy(40.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT EYE
                SingleCyberEye(
                    eyeColor = eyeColor,
                    scaleY = blinkScaleY.value * breathingScale,
                    gazeOffsetX = gazeDriftX,
                    state = state,
                    isLeft = true,
                    scanPulse = scanPulse
                )

                // RIGHT EYE
                SingleCyberEye(
                    eyeColor = eyeColor,
                    scaleY = blinkScaleY.value * breathingScale,
                    gazeOffsetX = gazeDriftX,
                    state = state,
                    isLeft = false,
                    scanPulse = scanPulse
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            // STATE BADGE / STATUS
            Surface(
                color = Color(0xFF0A1220),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(eyeColor)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when (state) {
                            MAState.IDLE -> "MA ONLINE"
                            MAState.LISTENING -> "LISTENING"
                            MAState.THINKING -> "PROCESSING"
                            MAState.WORKING -> "EXECUTING TASK"
                            MAState.COMPLETE -> "TASK COMPLETE"
                            MAState.ERROR -> "SYSTEM ALERT"
                        },
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                }
            }

            if (latestReply.isNotBlank()) {
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = latestReply.take(140) + if (latestReply.length > 140) "..." else "",
                    color = Color(0xFFA0B4D0),
                    fontSize = 13.sp,
                    maxLines = 3,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
        }
    }
}

/**
 * Individual Cybernetic Eye Renderer.
 * Dynamically alters shape depending on companion state.
 */
@Composable
private fun SingleCyberEye(
    eyeColor: Color,
    scaleY: Float,
    gazeOffsetX: Float,
    state: MAState,
    isLeft: Boolean,
    scanPulse: Float
) {
    val eyeWidth = 84.dp
    val eyeHeight = (120f * scaleY).dp

    Canvas(
        modifier = Modifier.size(width = eyeWidth, height = eyeHeight)
    ) {
        val w = size.width
        val h = size.height
        val cornerRadius = CornerRadius(w * 0.42f, h * 0.42f)

        when (state) {
            MAState.COMPLETE -> {
                // Happy curved eyes (^_^)
                val path = Path().apply {
                    moveTo(0f, h * 0.65f)
                    quadraticTo(
                        w * 0.5f, -h * 0.15f,
                        w, h * 0.65f
                    )
                }
                drawPath(
                    path = path,
                    color = eyeColor,
                    style = Stroke(width = 16f)
                )
            }
            MAState.WORKING -> {
                // Determined angled brow eye
                val slant = if (isLeft) 16f else -16f
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(eyeColor, eyeColor.copy(alpha = 0.7f))
                    ),
                    topLeft = Offset(gazeOffsetX * 0.4f, slant),
                    size = Size(w, h),
                    cornerRadius = cornerRadius
                )
                // Inner iris glow
                drawCircle(
                    color = Color.White.copy(alpha = 0.85f),
                    radius = 9f,
                    center = Offset(w * 0.5f + gazeOffsetX, h * 0.45f)
                )
            }
            MAState.THINKING -> {
                // Focused pupil with scanline
                drawRoundRect(
                    color = eyeColor,
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = cornerRadius
                )
                // Concentrated iris line
                drawLine(
                    color = Color.White.copy(alpha = scanPulse),
                    start = Offset(10f, h * 0.5f),
                    end = Offset(w - 10f, h * 0.5f),
                    strokeWidth = 6f
                )
            }
            else -> {
                // Standard organic cyber eye with inner glow and pupil
                // Outer eye contour
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = 0.9f),
                            eyeColor,
                            eyeColor.copy(alpha = 0.75f)
                        ),
                        center = Offset(w * 0.5f + gazeOffsetX, h * 0.45f),
                        radius = w * 0.7f
                    ),
                    topLeft = Offset(0f, 0f),
                    size = Size(w, h),
                    cornerRadius = cornerRadius
                )

                // High-tech pupil highlight
                if (scaleY > 0.4f) {
                    drawCircle(
                        color = Color.White,
                        radius = 8f,
                        center = Offset(w * 0.38f + gazeOffsetX * 0.6f, h * 0.35f)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.6f),
                        radius = 4f,
                        center = Offset(w * 0.65f + gazeOffsetX * 0.6f, h * 0.55f)
                    )
                }
            }
        }
    }
}
