package com.paperink.core.designsystem.component

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.paperink.core.designsystem.theme.PaperTheme
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier, color: Color = PaperTheme.palette.inkMuted) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = color,
        modifier = modifier,
    )
}

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = PaperTheme.palette
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = palette.ink,
            modifier = Modifier.weight(1f),
        )
        if (actionLabel != null && onAction != null) {
            Text(
                text = actionLabel,
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onAction)
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            )
        }
    }
}

enum class PaperButtonStyle { PRIMARY, OUTLINE, GHOST }

@Composable
fun PaperButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PaperButtonStyle = PaperButtonStyle.PRIMARY,
    enabled: Boolean = true,
    leading: (@Composable () -> Unit)? = null,
) {
    val palette = PaperTheme.palette
    val shape = RoundedCornerShape(12.dp)
    val background = when (style) {
        PaperButtonStyle.PRIMARY -> palette.accent
        PaperButtonStyle.OUTLINE -> Color.Transparent
        PaperButtonStyle.GHOST -> Color.Transparent
    }
    val content = when (style) {
        PaperButtonStyle.PRIMARY -> palette.background
        PaperButtonStyle.OUTLINE -> palette.ink
        PaperButtonStyle.GHOST -> palette.accent
    }
    val alpha = if (enabled) 1f else 0.4f
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(background.copy(alpha = background.alpha * alpha))
            .then(
                if (style == PaperButtonStyle.OUTLINE) {
                    Modifier.border(1.dp, palette.ink.copy(alpha = 0.22f * alpha), shape)
                } else {
                    Modifier
                },
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (leading != null) leading()
            Text(
                text = text,
                style = MaterialTheme.typography.labelLarge,
                color = content.copy(alpha = alpha),
            )
        }
    }
}

@Composable
fun PaperIconButton(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    icon: @Composable () -> Unit,
) {
    Box(
        modifier = modifier
            .size(40.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        icon()
    }
}

@Composable
fun PaperChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = PaperTheme.palette
    val shape = RoundedCornerShape(50)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (selected) palette.ink else Color.Transparent)
            .then(if (selected) Modifier else Modifier.border(1.dp, palette.hairline, shape))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.background else palette.inkMuted,
        )
    }
}

enum class StatusTone { ACCENT, NEUTRAL, DONE }

@Composable
fun StatusPill(label: String, tone: StatusTone, modifier: Modifier = Modifier) {
    val palette = PaperTheme.palette
    val dot = when (tone) {
        StatusTone.ACCENT -> palette.accent
        StatusTone.NEUTRAL -> palette.inkMuted
        StatusTone.DONE -> palette.ink
    }
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(palette.surface.copy(alpha = if (palette.isDark) 0.7f else 0.55f))
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(5.dp).clip(CircleShape).background(dot))
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.ink)
    }
}

@Composable
fun PaperDivider(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(1.dp).background(PaperTheme.palette.hairline))
}

@Composable
fun PaperTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Next,
) {
    val palette = PaperTheme.palette
    Column(modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = palette.inkMuted)
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            minLines = minLines,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.ink),
            cursorBrush = SolidColor(palette.accent),
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType, imeAction = imeAction),
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 10.dp),
            decorationBox = { innerTextField ->
                Box {
                    if (value.isEmpty() && placeholder != null) {
                        Text(
                            text = placeholder,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.inkMuted.copy(alpha = 0.65f),
                        )
                    }
                    innerTextField()
                }
            },
        )
        Box(Modifier.fillMaxWidth().height(1.dp).background(palette.hairline))
    }
}

/**
 * Half-star rating from 0.5 to 5. Interactive when [onRate] is set.
 */
@Composable
fun RatingStars(
    rating: Float?,
    modifier: Modifier = Modifier,
    starSize: Dp = 20.dp,
    spacing: Dp = 3.dp,
    onRate: ((Float) -> Unit)? = null,
) {
    val palette = PaperTheme.palette
    val value = rating ?: 0f
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(spacing)) {
        for (index in 1..5) {
            val fraction = (value - (index - 1)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(starSize)
                    .then(if (onRate != null) Modifier.clickable { onRate(index.toFloat()) } else Modifier),
                contentAlignment = Alignment.Center,
            ) {
                StarGlyph(
                    fraction = fraction,
                    fill = palette.accent,
                    empty = palette.inkMuted.copy(alpha = 0.35f),
                )
            }
        }
    }
}

@Composable
private fun StarGlyph(fraction: Float, fill: Color, empty: Color) {
    Canvas(Modifier.size(20.dp)) {
        val side = min(size.width, size.height)
        val outer = side / 2f
        val inner = outer * 0.44f
        val cx = size.width / 2f
        val cy = size.height / 2f
        val path = Path()
        for (i in 0 until 10) {
            val radius = if (i % 2 == 0) outer else inner
            val angle = (-PI / 2 + i * PI / 5).toFloat()
            val x = cx + radius * cos(angle)
            val y = cy + radius * sin(angle)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        drawPath(path, color = empty)
        if (fraction > 0f) {
            clipPath(path) {
                drawRect(color = fill, size = Size(size.width * fraction, size.height))
            }
        }
    }
}

/**
 * A book cover drawn from its title and author. Phase 1 has no cover images yet
 * (cover extraction arrives with the import work), so every cover is a
 * typographic plate in one of the palette's ink tones. Same input, same cover.
 */
@Composable
fun BookCover(
    title: String,
    author: String,
    modifier: Modifier = Modifier,
    width: Dp = 112.dp,
    radius: Dp = 3.dp,
    cover: ImageBitmap? = null,
) {
    val palette = PaperTheme.palette
    val tone = palette.coverTones[(title.hashCode() and 0x7FFFFFFF) % palette.coverTones.size]
    val shape = RoundedCornerShape(radius)
    val titleSize = (width.value * 0.125f).coerceIn(9f, 19f)
    // A cover's title has a narrow column to live in, and a single long word would otherwise be
    // split down the middle on the plate. The type shrinks until the longest word fits.
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val plateStyle = MaterialTheme.typography.titleMedium
    val fittedTitleSize = remember(title, width, plateStyle) {
        val longest = title.split(' ').maxByOrNull { it.length } ?: title
        val available = with(density) { (width * 0.77f).toPx() }.toInt()
        var size = titleSize
        repeat(16) {
            val measured = measurer.measure(
                text = AnnotatedString(longest),
                style = plateStyle.copy(fontSize = size.sp),
            ).size.width
            if (measured <= available || size <= 7f) return@repeat
            size -= 0.5f
        }
        size.coerceAtLeast(7f)
    }
    val minTitleSize = 9f
    // Below this the word would be broken rather than set, so the plate goes without it.
    Box(
        modifier = modifier
            .width(width)
            .height(width * 1.5f)
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(tone),
    ) {
        if (cover != null) {
            Image(
                bitmap = cover,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.width(width).height(width * 1.5f).fillMaxSize(),
            )
            Box(
                Modifier
                    .width(width * 0.055f)
                    .height(width * 1.5f)
                    .background(Color.Black.copy(alpha = 0.10f)),
            )
            Box(
                Modifier
                    .width(width)
                    .height(width * 1.5f)
                    .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
            )
            return@Box
        }
        Box(
            Modifier
                .width(width * 0.055f)
                .height(width * 1.5f)
                .background(Color.Black.copy(alpha = 0.14f)),
        )
        Box(
            Modifier
                .width(width)
                .height(width * 1.5f)
                .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
        )
        Column(
            modifier = Modifier
                .width(width)
                .height(width * 1.5f)
                .padding(
                    start = width * 0.13f,
                    end = width * 0.10f,
                    top = width * 0.13f,
                    bottom = width * 0.12f,
                ),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            // A cover this small cannot carry a title without breaking the word in half, so it
            // carries the plate and the author only. A 44dp thumbnail is a spine, not a cover.
            if (fittedTitleSize >= minTitleSize) {
                Text(
                    text = title,
                    style = plateStyle.copy(
                        fontSize = fittedTitleSize.sp,
                        lineHeight = (fittedTitleSize * 1.22f).sp,
                        fontWeight = FontWeight.Medium,
                    ),
                    color = Color(0xFFF4F0E8),
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = author.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = (width.value * 0.058f).coerceIn(6f, 9f).sp,
                    letterSpacing = 0.6.sp,
                ),
                color = Color(0xFFF4F0E8).copy(alpha = 0.72f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Loads a stored cover image for a book, downsampled: covers are shown small and a
 * full-size bitmap is megabytes each.
 */
@Composable
fun rememberCover(path: String?): ImageBitmap? = remember(path) {
    path?.let { decodeCoverFile(it) }
}

fun decodeCoverFile(path: String): ImageBitmap? = try {
    val file = File(path)
    if (!file.exists() || file.length() == 0L) {
        null
    } else {
        val options = BitmapFactory.Options().apply { inSampleSize = 2 }
        BitmapFactory.decodeFile(path, options)?.asImageBitmap()
    }
} catch (_: Throwable) {
    null
}

/** Same decoding from bytes, for covers that are not on disk yet. */
fun decodeCoverBytes(bytes: ByteArray): ImageBitmap? = try {
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
} catch (_: Throwable) {
    null
}

@Composable
fun EmptyState(
    eyebrow: String,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    primaryLabel: String? = null,
    onPrimary: (() -> Unit)? = null,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    note: String? = null,
) {
    val palette = PaperTheme.palette
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Eyebrow(eyebrow)
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = palette.ink,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 12.dp),
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.inkMuted,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 10.dp),
        )
        if (primaryLabel != null && onPrimary != null) {
            PaperButton(
                text = primaryLabel,
                onClick = onPrimary,
                modifier = Modifier.padding(top = 24.dp),
            )
        }
        if (secondaryLabel != null && onSecondary != null) {
            PaperButton(
                text = secondaryLabel,
                onClick = onSecondary,
                style = PaperButtonStyle.OUTLINE,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
        if (note != null) {
            Text(
                text = note,
                style = MaterialTheme.typography.bodySmall,
                color = palette.inkMuted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 18.dp),
            )
        }
    }
}
