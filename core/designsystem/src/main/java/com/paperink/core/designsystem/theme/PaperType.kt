package com.paperink.core.designsystem.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.paperink.core.designsystem.R

/** Serif for headings and book titles. */
val PaperSerif = FontFamily(
    Font(R.font.newsreader_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.newsreader_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.newsreader_semibold, FontWeight.SemiBold, FontStyle.Normal),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic),
)

/** Sans for body copy and controls. */
val PaperSans = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.inter_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.inter_semibold, FontWeight.SemiBold, FontStyle.Normal),
)

/** Naskh for Arabic headings: a serif Arabic face that sits next to Newsreader. */
val PaperNaskh = FontFamily(
    Font(R.font.noto_naskh_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.noto_naskh_semibold, FontWeight.SemiBold, FontStyle.Normal),
)

/** Arabic sans for body copy and controls. */
val PaperArabicSans = FontFamily(
    Font(R.font.noto_sans_arabic_regular, FontWeight.Normal, FontStyle.Normal),
    Font(R.font.noto_sans_arabic_medium, FontWeight.Medium, FontStyle.Normal),
    Font(R.font.noto_sans_arabic_semibold, FontWeight.SemiBold, FontStyle.Normal),
)

/**
 * Arabic letterforms read smaller than Latin at the same point size and need
 * more leading, so the Arabic scale is set slightly larger.
 */
fun paperTypography(isArabic: Boolean): Typography {
    val serif = if (isArabic) PaperNaskh else PaperSerif
    val sans = if (isArabic) PaperArabicSans else PaperSans
    val bump = if (isArabic) 1.12f else 1f

    fun display(size: Int, line: Int, weight: FontWeight = FontWeight.Medium, spacing: Float = -0.4f) =
        TextStyle(
            fontFamily = serif,
            fontWeight = weight,
            fontSize = (size * bump).sp,
            lineHeight = (line * bump).sp,
            letterSpacing = spacing.sp,
        )

    fun body(size: Int, line: Int, weight: FontWeight = FontWeight.Normal, spacing: Float = 0f) =
        TextStyle(
            fontFamily = sans,
            fontWeight = weight,
            fontSize = (size * bump).sp,
            lineHeight = (line * bump).sp,
            letterSpacing = spacing.sp,
        )

    return Typography(
        displayLarge = display(44, 50),
        displayMedium = display(36, 42),
        displaySmall = display(30, 36),
        headlineLarge = display(28, 34),
        headlineMedium = display(24, 30),
        headlineSmall = display(21, 27),
        titleLarge = display(19, 25, FontWeight.Medium, -0.2f),
        titleMedium = body(17, 24, FontWeight.Medium),
        titleSmall = body(15, 21, FontWeight.Medium),
        bodyLarge = body(16, 26),
        bodyMedium = body(14, 22),
        bodySmall = body(13, 20),
        labelLarge = body(14, 18, FontWeight.Medium, 0.1f),
        labelMedium = body(12, 16, FontWeight.Medium, 0.2f),
        labelSmall = body(11, 14, FontWeight.SemiBold, 1.3f),
    )
}
