package com.musacmyk.artiin.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Ruang Digital: deep navy + electric lime, on a calm off-white.
private val Light = lightColorScheme(
    primary = Color(0xFF14213D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE6EAF3),
    onPrimaryContainer = Color(0xFF14213D),
    secondary = Color(0xFF5B7A00),
    secondaryContainer = Color(0xFFEAF8C2),
    onSecondaryContainer = Color(0xFF243300),
    background = Color(0xFFF7F7F3),
    onBackground = Color(0xFF16181D),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF16181D),
    surfaceVariant = Color(0xFFEEEFEA),
    onSurfaceVariant = Color(0xFF666A73),
    outline = Color(0xFFDADCD5),
    outlineVariant = Color(0xFFE7E8E2),
    error = Color(0xFFA23B1E),
    errorContainer = Color(0xFFFBEDE8),
    onErrorContainer = Color(0xFF8A2F15),
    tertiary = Color(0xFFC6F432),
)

private val Dark = darkColorScheme(
    primary = Color(0xFFC6F432),
    onPrimary = Color(0xFF14213D),
    primaryContainer = Color(0xFF223154),
    onPrimaryContainer = Color(0xFFDCE4F5),
    secondary = Color(0xFFC6F432),
    secondaryContainer = Color(0xFF2C3A10),
    onSecondaryContainer = Color(0xFFE3F6B0),
    background = Color(0xFF0E1220),
    onBackground = Color(0xFFE9EAEE),
    surface = Color(0xFF161B2B),
    onSurface = Color(0xFFE9EAEE),
    surfaceVariant = Color(0xFF1F2638),
    onSurfaceVariant = Color(0xFFA3A9B8),
    outline = Color(0xFF2E3650),
    outlineVariant = Color(0xFF262D44),
    error = Color(0xFFF2A68A),
    errorContainer = Color(0xFF3A1F16),
    onErrorContainer = Color(0xFFF6C3B1),
    tertiary = Color(0xFFC6F432),
)

private val Type = Typography().let {
    it.copy(
        headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 36.sp),
        titleLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.SemiBold, fontSize = 21.sp, lineHeight = 26.sp),
    )
}

@Composable
fun ArtiinTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Type, content = content)
}
