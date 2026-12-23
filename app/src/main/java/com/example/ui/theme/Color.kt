package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Light Mode — Chunky iOS 27 Liquid Glass Monochrome Tokens
val LightBackground = Color(0xFFEFF1F5)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceVariant = Color(0xFFE4E7EE)
val LightBorder = Color(0xFFDCDFE6)
val LightSwitchUncheckedTrack = Color(0xFFD8DCE4)
val LightTextPrimary = Color(0xFF0A0A0A)
val LightTextSecondary = Color(0xFF52525B)
val LightAccentLow = Color(0xFF15803D)
val LightAccentLowContainer = Color(0xFFDCFCE7)
val LightAccentHigh = Color(0xFFB45309)
val LightAccentHighContainer = Color(0xFFFEF3C7)
val LightError = Color(0xFFB91C1C)

// Light Liquid Glass Surfaces & Specular Rim Highlights
val LightGlassSurface = Color(0xDEFFFFFF)
val LightGlassElevated = Color(0xEBFFFFFF)
val LightGlassDockSurface = Color(0xECFFFFFF)
val LightGlassRimTop = Color(0xF2FFFFFF)
val LightGlassRimBottom = Color(0x1F000000)
val LightAmbientWashTop = Color(0xFFFFFFFF)
val LightAmbientWashBottom = Color(0xFFE8EBF2)

// OLED Dark Mode — Pure Black Canvas + Frosted Obsidian Liquid Glass
val DarkBackground = Color(0xFF000000)
val DarkSurface = Color(0xFF1C1C1E)
val DarkSurfaceVariant = Color(0xFF2C2C2E)
val DarkBorder = Color(0xFF2E2E32)
val DarkSwitchUncheckedTrack = Color(0xFF3A3A3C)
val DarkTextPrimary = Color(0xFFFAFAFA)
val DarkTextSecondary = Color(0xFFA1A1AA)
val DarkAccentLow = Color(0xFF4ADE80)
val DarkAccentLowContainer = Color(0xFF0D2B19)
val DarkAccentHigh = Color(0xFFFBBF24)
val DarkAccentHighContainer = Color(0xFF2D2106)
val DarkError = Color(0xFFF87171)

// OLED Dark Liquid Glass Surfaces & Specular Rim Highlights
val DarkGlassSurface = Color(0xD61A1A1D)
val DarkGlassElevated = Color(0xE0222226)
val DarkGlassDockSurface = Color(0xEB18181B)
val DarkGlassRimTop = Color(0x3DFFFFFF)
val DarkGlassRimBottom = Color(0x0DFFFFFF)
val DarkAmbientWashTop = Color(0xFF121215)
val DarkAmbientWashBottom = Color(0xFF000000)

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
    val glassSurface: Color,
    val glassElevated: Color,
    val glassDockSurface: Color,
    val glassRimTop: Color,
    val glassRimBottom: Color,
    val ambientWashTop: Color,
    val ambientWashBottom: Color,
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
    glassSurface = LightGlassSurface,
    glassElevated = LightGlassElevated,
    glassDockSurface = LightGlassDockSurface,
    glassRimTop = LightGlassRimTop,
    glassRimBottom = LightGlassRimBottom,
    ambientWashTop = LightAmbientWashTop,
    ambientWashBottom = LightAmbientWashBottom,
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
    glassSurface = DarkGlassSurface,
    glassElevated = DarkGlassElevated,
    glassDockSurface = DarkGlassDockSurface,
    glassRimTop = DarkGlassRimTop,
    glassRimBottom = DarkGlassRimBottom,
    ambientWashTop = DarkAmbientWashTop,
    ambientWashBottom = DarkAmbientWashBottom,
    isDark = true
)

val LocalKuryenTipidColors = staticCompositionLocalOf { LightExtendedColors }
