package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Mode — Chunky iOS-Inspired Monochrome Tokens
val LightBackground = Color(0xFFF2F2F7)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE9E9EE)
val LightBorder = Color(0xFFE5E5EA)
val LightSwitchUncheckedTrack = Color(0xFFE5E5EA)
val LightTextPrimary = Color(0xFF0A0A0A)
val LightTextSecondary = Color(0xFF525252)
val LightAccentLow = Color(0xFF15803D)
val LightAccentLowContainer = Color(0xFFDCFCE7)
val LightAccentHigh = Color(0xFFB45309)
val LightAccentHighContainer = Color(0xFFFEF3C7)
val LightError = Color(0xFFB91C1C)

// OLED Dark Mode — Pure Black Canvas + Elevated Charcoal Cards
val DarkBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF1C1C1E)
val DarkSurfaceVariant = Color(0xFF2C2C2E)
val DarkBorder = Color(0xFF2C2C2E)
val DarkSwitchUncheckedTrack = Color(0xFF3A3A3C)
val DarkTextPrimary = Color(0xFFFAFAFA)
val DarkTextSecondary = Color(0xFFA3A3A3)
val DarkAccentLow = Color(0xFF4ADE80)
val DarkAccentLowContainer = Color(0xFF0D2B19)
val DarkAccentHigh = Color(0xFFFBBF24)
val DarkAccentHighContainer = Color(0xFF2D2106)
val DarkError = Color(0xFFF87171)

val SwitchThumbWhite = Color(0xFFFFFFFF)

@Immutable
data class KuryenTipidExtendedColors(
    val border: Color,
    val segmentedTrack: Color,
    val switchUncheckedTrack: Color,
    val switchThumb: Color,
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
    segmentedTrack = LightSurfaceVariant,
    switchUncheckedTrack = LightSwitchUncheckedTrack,
    switchThumb = SwitchThumbWhite,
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
    segmentedTrack = DarkSurfaceVariant,
    switchUncheckedTrack = DarkSwitchUncheckedTrack,
    switchThumb = SwitchThumbWhite,
    accentLow = DarkAccentLow,
    accentLowContainer = DarkAccentLowContainer,
    accentHigh = DarkAccentHigh,
    accentHighContainer = DarkAccentHighContainer,
    barTrack = DarkBorder,
    barFill = DarkTextPrimary,
    isDark = true
)

val LocalKuryenTipidColors = staticCompositionLocalOf { LightExtendedColors }
