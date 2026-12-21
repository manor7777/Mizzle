package app.mizzle

import app.mizzle.data.RainState
import app.mizzle.work.LiveRain
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LiveRainTest {
    private val min = 60_000L

    @Test fun showsOnlyWhenChangeIsNear() {
        assertTrue(LiveRain.shouldShow(RainState.STARTING, 60 * min, 0))
        assertFalse(LiveRain.shouldShow(RainState.STARTING, 61 * min, 0))
        assertTrue(LiveRain.shouldShow(RainState.STOPPING, 90 * min, 0))
        assertFalse(LiveRain.shouldShow(RainState.STOPPING, 0, 0))
        assertFalse(LiveRain.shouldShow(RainState.RAINING, null, 0))
        assertFalse(LiveRain.shouldShow(RainState.DRY, null, 0))
    }

    @Test fun swipeHidesOnlyThatKindForTwoHours() {
        assertTrue(LiveRain.isDismissed("STARTING:0", RainState.STARTING, 30 * min))
        assertFalse(LiveRain.isDismissed("STARTING:0", RainState.STOPPING, 30 * min))
        assertFalse(LiveRain.isDismissed("STARTING:0", RainState.STARTING, 121 * min))
        assertFalse(LiveRain.isDismissed(null, RainState.STARTING, 0))
        assertFalse(LiveRain.isDismissed("rubbish", RainState.STARTING, 0))
    }
}
