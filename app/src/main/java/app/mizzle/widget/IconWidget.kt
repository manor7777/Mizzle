package app.mizzle.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.size
import app.mizzle.MainActivity
import app.mizzle.data.Mood
import app.mizzle.ui.Accents
import app.mizzle.ui.Glyph
import app.mizzle.ui.glyphBitmap
import app.mizzle.ui.glyphForMood
import kotlin.math.min
import kotlin.math.roundToInt

/** A 1x1 widget that looks like an app icon but shows the weather and temperature where you are. */
class IconWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val d = context.widgetData(WidgetConfig.HOME)
        val glyph = d?.let { glyphForMood(it.mood, app.mizzle.data.Current(it.tempC, it.feelsC, it.code, 0.0, it.gustMph, 0, it.isDay)) } ?: Glyph.PARTLY_DAY
        val pic = iconBitmap(glyph, d?.let { "${it.tempC.roundToInt()}°" } ?: "–", d?.mood ?: Mood.MEH, d?.isDay ?: true)
        val label = d?.let { "Mizzle: ${it.tempC.roundToInt()}° in ${it.place}" } ?: "Mizzle"
        provideContent {
            val s = LocalSize.current
            Box(GlanceModifier.fillMaxSize().clickable(actionStartActivity<MainActivity>()), contentAlignment = Alignment.Center) {
                // About the size of the icons around it at 1x1, and bigger if it's stretched.
                val side = min(s.width.value, s.height.value).let { if (it <= 76f) min(it, 60f) else it - 16f }
                Image(ImageProvider(pic), contentDescription = label, modifier = GlanceModifier.size(side.dp))
            }
        }
    }
}

class IconWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = IconWidget()
}

internal fun iconBitmap(glyph: Glyph, temp: String, mood: Mood, day: Boolean): Bitmap {
    val px = 256
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val c = Canvas(bmp)
    fun mix(a: Color, b: Color, t: Float) = Color(a.red + (b.red - a.red) * t, a.green + (b.green - a.green) * t, a.blue + (b.blue - a.blue) * t)
    val ink = Color(0xFF101828)
    val base = Accents.forMood(mood)
    // Darkened towards the bottom so white text stays readable on the paler accents.
    val top = mix(base, ink, if (day) 0.12f else 0.45f)
    val bottom = mix(base, ink, if (day) 0.5f else 0.8f)
    c.drawRoundRect(0f, 0f, px.toFloat(), px.toFloat(), 72f, 72f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        shader = LinearGradient(0f, 0f, 0f, px.toFloat(), top.toArgb(), bottom.toArgb(), Shader.TileMode.CLAMP)
    })
    c.drawBitmap(glyphBitmap(glyph, Color.White, Color.Transparent, 150), 53f, 14f, null)
    c.drawText(temp, px / 2f + 8f, 224f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.WHITE; textSize = 78f; textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    })
    return bmp
}
