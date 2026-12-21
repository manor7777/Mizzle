package app.mizzle.data

import android.content.Context
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey

/** What shapes the headline besides the weather: manual reshuffles, favourites and banned sayings. */
data class Words(
    /** Goes up by one each time the words are refreshed by hand, dealing the next card from every deck. */
    val shuffle: Long = 0,
    /** Entries made by [loveKey]. */
    val loved: Set<String> = emptySet(),
    /** Whole headlines, openers or endings (with their *accent* marks) that must not be shown. */
    val banned: Set<String> = emptySet(),
) {
    fun isLoved(mood: Mood, sweary: Boolean, line: Line) = loveKey(mood, sweary, line) in loved

    /** Favourites that fit this weather and politeness level. */
    fun favourites(mood: Mood, sweary: Boolean): List<Line> {
        val prefix = "${mood.name}|${if (sweary) 1 else 0}|"
        return loved.filter { it.startsWith(prefix) }.sorted().mapNotNull { e ->
            val bits = e.removePrefix(prefix).split("|")
            if (bits.size == 2) Line(bits[0], bits[1]) else null
        }.filter { it.headline !in banned }
    }

    companion object {
        /** "MOOD|sweary|headline|small print", using the unfilled templates so {m} and {t} stay live. */
        fun loveKey(mood: Mood, sweary: Boolean, line: Line): String {
            val t = line.template ?: line
            return "${mood.name}|${if (sweary) 1 else 0}|${t.headline}|${t.sub}"
        }

        fun headlineOf(loveKey: String): String = loveKey.split("|").getOrElse(2) { loveKey }

        const val MIN_GAP_MS = 60_000L

        /** New words at most once a minute, however often the page is pulled. */
        fun canShuffle(last: Long?, now: Long) = last == null || now - last !in 0 until MIN_GAP_MS
    }
}

object WordKeys {
    // "w_" keys are left out of backups; the other two are kept.
    val SHUFFLE = longPreferencesKey("w_words")
    val SHUFFLED_AT = longPreferencesKey("w_words_at")
    val LOVED = stringSetPreferencesKey("words_loved_v1")
    val BANNED = stringSetPreferencesKey("words_banned_v1")
}

/** Deals new words everywhere (app and widgets read the same number), unless they changed in the last minute. */
suspend fun Context.shuffleWords(now: Long = System.currentTimeMillis()) = editPrefs {
    if (Words.canShuffle(it[WordKeys.SHUFFLED_AT], now)) {
        it[WordKeys.SHUFFLE] = (it[WordKeys.SHUFFLE] ?: 0L) + 1
        it[WordKeys.SHUFFLED_AT] = now
    }
}

suspend fun Context.setLoved(key: String, on: Boolean) = editPrefs {
    val cur = it[WordKeys.LOVED].orEmpty()
    it[WordKeys.LOVED] = if (on) cur + key else cur - key
}

suspend fun Context.setBanned(part: String, on: Boolean) = editPrefs {
    val cur = it[WordKeys.BANNED].orEmpty()
    it[WordKeys.BANNED] = if (on) cur + part else cur - part
}
