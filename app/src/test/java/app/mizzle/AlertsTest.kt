package app.mizzle

import app.mizzle.data.ALL_DAYS
import app.mizzle.work.CUSTOM_ID_BASE
import app.mizzle.work.WARNING_ID_BASE
import app.mizzle.work.customNotificationId
import app.mizzle.work.dueOccurrence
import app.mizzle.work.warningNotificationId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class AlertsTest {
    private val today = LocalDate.of(2026, 12, 10) // a Thursday
    private val yesterday = today.minusDays(1)
    private fun at(h: Int, m: Int = 0) = h * 60 + m

    @Test fun firesFromItsTimeForFourHours() {
        val t = at(7, 30)
        assertNull(dueOccurrence(today, at(7, 29), t, null))
        assertEquals(today, dueOccurrence(today, at(7, 30), t, null))
        assertEquals(today, dueOccurrence(today, at(11, 29), t, null))
        assertNull(dueOccurrence(today, at(11, 30), t, null))
    }

    @Test fun firesOncePerDay() {
        val t = at(7, 30)
        assertNull(dueOccurrence(today, at(8), t, today.toString()))
        assertEquals(today, dueOccurrence(today, at(8), t, yesterday.toString()))
    }

    @Test fun noTimeNeverFires() {
        assertNull(dueOccurrence(today, at(8), null, null))
    }

    @Test fun lateWindowWrapsPastMidnight() {
        val t = at(22)
        // 22:00 alert missed until 00:30 still fires, as yesterday's.
        assertEquals(yesterday, dueOccurrence(today, at(0, 30), t, null))
        assertEquals(yesterday, dueOccurrence(today, at(1, 59), t, yesterday.minusDays(1).toString()))
        // The window ends four hours after 22:00.
        assertNull(dueOccurrence(today, at(2), t, null))
        // Not before its time later today.
        assertNull(dueOccurrence(today, at(21, 59), t, null))
    }

    @Test fun wrapDoesNotFireTwice() {
        val t = at(22)
        // Fired at 22:30 yesterday: not again after midnight.
        assertNull(dueOccurrence(today, at(0, 30), t, yesterday.toString()))
        // Fired late at 00:30 (as yesterday's): today's 22:00 still fires.
        assertEquals(today, dueOccurrence(today, at(22), t, yesterday.toString()))
        // ...and today's doesn't fire twice.
        assertNull(dueOccurrence(today, at(23), t, today.toString()))
    }

    @Test fun earlyAlertsDoNotWrap() {
        // 07:30's window ends at 11:30, so the small hours never count as yesterday's.
        assertNull(dueOccurrence(today, at(0, 30), at(7, 30), null))
        // 20:00 ends exactly at midnight.
        assertNull(dueOccurrence(today, at(0), at(20), null))
        assertEquals(yesterday, dueOccurrence(today, at(0), at(20, 1), null))
    }

    @Test fun lateWindowUsesTheAlertsOwnDay() {
        val thursdayOnly = 1 shl 3 // ISO Thursday = 4
        val wednesdayOnly = 1 shl 2
        // Running late on Thursday morning for Wednesday's 22:00 alert.
        assertEquals(yesterday, dueOccurrence(today, at(0, 30), at(22), null, wednesdayOnly))
        assertNull(dueOccurrence(today, at(0, 30), at(22), null, thursdayOnly))
        assertEquals(today, dueOccurrence(today, at(22), at(22), null, thursdayOnly))
        assertNull(dueOccurrence(today, at(22), at(22), null, wednesdayOnly))
        assertEquals(today, dueOccurrence(today, at(22), at(22), null, ALL_DAYS))
    }

    @Test fun notificationIdRangesDoNotOverlap() {
        val fixed = setOf(7, 999) + (10..24)
        val customMin = CUSTOM_ID_BASE
        val customMax = CUSTOM_ID_BASE + 0xfff
        val warningMin = WARNING_ID_BASE
        val warningMax = WARNING_ID_BASE + 0xffff
        assertTrue(customMax < warningMin)
        assertTrue(fixed.all { it < customMin })

        val ids = listOf("", "a", "warning-123", "550e8400-e29b-41d4-a716-446655440000", "zzzzzzzzzzzzzzzz") +
            (0 until 2000).map { "id$it" }
        ids.forEach {
            assertTrue(customNotificationId(it) in customMin..customMax)
            assertTrue(warningNotificationId(it) in warningMin..warningMax)
        }
        // Extremes of the hash.
        assertFalse(customNotificationId("polygenelubricants") > customMax) // hashCode is Int.MIN_VALUE
        assertTrue(warningNotificationId("polygenelubricants") >= warningMin)
    }
}
