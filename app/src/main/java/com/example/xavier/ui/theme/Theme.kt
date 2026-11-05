package com.example.xavier.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView

private val XavierDarkColorScheme = darkColorScheme(
    primary = ElectricCyan,
    onPrimary = TextOnCyan,
    primaryContainer = HolographicBlue,
    onPrimaryContainer = TextPrimary,

    secondary = IceBlue,
    onSecondary = TextOnCyan,
    secondaryContainer = DarkSteelBlue,
    onSecondaryContainer = TextPrimary,

    tertiary = Amber,
    onTertiary = TextOnCyan,

    background = DeepBlack,
    onBackground = TextPrimary,

    surface = MidnightNavy,
    onSurface = TextPrimary,
    surfaceVariant = DarkSteelBlue,
    onSurfaceVariant = TextSecondary,

    outline = LayeredNavy,
    outlineVariant = DeepBlueMetallic,
    error = StatusError,
    onError = TextPrimary
)

@Composable
fun XavierTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = DeepBlack.toArgb()
            window.navigationBarColor = DeepBlack.toArgb()
        }
    }

    MaterialTheme(
        colorScheme = XavierDarkColorScheme,
        typography = Typography,
        content = content
    )
}
