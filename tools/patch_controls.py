import re

p = 'core/designsystem/src/main/java/com/paperink/core/designsystem/component/Controls.kt'
s = open(p, encoding='utf-8').read()

if 'rememberCover' not in s:
    s = s.replace("import androidx.compose.foundation.Canvas",
                  "import android.graphics.BitmapFactory\nimport androidx.compose.foundation.Canvas")
    s = s.replace("import androidx.compose.foundation.layout.size",
                  "import androidx.compose.foundation.Image\nimport androidx.compose.foundation.layout.fillMaxSize\nimport androidx.compose.foundation.layout.size")
    s = s.replace("import androidx.compose.runtime.Composable",
                  "import androidx.compose.runtime.Composable\nimport androidx.compose.runtime.remember")
    s = s.replace("import androidx.compose.ui.graphics.Color",
                  "import androidx.compose.ui.graphics.Color\nimport androidx.compose.ui.graphics.ImageBitmap\nimport androidx.compose.ui.graphics.asImageBitmap")
    s = s.replace("import androidx.compose.ui.text.font.FontWeight",
                  "import androidx.compose.ui.layout.ContentScale\nimport androidx.compose.ui.text.font.FontWeight")
    s = s.replace("import com.paperink.core.designsystem.theme.PaperTheme",
                  "import com.paperink.core.designsystem.theme.PaperTheme\nimport java.io.File")

    old_head = """fun BookCover(
    title: String,
    author: String,
    modifier: Modifier = Modifier,
    width: Dp = 112.dp,
    radius: Dp = 3.dp,
) {
    val palette = PaperTheme.palette
    val tone = palette.coverTones[(title.hashCode() and 0x7FFFFFFF) % palette.coverTones.size]
    val shape = RoundedCornerShape(radius)
    val titleSize = (width.value * 0.125f).coerceIn(9f, 19f)
    Box(
        modifier = modifier
            .width(width)
            .height(width * 1.5f)
            .shadow(6.dp, shape, clip = false)
            .clip(shape)
            .background(tone),
    ) {
"""
    new_head = """fun BookCover(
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
"""
    assert old_head in s
    s = s.replace(old_head, new_head)

    helpers = """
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
"""
    end_marker = """                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
"""
    idx = s.index(new_head)
    end_idx = s.index(end_marker, idx) + len(end_marker)
    s = s[:end_idx] + helpers + s[end_idx:]

open(p, 'w', encoding='utf-8').write(s)
print('controls updated')
