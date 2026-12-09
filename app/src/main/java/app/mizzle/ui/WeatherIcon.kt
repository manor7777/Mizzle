package app.mizzle.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import android.graphics.Bitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import app.mizzle.data.Current
import app.mizzle.data.Mood
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

enum class Glyph { SUN, MOON, PARTLY_DAY, PARTLY_NIGHT, CLOUD, DRIZZLE, RAIN, SNOW, THUNDER, FOG }

fun glyphFor(code: Int, isDay: Boolean): Glyph = when {
    code == 0 -> if (isDay) Glyph.SUN else Glyph.MOON
    code in 1..2 -> if (isDay) Glyph.PARTLY_DAY else Glyph.PARTLY_NIGHT
    code == 45 || code == 48 -> Glyph.FOG
    code in 51..57 -> Glyph.DRIZZLE
    code in 61..67 || code in 80..82 -> Glyph.RAIN
    code in 71..77 || code in 85..86 -> Glyph.SNOW
    code >= 95 -> Glyph.THUNDER
    else -> Glyph.CLOUD
}

fun glyphForMood(m: Mood, c: Current): Glyph = when (m) {
    Mood.THUNDER -> Glyph.THUNDER
    Mood.SNOW_NOW, Mood.SNOW_SOON -> Glyph.SNOW
    Mood.RAIN_NOW, Mood.RAIN_SOON, Mood.RAIN_STOPPING -> Glyph.RAIN
    Mood.DRIZZLE -> Glyph.DRIZZLE
    Mood.FOG -> Glyph.FOG
    Mood.SCORCHING, Mood.HOT, Mood.LOVELY -> if (c.isDay) Glyph.SUN else Glyph.MOON
    Mood.GREY -> Glyph.CLOUD
    else -> glyphFor(c.code, c.isDay).let {
        // Not raining right now, so don't show a wet icon.
        if (it == Glyph.RAIN || it == Glyph.DRIZZLE || it == Glyph.SNOW || it == Glyph.THUNDER) Glyph.CLOUD else it
    }
}

/** Thin line-drawn weather icons. [background] is used to mask shapes behind the cloud. */
@Composable
fun WeatherIcon(glyph: Glyph, color: Color, background: Color, modifier: Modifier = Modifier) {
    Canvas(modifier) { drawGlyph(glyph, color, background) }
}

/** Renders a glyph to a bitmap, for home-screen widgets (which can't draw custom shapes). */
fun glyphBitmap(glyph: Glyph, color: Color, background: Color, px: Int): Bitmap {
    val img = ImageBitmap(px, px)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, androidx.compose.ui.graphics.Canvas(img), Size(px.toFloat(), px.toFloat())) {
        drawGlyph(glyph, color, background)
    }
    return img.asAndroidBitmap()
}

/** Thin line-drawn weather icons. [background] masks shapes behind the cloud (transparent clears them). */
fun DrawScope.drawGlyph(glyph: Glyph, color: Color, background: Color) {
    run {
        val w = size.minDimension
        val sw = w * 0.045f
        val stroke = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)

        fun sun(cx: Float, cy: Float, r: Float) {
            drawCircle(color, r, Offset(cx, cy), style = stroke)
            for (i in 0 until 8) {
                val a = (i * PI / 4).toFloat()
                drawLine(
                    color,
                    Offset(cx + cos(a) * r * 1.5f, cy + sin(a) * r * 1.5f),
                    Offset(cx + cos(a) * r * 2.1f, cy + sin(a) * r * 2.1f),
                    sw, StrokeCap.Round,
                )
            }
        }

        fun moon(cx: Float, cy: Float, r: Float) {
            val outer = Path().apply { addOval(Rect(Offset(cx, cy), r)) }
            val bite = Path().apply { addOval(Rect(Offset(cx + r * 0.55f, cy - r * 0.45f), r * 0.9f)) }
            val crescent = Path.combine(PathOperation.Difference, outer, bite)
            drawPath(crescent, color, style = stroke)
        }

        fun cloud(dy: Float) {
            fun oval(x: Float, y: Float, r: Float) = Path().apply { addOval(Rect(Offset(x * w, (y + dy) * w), r * w)) }
            var p = Path.combine(PathOperation.Union, oval(0.33f, 0.55f, 0.14f), oval(0.52f, 0.44f, 0.2f))
            p = Path.combine(PathOperation.Union, p, oval(0.70f, 0.55f, 0.14f))
            val base = Path().apply { addRect(Rect(0.33f * w, (0.5f + dy) * w, 0.70f * w, (0.69f + dy) * w)) }
            p = Path.combine(PathOperation.Union, p, base)
            if (background.alpha == 0f) drawPath(p, Color.Black, blendMode = BlendMode.Clear) else drawPath(p, background)
            drawPath(p, color, style = stroke)
        }

        fun slant(x: Float, y0: Float, y1: Float) =
            drawLine(color, Offset(x * w, y0 * w), Offset((x - 0.04f) * w, y1 * w), sw, StrokeCap.Round)

        when (glyph) {
            Glyph.SUN -> sun(w / 2, w / 2, w * 0.17f)
            Glyph.MOON -> moon(w / 2, w / 2, w * 0.28f)
            Glyph.PARTLY_DAY -> { sun(w * 0.36f, w * 0.34f, w * 0.11f); cloud(0.08f) }
            Glyph.PARTLY_NIGHT -> { moon(w * 0.38f, w * 0.34f, w * 0.15f); cloud(0.08f) }
            Glyph.CLOUD -> cloud(0f)
            Glyph.RAIN -> {
                cloud(-0.1f)
                listOf(0.40f, 0.53f, 0.66f).forEach { slant(it, 0.68f, 0.84f) }
            }
            Glyph.DRIZZLE -> {
                cloud(-0.1f)
                listOf(0.40f, 0.53f, 0.66f).forEach { slant(it, 0.68f, 0.72f); slant(it - 0.03f, 0.80f, 0.84f) }
            }
            Glyph.SNOW -> {
                cloud(-0.1f)
                listOf(0.38f to 0.72f, 0.52f to 0.70f, 0.66f to 0.72f, 0.45f to 0.84f, 0.59f to 0.84f).forEach { (x, y) ->
                    drawCircle(color, sw * 0.9f, Offset(x * w, y * w))
                }
            }
            Glyph.THUNDER -> {
                cloud(-0.1f)
                val bolt = Path().apply {
                    moveTo(0.56f * w, 0.62f * w); lineTo(0.46f * w, 0.76f * w)
                    lineTo(0.56f * w, 0.76f * w); lineTo(0.47f * w, 0.90f * w)
                }
                drawPath(bolt, color, style = stroke)
            }
            Glyph.FOG -> fog(color, w, sw)
        }
    }
}

private fun DrawScope.fog(color: Color, w: Float, sw: Float) {
    listOf(0.36f to (0.2f to 0.8f), 0.48f to (0.28f to 0.72f), 0.60f to (0.2f to 0.8f), 0.72f to (0.3f to 0.7f)).forEach { (y, xs) ->
        drawLine(color, Offset(xs.first * w, y * w), Offset(xs.second * w, y * w), sw, StrokeCap.Round)
    }
}
