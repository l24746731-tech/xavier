package com.example.xavier.ui.theme

import androidx.compose.ui.graphics.Color

// Primary Emerald / Pine Backgrounds (from user's reference image)
val PineBlack = Color(0xFF040E0C)
val DeepPine = Color(0xFF071B17)
val ForestEmeraldDark = Color(0xFF0B2520)

// Secondary Emerald Surfaces & Cards
val EmeraldSurface = Color(0xFF0E2B25)
val EmeraldSurfaceVariant = Color(0xFF153B32)
val EmeraldBorder = Color(0xFF1E4D42)

// Luminous AI Mint / Emerald Glow Colors
val LuminousMint = Color(0xFF2DE2B6)
val BrightMint = Color(0xFF4EEDB2)
val VividSeafoam = Color(0xFF1FCFA4)
val DeepMintTeal = Color(0xFF124338)

// Secondary Energy Colors
val Amber = Color(0xFFFF9B36)
val WarmOrange = Color(0xFFFF6A24)
val Gold = Color(0xFFE6B45C)

// Typography Colors
val TextPrimary = Color(0xFFEEFBF7)
val TextSecondary = Color(0xFF96B8B0)
val TextMuted = Color(0xFF658A82)
val TextOnCyan = Color(0xFF031A15)

// Status & Auxiliary
val StatusError = Color(0xFFFF4D4D)
val StatusSuccess = LuminousMint
val StatusWarning = Amber

// --- ALIASED MAPPINGS FOR 100% SEAMLESS APP-WIDE THEME ADOPTION ---
val DeepBlack = PineBlack
val MidnightNavy = DeepPine
val DarkSpaceBlue = ForestEmeraldDark

val DeepBlueMetallic = EmeraldSurface
val DarkSteelBlue = EmeraldSurfaceVariant
val LayeredNavy = EmeraldBorder

val ElectricCyan = LuminousMint
val IceBlue = BrightMint
val HolographicBlue = VividSeafoam

val OledBlack = PineBlack
val DarkBackground = DeepPine
val SurfaceDark = EmeraldSurface
val SurfaceVariantDark = EmeraldSurfaceVariant
val SurfaceBorderDark = EmeraldBorder

val NeonCyan = LuminousMint
val CyberpunkBlue = BrightMint
val AccentCyan = VividSeafoam
val DeepCyan = DeepMintTeal
val GlowCyan = LuminousMint.copy(alpha = 0.4f)
val GlowCyanBright = LuminousMint.copy(alpha = 0.8f)

val NeonPurple = Color(0xFF8B5CF6)
val NeonGreen = LuminousMint
val NeonYellow = Color(0xFFFACC15)
val NeonRed = StatusError
