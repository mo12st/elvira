package com.paperink.core.designsystem.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * The Paper & Ink palette, exactly as specified in the blueprint.
 * A few derived tones (surfaceRaised, hairline, accentWash, cover tones) are
 * mixes of the specified colors, never new hues.
 */
@Immutable
data class PaperPalette(
    val background: Color,
    val surface: Color,
    val surfaceRaised: Color,
    val ink: Color,
    val inkMuted: Color,
    val accent: Color,
    val accentWash: Color,
    val hairline: Color,
    val coverTones: List<Color>,
    val isDark: Boolean,
)

val PaperLightPalette = PaperPalette(
    background = Color(0xFFF4F0E8),
    surface = Color(0xFFDED7C9),
    surfaceRaised = Color(0xFFFBF8F2),
    ink = Color(0xFF252923),
    inkMuted = Color(0xFF8C8A72),
    accent = Color(0xFFB46F50),
    accentWash = Color(0x1FB46F50),
    hairline = Color(0x1F252923),
    coverTones = listOf(
        Color(0xFF8A5238),
        Color(0xFF4C5A4B),
        Color(0xFF3D4C5A),
        Color(0xFF6B6552),
        Color(0xFF5B4636),
        Color(0xFF6A3D4A),
        Color(0xFF3F5A56),
    ),
    isDark = false,
)

val PaperDarkPalette = PaperPalette(
    background = Color(0xFF171A18),
    surface = Color(0xFF252923),
    surfaceRaised = Color(0xFF1E221F),
    ink = Color(0xFFF4F0E8),
    inkMuted = Color(0xFFB7B2A7),
    accent = Color(0xFFB98A70),
    accentWash = Color(0x26B98A70),
    hairline = Color(0x26F4F0E8),
    coverTones = listOf(
        Color(0xFF9A6247),
        Color(0xFF5C6B5A),
        Color(0xFF4B5C6B),
        Color(0xFF7A7460),
        Color(0xFF6B5340),
        Color(0xFF7A4A58),
        Color(0xFF4C6B66),
    ),
    isDark = true,
)

/**
 * The reading sepia: the same ink and accent, on a warmer paper. It is not a filter over the
 * light palette; every tone is its own so text stays as readable as it is in light mode.
 */
val PaperSepiaPalette = PaperPalette(
    background = Color(0xFFF0E3CB),
    surface = Color(0xFFE2D2B4),
    surfaceRaised = Color(0xFFF7EDDA),
    ink = Color(0xFF3B3126),
    inkMuted = Color(0xFF8A7757),
    accent = Color(0xFFA5603C),
    accentWash = Color(0x1FA5603C),
    hairline = Color(0x263B3126),
    coverTones = PaperLightPalette.coverTones,
    isDark = false,
)

val LocalPaperPalette = staticCompositionLocalOf { PaperLightPalette }
val LocalIsArabic = staticCompositionLocalOf { false }
