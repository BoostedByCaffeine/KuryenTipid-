package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Mode Editorial Monochrome Tokens
val LightBackground = Color(0xFFFAFAFA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFF3F3F3)
val LightBorder = Color(0xFFE5E5E5)
val LightTextPrimary = Color(0xFF0A0A0A)
val LightTextSecondary = Color(0xFF525252)
val LightAccentLow = Color(0xFF15803D)
val LightAccentLowContainer = Color(0xFFDCFCE7)
val LightAccentHigh = Color(0xFFB45309)
val LightAccentHighContainer = Color(0xFFFEF3C7)
val LightError = Color(0xFFB91C1C)

// OLED Dark Mode Editorial Monochrome Tokens
val DarkBackground = Color(0xFF0A0A0A)
val DarkSurface = Color(0xFF141414)
val DarkSurfaceVariant = Color(0xFF1C1C1C)
val DarkBorder = Color(0xFF262626)
val DarkTextPrimary = Color(0xFFFAFAFA)
val DarkTextSecondary = Color(0xFFA3A3A3)
val DarkAccentLow = Color(0xFF4ADE80)
val DarkAccentLowContainer = Color(0xFF0D2B19)
val DarkAccentHigh = Color(0xFFFBBF24)
val DarkAccentHighContainer = Color(0xFF2D2106)
val DarkError = Color(0xFFF87171)

@Immutable
data class KuryenTipidExtendedColors(
    val border: Color,
    val accentLow: Color,
    val accentLowContainer: Color,
    val accentHigh: Color,
    val accentHighContainer: Color,
    val barTrack: Color,
    val barFill: Color,
    val isDark: Boolean
)

val LightExtendedColors = KuryenTipidExtendedColors(
    border = LightBorder,
    accentLow = LightAccentLow,
    accentLowContainer = LightAccentLowContainer,
    accentHigh = LightAccentHigh,
    accentHighContainer = LightAccentHighContainer,
    barTrack = LightBorder,
    barFill = LightTextPrimary,
    isDark = false
)

val DarkExtendedColors = KuryenTipidExtendedColors(
    border = DarkBorder,
    accentLow = DarkAccentLow,
    accentLowContainer = DarkAccentLowContainer,
    accentHigh = DarkAccentHigh,
    accentHighContainer = DarkAccentHighContainer,
    barTrack = DarkBorder,
    barFill = DarkTextPrimary,
    isDark = true
)

val LocalKuryenTipidColors = staticCompositionLocalOf { LightExtendedColors }
