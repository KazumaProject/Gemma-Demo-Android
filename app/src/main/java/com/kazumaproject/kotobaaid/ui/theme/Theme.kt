package com.kazumaproject.kotobaaid.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val LightColorScheme = lightColorScheme(
    primary = Moss40,
    onPrimary = Clay90,
    secondary = Clay40,
    onSecondary = Clay90,
    tertiary = Moss60,
    surface = Clay90,
    onSurface = Ink90,
    background = Clay90,
    onBackground = Ink90,
    error = Alert,
)

private val DarkColorScheme = darkColorScheme(
    primary = Clay70,
    onPrimary = Ink90,
    secondary = Moss60,
    onSecondary = Ink90,
    tertiary = Clay40,
    surface = Ink70,
    onSurface = Clay90,
    background = Ink90,
    onBackground = Clay90,
    error = Alert,
)

@Composable
fun KotobaAidTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = Typography,
        content = content,
    )
}
