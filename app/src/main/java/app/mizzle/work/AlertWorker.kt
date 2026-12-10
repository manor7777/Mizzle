package app.mizzle.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.mizzle.data.Keys
import app.mizzle.data.Locator
import app.mizzle.data.WeatherRepository
import app.mizzle.data.alertConfig
import app.mizzle.data.editPrefs
import app.mizzle.data.settings
import app.mizzle.widget.WidgetConfig
import app.mizzle.widget.WidgetData
import app.mizzle.widget.WidgetRefresher
import app.mizzle.widget.widgetData
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.mizzle.data.attempt
import java.util.concurrent.TimeUnit

/**
 * Runs about every 15 minutes (and more often while rain is due): refreshes widgets and sends alerts.
 * Also runs on demand when a widget is tapped in "refresh only" mode.
 */
class AlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = lock.withLock { run() }

    /** Needed for expedited work on Android 11 and older. */
    override suspend fun getForegroundInfo(): androidx.work.ForegroundInfo {
        val ctx = applicationContext
        Notifier.ensureChannel(ctx)
        val n = androidx.core.app.NotificationCompat.Builder(ctx, Notifier.SYNC_CHANNEL)
            .setSmallIcon(app.mizzle.R.drawable.ic_stat_mizzle)
            .setContentTitle("Checking the weather")
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .build()
        return androidx.work.ForegroundInfo(7, n)
    }

    private suspend fun run(): Result {
        val ctx = applicationContext
        try {
            val s = ctx.settings()
            val loc = Locator.lastKnown(ctx)
            val lat = loc?.latitude ?: s.lat
            val lon = loc?.longitude ?: s.lon
            val fresh = ArrayList<WidgetData>()

            if (lat != null && lon != null) {
                val bundle = attempt { WeatherRepository.load(lat, lon, s.tomorrowKey) }.getOrNull()
                if (bundle != null) {
                    WidgetRefresher.cacheHome(ctx, bundle, s)
                    ctx.widgetData(WidgetConfig.HOME)?.let { fresh += it }
                    if (s.alerts && System.currentTimeMillis() - bundle.fetchedAtMillis < 30 * 60_000L) Alerts.evaluate(ctx, bundle, s, ctx.alertConfig())
                } else if (runAttemptCount < 2) {
                    return Result.retry()
                }
            }
            fresh += WidgetRefresher.refreshPlaces(ctx, s)
            WidgetRefresher.scheduleSoon(ctx, fresh)
            return Result.success()
        } finally {
            ctx.editPrefs { it[Keys.WIDGET_REFRESHING] = false }
            WidgetRefresher.redraw(ctx)
        }
    }

    companion object {
        /** The periodic, "soon" and "tap" jobs share alert history, so they must not overlap. */
        private val lock = Mutex()

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("mizzle-alerts", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
