package com.vap.pockettorrent.ui.theme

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

object PocketColors {
    val Background = Color(0xFF0F1115)
    val Card = Color(0xFF1A1D24)
    val CardAlt = Color(0xFF141820)
    val Accent = Color(0xFF7EB6FF)
    val AccentSoft = Color(0xFFA8C7FA)
    val Green = Color(0xFF7DD87D)
    val Yellow = Color(0xFFFBBF24)
    val Danger = Color(0xFFF87171)
    val TextPrimary = Color(0xFFF3F4F6)
    val TextSecondary = Color(0xFF9CA3AF)
    val TextMuted = Color(0xFF6B7280)
    val Divider = Color(0xFF1F2937)
    val ChipBorder = Color(0xFF374151)
    val SurfaceDark = Color(0xFF1E293B)
    val SurfaceDarkAlt = Color(0xFF1E222B)
    val NavBackground = Color(0xFF12151A)
}

internal val DarkColors = darkColorScheme(
    primary = PocketColors.Accent,
    onPrimary = PocketColors.Background,
    secondary = PocketColors.Green,
    onSecondary = PocketColors.Background,
    tertiary = PocketColors.Yellow,
    onTertiary = PocketColors.Background,
    background = PocketColors.Background,
    onBackground = PocketColors.TextPrimary,
    surface = PocketColors.Card,
    onSurface = PocketColors.TextPrimary,
    surfaceVariant = PocketColors.SurfaceDark,
    onSurfaceVariant = PocketColors.TextSecondary,
    error = PocketColors.Danger,
    onError = PocketColors.Background,
    outline = PocketColors.ChipBorder
)

internal val LightColors = lightColorScheme(
    primary = Color(0xFF2A64DB),
    onPrimary = Color.White,
    secondary = Color(0xFF2E7D32),
    onSecondary = Color.White,
    tertiary = Color(0xFF8A5A00),
    onTertiary = Color.White,
    background = Color(0xFFF7F8FA),
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F5),
    onSurfaceVariant = Color(0xFF4B5563),
    error = Color(0xFFB91C1C),
    onError = Color.White,
    outline = Color(0xFFCBD5E1)
)

private val PocketTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp
    )
)

@Composable
fun PocketTorrentTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = PocketTypography,
        content = content
    )
}
