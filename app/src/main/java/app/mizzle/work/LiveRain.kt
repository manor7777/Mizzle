package app.mizzle.work

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.mizzle.MainActivity
import app.mizzle.R
import app.mizzle.data.Keys
import app.mizzle.data.RainState
import app.mizzle.data.Settings
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import app.mizzle.widget.WidgetData
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * One silent notification that counts down to rain starting or stopping where you are. The clock ticks by
 * itself; each weather check only corrects the time. Swiping it away hides it for that spell of rain.
 */
object LiveRain {
    private const val ID = 40
    private const val MIN = 60_000L

    /** How close the change must be: an hour before rain starts, two hours before it stops. */
    fun shouldShow(state: RainState?, eventAt: Long?, now: Long): Boolean {
        val left = (eventAt ?: return false) - now
        return when (state) {
            RainState.STARTING -> left in 1..60 * MIN
            RainState.STOPPING -> left in 1..120 * MIN
            else -> false
        }
    }

    /** [dismissed] is "STATE:millis"; the same kind of countdown stays away for two hours. */
    fun isDismissed(dismissed: String?, state: RainState, now: Long): Boolean {
        val (s, t) = dismissed?.split(":")?.takeIf { it.size == 2 } ?: return false
        return s == state.name && now - (t.toLongOrNull() ?: 0L) in 0 until 120 * MIN
    }

    @SuppressLint("MissingPermission")
    suspend fun update(ctx: Context, d: WidgetData, s: Settings, now: Long = System.currentTimeMillis()) {
        val state = d.rainState
        val at = d.rainEventMillis
        val fresh = now - d.updatedMillis < 30 * MIN
        if (!s.alerts || !s.liveRain || !fresh || state == null || at == null || !Notifier.canNotify(ctx) ||
            !shouldShow(state, at, now) || isDismissed(ctx.prefs()[Keys.LIVE_DISMISSED], state, now)
        ) {
            NotificationManagerCompat.from(ctx).cancel(ID)
            return
        }
        val time = Instant.ofEpochMilli(at).atOffset(ZoneOffset.ofTotalSeconds(d.utcOffsetSeconds)).format(DateTimeFormatter.ofPattern("HH:mm"))
        val what = if (d.rainSnow) "Snow" else "Rain"
        val strength = when { d.rainHeavy -> "Heavy"; d.rainLight -> "Light"; else -> "Moderate" }
        val starting = state == RainState.STARTING
        val title = if (starting) "$what starts about $time" else "$what stops about $time"
        val body = when {
            starting && s.sweary -> "$strength ${what.lowercase()} on its way. Move your arse."
            starting -> "$strength ${what.lowercase()} on its way."
            s.sweary -> "Hold your piss, it's nearly over."
            else -> "Hang on, it's nearly over."
        }
        val flags = PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        val open = PendingIntent.getActivity(
            ctx, ID, Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), flags,
        )
        val swiped = PendingIntent.getBroadcast(
            ctx, ID, Intent(ctx, LiveRainReceiver::class.java).putExtra(LiveRainReceiver.STATE, state.name).putExtra(LiveRainReceiver.AT, at), flags,
        )
        val n = NotificationCompat.Builder(ctx, Notifier.LIVE_CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mizzle)
            .setContentTitle(title)
            .setContentText(body)
            .setWhen(at)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setTimeoutAfter(at - now + MIN / 2)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(open)
            .setDeleteIntent(swiped)
            .setColor(0xFF1E88FF.toInt())
            .build()
        NotificationManagerCompat.from(ctx).notify(ID, n)
    }

    fun cancel(ctx: Context) = NotificationManagerCompat.from(ctx).cancel(ID)
}

/** Remembers that the countdown was swiped away. */
class LiveRainReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val state = intent.getStringExtra(STATE) ?: return
        val now = System.currentTimeMillis()
        // The countdown running out also lands here; that isn't a swipe.
        if (now >= intent.getLongExtra(AT, 0L)) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try { context.applicationContext.editPrefs { it[Keys.LIVE_DISMISSED] = "$state:$now" } } finally { pending?.finish() }
        }
    }

    companion object {
        const val STATE = "state"
        const val AT = "at"
    }
}
