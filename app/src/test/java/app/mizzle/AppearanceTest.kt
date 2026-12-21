package app.mizzle

import app.mizzle.data.Section
import app.mizzle.data.encodeSections
import app.mizzle.data.parseSections
import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceTest {
    @Test fun roundTrips() {
        val list = listOf(Section.DAILY to true, Section.RAIN to false) +
            Section.values().filter { it != Section.DAILY && it != Section.RAIN }.map { it to true }
        assertEquals(list, parseSections(encodeSections(list)))
    }

    @Test fun addsMissingAndDropsUnknown() {
        val parsed = parseSections("HOURLY,!BOGUS,!RAIN")
        assertEquals(Section.HOURLY to true, parsed[0])
        assertEquals(Section.RAIN to false, parsed[1])
        assertEquals(Section.OUTSIDE to true, parsed[2]) // new cards don't land at the very bottom
        assertEquals(Section.values().size, parsed.size)
    }

    @Test fun defaultsWhenEmpty() {
        assertEquals(Section.values().map { it to true }, parseSections(null))
    }
}
