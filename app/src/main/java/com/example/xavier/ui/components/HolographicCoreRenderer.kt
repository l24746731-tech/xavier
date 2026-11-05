package com.example.xavier.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.example.xavier.data.models.OperationalState
import com.example.xavier.ui.theme.*
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Advanced pseudo-3D Holographic Core rendering engine.
 * Renders a free-floating mechanical planetary AI sphere with:
 * - Central orange-gold energy nucleus
 * - Radial mechanical arms & dark segmented armour
 * - Multiple planetary orbital rings
 * - Volumetric dual-color (Golden & Cyan) particles
 * - Pure operational state transitions without any cartoon or facial elements.
 */
@Composable
fun XavierHolographicCore(
    operationalState: OperationalState,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "HoloCoreTransition")

    // Core Rotation
    val coreRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(20000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "CoreRotation"
    )

    // Breathing / Pulsing Energy
    val energyPulse by infiniteTransition.animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "EnergyPulse"
    )

    // Fast Planetary Orbit (Cyan Ring)
    val fastOrbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "FastOrbit"
    )

    // Medium Planetary Orbit (Ice-Blue Ring)
    val medOrbit by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MedOrbit"
    )

    // Inner Mechanical Ring
    val innerMechOrbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(4000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "InnerMechOrbit"
    )

    // Weightless 3D spatial hover effect
    val hoverY by infiniteTransition.animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HoverY"
    )

    val hoverX by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(4500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HoverX"
    )

    // Operational state speed multiplier
    val stateMultiplier = when (operationalState) {
        OperationalState.IDLE -> 1.0f
        OperationalState.LISTENING -> 1.25f
        OperationalState.THINKING -> 2.6f
        OperationalState.SPEAKING -> 1.6f
        OperationalState.OBSERVING -> 1.1f
        OperationalState.TRACKING -> 1.8f
        OperationalState.EXECUTING -> 3.2f
        OperationalState.WAITING_FOR_PERMISSION -> 0.6f
        OperationalState.DOWNLOADING_MODEL -> 1.5f
        OperationalState.LOADING_MODEL -> 2.8f
        OperationalState.OFFLINE -> 0.3f
        OperationalState.ERROR -> 0.4f
    }

    // Generate dual-colored volumetric particles (Cyan & Golden energy sparks)
    val particles = remember {
        List(280) { idx ->
            val theta = Random.nextFloat() * 2 * Math.PI.toFloat()
            val phi = Math.acos(2 * Random.nextFloat() - 1.0).toFloat()
            val r = Random.nextFloat() * 0.4f + 0.65f
            val isGolden = (idx % 3 == 0) // 1/3 golden, 2/3 cyan
            VolumetricParticle(r, theta, phi, isGolden)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(290.dp)) {
            val cx = size.width / 2f + hoverX
            val cy = size.height / 2f + hoverY
            val baseRadius = size.width * 0.34f

            // Color scheme based on state
            val nucleusColor = when (operationalState) {
                OperationalState.ERROR -> StatusError
                OperationalState.WAITING_FOR_PERMISSION -> Amber
                OperationalState.OFFLINE -> TextMuted
                else -> Color(0xFFFF9B36) // Central Orange-Gold energy
            }

            val ringColorPrimary = when (operationalState) {
                OperationalState.ERROR -> StatusError
                OperationalState.TRACKING -> Color(0xFF00FFCC)
                OperationalState.WAITING_FOR_PERMISSION -> Amber
                OperationalState.OFFLINE -> TextMuted.copy(alpha = 0.4f)
                else -> ElectricCyan
            }

            val ringColorSecondary = when (operationalState) {
                OperationalState.ERROR -> Color(0xFFFF4D4D)
                OperationalState.TRACKING -> ElectricCyan
                else -> IceBlue
            }

            // 1. Ambient Background Glow
            drawCircle(
                color = ringColorPrimary.copy(alpha = 0.06f * energyPulse),
                radius = baseRadius * 1.6f,
                center = Offset(cx, cy)
            )

            // 2. Back Half Planetary Orbital Rings
            drawOrbitalRing(cx, cy, baseRadius * 1.35f, medOrbit * stateMultiplier, ringColorPrimary, 22f, isFront = false)
            drawOrbitalRing(cx, cy, baseRadius * 1.15f, fastOrbit * stateMultiplier, ringColorSecondary, -18f, isFront = false)

            // 3. Volumetric Particles (Back Half)
            drawVolumetricParticles(cx, cy, baseRadius, particles, coreRotation * stateMultiplier, isFront = false)

            // 4. Radial Mechanical Arms (Inner Structure)
            drawMechanicalRadialArms(cx, cy, baseRadius * 0.75f, innerMechOrbit * stateMultiplier * 0.5f)

            // 5. Central Orange-Gold Energy Nucleus
            drawCircle(
                color = nucleusColor.copy(alpha = 0.25f * energyPulse),
                radius = baseRadius * 0.48f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = nucleusColor.copy(alpha = 0.65f),
                radius = baseRadius * 0.32f * (if (operationalState == OperationalState.SPEAKING) energyPulse else 1f),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color(0xFFFFF2D6).copy(alpha = 0.95f),
                radius = baseRadius * 0.16f,
                center = Offset(cx, cy)
            )

            // 6. Segmented Metallic Armour Plates
            drawSegmentedArmourPlates(cx, cy, baseRadius, coreRotation * 0.5f * stateMultiplier)

            // 7. Volumetric Particles (Front Half)
            drawVolumetricParticles(cx, cy, baseRadius, particles, coreRotation * stateMultiplier, isFront = true)

            // 8. Front Half Planetary Orbital Rings
            drawOrbitalRing(cx, cy, baseRadius * 1.15f, fastOrbit * stateMultiplier, ringColorSecondary, -18f, isFront = true)
            drawOrbitalRing(cx, cy, baseRadius * 1.35f, medOrbit * stateMultiplier, ringColorPrimary, 22f, isFront = true)

            // 9. Operational State Special Overlays:
            // Listening / Observing Scanning Waves
            if (operationalState == OperationalState.LISTENING || operationalState == OperationalState.OBSERVING) {
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.35f / energyPulse),
                    radius = baseRadius * energyPulse * 1.45f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }

            // Tracking Reticle Alignment Rings
            if (operationalState == OperationalState.TRACKING) {
                drawCircle(
                    color = Color(0xFF00FFCC).copy(alpha = 0.5f),
                    radius = baseRadius * 1.25f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 1.5.dp.toPx())
                )
                // Draw 4 crosshair reticle ticks
                val tickLen = 16.dp.toPx()
                drawLine(Color(0xFF00FFCC), Offset(cx - baseRadius * 1.25f - tickLen, cy), Offset(cx - baseRadius * 1.25f, cy), 2.dp.toPx())
                drawLine(Color(0xFF00FFCC), Offset(cx + baseRadius * 1.25f, cy), Offset(cx + baseRadius * 1.25f + tickLen, cy), 2.dp.toPx())
                drawLine(Color(0xFF00FFCC), Offset(cx, cy - baseRadius * 1.25f - tickLen), Offset(cx, cy - baseRadius * 1.25f), 2.dp.toPx())
                drawLine(Color(0xFF00FFCC), Offset(cx, cy + baseRadius * 1.25f), Offset(cx, cy + baseRadius * 1.25f + tickLen), 2.dp.toPx())
            }

            // Downloading / Loading Progress Sweep Ring
            if (operationalState == OperationalState.DOWNLOADING_MODEL || operationalState == OperationalState.LOADING_MODEL) {
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.4f),
                    radius = baseRadius * 1.05f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 3.dp.toPx())
                )
            }
        }
    }
}

private data class VolumetricParticle(val r: Float, val theta: Float, val phi: Float, val isGolden: Boolean)

private fun DrawScope.drawVolumetricParticles(
    cx: Float, cy: Float, radius: Float, particles: List<VolumetricParticle>, rotation: Float, isFront: Boolean
) {
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()

    particles.forEach { p ->
        val currentTheta = p.theta + rotRad

        val x3d = p.r * sin(p.phi) * cos(currentTheta)
        val y3d = p.r * cos(p.phi)
        val z3d = p.r * sin(p.phi) * sin(currentTheta)

        if ((isFront && z3d >= 0) || (!isFront && z3d < 0)) {
            val screenX = cx + x3d * radius
            val screenY = cy + y3d * radius

            val depthFactor = (z3d + 1f) / 2f
            val pSize = 1.dp.toPx() + (depthFactor * 2.8.dp.toPx())
            val pAlpha = 0.25f + (depthFactor * 0.75f)

            val color = if (p.isGolden) Color(0xFFFFB347).copy(alpha = pAlpha) else ElectricCyan.copy(alpha = pAlpha)

            drawCircle(
                color = color,
                radius = pSize,
                center = Offset(screenX, screenY)
            )
        }
    }
}

private fun DrawScope.drawOrbitalRing(
    cx: Float, cy: Float, radius: Float, rotation: Float, color: Color, tiltDegrees: Float, isFront: Boolean
) {
    val tiltRad = Math.toRadians(tiltDegrees.toDouble()).toFloat()
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()

    val path = Path()
    var first = true

    for (angleDeg in 0..360 step 5) {
        val angleRad = Math.toRadians(angleDeg.toDouble()).toFloat()

        val x = cos(angleRad)
        val z = sin(angleRad)

        val xTilted = x * cos(tiltRad)
        val yTilted = x * sin(tiltRad)

        val xRot = xTilted * cos(rotRad) - z * sin(rotRad)
        val zRot = xTilted * sin(rotRad) + z * cos(rotRad)

        if ((zRot >= 0) == isFront) {
            val screenX = cx + xRot * radius
            val screenY = cy + yTilted * radius

            if (first) {
                path.moveTo(screenX, screenY)
                first = false
            } else {
                path.lineTo(screenX, screenY)
            }
        } else {
            first = true
        }
    }

    drawPath(
        path = path,
        color = color.copy(alpha = if (isFront) 0.85f else 0.3f),
        style = Stroke(width = 2.dp.toPx())
    )
}

private fun DrawScope.drawMechanicalRadialArms(cx: Float, cy: Float, radius: Float, rotation: Float) {
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()
    val arms = 6

    for (i in 0 until arms) {
        val angleRad = (i * 2 * Math.PI / arms).toFloat() + rotRad
        val startR = radius * 0.35f
        val endR = radius * 0.95f

        val startX = cx + cos(angleRad) * startR
        val startY = cy + sin(angleRad) * startR
        val endX = cx + cos(angleRad) * endR
        val endY = cy + sin(angleRad) * endR

        drawLine(
            color = LayeredNavy,
            start = Offset(startX, startY),
            end = Offset(endX, endY),
            strokeWidth = 3.dp.toPx()
        )
        drawCircle(
            color = ElectricCyan.copy(alpha = 0.6f),
            radius = 2.dp.toPx(),
            center = Offset(endX, endY)
        )
    }
}

private fun DrawScope.drawSegmentedArmourPlates(cx: Float, cy: Float, radius: Float, rotation: Float) {
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()
    val segments = 8

    for (i in 0 until segments) {
        val angleRad = (i * 2 * Math.PI / segments).toFloat() + rotRad
        val x = cos(angleRad)
        val z = sin(angleRad)

        if (z >= 0) {
            val screenX = cx + x * radius * 0.82f
            val screenY = cy

            val plateWidth = 24.dp.toPx()
            val plateHeight = 42.dp.toPx() * (1f - Math.abs(x) * 0.5f)

            drawPath(
                path = Path().apply {
                    moveTo(screenX - plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY + plateHeight/2)
                    lineTo(screenX - plateWidth/2, screenY + plateHeight/2)
                    close()
                },
                color = DeepBlueMetallic.copy(alpha = 0.92f),
                style = androidx.compose.ui.graphics.drawscope.Fill
            )
            drawPath(
                path = Path().apply {
                    moveTo(screenX - plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY + plateHeight/2)
                    lineTo(screenX - plateWidth/2, screenY + plateHeight/2)
                    close()
                },
                color = LayeredNavy,
                style = Stroke(width = 1.5.dp.toPx())
            )
        }
    }
}
