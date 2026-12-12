package app.mizzle.work

import android.content.Context
import androidx.datastore.preferences.core.stringPreferencesKey
import app.mizzle.data.editPrefs
import app.mizzle.data.prefs
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** The last few background checks (when, what triggered them, how they ended), shown in Settings to diagnose delays. */
object BgLog {
    private val KEY = stringPreferencesKey("bg_log")
    private const val MAX = 25
    private val hhmm = DateTimeFormatter.ofPattern("EEE HH:mm:ss")

    suspend fun add(ctx: Context, source: String, result: String) {
        runCatching {
            ctx.editPrefs {
                val old = it[KEY].orEmpty().lines().filter { l -> l.isNotBlank() }
                it[KEY] = (old + "${System.currentTimeMillis()}|$source|$result").takeLast(MAX).joinToString("\n")
            }
        }
    }

    /** Newest first, ready to show. */
    suspend fun read(ctx: Context): List<String> =
        ctx.prefs()[KEY].orEmpty().lines().filter { it.isNotBlank() }.reversed().mapNotNull { l ->
            val p = l.split('|')
            val t = p.getOrNull(0)?.toLongOrNull() ?: return@mapNotNull null
            "${hhmm.format(Instant.ofEpochMilli(t).atZone(ZoneId.systemDefault()))}  ${p.getOrElse(1) { "" }}: ${p.getOrElse(2) { "" }}"
        }
}
