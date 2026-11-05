package com.example.xavier.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Backgrounds
val DeepBlack = Color(0xFF03060B)
val MidnightNavy = Color(0xFF07111F)
val DarkSpaceBlue = Color(0xFF0A1726)

// Secondary Surfaces
val DeepBlueMetallic = Color(0xFF0D1B2A)
val DarkSteelBlue = Color(0xFF122538)
val LayeredNavy = Color(0xFF152B40)

// Primary AI Colors
val ElectricCyan = Color(0xFF00D9FF)
val IceBlue = Color(0xFF75DFFF)
val HolographicBlue = Color(0xFF278BFF)

// Secondary Energy Colors
val Amber = Color(0xFFFF9B36)
val WarmOrange = Color(0xFFFF6A24)
val Gold = Color(0xFFE6B45C)

// Typography Colors
val TextPrimary = Color(0xFFE8F3FC)
val TextSecondary = Color(0xFF91A8BB)
val TextMuted = Color(0xFF60788D)
val TextOnCyan = Color(0xFF001520)

// Status & Auxiliary
val StatusError = Color(0xFFFF4D4D)
val StatusSuccess = Color(0xFF00E676)
val StatusWarning = Amber

// --- LEGACY MAPPINGS TO PREVENT BUILD ERRORS DURING REFACTORING ---
val OledBlack = DeepBlack
val DarkBackground = MidnightNavy
val SurfaceDark = DeepBlueMetallic
val SurfaceVariantDark = DarkSteelBlue
val SurfaceBorderDark = LayeredNavy

val NeonCyan = ElectricCyan
val CyberpunkBlue = IceBlue
val AccentCyan = HolographicBlue
val DeepCyan = DarkSpaceBlue
val GlowCyan = ElectricCyan.copy(alpha = 0.4f)
val GlowCyanBright = ElectricCyan.copy(alpha = 0.8f)

val NeonPurple = Color(0xFFB000FF)
val NeonGreen = StatusSuccess
val NeonYellow = StatusWarning
val NeonRed = StatusError
