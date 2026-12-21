package app.mizzle.widget

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import app.mizzle.data.attempt
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import app.mizzle.data.Keys
import app.mizzle.data.RainState
import app.mizzle.data.Settings
import app.mizzle.data.WeatherBundle
import app.mizzle.data.WeatherRepository
import app.mizzle.data.editPrefs
import app.mizzle.data.shuffleWords
import app.mizzle.work.AlertWorker
import java.util.concurrent.TimeUnit

object WidgetRefresher {
    suspend fun widgetIds(ctx: Context): List<Int> = attempt {
        val mgr = GlanceAppWidgetManager(ctx)
        mgr.getGlanceIds(MizzleWidget::class.java).map { mgr.getAppWidgetId(it) }
    }.getOrDefault(emptyList())

    /** Cache home weather for widgets set to "my location", and redraw everything unless the caller will. */
    suspend fun cacheHome(ctx: Context, b: WeatherBundle, s: Settings, redraw: Boolean = true) {
        val d = WidgetData.from(b, s.place ?: "Here")
        ctx.saveWidgetData(WidgetConfig.HOME, d)
        attempt { app.mizzle.work.LiveRain.update(ctx, d, s) }
        if (redraw) redraw(ctx)
    }

    /** Fetch weather for every saved place that a widget is showing. */
    suspend fun refreshPlaces(ctx: Context, s: Settings): List<WidgetData> {
        val places = widgetIds(ctx).mapNotNull { ctx.widgetConfig(it).place }.distinctBy { it.key }
        return coroutineScope {
            places.map { p ->
                async {
                    attempt { WeatherRepository.load(p.lat, p.lon, s.tomorrowKey) }.getOrNull()?.let { b ->
                        WidgetData.from(b, p.name).also { ctx.saveWidgetData(p.key, it) }
                    }
                }
            }.awaitAll().filterNotNull()
        }
    }

    suspend fun redraw(ctx: Context) {
        attempt { MizzleWidget().updateAll(ctx) }
        attempt { IconWidget().updateAll(ctx) }
    }

    /**
     * Refresh more often while rain is about to start or stop: every 3 minutes when it's within 20 minutes,
     * every 8 within 90 minutes, every 10 while it's raining. Otherwise the normal 15-minute job is enough.
     */
    fun scheduleSoon(ctx: Context, data: List<WidgetData>) {
        val now = System.currentTimeMillis()
        val delays = data.mapNotNull { d ->
            val ev = d.rainEventMillis
            when (d.rainState) {
                RainState.STARTING, RainState.STOPPING -> ev?.let {
                    val mins = (it - now) / 60_000L
                    when {
                        mins <= 20 -> 3L
                        mins <= 90 -> 8L
                        else -> null
                    }
                }
                RainState.RAINING -> 10L
                else -> null
            }
        }
        val wm = WorkManager.getInstance(ctx)
        val delay = delays.minOrNull()
        if (delay == null) {
            wm.cancelUniqueWork(SOON)
            return
        }
        val req = OneTimeWorkRequestBuilder<AlertWorker>()
            .setInitialDelay(delay, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        wm.enqueueUniqueWork(SOON, ExistingWorkPolicy.REPLACE, req)
    }

    fun refreshNow(ctx: Context) {
        // No network constraint: offline, the job still runs and clears the "Updating…" state.
        // Expedited, so Doze and app standby don't hold a tap back until the app is opened.
        val req = OneTimeWorkRequestBuilder<AlertWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork(NOW, ExistingWorkPolicy.REPLACE, req)
    }

    private const val SOON = "mizzle-soon"
    private const val NOW = "mizzle-now"
}

/** Kept for the app's existing calls: caches home weather for widgets. */
object WidgetUpdater {
    suspend fun update(ctx: Context, b: WeatherBundle, s: Settings) = WidgetRefresher.cacheHome(ctx, b, s)
}

/** Widget tap in "Refresh only" mode. */
class RefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        context.shuffleWords()
        context.editPrefs { it[Keys.WIDGET_REFRESH_SINCE] = System.currentTimeMillis() }
        WidgetRefresher.redraw(context)
        WidgetRefresher.refreshNow(context)
    }
}
