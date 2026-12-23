package com.zellige.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Warm Algerian / Maghrebi Zellige color palette:
 * deep blue, emerald, ochre, and ivory.
 */
object ZelligeColors {
    val DeepBlue = Color(0xFF123564)
    val DeepBlueDark = Color(0xFF0A203F)
    val Emerald = Color(0xFF0E6B53)
    val EmeraldDark = Color(0xFF074435)
    val Ochre = Color(0xFFC88022)
    val GoldBright = Color(0xFFE5AC40)
    val Ivory = Color(0xFFFAF3E3)
    val SandSurface = Color(0xFFF0E4C8)
    val WarmBorder = Color(0xFFD6C29B)
    val Grout = Color(0xFFE5D4B2)
    val Ink = Color(0xFF1A2433)
    val MutedInk = Color(0xFF56606E)
    val StarEmpty = Color(0xFFCEBF9E)
    val LockAmber = Color(0xFFE8B038)
}

private val ZelligeColorScheme = lightColorScheme(
    primary = ZelligeColors.DeepBlue,
    onPrimary = ZelligeColors.Ivory,
    primaryContainer = ZelligeColors.SandSurface,
    onPrimaryContainer = ZelligeColors.DeepBlueDark,
    secondary = ZelligeColors.Emerald,
    onSecondary = ZelligeColors.Ivory,
    secondaryContainer = Color(0xFFD4ECE3),
    onSecondaryContainer = ZelligeColors.EmeraldDark,
    tertiary = ZelligeColors.Ochre,
    onTertiary = ZelligeColors.Ivory,
    background = ZelligeColors.Ivory,
    onBackground = ZelligeColors.Ink,
    surface = Color(0xFFFFFBF2),
    onSurface = ZelligeColors.Ink,
    surfaceVariant = ZelligeColors.SandSurface,
    onSurfaceVariant = ZelligeColors.MutedInk,
    outline = ZelligeColors.WarmBorder,
)

private val ZelligeTypography = Typography(
    headlineSmall = TextStyle(
        fontSize = 22.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = 0.2.sp,
    ),
    titleMedium = TextStyle(
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    titleSmall = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.4.sp,
    ),
    labelLarge = TextStyle(
        fontSize = 13.sp,
        fontWeight = FontWeight.SemiBold,
    ),
    labelSmall = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        fontWeight = FontWeight.Normal,
    ),
)

@Composable
fun ZelligeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ZelligeColorScheme,
        typography = ZelligeTypography,
        content = content,
    )
}
