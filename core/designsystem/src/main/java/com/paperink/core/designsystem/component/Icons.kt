package com.paperink.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * The app draws its own icons so the whole interface keeps one line weight and
 * the same rounded terminals as the type. 24dp grid, 1.8dp stroke.
 */

private fun strokeFor(w: Float, h: Float) = Stroke(
    width = minOf(w, h) * 0.075f,
    cap = StrokeCap.Round,
    join = StrokeJoin.Round,
)

@Composable
fun IconBack(tint: Color, size: Dp = 22.dp) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sx = if (rtl) -1f else 1f
        fun x(v: Float) = w / 2f + (v - w / 2f) * sx
        val p = Path().apply {
            moveTo(x(w * 0.62f), h * 0.18f)
            lineTo(x(w * 0.34f), h * 0.5f)
            lineTo(x(w * 0.62f), h * 0.82f)
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconSearch(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = minOf(w, h) * 0.30f
        drawCircle(
            color = tint,
            radius = r,
            center = Offset(w * 0.44f, h * 0.44f),
            style = strokeFor(w, h),
        )
        drawLine(
            color = tint,
            start = Offset(w * 0.65f, h * 0.65f),
            end = Offset(w * 0.83f, h * 0.83f),
            strokeWidth = minOf(w, h) * 0.075f,
            cap = StrokeCap.Round,
        )
    }
}

@Composable
fun IconClose(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        drawLine(tint, Offset(w * 0.25f, h * 0.25f), Offset(w * 0.75f, h * 0.75f), s.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.75f, h * 0.25f), Offset(w * 0.25f, h * 0.75f), s.width, StrokeCap.Round)
    }
}

@Composable
fun IconCheck(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.22f, h * 0.52f)
            lineTo(w * 0.42f, h * 0.72f)
            lineTo(w * 0.79f, h * 0.30f)
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconMore(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val r = minOf(w, h) * 0.075f
        listOf(0.26f, 0.5f, 0.74f).forEach { fx ->
            drawCircle(tint, radius = r, center = Offset(w * fx, h * 0.5f))
        }
    }
}

@Composable
fun IconPlus(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = minOf(w, h) * 0.075f
        drawLine(tint, Offset(w * 0.5f, h * 0.22f), Offset(w * 0.5f, h * 0.78f), sw, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.22f, h * 0.5f), Offset(w * 0.78f, h * 0.5f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconHeart(tint: Color, size: Dp = 22.dp, filled: Boolean) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.5f, h * 0.82f)
            cubicTo(w * 0.10f, h * 0.56f, w * 0.16f, h * 0.16f, w * 0.5f, h * 0.34f)
            cubicTo(w * 0.84f, h * 0.16f, w * 0.90f, h * 0.56f, w * 0.5f, h * 0.82f)
            close()
        }
        if (filled) drawPath(p, tint) else drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconSun(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val c = Offset(w * 0.5f, h * 0.5f)
        drawCircle(tint, radius = minOf(w, h) * 0.19f, center = c, style = strokeFor(w, h))
        val sw = minOf(w, h) * 0.07f
        for (i in 0 until 8) {
            val a = (i * Math.PI / 4).toFloat()
            val r1 = minOf(w, h) * 0.31f
            val r2 = minOf(w, h) * 0.42f
            drawLine(
                tint,
                Offset(c.x + r1 * kotlin.math.cos(a), c.y + r1 * kotlin.math.sin(a)),
                Offset(c.x + r2 * kotlin.math.cos(a), c.y + r2 * kotlin.math.sin(a)),
                sw,
                StrokeCap.Round,
            )
        }
    }
}

@Composable
fun IconMoon(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.62f, h * 0.16f)
            cubicTo(w * 0.28f, h * 0.24f, w * 0.24f, h * 0.74f, w * 0.62f, h * 0.84f)
            cubicTo(w * 0.38f, h * 0.66f, w * 0.38f, h * 0.34f, w * 0.62f, h * 0.16f)
            close()
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconGrid(tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val g = w * 0.10f
        val cell = (w - g * 3f) / 2f
        listOf(0f to 0f, 1f to 0f, 0f to 1f, 1f to 1f).forEach { (cx, cy) ->
            drawRect(
                tint,
                topLeft = Offset(g + cx * (cell + g), g + cy * (cell + g)),
                size = Size(cell, cell),
            )
        }
    }
}

@Composable
fun IconList(tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = h * 0.075f
        // Bullets and short lines, so this reads as a list and not as the page-of-text glyph it
        // sat next to in the reader's tool row: two tools he cannot tell apart are one tool.
        listOf(0.25f, 0.5f, 0.75f).forEach { fy ->
            drawCircle(tint, radius = sw * 0.8f, center = Offset(w * 0.18f, h * fy))
            drawLine(tint, Offset(w * 0.34f, h * fy), Offset(w * 0.84f, h * fy), sw, StrokeCap.Round)
        }
    }
}

@Composable
fun IconShelf(tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sw = h * 0.075f
        // three books standing on a shelf line
        drawRect(tint, topLeft = Offset(w * 0.14f, h * 0.26f), size = Size(w * 0.14f, h * 0.42f))
        drawRect(tint, topLeft = Offset(w * 0.34f, h * 0.18f), size = Size(w * 0.14f, h * 0.50f))
        drawRect(tint, topLeft = Offset(w * 0.54f, h * 0.32f), size = Size(w * 0.14f, h * 0.36f))
        drawLine(tint, Offset(w * 0.10f, h * 0.76f), Offset(w * 0.90f, h * 0.76f), sw, StrokeCap.Round)
    }
}

@Composable
fun IconHome(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.16f, h * 0.48f)
            lineTo(w * 0.5f, h * 0.18f)
            lineTo(w * 0.84f, h * 0.48f)
            moveTo(w * 0.26f, h * 0.44f)
            lineTo(w * 0.26f, h * 0.82f)
            lineTo(w * 0.74f, h * 0.82f)
            lineTo(w * 0.74f, h * 0.44f)
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconBooks(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        drawRoundRectBook(tint, Offset(w * 0.14f, h * 0.18f), Size(w * 0.28f, h * 0.64f), s.width)
        drawRoundRectBook(tint, Offset(w * 0.50f, h * 0.14f), Size(w * 0.28f, h * 0.68f), s.width)
    }
}

@Composable
fun IconPerson(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        drawCircle(
            color = tint,
            radius = w * 0.17f,
            center = Offset(w * 0.5f, h * 0.32f),
            style = Stroke(width = s.width),
        )
        drawArc(
            color = tint,
            startAngle = 200f,
            sweepAngle = 140f,
            useCenter = false,
            topLeft = Offset(w * 0.18f, h * 0.52f),
            size = Size(w * 0.64f, h * 0.46f),
            style = Stroke(width = s.width, cap = StrokeCap.Round),
        )
    }
}

@Composable
fun IconGear(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        val cx = w * 0.5f
        val cy = h * 0.5f
        drawCircle(color = tint, radius = w * 0.20f, center = Offset(cx, cy), style = Stroke(width = s.width))
        for (i in 0 until 8) {
            val angle = Math.toRadians((i * 45).toDouble())
            val r0 = w * 0.30f
            val r1 = w * 0.42f
            drawLine(
                color = tint,
                start = Offset(cx + (r0 * Math.cos(angle)).toFloat(), cy + (r0 * Math.sin(angle)).toFloat()),
                end = Offset(cx + (r1 * Math.cos(angle)).toFloat(), cy + (r1 * Math.sin(angle)).toFloat()),
                strokeWidth = s.width,
                cap = StrokeCap.Round,
            )
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawRoundRectBook(
    tint: Color,
    topLeft: Offset,
    size: Size,
    strokeWidth: Float,
) {
    drawRoundRect(
        color = tint,
        topLeft = topLeft,
        size = size,
        cornerRadius = androidx.compose.ui.geometry.CornerRadius(size.width * 0.18f),
        style = Stroke(width = strokeWidth),
    )
}

@Composable
fun IconLayers(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        val p1 = Path().apply {
            moveTo(w * 0.5f, h * 0.20f)
            lineTo(w * 0.86f, h * 0.40f)
            lineTo(w * 0.5f, h * 0.60f)
            lineTo(w * 0.14f, h * 0.40f)
            close()
        }
        val p2 = Path().apply {
            moveTo(w * 0.14f, h * 0.58f)
            lineTo(w * 0.5f, h * 0.78f)
            lineTo(w * 0.86f, h * 0.58f)
        }
        drawPath(p1, tint, style = s)
        drawPath(p2, tint, style = s)
    }
}

@Composable
fun IconChevronDown(tint: Color, size: Dp = 20.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.26f, h * 0.40f)
            lineTo(w * 0.5f, h * 0.64f)
            lineTo(w * 0.74f, h * 0.40f)
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconTrash(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        drawLine(tint, Offset(w * 0.18f, h * 0.28f), Offset(w * 0.82f, h * 0.28f), s.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.40f, h * 0.20f), Offset(w * 0.60f, h * 0.20f), s.width, StrokeCap.Round)
        val p = Path().apply {
            moveTo(w * 0.26f, h * 0.30f)
            lineTo(w * 0.31f, h * 0.82f)
            lineTo(w * 0.69f, h * 0.82f)
            lineTo(w * 0.74f, h * 0.30f)
        }
        drawPath(p, tint, style = s)
    }
}

@Composable
fun IconBookmark(tint: Color, size: Dp = 22.dp, filled: Boolean = false) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val p = Path().apply {
            moveTo(w * 0.28f, h * 0.18f)
            lineTo(w * 0.72f, h * 0.18f)
            lineTo(w * 0.72f, h * 0.84f)
            lineTo(w * 0.50f, h * 0.66f)
            lineTo(w * 0.28f, h * 0.84f)
            close()
        }
        if (filled) drawPath(p, tint) else drawPath(p, tint, style = strokeFor(w, h))
    }
}

@Composable
fun IconTranslate(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        // An A, and an arrow under it: letters going somewhere else.
        val a = Path().apply {
            moveTo(w * 0.20f, h * 0.62f)
            lineTo(w * 0.38f, h * 0.20f)
            lineTo(w * 0.56f, h * 0.62f)
        }
        drawPath(a, tint, style = s)
        drawLine(tint, Offset(w * 0.28f, h * 0.48f), Offset(w * 0.48f, h * 0.48f), s.width, StrokeCap.Round)
        drawLine(tint, Offset(w * 0.52f, h * 0.78f), Offset(w * 0.82f, h * 0.78f), s.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.70f, h * 0.66f)
            lineTo(w * 0.83f, h * 0.78f)
            lineTo(w * 0.70f, h * 0.90f)
        }
        drawPath(head, tint, style = s)
    }
}

/** A chevron pointing the way the reader goes: left in Arabic, right in English. */
@Composable
fun IconForward(tint: Color, size: Dp = 22.dp) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val sx = if (rtl) -1f else 1f
        fun x(v: Float) = w / 2f + (v - w / 2f) * sx
        val p = Path().apply {
            moveTo(x(w * 0.38f), h * 0.18f)
            lineTo(x(w * 0.66f), h * 0.5f)
            lineTo(x(w * 0.38f), h * 0.82f)
        }
        drawPath(p, tint, style = strokeFor(w, h))
    }
}

/** A page and the arrow that turns it: the screen's orientation. */
@Composable
fun IconRotate(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        val body = Path().apply {
            moveTo(w * 0.30f, h * 0.30f)
            lineTo(w * 0.70f, h * 0.22f)
            lineTo(w * 0.78f, h * 0.60f)
            lineTo(w * 0.38f, h * 0.68f)
            close()
        }
        drawPath(body, tint, style = s)
        drawLine(tint, Offset(w * 0.40f, h * 0.82f), Offset(w * 0.72f, h * 0.82f), s.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.60f, h * 0.72f)
            lineTo(w * 0.74f, h * 0.82f)
            lineTo(w * 0.60f, h * 0.92f)
        }
        drawPath(head, tint, style = s)
    }
}

/** Back to the mark he left: a bookmark with an arrow running into it. */
@Composable
fun IconToMark(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        val p = Path().apply {
            moveTo(w * 0.58f, h * 0.18f)
            lineTo(w * 0.88f, h * 0.18f)
            lineTo(w * 0.88f, h * 0.84f)
            lineTo(w * 0.73f, h * 0.70f)
            lineTo(w * 0.58f, h * 0.84f)
            close()
        }
        drawPath(p, tint, style = s)
        drawLine(tint, Offset(w * 0.12f, h * 0.50f), Offset(w * 0.46f, h * 0.50f), s.width, StrokeCap.Round)
        val head = Path().apply {
            moveTo(w * 0.34f, h * 0.38f)
            lineTo(w * 0.47f, h * 0.50f)
            lineTo(w * 0.34f, h * 0.62f)
        }
        drawPath(head, tint, style = s)
    }
}

/** A page of text: four lines of type, the last one short. The text view, as a glyph. */
@Composable
fun IconTextPage(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        val start = w * 0.22f
        listOf(0.30f, 0.45f, 0.60f, 0.75f).forEachIndexed { index, y ->
            val end = if (index == 3) w * 0.58f else w * 0.78f
            drawLine(tint, Offset(start, h * y), Offset(end, h * y), s.width, StrokeCap.Round)
        }
    }
}

/**
 * A pencil: the mark for writing something of his own.
 *
 * It is deliberately not the page glyph the text view uses. Two tools that look the same are two
 * tools he cannot tell apart.
 */
@Composable
fun IconNote(tint: Color, size: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val s = strokeFor(w, h)
        // The barrel.
        drawLine(
            color = tint,
            start = Offset(w * 0.34f, h * 0.68f),
            end = Offset(w * 0.76f, h * 0.26f),
            strokeWidth = s.width * 1.8f,
            cap = StrokeCap.Round,
        )
        // The nib, filled, so the end reads as a point rather than a cut line.
        val nib = Path().apply {
            moveTo(w * 0.20f, h * 0.82f)
            lineTo(w * 0.38f, h * 0.74f)
            lineTo(w * 0.26f, h * 0.62f)
            close()
        }
        drawPath(nib, tint)
    }
}

