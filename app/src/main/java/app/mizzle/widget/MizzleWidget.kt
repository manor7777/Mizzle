package app.mizzle.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import app.mizzle.MainActivity
import app.mizzle.data.Copy
import app.mizzle.data.Keys
import app.mizzle.data.Moods
import app.mizzle.data.Rain
import app.mizzle.data.Settings
import app.mizzle.data.WeatherBundle
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import app.mizzle.ui.Accents
import kotlin.math.roundToInt
import androidx.glance.color.ColorProvider as DayNight

class MizzleWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val p = context.prefs()
        val headline = Copy.plain(p[Keys.WIDGET_HEADLINE] ?: "Open Mizzle to load the weather.")
        val sub = Copy.plain(p[Keys.WIDGET_SUB].orEmpty())
        val temp = p[Keys.WIDGET_TEMP].orEmpty()
        val accent = Color(p[Keys.WIDGET_ACCENT]?.toInt() ?: 0xFF1E88FF.toInt())

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(DayNight(day = Color(0xFFF4F4F2), night = Color(0xFF111111)))
                    .padding(14.dp)
                    .clickable(actionStartActivity<MainActivity>()),
            ) {
                if (temp.isNotEmpty()) {
                    Text(temp, style = TextStyle(color = ColorProvider(accent), fontSize = 15.sp, fontWeight = FontWeight.Bold))
                    Spacer(GlanceModifier.height(4.dp))
                }
                Text(
                    headline,
                    style = TextStyle(
                        color = DayNight(day = Color.Black, night = Color.White),
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                    ),
                    maxLines = 3,
                )
                if (sub.isNotEmpty()) {
                    Spacer(GlanceModifier.height(4.dp))
                    Text(
                        sub,
                        style = TextStyle(color = DayNight(day = Color(0xFF777777), night = Color(0xFFAAAAAA)), fontSize = 12.sp),
                        maxLines = 2,
                    )
                }
            }
        }
    }
}

class MizzleWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MizzleWidget()
}

object WidgetUpdater {
    suspend fun update(ctx: Context, b: WeatherBundle, s: Settings) {
        val now = System.currentTimeMillis()
        val c = b.forecast.current
        val rain = Rain.summarise(b.nowcast, now)
        val mood = Moods.classify(c, rain)
        val line = Copy.pick(mood, s.sweary, rain?.minutes, c.tempC, c.gustMph, now)
        ctx.editPrefs {
            it[Keys.WIDGET_HEADLINE] = line.headline
            it[Keys.WIDGET_SUB] = line.sub
            it[Keys.WIDGET_TEMP] = "${c.tempC.roundToInt()}°" + (s.place?.let { p -> "  ·  $p" } ?: "")
            it[Keys.WIDGET_ACCENT] = Accents.forMood(mood).toArgb().toLong()
        }
        runCatching { MizzleWidget().updateAll(ctx) }
    }
}
