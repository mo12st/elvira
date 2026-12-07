package com.paperink.core.designsystem.component

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.paperink.core.designsystem.R
import com.paperink.core.model.BookFormat
import com.paperink.core.model.ReadingStatus
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
fun statusLabel(status: ReadingStatus): String = stringResource(
    when (status) {
        ReadingStatus.WANT_TO_READ -> R.string.status_want_to_read
        ReadingStatus.READING -> R.string.status_reading
        ReadingStatus.FINISHED -> R.string.status_finished
        ReadingStatus.ON_HOLD -> R.string.status_on_hold
        ReadingStatus.DROPPED -> R.string.status_dropped
    },
)

fun statusTone(status: ReadingStatus): StatusTone = when (status) {
    ReadingStatus.READING -> StatusTone.ACCENT
    ReadingStatus.FINISHED -> StatusTone.DONE
    else -> StatusTone.NEUTRAL
}

@Composable
fun formatLabel(format: BookFormat?): String? = when (format) {
    null -> null
    BookFormat.EPUB -> stringResource(R.string.format_epub)
    BookFormat.PDF -> stringResource(R.string.format_pdf)
    BookFormat.TXT -> stringResource(R.string.format_txt)
    BookFormat.PRINT -> stringResource(R.string.format_print)
    BookFormat.OTHER -> stringResource(R.string.format_other)
}

@Composable
fun bookCountLabel(count: Int): String = pluralStringResource(R.plurals.book_count, count, count)

@Composable
fun collectionCountLabel(count: Int): String = pluralStringResource(R.plurals.collection_count, count, count)

fun currentLocale(): Locale = Locale.getDefault()

/** Parses a #RRGGBB or #AARRGGBB string, falling back to [fallback] when it is not valid. */
fun parseHexColor(hex: String, fallback: androidx.compose.ui.graphics.Color): androidx.compose.ui.graphics.Color {
    val cleaned = hex.removePrefix("#")
    return try {
        val value = cleaned.toLong(16)
        if (cleaned.length == 6) androidx.compose.ui.graphics.Color(0xFF000000L or value) else androidx.compose.ui.graphics.Color(value)
    } catch (_: NumberFormatException) {
        fallback
    }
}

fun formatDate(epochMillis: Long, locale: Locale, pattern: String = "d MMM yyyy"): String =
    Instant.ofEpochMilli(epochMillis)
        .atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(pattern, locale))

@Composable
fun rememberFormattedDate(epochMillis: Long, pattern: String = "d MMM yyyy"): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(epochMillis, pattern, locale) { formatDate(epochMillis, locale, pattern) }
}
