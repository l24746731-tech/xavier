package com.example.xavier.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.xavier.ui.theme.CyberpunkBlue
import com.example.xavier.ui.theme.NeonCyan
import com.example.xavier.ui.theme.OledBlack
import com.example.xavier.ui.theme.SurfaceDark
import com.example.xavier.ui.theme.glowingBorder
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Real Drag-Controlled Virtual Joystick Component for Cozmo Robot Control.
 * Calculates normalized coordinates and fires release-to-stop on gesture completion.
 */
@Composable
fun CozmoVirtualJoystick(
    modifier: Modifier = Modifier,
    sizeDp: Dp = 200.dp,
    thumbSizeDp: Dp = 60.dp,
    onJoystickMoved: (direction: String, normalizedX: Float, normalizedY: Float) -> Unit,
    onJoystickReleased: () -> Unit
) {
    val density = LocalDensity.current
    val radiusPx = with(density) { (sizeDp / 2).toPx() }
    val maxThumbOffsetPx = radiusPx * 0.7f

    var thumbOffset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(SurfaceDark)
            .glowingBorder(
                color = NeonCyan,
                strokeWidth = 2.dp,
                glowRadius = 8.dp,
                shape = CircleShape
            )
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { offset ->
                        val centered = Offset(offset.x - radiusPx, offset.y - radiusPx)
                        val clamped = clampOffset(centered, maxThumbOffsetPx)
                        thumbOffset = clamped
                        emitMoveEvent(clamped, maxThumbOffsetPx, onJoystickMoved)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        val newOffset = thumbOffset + dragAmount
                        val clamped = clampOffset(newOffset, maxThumbOffsetPx)
                        thumbOffset = clamped
                        emitMoveEvent(clamped, maxThumbOffsetPx, onJoystickMoved)
                    },
                    onDragEnd = {
                        thumbOffset = Offset.Zero
                        onJoystickReleased()
                    },
                    onDragCancel = {
                        thumbOffset = Offset.Zero
                        onJoystickReleased()
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        // Crosshair Center Line Canvas
        Canvas(modifier = Modifier.size(sizeDp)) {
            val center = Offset(size.width / 2, size.height / 2)
            drawLine(
                color = NeonCyan.copy(alpha = 0.2f),
                start = Offset(center.x, 0f),
                end = Offset(center.x, size.height),
                strokeWidth = 1.5f
            )
            drawLine(
                color = NeonCyan.copy(alpha = 0.2f),
                start = Offset(0f, center.y),
                end = Offset(size.width, center.y),
                strokeWidth = 1.5f
            )
        }

        // Movable Thumb Stick
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = thumbOffset.x.roundToInt(),
                        y = thumbOffset.y.roundToInt()
                    )
                }
                .size(thumbSizeDp)
                .clip(CircleShape)
                .background(NeonCyan)
                .border(2.dp, CyberpunkBlue, CircleShape)
        )
    }
}

private fun clampOffset(offset: Offset, maxDistance: Float): Offset {
    val distance = sqrt(offset.x * offset.x + offset.y * offset.y)
    return if (distance > maxDistance) {
        val angle = atan2(offset.y, offset.x)
        Offset(cos(angle) * maxDistance, sin(angle) * maxDistance)
    } else {
        offset
    }
}

private fun emitMoveEvent(
    clampedOffset: Offset,
    maxDistance: Float,
    onMove: (direction: String, normalizedX: Float, normalizedY: Float) -> Unit
) {
    val normX = (clampedOffset.x / maxDistance).coerceIn(-1.0f, 1.0f)
    val normY = (-clampedOffset.y / maxDistance).coerceIn(-1.0f, 1.0f) // Invert Y so UP is +1

    val direction = when {
        normY > 0.4f && normX < -0.4f -> "FORWARD_LEFT"
        normY > 0.4f && normX > 0.4f -> "FORWARD_RIGHT"
        normY < -0.4f && normX < -0.4f -> "BACKWARD_LEFT"
        normY < -0.4f && normX > 0.4f -> "BACKWARD_RIGHT"
        normY > 0.4f -> "FORWARD"
        normY < -0.4f -> "BACKWARD"
        normX < -0.4f -> "LEFT"
        normX > 0.4f -> "RIGHT"
        else -> "CENTER"
    }

    onMove(direction, normX, normY)
}
