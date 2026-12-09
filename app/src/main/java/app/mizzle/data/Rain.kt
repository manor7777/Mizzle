package app.mizzle.data

import kotlin.math.max
import kotlin.math.roundToInt

enum class RainState { DRY, STARTING, RAINING, STOPPING }

data class RainSummary(
    val state: RainState,
    /** Minutes until rain starts (STARTING) or stops (STOPPING). */
    val minutes: Int?,
    val heavy: Boolean,
    val light: Boolean,
    val snow: Boolean,
    /** How far ahead the nowcast looks, in minutes. */
    val horizonMinutes: Int,
    /** True for 15-minute data, so the UI says "about". */
    val approximate: Boolean,
)

object Rain {
    /** mm/h at or above which we call it "raining". */
    const val WET = 0.2
    const val HEAVY = 4.0
    const val LIGHT = 0.6

    fun summarise(nowcast: Nowcast?, nowMillis: Long): RainSummary? {
        if (nowcast == null) return null
        val pts = nowcast.points.filter { it.endMillis > nowMillis }.sortedBy { it.startMillis }
        if (pts.isEmpty()) return null
        // "About" when the slice where things change is a coarse 15-minute one.
        fun coarse(p: NowcastPoint) = p.endMillis - p.startMillis >= 10 * 60_000L
        var approx = nowcast.resolutionMinutes >= 10
        val horizon = ((pts.last().endMillis - nowMillis) / 60_000).toInt()
        val nowPt = pts.first()
        val wetNow = nowPt.mmPerHour >= WET

        fun minutesUntil(t: Long, p: NowcastPoint? = null): Int {
            if (p != null) approx = coarse(p)
            val raw = max(0L, t - nowMillis) / 60_000.0
            return if (approx) (raw / 5.0).roundToInt() * 5 else raw.roundToInt()
        }

        return if (wetNow) {
            val dryIdx = pts.indexOfFirst { it.mmPerHour < WET }
            val wetRun = if (dryIdx == -1) pts else pts.subList(0, dryIdx)
            val peak = wetRun.maxOf { it.mmPerHour }
            RainSummary(
                state = if (dryIdx == -1) RainState.RAINING else RainState.STOPPING,
                minutes = if (dryIdx == -1) null else minutesUntil(pts[dryIdx].startMillis, pts[dryIdx]),
                heavy = peak >= HEAVY,
                light = peak < LIGHT,
                snow = wetRun.count { it.snow } * 2 >= wetRun.size,
                horizonMinutes = horizon,
                approximate = approx,
            )
        } else {
            val wetIdx = pts.indexOfFirst { it.mmPerHour >= WET }
            if (wetIdx == -1) {
                RainSummary(RainState.DRY, null, false, false, false, horizon, approx)
            } else {
                val rest = pts.drop(wetIdx)
                val endIdx = rest.indexOfFirst { it.mmPerHour < WET }
                val run = if (endIdx == -1) rest else rest.subList(0, endIdx)
                val peak = run.maxOf { it.mmPerHour }
                RainSummary(
                    state = RainState.STARTING,
                    minutes = minutesUntil(pts[wetIdx].startMillis, pts[wetIdx]),
                    heavy = peak >= HEAVY,
                    light = peak < LIGHT,
                    snow = run.count { it.snow } * 2 >= run.size,
                    horizonMinutes = horizon,
                    approximate = approx,
                )
            }
        }
    }

    fun describeIntensity(mmPerHour: Double): String = when {
        mmPerHour >= HEAVY -> "Heavy"
        mmPerHour >= LIGHT -> "Moderate"
        else -> "Light"
    }
}
