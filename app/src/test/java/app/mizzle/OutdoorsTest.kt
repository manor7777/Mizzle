package app.mizzle

import app.mizzle.data.Current
import app.mizzle.data.Drying
import app.mizzle.data.Forecast
import app.mizzle.data.Hour
import app.mizzle.data.Nowcast
import app.mizzle.data.NowcastPoint
import app.mizzle.data.Outdoors
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OutdoorsTest {
    private val h = 3_600_000L
    private val nine = 1_750_000_000_000L / (24 * h) * (24 * h) + 9 * h

    /** 48 hours from 09:00. [rainAt] holds hours of the forecast (0 = 09:00) during which it rains. */
    private fun forecast(temp: Double, rh: Int, wind: Double, rainAt: Set<Int> = emptySet()) = Forecast(
        Current(temp, temp, 1, wind, wind, rh, true),
        (0 until 48).map { i ->
            val clock = (9 + i) % 24
            val wet = (i - 1) in rainAt // totals are for the hour before
            Hour(nine + i * h, temp, 1, if (wet) 90 else 5, if (wet) 1.0 else 0.0, wind, wind * 1.5, clock in 7..19, humidity = rh)
        },
        emptyList(), 0,
    )

    @Test fun warmBreezyDayDries() {
        val w = Outdoors.washing(forecast(20.0, 50, 10.0), null, nine)
        assertEquals(Drying.DRY, w.drying)
        assertEquals(nine, w.start)
        assertFalse(w.tomorrow)
    }

    @Test fun waitsForTheRainToPass() {
        val w = Outdoors.washing(forecast(20.0, 50, 10.0, setOf(0, 1, 2)), null, nine)
        assertEquals(Drying.DRY, w.drying)
        assertEquals(nine + 3 * h, w.start)
    }

    @Test fun nowcastRainCounts() {
        val nc = Nowcast(listOf(NowcastPoint(nine, nine + h, 2.0, false)), "test", 15)
        assertEquals(nine + h, Outdoors.washing(forecast(20.0, 50, 10.0), nc, nine).start)
    }

    @Test fun wetTodayMeansTomorrow() {
        val w = Outdoors.washing(forecast(20.0, 50, 10.0, (0..14).toSet()), null, nine)
        assertTrue(w.tomorrow)
        assertEquals(Drying.DRY, w.drying)
    }

    @Test fun dampColdNeverDries() {
        assertEquals(Drying.NO, Outdoors.washing(forecast(3.0, 95, 3.0), null, nine).drying)
        assertEquals(Drying.NO, Outdoors.washing(forecast(20.0, 50, 10.0, (0..47).toSet()), null, nine).drying)
    }

    @Test fun bestOutingAvoidsRain() {
        val o = Outdoors.bestOuting(forecast(15.0, 60, 5.0, (0..3).toSet()), null, nine)!!
        assertTrue(o.dry)
        assertTrue(o.start >= nine + 4 * h)
        assertEquals(2 * h, o.end - o.start)
    }

    @Test fun lateEveningLooksToTomorrow() {
        val o = Outdoors.bestOuting(forecast(15.0, 60, 5.0), null, nine + 13 * h)!!
        assertTrue(o.tomorrow)
    }

    @Test fun yesterday() {
        val y = listOf(nine - 25 * h to 1.0, nine - 24 * h to 10.0, nine - 23 * h to 20.0)
        assertEquals("4° colder than this time yesterday", Outdoors.comparedWithYesterday(y, 6.0, nine))
        assertEquals("2° warmer than this time yesterday", Outdoors.comparedWithYesterday(y, 12.2, nine))
        assertEquals("About the same as this time yesterday", Outdoors.comparedWithYesterday(y, 10.3, nine))
        assertNull(Outdoors.comparedWithYesterday(emptyList(), 6.0, nine))
    }
}
