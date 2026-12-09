package app.mizzle

import app.mizzle.data.Settings
import app.mizzle.data.Warning
import app.mizzle.data.WarningLevel
import app.mizzle.data.Warnings
import app.mizzle.work.isRelevant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarningsTest {
    @Test fun levelsUseWholeWords() {
        assertEquals(WarningLevel.RED, Warnings.levelOf("Red warning of wind"))
        assertEquals(WarningLevel.AMBER, Warnings.levelOf("Amber warning of rain"))
        assertEquals(WarningLevel.YELLOW, Warnings.levelOf("Yellow warning of scattered showers considered likely"))
        assertEquals(WarningLevel.YELLOW, Warnings.levelOf("Yellow warning of thunderstorms"))
    }

    private fun warning(text: String) = Warning("id", text, "", WarningLevel.YELLOW, null)
    private fun settings(place: String, area: String? = null) = Settings("", false, true, null, null, place, area)

    @Test fun placeMatchesWholeWordsOnly() {
        assertFalse(isRelevant(warning("Yellow warning of rain, likely heavy"), settings("Ely")))
        assertFalse(isRelevant(warning("Be aware of flooding"), settings("Ware")))
        assertTrue(isRelevant(warning("Yellow warning of rain for Ely and Cambridgeshire"), settings("Ely")))
        assertTrue(isRelevant(warning("Wind warning for Kent"), settings("Dover", "Kent")))
    }
}
