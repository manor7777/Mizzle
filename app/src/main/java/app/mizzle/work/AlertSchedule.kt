package app.mizzle.work

import app.mizzle.data.ALL_DAYS
import app.mizzle.data.dayOn
import java.time.LocalDate

/** Timed alerts may fire this long after their time, e.g. if the phone was off. */
internal const val LATE_WINDOW_MINUTES = 240
private const val MINUTES_PER_DAY = 24 * 60

/**
 * The day whose timed alert (set for [time], minutes after midnight) is due at [minuteOfDay] on [today], or null.
 * It's due from its time until [LATE_WINDOW_MINUTES] later, once per day: [lastFired] is the day it last fired.
 * A late window that runs past midnight belongs to yesterday, so a 22:00 alert missed until 00:30 still
 * fires (once, as yesterday's), and today's 22:00 alert is unaffected.
 */
internal fun dueOccurrence(today: LocalDate, minuteOfDay: Int, time: Int?, lastFired: String?, days: Int = ALL_DAYS): LocalDate? {
    val t = time ?: return null
    val day = when {
        minuteOfDay >= t && minuteOfDay < t + LATE_WINDOW_MINUTES -> today
        minuteOfDay < t + LATE_WINDOW_MINUTES - MINUTES_PER_DAY -> today.minusDays(1)
        else -> return null
    }
    if (!dayOn(days, day.dayOfWeek.value)) return null
    return day.takeIf { it.toString() != lastFired }
}

/*
 * Notification ids. Each kind has its own range so one can never replace another:
 *   7 sync, 10-24 built-in alerts, 999 test,
 *   custom rules 1000-5095, Met Office warnings 10000-75535.
 */
internal const val CUSTOM_ID_BASE = 1_000
internal const val WARNING_ID_BASE = 10_000

internal fun customNotificationId(ruleId: String) = CUSTOM_ID_BASE + (ruleId.hashCode() and 0xfff)
internal fun warningNotificationId(warningId: String) = WARNING_ID_BASE + (warningId.hashCode() and 0xffff)
