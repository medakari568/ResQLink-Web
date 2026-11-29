package com.iset.resqlink.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Same palette as the web app and the presentation.
val Navy = Color(0xFF14213D)
val NavyLight = Color(0xFF1E2D4F)
val Cream = Color(0xFFF7F4EE)
val Paper = Color(0xFFFFFDF9)
val Orange = Color(0xFFF26B3A)
val OrangeDark = Color(0xFFB8441A)
val Soft = Color(0xFF4A5568)
val Green = Color(0xFF2E7D4F)
val Blue = Color(0xFF2F5BA8)
val Red = Color(0xFFB3261E)

private val LightColors = lightColorScheme(
    primary = Navy,
    onPrimary = Cream,
    secondary = Orange,
    onSecondary = Navy,
    tertiary = OrangeDark,
    background = Cream,
    onBackground = Navy,
    surface = Paper,
    onSurface = Navy,
    surfaceVariant = Color(0xFFEDE7DC),
    onSurfaceVariant = Soft,
    primaryContainer = Color(0xFFDCE3F2),
    onPrimaryContainer = Navy,
    secondaryContainer = Color(0xFFFFE0D3),
    onSecondaryContainer = Navy,
    error = Red
)

private val DarkColors = darkColorScheme(
    primary = Orange,
    onPrimary = Navy,
    secondary = Orange,
    onSecondary = Navy,
    tertiary = Orange,
    background = Navy,
    onBackground = Cream,
    surface = NavyLight,
    onSurface = Cream,
    surfaceVariant = Color(0xFF2E4170),
    onSurfaceVariant = Color(0xFFC9D3E6),
    primaryContainer = Color(0xFF2E4170),
    onPrimaryContainer = Cream,
    secondaryContainer = Color(0xFF5A2E1E),
    onSecondaryContainer = Cream,
    error = Color(0xFFF2B8B5)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
)

@Composable
fun ResQLinkTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        content = content
    )
}
