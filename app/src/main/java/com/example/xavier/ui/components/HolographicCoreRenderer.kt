package com.example.xavier.ui.components

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
 * Simulates a free-floating mechanical planetary AI core with a central energy reactor,
 * orbital rings, volumetric particles, and segmented armour plates.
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
        initialValue = 0.8f,
        targetValue = 1.2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "EnergyPulse"
    )

    // Orbital Ring Speeds (Fast, Medium, Slow)
    val fastOrbit by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(6000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "FastOrbit"
    )
    val medOrbit by infiniteTransition.animateFloat(
        initialValue = 360f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(12000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "MedOrbit"
    )

    // Hover effect
    val hoverY by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(3000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "HoverY"
    )

    // State-dependent variables
    val stateMultiplier = when (operationalState) {
        OperationalState.IDLE -> 1.0f
        OperationalState.LISTENING -> 1.2f
        OperationalState.THINKING -> 2.5f
        OperationalState.SPEAKING -> 1.5f
        OperationalState.EXECUTING -> 3.0f
        OperationalState.ERROR -> 0.5f
        else -> 1.0f
    }

    // Generate static particle data once
    val particles = remember {
        List(250) {
            val theta = Random.nextFloat() * 2 * Math.PI.toFloat()
            val phi = Math.acos(2 * Random.nextFloat() - 1.0).toFloat()
            val r = Random.nextFloat() * 0.4f + 0.6f // Distributed in a shell
            Particle3D(r, theta, phi)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(300.dp)) {
            val cx = size.width / 2f
            val cy = size.height / 2f + hoverY
            val baseRadius = size.width * 0.35f

            // 1. Draw Background Ambient Glow
            drawCircle(
                color = ElectricCyan.copy(alpha = 0.05f * energyPulse),
                radius = baseRadius * 1.5f,
                center = Offset(cx, cy)
            )

            // 2. Draw Back Orbital Rings (Pseudo-3D projection)
            drawOrbitalRing(cx, cy, baseRadius * 1.3f, medOrbit * stateMultiplier, ElectricCyan, 20f, isFront = false)
            drawOrbitalRing(cx, cy, baseRadius * 1.1f, fastOrbit * stateMultiplier, IceBlue, -15f, isFront = false)

            // 3. Volumetric Particles (Back Half)
            drawParticles(cx, cy, baseRadius, particles, coreRotation * stateMultiplier, isFront = false)

            // 4. Central Energy Nucleus
            val reactorColor = if (operationalState == OperationalState.ERROR) StatusError else Amber
            drawCircle(
                color = reactorColor.copy(alpha = 0.2f * energyPulse),
                radius = baseRadius * 0.45f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = reactorColor.copy(alpha = 0.6f),
                radius = baseRadius * 0.3f * (if (operationalState == OperationalState.SPEAKING) energyPulse else 1f),
                center = Offset(cx, cy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.9f),
                radius = baseRadius * 0.15f,
                center = Offset(cx, cy)
            )

            // 5. Segmented Armour Plates (Equatorial mechanical structures)
            drawArmourPlates(cx, cy, baseRadius, coreRotation * 0.5f * stateMultiplier)

            // 6. Volumetric Particles (Front Half)
            drawParticles(cx, cy, baseRadius, particles, coreRotation * stateMultiplier, isFront = true)

            // 7. Draw Front Orbital Rings
            drawOrbitalRing(cx, cy, baseRadius * 1.1f, fastOrbit * stateMultiplier, IceBlue, -15f, isFront = true)
            drawOrbitalRing(cx, cy, baseRadius * 1.3f, medOrbit * stateMultiplier, ElectricCyan, 20f, isFront = true)

            // 8. Scanning Wave (if listening or observing)
            if (operationalState == OperationalState.LISTENING || operationalState == OperationalState.OBSERVING) {
                drawCircle(
                    color = ElectricCyan.copy(alpha = 0.3f / energyPulse),
                    radius = baseRadius * energyPulse * 1.4f,
                    center = Offset(cx, cy),
                    style = Stroke(width = 2.dp.toPx())
                )
            }
        }
    }
}

private data class Particle3D(val r: Float, val theta: Float, val phi: Float)

/**
 * Projects spherical coordinates to 2D screen coordinates, filtering front vs back.
 */
private fun DrawScope.drawParticles(
    cx: Float, cy: Float, radius: Float, particles: List<Particle3D>, rotation: Float, isFront: Boolean
) {
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()

    particles.forEach { p ->
        // Apply rotation to theta
        val currentTheta = p.theta + rotRad

        // 3D Cartesian coordinates
        val x3d = p.r * sin(p.phi) * cos(currentTheta)
        val y3d = p.r * cos(p.phi)
        val z3d = p.r * sin(p.phi) * sin(currentTheta)

        // Z > 0 is front, Z < 0 is back
        if ((isFront && z3d >= 0) || (!isFront && z3d < 0)) {
            val screenX = cx + x3d * radius
            val screenY = cy + y3d * radius

            // Size and alpha based on Z depth
            val depthFactor = (z3d + 1f) / 2f // 0.0 to 1.0
            val pSize = 1.dp.toPx() + (depthFactor * 3.dp.toPx())
            val pAlpha = 0.2f + (depthFactor * 0.8f)

            drawCircle(
                color = ElectricCyan.copy(alpha = pAlpha),
                radius = pSize,
                center = Offset(screenX, screenY)
            )
        }
    }
}

/**
 * Draws a 3D tilted orbital ring.
 */
private fun DrawScope.drawOrbitalRing(
    cx: Float, cy: Float, radius: Float, rotation: Float, color: Color, tiltDegrees: Float, isFront: Boolean
) {
    val tiltRad = Math.toRadians(tiltDegrees.toDouble()).toFloat()
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()

    val path = Path()
    var first = true

    // Draw in 5-degree increments
    for (angleDeg in 0..360 step 5) {
        val angleRad = Math.toRadians(angleDeg.toDouble()).toFloat()

        // Base circle
        val x = cos(angleRad)
        val z = sin(angleRad)

        // Apply Y-axis tilt
        val xTilted = x * cos(tiltRad)
        val yTilted = x * sin(tiltRad)

        // Apply animation rotation around Y axis
        val xRot = xTilted * cos(rotRad) - z * sin(rotRad)
        val zRot = xTilted * sin(rotRad) + z * cos(rotRad)

        // Filter front/back based on final Z
        val isPointFront = zRot >= 0
        if (isPointFront == isFront) {
            val screenX = cx + xRot * radius
            val screenY = cy + yTilted * radius

            if (first) {
                path.moveTo(screenX, screenY)
                first = false
            } else {
                path.lineTo(screenX, screenY)
            }
        } else {
            first = true // Break the line if it goes behind
        }
    }

    drawPath(
        path = path,
        color = color.copy(alpha = if (isFront) 0.8f else 0.3f),
        style = Stroke(width = 2.dp.toPx())
    )
}

/**
 * Draws mechanical equatorial segments.
 */
private fun DrawScope.drawArmourPlates(cx: Float, cy: Float, radius: Float, rotation: Float) {
    val rotRad = Math.toRadians(rotation.toDouble()).toFloat()
    val segments = 8

    for (i in 0 until segments) {
        val angleRad = (i * 2 * Math.PI / segments).toFloat() + rotRad
        val x = cos(angleRad)
        val z = sin(angleRad)

        if (z >= 0) { // Only draw front segments for depth illusion
            val screenX = cx + x * radius * 0.8f
            val screenY = cy

            val plateWidth = 24.dp.toPx()
            val plateHeight = 40.dp.toPx() * (1f - Math.abs(x) * 0.5f) // Perspective foreshortening

            drawPath(
                path = Path().apply {
                    moveTo(screenX - plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY - plateHeight/2)
                    lineTo(screenX + plateWidth/2, screenY + plateHeight/2)
                    lineTo(screenX - plateWidth/2, screenY + plateHeight/2)
                    close()
                },
                color = DeepBlueMetallic.copy(alpha = 0.9f),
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
