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
        runCatching {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delayMs, pending(ctx)!!)
        }
    }

    fun checkNow(ctx: Context) {
        val req = OneTimeWorkRequestBuilder<AlertWorker>()
            .setInputData(AlertWorker.backgroundInput)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(ctx).enqueueUniqueWork("mizzle-alarm", ExistingWorkPolicy.KEEP, req)
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Re-arm first, so one failure never ends the chain.
        Alarms.schedule(context)
        if (intent.action == Alarms.ACTION) Alarms.checkNow(context)
    }
}
