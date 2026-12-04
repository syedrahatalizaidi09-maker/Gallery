package com.mygallery.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Samsung jaisa laal (red) accent, phone ke dark/light mode ke mutabiq. */
private val Red = Color(0xFFE53950)
private val RedDark = Color(0xFFFF6B7D)

private val LightColors = lightColorScheme(
    primary = Red,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDADC),
    onPrimaryContainer = Color(0xFF410008),
    secondaryContainer = Color(0xFFFFE4E6),
    onSecondaryContainer = Color(0xFF410008)
)

private val DarkColors = darkColorScheme(
    primary = RedDark,
    onPrimary = Color(0xFF5F0012),
    primaryContainer = Color(0xFF8C1D2E),
    onPrimaryContainer = Color(0xFFFFDADC),
    secondaryContainer = Color(0xFF5A2A30),
    onSecondaryContainer = Color(0xFFFFDADC)
)

@Composable
fun GalleryTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isSystemInDarkTheme()) DarkColors else LightColors,
        content = content
    )
}
