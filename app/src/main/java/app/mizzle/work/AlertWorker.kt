package app.mizzle.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import app.mizzle.data.Keys
import app.mizzle.data.Locator
import app.mizzle.data.WeatherRepository
import app.mizzle.data.alertConfig
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import app.mizzle.data.settings
import app.mizzle.widget.WidgetConfig
import app.mizzle.widget.WidgetData
import app.mizzle.widget.WidgetRefresher
import app.mizzle.widget.widgetData
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import app.mizzle.data.attempt
import java.util.concurrent.TimeUnit

/**
 * Runs about every 15 minutes (and more often while rain is due): refreshes widgets and sends alerts.
 * Also runs on demand when a widget is tapped in "refresh only" mode.
 *
 * Both the periodic job and the Doze alarm ([Alarms]) start it. Those two are marked [KEY_BACKGROUND] and
 * skip the run if the weather was checked in the last [MIN_GAP_MS], so the check happens about every
 * 15 minutes rather than twice as often. Taps and the "rain is due" jobs always run.
 */
class AlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result =
        if (check(applicationContext, inputData.getBoolean(KEY_BACKGROUND, false), runAttemptCount,
                if (inputData.getBoolean(KEY_BACKGROUND, false)) "job" else "tap/soon")) Result.success()
        else Result.retry()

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

    companion object {
        /**
         * One weather check: refresh widgets and send alerts. Returns false if it should be retried.
         * Shared by the worker and by the alarm receiver, which runs it directly because an alarm gives the
         * app a short window to use the network even in Doze, and a queued job may not get one.
         */
        suspend fun check(ctx: Context, background: Boolean, runAttemptCount: Int = 0, source: String = "job"): Boolean = lock.withLock {
            if (background &&
                !shouldRun(ctx.prefs()[Keys.LAST_CHECK], System.currentTimeMillis())
            ) {
                BgLog.add(ctx, source, "skipped, checked recently")
                return@withLock true
            }
            var outcome = "unfinished"
            // True when the network failed and the weather came from an old cache: not a real check.
            var stale = false
            try {
                val s = ctx.settings()
                val loc = Locator.lastKnown(ctx)
                val lat = loc?.latitude ?: s.lat
                val lon = loc?.longitude ?: s.lon
                val fresh = ArrayList<WidgetData>()
                // No location yet counts as a completed check: there is nothing to load.
                var loaded = lat == null || lon == null

                if (lat != null && lon != null) {
                    val bundle = attempt { WeatherRepository.load(lat, lon, s.tomorrowKey) }.getOrNull()
                    if (bundle != null) {
                        loaded = true
                        val age = (System.currentTimeMillis() - bundle.fetchedAtMillis) / 60_000L
                        stale = age >= 3
                        outcome = if (!stale) "ok, fresh data" else "NO NETWORK, data is ${age} min old (${bundle.lastError ?: "no error recorded"})" + if (runAttemptCount < 2) ", retrying" else ""
                        WidgetRefresher.cacheHome(ctx, bundle, s, redraw = false)
                        ctx.widgetData(WidgetConfig.HOME)?.let { fresh += it }
                        if (s.alerts && System.currentTimeMillis() - bundle.fetchedAtMillis < 30 * 60_000L) Alerts.evaluate(ctx, bundle, s, ctx.alertConfig())
                    } else if (runAttemptCount < 2) {
                        outcome = "failed, will retry"
                        return@withLock false
                    } else {
                        outcome = "failed (no data, no cache)"
                    }
                }
                fresh += WidgetRefresher.refreshPlaces(ctx, s)
                WidgetRefresher.scheduleSoon(ctx, fresh)
                // An old-cache answer doesn't count as a check, so the next trigger isn't skipped and a retry can run.
                if (loaded && !stale) ctx.editPrefs { it[Keys.LAST_CHECK] = System.currentTimeMillis() }
                return@withLock !(stale && runAttemptCount < 2)
            } finally {
                withContext(NonCancellable) { BgLog.add(ctx, source, outcome) }
                // Still runs if the alarm receiver gives up on us part-way.
                withContext(NonCancellable) {
                    ctx.editPrefs { it.remove(Keys.WIDGET_REFRESH_SINCE) }
                    // The only redraw of the run: picks up new home and place data and clears "Updating…".
                    WidgetRefresher.redraw(ctx)
                }
            }
        }

        /** The periodic, "soon" and "tap" jobs share alert history, so they must not overlap. */
        private val lock = Mutex()

        /** Input flag for the periodic job and the alarm: skip if the weather was checked recently. */
        const val KEY_BACKGROUND = "background"

        /** Less than the 15-minute interval, so a slightly early run of either trigger still goes ahead. */
        const val MIN_GAP_MS = 10 * 60_000L

        /** Whether a background run should go ahead, given when the last one finished. */
        fun shouldRun(lastCheck: Long?, now: Long): Boolean =
            lastCheck == null || now - lastCheck !in 0 until MIN_GAP_MS

        val backgroundInput get() = workDataOf(KEY_BACKGROUND to true)

        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES)
                .setInputData(backgroundInput)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("mizzle-alerts", ExistingPeriodicWorkPolicy.UPDATE, req)
        }
    }
}
