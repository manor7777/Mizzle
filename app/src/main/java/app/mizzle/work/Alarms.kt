package app.mizzle.work

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * WorkManager's periodic job is deferred while the phone is dozing, which is why alerts used to arrive
 * only when you woke it. An alarm that is allowed to fire in Doze wakes Mizzle every ~15 minutes
 * and kicks off the same check as an expedited job.
 */
object Alarms {
    private const val INTERVAL_MS = 15 * 60_000L
    const val ACTION = "app.mizzle.CHECK"

    private fun pending(ctx: Context, flags: Int = PendingIntent.FLAG_UPDATE_CURRENT): PendingIntent? =
        PendingIntent.getBroadcast(
            ctx, 4242, Intent(ctx, AlarmReceiver::class.java).setAction(ACTION),
            PendingIntent.FLAG_IMMUTABLE or flags,
        )

    /**
     * Called on every app start: arms the alarm only if none is pending. Re-arming each time would push
     * the next check another 15 minutes out, and frequent app starts could stop it ever firing.
     */
    fun ensureScheduled(ctx: Context) {
        if (pending(ctx, PendingIntent.FLAG_NO_CREATE) == null) schedule(ctx)
    }

    fun schedule(ctx: Context, delayMs: Long = INTERVAL_MS) {
        val am = ctx.getSystemService(AlarmManager::class.java) ?: return
        val at = System.currentTimeMillis() + delayMs
        runCatching {
            // Exact alarms are on time even in Doze; they need the "Alarms & reminders" permission on Android 12+.
            if (canUseExact(ctx)) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx)!!)
            else am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending(ctx)!!)
        }
    }

    fun canUseExact(ctx: Context): Boolean =
        android.os.Build.VERSION.SDK_INT < 31 || ctx.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true

    fun checkNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<AlertWorker>()
            .setInputData(AlertWorker.backgroundInput)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("mizzle-alarm", ExistingWorkPolicy.KEEP, req)
    }
}

/** How long the receiver may work before handing over; broadcasts are cut off at about 10 seconds. */
private const val RECEIVER_BUDGET_MS = 8_000L

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Re-arm first, so one failure never ends the chain.
        Alarms.schedule(context)
        val app = context.applicationContext
        val isCheck = intent.action == Alarms.ACTION
        // goAsync() can only be called once per broadcast: a second call returns null.
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                BgLog.add(app, "alarm", if (isCheck) "fired" else "re-armed (${intent.action?.substringAfterLast('.')})")
                if (isCheck) {
                    // Run the check right here: the alarm briefly lets the app use the network even in Doze.
                    // If it doesn't finish in time, hand over to an expedited job.
                    val done = withTimeoutOrNull(RECEIVER_BUDGET_MS) { AlertWorker.check(app, background = true, source = "alarm") }
                    if (done != true) Alarms.checkNow(app)
                }
            } catch (_: Throwable) {
                if (isCheck) Alarms.checkNow(app)
            } finally {
                pending?.finish()
            }
        }
    }
}
