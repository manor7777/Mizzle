package app.mizzle.work

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.mizzle.data.Locator
import app.mizzle.data.WeatherRepository
import app.mizzle.data.alertConfig
import app.mizzle.data.settings
import app.mizzle.widget.WidgetUpdater
import java.util.concurrent.TimeUnit

/** Runs about every 15 minutes: refreshes the widget and sends any alerts. */
class AlertWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        val s = ctx.settings()
        val loc = Locator.lastKnown(ctx)
        val lat = loc?.latitude ?: s.lat ?: return Result.success()
        val lon = loc?.longitude ?: s.lon ?: return Result.success()
        val bundle = runCatching { WeatherRepository.load(lat, lon, s.tomorrowKey) }
            .getOrElse { return if (runAttemptCount < 2) Result.retry() else Result.success() }
        WidgetUpdater.update(ctx, bundle, s)
        if (s.alerts) Alerts.evaluate(ctx, bundle, s, ctx.alertConfig())
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<AlertWorker>(15, TimeUnit.MINUTES)
                .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build()
            WorkManager.getInstance(ctx)
                .enqueueUniquePeriodicWork("mizzle-alerts", ExistingPeriodicWorkPolicy.KEEP, req)
        }
    }
}
