package com.scaryghostcall.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val GhostDarkColorScheme = darkColorScheme(
    primary = EctoplasmCyan,
    onPrimary = VoidBlack,
    secondary = SpectralLavender,
    onSecondary = VoidBlack,
    tertiary = GhostGlowGreen,
    background = VoidBlack,
    onBackground = Color(0xFFF6F2FF),
    surface = AbyssPurple,
    onSurface = Color(0xFFF6F2FF),
    surfaceVariant = CryptPurple,
    onSurfaceVariant = SpectralLavender,
    error = BloodCrimson,
    onError = Color.White
)

@Composable
fun ScaryGhostCallTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GhostDarkColorScheme,
        typography = GhostTypography,
        content = content
    )
}
