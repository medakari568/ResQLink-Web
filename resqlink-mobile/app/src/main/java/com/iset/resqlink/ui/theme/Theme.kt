package com.iset.resqlink.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

// Editorial Warm Linen + Coastal Teal + Coral-Peach palette (matches resqlink-frontend/src/styles.css)
val Linen = Color(0xFFF8F2EC)
val SurfaceWhite = Color(0xFFFFFFFF)
val SurfaceAlt = Color(0xFFF1E8DF)
val Line = Color(0xFFE5D9CD)
val Ink = Color(0xFF13242E)
val Muted = Color(0xFF526773)

val Teal = Color(0xFF16747D)
val TealDark = Color(0xFF0F565D)
val TealTint = Color(0xFFD8EFEF)

val Peach = Color(0xFFEABFA9)
val PeachLight = Color(0xFFF4D7C7)

val Sun = Color(0xFFF2B646)
val SunTint = Color(0xFFFDEEC9)
val SunInk = Color(0xFF7A4E00)

val OkGreen = Color(0xFF17714F)
val OkTint = Color(0xFFDFF3EA)

val CoralRed = Color(0xFFD9483B)
val RedDark = Color(0xFFB6362B)
val RedTint = Color(0xFFFDE8E5)

val NeutralBadgeBg = Color(0xFFECE4DC)
val NeutralBadgeInk = Color(0xFF5B6368)

// Dark coastal slate palette
private val DarkBg = Color(0xFF0E1B22)
private val DarkSurface = Color(0xFF162730)
private val DarkSurfaceAlt = Color(0xFF1E323D)
private val DarkLine = Color(0xFF28404D)
private val DarkTeal = Color(0xFF29A3AE)
private val DarkTealTint = Color(0xFF153B42)
private val DarkInk = Color(0xFFF4EFEA)
private val DarkMuted = Color(0xFFA7BAC4)

val LocalResQLinkDark = staticCompositionLocalOf { false }

/** Category accent foreground color matching resqlink-frontend/src/app/core/models.ts. */
fun categoryAccent(category: String): Color = when (category) {
    "GROCERIES" -> Color(0xFF17714F)
    "CLOTHING" -> Color(0xFF5B3FB5)
    "TUTORING" -> Color(0xFF9A5800)
    else -> Color(0xFF24648F)
}

/** Category pastel tint background color matching resqlink-frontend/src/app/core/models.ts. */
fun categoryTint(category: String): Color = when (category) {
    "GROCERIES" -> Color(0xFFDFF3EA)
    "CLOTHING" -> Color(0xFFEBE6FA)
    "TUTORING" -> Color(0xFFFDECCF)
    else -> Color(0xFFDCECF7)
}

private val LightColors = lightColorScheme(
    primary = Teal,
    onPrimary = SurfaceWhite,
    primaryContainer = TealTint,
    onPrimaryContainer = TealDark,
    secondary = Peach,
    onSecondary = Ink,
    secondaryContainer = PeachLight,
    onSecondaryContainer = Ink,
    tertiary = TealDark,
    onTertiary = SurfaceWhite,
    tertiaryContainer = TealTint,
    onTertiaryContainer = TealDark,
    background = Linen,
    onBackground = Ink,
    surface = SurfaceWhite,
    onSurface = Ink,
    surfaceVariant = SurfaceAlt,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFFCF9F6),
    surfaceContainer = SurfaceAlt,
    surfaceContainerHigh = Color(0xFFEBE1D7),
    surfaceContainerHighest = SurfaceWhite,
    outline = Color(0xFFD7C9BC),
    outlineVariant = Line,
    error = CoralRed,
    onError = SurfaceWhite,
    errorContainer = RedTint,
    onErrorContainer = RedDark
)

private val DarkColors = darkColorScheme(
    primary = DarkTeal,
    onPrimary = DarkBg,
    primaryContainer = DarkTealTint,
    onPrimaryContainer = Color(0xFFBDEBED),
    secondary = Peach,
    onSecondary = Ink,
    secondaryContainer = Color(0xFF3E2A21),
    onSecondaryContainer = PeachLight,
    tertiary = Color(0xFF56C2CC),
    onTertiary = DarkBg,
    tertiaryContainer = DarkTealTint,
    onTertiaryContainer = Color(0xFFBDEBED),
    background = DarkBg,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceAlt,
    onSurfaceVariant = DarkMuted,
    surfaceContainerLowest = DarkBg,
    surfaceContainerLow = Color(0xFF122129),
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceAlt,
    surfaceContainerHighest = DarkSurface,
    outline = Color(0xFF36505E),
    outlineVariant = DarkLine,
    error = Color(0xFFF28B82),
    onError = Color(0xFF4A100B),
    errorContainer = Color(0xFF5C1E19),
    onErrorContainer = RedTint
)

val AppTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.4).sp
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.15).sp
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 23.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 12.sp, lineHeight = 16.sp)
)

@Composable
fun ResQLinkTheme(darkTheme: Boolean = false, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalResQLinkDark provides darkTheme) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            typography = AppTypography,
            content = content
        )
    }
}
