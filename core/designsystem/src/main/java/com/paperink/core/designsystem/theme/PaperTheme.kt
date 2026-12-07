package com.paperink.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

enum class ThemeMode { SYSTEM, LIGHT, DARK, SEPIA }

object PaperTheme {
    val palette: PaperPalette
        @Composable get() = LocalPaperPalette.current
    val isArabic: Boolean
        @Composable get() = LocalIsArabic.current
}

@Composable
fun PaperTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SEPIA -> false
    }
    val palette = when {
        mode == ThemeMode.SEPIA -> PaperSepiaPalette
        dark -> PaperDarkPalette
        else -> PaperLightPalette
    }
    val configuration = LocalConfiguration.current
    val language = configuration.locales[0].language
    val isArabic = language == "ar"
    val typography = remember(isArabic) { paperTypography(isArabic) }

    val colors = if (dark) {
        darkColorScheme(
            primary = palette.accent,
            onPrimary = palette.background,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.surfaceRaised,
            onSurface = palette.ink,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.inkMuted,
            error = palette.accent,
        )
    } else {
        lightColorScheme(
            primary = palette.accent,
            onPrimary = palette.background,
            background = palette.background,
            onBackground = palette.ink,
            surface = palette.surfaceRaised,
            onSurface = palette.ink,
            surfaceVariant = palette.surface,
            onSurfaceVariant = palette.inkMuted,
            outline = palette.inkMuted,
            error = palette.accent,
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(12.dp),
        large = RoundedCornerShape(18.dp),
        extraLarge = RoundedCornerShape(26.dp),
    )

    // The layout direction follows the language the app is in, not only whatever the platform
    // configuration happens to say. Arabic is right to left everywhere: headers put their back
    // arrow on the right, rows read from the right, and a render outside Android follows too.
    val direction = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalPaperPalette provides palette,
        LocalIsArabic provides isArabic,
        LocalLayoutDirection provides direction,
    ) {
        MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes, content = content)
    }
}
