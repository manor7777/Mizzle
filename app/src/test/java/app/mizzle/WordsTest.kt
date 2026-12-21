package app.mizzle

import app.mizzle.data.Copy
import app.mizzle.data.Mood
import app.mizzle.data.Words
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WordsTest {
    private fun pick(m: Mood, sweary: Boolean, w: Words, now: Long = 0L) = Copy.pick(m, sweary, 12, 8.0, 40.0, now, w)

    @Test fun everyRefreshChangesTheHeadline() {
        for (m in Mood.values()) for (sweary in listOf(true, false)) {
            var prev = ""
            for (i in 0L until 300L) {
                val h = pick(m, sweary, Words(shuffle = i)).headline
                assertNotEquals(prev, h)
                prev = h
            }
        }
    }

    @Test fun swearyAlwaysSwearsAndPoliteNeverDoes() {
        val swears = listOf("fuck", "shit", "bollocks", "bastard", "piss", "arse", "bloody", "twat", "sod",
            "christ", "hell", "dick", "balls", "bugger", "tit", "git", "bitch")
        val rude = listOf("fuck", "shit", "bollock", "bastard", "piss", "arse", "bloody", "twat", "dick", "tits", "bugger")
        for (m in Mood.values()) for (i in 0L until 600L) {
            val s = pick(m, true, Words(shuffle = i)).headline
            assertTrue("Not sweary: $s", swears.any { s.lowercase().contains(it) })
            val c = pick(m, false, Words(shuffle = i))
            assertFalse("Rude: ${c.headline} / ${c.sub}", rude.any { "${c.headline} ${c.sub}".lowercase().contains(it) })
        }
    }

    @Test fun plentyOfVariety() {
        for (m in Mood.values()) for (sweary in listOf(true, false)) {
            val seen = (0L until 200L).map { pick(m, sweary, Words(shuffle = it)).headline }.toSet()
            assertTrue("$m $sweary only ${seen.size}", seen.size >= 125)
        }
    }

    @Test fun bannedPartsNeverShow() {
        val w = pick(Mood.COLD, true, Words(shuffle = 3))
        val banned = w.parts.toSet()
        for (i in 0L until 500L) assertTrue(pick(Mood.COLD, true, Words(i, banned = banned)).parts.none { it in banned })
    }

    @Test fun favouritesComeRoundOftenButNeverTwiceRunning() {
        val fav = pick(Mood.GREY, false, Words(shuffle = 5))
        val loved = setOf(Words.loveKey(Mood.GREY, false, fav))
        val all = (0L until 200L).map { pick(Mood.GREY, false, Words(it, loved)).headline }
        assertTrue(all.count { it == fav.headline } in 45..60)
        all.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
        // Only for the same weather.
        assertTrue(Words(0, loved).favourites(Mood.FOG, false).isEmpty())
        assertTrue(Words(0, loved).isLoved(Mood.GREY, false, fav))
    }

    @Test fun wordsChangeAtMostOnceAMinute() {
        assertTrue(Words.canShuffle(null, 5))
        assertFalse(Words.canShuffle(1_000, 60_000))
        assertTrue(Words.canShuffle(1_000, 61_000))
        assertTrue(Words.canShuffle(100_000, 5_000)) // clock moved back
    }

    @Test fun alertsFillTheirPlaceholders() {
        val vars = "m time i t g max min summary p day n uv aqi label cm name detail title body level type".split(" ").associateWith { "X" }
        for (k in Copy.AlertKind.values()) for (s in listOf(true, false)) for (i in 0L until 60L) {
            val l = Copy.alert(k, s, vars, i * 60_000L)
            assertFalse(l.headline + l.sub, (l.headline + l.sub).contains("{"))
        }
        assertEquals("X", Copy.alert(Copy.AlertKind.CUSTOM, false, vars, 0).headline)
    }
}
