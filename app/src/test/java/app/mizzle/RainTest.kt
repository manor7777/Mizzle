package app.mizzle

import app.mizzle.data.Copy
import app.mizzle.data.Mood
import app.mizzle.data.Nowcast
import app.mizzle.data.NowcastPoint
import app.mizzle.data.Rain
import app.mizzle.data.RainState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RainTest {
    private val now = 1_800_000_000_000L
    private val q = 15 * 60_000L

    private fun nc(vararg mmPerHour: Double, startOffset: Long = 0) = Nowcast(
        mmPerHour.mapIndexed { i, v -> NowcastPoint(now + startOffset + i * q, now + startOffset + (i + 1) * q, v, false) },
        "test", 15,
    )

    @Test fun dry() {
        val r = Rain.summarise(nc(0.0, 0.0, 0.0, 0.0), now)!!
        assertEquals(RainState.DRY, r.state)
        assertEquals(60, r.horizonMinutes)
    }

    @Test fun starting() {
        val r = Rain.summarise(nc(0.0, 0.0, 2.0, 5.0), now)!!
        assertEquals(RainState.STARTING, r.state)
        assertEquals(30, r.minutes)
        assertTrue(r.heavy)
    }

    @Test fun stopping() {
        val r = Rain.summarise(nc(0.4, 0.4, 0.0), now)!!
        assertEquals(RainState.STOPPING, r.state)
        assertEquals(30, r.minutes)
        assertTrue(r.light)
    }

    @Test fun rainingThroughout() {
        val r = Rain.summarise(nc(1.0, 1.0, 1.0), now)!!
        assertEquals(RainState.RAINING, r.state)
        assertFalse(r.heavy)
    }

    @Test fun ignoresPastSlots() {
        // First slot already ended, so the wet one is ignored.
        val r = Rain.summarise(nc(5.0, 0.0, 0.0, startOffset = -q), now)!!
        assertEquals(RainState.DRY, r.state)
    }

    @Test fun everyLineFillsItsPlaceholders() {
        for (mood in Mood.values()) for (sweary in listOf(true, false)) for (h in 0L until 48L) {
            val line = Copy.pick(mood, sweary, 12, 21.4, 44.0, h * 3_600_000L)
            assertFalse(line.headline, line.headline.contains("{"))
            assertFalse(line.sub, line.sub.contains("{"))
            assertEquals(line.headline, 0, line.headline.count { it == '*' } % 2)
        }
    }

    @Test fun swearyHeadlinesAlwaysSwear() {
        val swears = listOf("fuck", "shit", "bollocks", "bastard", "piss", "arse", "bloody", "twat", "sod",
            "christ", "hell", "dickhead", "balls", "buggery", "bugger", "tit", "git", "shite")
        for (mood in Mood.values()) for (h in 0L until 72L) {
            val line = Copy.pick(mood, true, 12, 21.0, 44.0, h * 3_600_000L)
            val text = line.headline.lowercase()
            assertTrue("Not sweary enough: ${line.headline}", swears.any { text.contains(it) })
        }
    }

    @Test fun headlinesDontRepeatInARow() {
        for (mood in Mood.values()) for (sweary in listOf(true, false)) {
            var prev = ""
            for (slot in 0L until 200L) {
                val h = Copy.pick(mood, sweary, 12, 8.0, 10.0, slot * 30 * 60_000L).headline
                assertTrue("Repeated: $h", h != prev)
                prev = h
            }
        }
    }

    @Test fun dealUsesTheWholeDeckBeforeRepeating() {
        val items = (0 until 17).toList()
        for (cycle in 0L until 5L) {
            val seen = (0L until 17L).map { Copy.deal(items, cycle * 17 + it, 42) }.toSet()
            assertEquals(17, seen.size)
        }
    }
}
