package com.alumcut.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val AlumTealDark = Color(0xFF0B3041)
val AlumTeal = Color(0xFF0E7490)
val AlumAmber = Color(0xFFD97706)
val AlumAmberSoft = Color(0xFFFEF3C7)
val AlumEmerald = Color(0xFF059669)
val AlumGridBg = Color(0xFFF1F5F9)
val AlumKickBlue = Color(0xFF0284C7)

private val LightColors = lightColorScheme(
    primary = AlumTealDark,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCFEAF4),
    onPrimaryContainer = Color(0xFF062330),
    secondary = AlumTeal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD5F0F7),
    onSecondaryContainer = Color(0xFF083344),
    tertiary = AlumAmber,
    onTertiary = Color.White,
    tertiaryContainer = AlumAmberSoft,
    onTertiaryContainer = Color(0xFF6B3700),
    background = Color(0xFFF4F7FA),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE8EEF4),
    onSurfaceVariant = Color(0xFF475569),
    outline = Color(0xFFCBD5E1),
    outlineVariant = Color(0xFFDFE6EE),
    error = Color(0xFFDC2626),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF67CFE8),
    onPrimary = Color(0xFF05222F),
    primaryContainer = Color(0xFF0E455C),
    onPrimaryContainer = Color(0xFFCCF2FC),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF103F59),
    onSecondaryContainer = Color(0xFFE0F2FE),
    tertiary = Color(0xFFFBBF24),
    onTertiary = Color(0xFF451A03),
    tertiaryContainer = Color(0xFF5C3400),
    onTertiaryContainer = Color(0xFFFEF3C7),
    background = Color(0xFF0A141B),
    onBackground = Color(0xFFF1F5F9),
    surface = Color(0xFF111F29),
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = Color(0xFF192C3A),
    onSurfaceVariant = Color(0xFF94A3B8),
    outline = Color(0xFF334155),
    outlineVariant = Color(0xFF213444),
    error = Color(0xFFF87171),
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.4).sp),
    headlineMedium = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
    titleSmall = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp),
    bodyMedium = TextStyle(fontSize = 13.5.sp),
    bodySmall = TextStyle(fontSize = 12.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 10.5.sp, fontWeight = FontWeight.Medium),
)

@Composable
fun AlumCutTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
