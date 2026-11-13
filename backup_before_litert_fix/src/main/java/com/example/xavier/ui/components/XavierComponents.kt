package com.example.xavier.ui.theme

import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.xavier.ui.theme.*

/**
 * Technical Panel Card for XAVIER UI.
 * Replaces the old glowing cards with a professional metallic/dark navy technical panel.
 */
@Composable
fun XavierCard(
    modifier: Modifier = Modifier,
    backgroundColor: Color = DeepBlueMetallic,
    borderColor: Color = LayeredNavy,
    shape: Shape = RoundedCornerShape(12.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val cardModifier = modifier
        .clip(shape)
        .background(backgroundColor)
        .border(1.dp, borderColor, shape)
        .then(
            if (onClick != null) Modifier.clickable { onClick() } else Modifier
        )
        .padding(16.dp)

    Box(
        modifier = cardModifier,
        content = content
    )
}

/**
 * Primary Action Button.
 * Replaces the glowing cyberpunk button with a clean technical aesthetic.
 */
@Composable
fun XavierButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = DeepBlueMetallic,
    textColor: Color = ElectricCyan,
    enabled: Boolean = true,
    paddingValues: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    val buttonShape = RoundedCornerShape(8.dp)
    val bgColor = if (enabled) color else DarkSpaceBlue
    val contentColor = if (enabled) textColor else TextMuted
    val borderColor = if (enabled) LayeredNavy else DarkSteelBlue

    Box(
        modifier = modifier
            .clip(buttonShape)
            .background(bgColor)
            .border(1.dp, borderColor, buttonShape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(paddingValues),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text.uppercase(),
            style = Typography.labelLarge,
            color = contentColor,
            letterSpacing = 1.0.sp
        )
    }
}

/**
 * Restrained Status Badge Component.
 */
@Composable
fun XavierStatusBadge(
    statusText: String,
    badgeColor: Color = ElectricCyan,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "pulse")
    val alpha by infiniteTransition.animateFloat(
        initialValue = 0.3f,
        targetValue = 0.8f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "alphaPulse"
    )

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = DarkSpaceBlue,
        border = BorderStroke(1.dp, badgeColor.copy(alpha = alpha))
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "● $statusText",
                style = Typography.labelSmall,
                color = badgeColor
            )
        }
    }
}

// --- LEGACY COMPONENTS FOR COMPATIBILITY DURING REFACTORING ---

/**
 * Modifier that draws a glowing border effect around any composable.
 */
fun Modifier.glowingBorder(
    color: Color = ElectricCyan,
    strokeWidth: Dp = 1.5.dp,
    glowRadius: Dp = 6.dp,
    shape: Shape = RoundedCornerShape(12.dp),
    glowAlpha: Float = 0.4f
): Modifier = this.drawBehind {
    val strokePx = strokeWidth.toPx()
    val glowPx = glowRadius.toPx()
    val outline = shape.createOutline(size, layoutDirection, this)

    // Outer soft glow
    drawOutline(
        outline = outline,
        color = color.copy(alpha = glowAlpha * 0.3f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx + glowPx)
    )
    // Inner vibrant glow
    drawOutline(
        outline = outline,
        color = color.copy(alpha = glowAlpha * 0.7f),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx + glowPx * 0.4f)
    )
    // Core crisp border line
    drawOutline(
        outline = outline,
        color = color,
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx)
    )
}

@Composable
fun XavierGlowCard(
    modifier: Modifier = Modifier,
    glowColor: Color = ElectricCyan,
    backgroundColor: Color = DeepBlueMetallic,
    borderColor: Color = LayeredNavy,
    shape: Shape = RoundedCornerShape(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    XavierCard(modifier, backgroundColor, borderColor, shape, onClick, content)
}

@Composable
fun XavierGlowingButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    glowColor: Color = ElectricCyan,
    enabled: Boolean = true,
    paddingValues: PaddingValues = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
) {
    XavierButton(text, onClick, modifier, DeepBlueMetallic, glowColor, enabled, paddingValues)
}
