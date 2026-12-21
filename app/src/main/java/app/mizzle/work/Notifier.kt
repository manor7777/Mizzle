package app.mizzle.work

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.mizzle.MainActivity
import app.mizzle.R
import app.mizzle.data.Copy
import app.mizzle.data.Line

object Notifier {
    private const val CHANNEL = "weather_alerts"
    const val SYNC_CHANNEL = "weather_sync"
    const val LIVE_CHANNEL = "rain_countdown"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        val ch = NotificationChannel(CHANNEL, "Weather alerts", NotificationManager.IMPORTANCE_DEFAULT).apply {
            description = "Rain, snow, heat, frost, wind and Met Office warnings"
        }
        nm.createNotificationChannel(ch)
        nm.createNotificationChannel(NotificationChannel(SYNC_CHANNEL, "Background checks", NotificationManager.IMPORTANCE_MIN))
        nm.createNotificationChannel(
            NotificationChannel(LIVE_CHANNEL, "Rain countdown", NotificationManager.IMPORTANCE_LOW).apply {
                description = "A silent countdown to rain starting or stopping"
                setShowBadge(false)
            },
        )
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun show(ctx: Context, id: Int, line: Line) {
        if (!canNotify(ctx)) return
        val intent = Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pi = PendingIntent.getActivity(ctx, id, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val title = Copy.plain(line.headline)
        val body = Copy.plain(line.sub)
        val n = NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_mizzle)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .setColor(0xFF1E88FF.toInt())
            .build()
        NotificationManagerCompat.from(ctx).notify(id, n)
    }
}
