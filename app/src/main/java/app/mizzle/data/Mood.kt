package app.mizzle.data

enum class Mood {
    THUNDER, SNOW_NOW, SNOW_SOON, RAIN_NOW, DRIZZLE, RAIN_STOPPING, RAIN_SOON,
    SCORCHING, HOT, FREEZING, COLD, WINDY, FOG, LOVELY, CLEAR_NIGHT, GREY, MEH
}

object Moods {
    fun isThunder(code: Int) = code in 95..99
    fun isSnow(code: Int) = code in 71..77 || code in 85..86
    fun isFog(code: Int) = code == 45 || code == 48
    fun isDrizzle(code: Int) = code in 51..57
    fun isRain(code: Int) = code in 61..67 || code in 80..82

    fun classify(c: Current, rain: RainSummary?): Mood {
        val wetNow = rain?.state == RainState.RAINING || rain?.state == RainState.STOPPING
        val soon = rain?.state == RainState.STARTING && (rain.minutes ?: 999) <= 60
        return when {
            isThunder(c.code) -> Mood.THUNDER
            wetNow && rain!!.snow -> Mood.SNOW_NOW
            rain == null && isSnow(c.code) -> Mood.SNOW_NOW
            soon && rain!!.snow -> Mood.SNOW_SOON
            rain?.state == RainState.STOPPING && (rain.minutes ?: 999) <= 45 -> Mood.RAIN_STOPPING
            wetNow && rain!!.light -> Mood.DRIZZLE
            wetNow -> Mood.RAIN_NOW
            rain == null && isDrizzle(c.code) -> Mood.DRIZZLE
            rain == null && isRain(c.code) -> Mood.RAIN_NOW
            soon -> Mood.RAIN_SOON
            c.tempC >= 28 || c.feelsLikeC >= 30 -> Mood.SCORCHING
            c.tempC <= 0 -> Mood.FREEZING
            c.gustMph >= 40 -> Mood.WINDY
            isFog(c.code) -> Mood.FOG
            c.tempC >= 23 -> Mood.HOT
            c.tempC <= 6 || c.feelsLikeC <= 3 -> Mood.COLD
            c.code <= 2 && c.isDay && c.tempC >= 12 -> Mood.LOVELY
            c.code <= 1 && !c.isDay -> Mood.CLEAR_NIGHT
            // Model says rain but the short-range forecast is dry: just call it grey.
            c.code == 3 || isRain(c.code) || isDrizzle(c.code) || isSnow(c.code) -> Mood.GREY
            else -> Mood.MEH
        }
    }
}
