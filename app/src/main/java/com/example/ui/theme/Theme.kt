package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColorScheme = darkColorScheme(
    primary = CyberPrimary,
    secondary = CyberAccent,
    tertiary = CyberGlow,
    background = CarbonDark,
    surface = CyberCard,
    onPrimary = Color.White,
    onSecondary = Color.White,
    onTertiary = CarbonDark,
    onBackground = Color(0xFFE6EDF0),
    onSurface = Color(0xFFF0F6FC),
    outline = DarkGreyOutline
)

@Composable
fun MyApplicationTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        typography = Typography,
        content = content
    )
}
