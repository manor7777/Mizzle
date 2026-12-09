package app.mizzle.data

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Headlines. Wrap the accent word in *asterisks*; the UI colours it.
 * Placeholders: {m} minutes, {t} temperature, {g} gust mph.
 */
data class Line(val headline: String, val sub: String)

private fun l(h: String, s: String) = Line(h, s)

object Copy {
    private val clean: Map<Mood, List<Line>> = mapOf(
        Mood.THUNDER to listOf(
            l("*Thunder* about.", "Unplug the telly and stay in."),
            l("*Storms*. Proper ones.", "Stay off the golf course."),
        ),
        Mood.SNOW_NOW to listOf(
            l("It's *snowing*.", "Every train in the country has just been cancelled."),
            l("*Snow*. Actual snow.", "Wrap up and go and build something."),
        ),
        Mood.SNOW_SOON to listOf(
            l("*Snow* in {m} minutes.", "Go and panic-buy some bread."),
            l("Snow on the way. *{m}* mins.", "Gloves. Hat. Go."),
        ),
        Mood.RAIN_NOW to listOf(
            l("It's *raining*.", "Proper British weather."),
            l("Wetter than an *otter's* pocket.", "Kettle on, stay in."),
            l("*Wet*. Very wet.", "Coat. Hood. Up."),
        ),
        Mood.DRIZZLE to listOf(
            l("It's *spitting*.", "Not proper rain. Calm down."),
            l("*Mizzling*.", "That fine wet stuff that soaks you anyway."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain *stopping* in {m} minutes.", "Hang in there."),
            l("Nearly *dry*. {m} more minutes.", "Hold your nerve."),
        ),
        Mood.RAIN_SOON to listOf(
            l("Rain in *{m}* minutes.", "Plenty of time to get the washing in."),
            l("Dry for now. *Rain* in {m}.", "Enjoy it while it lasts."),
            l("*Wet* stuff incoming. {m} mins.", "Grab a brolly on the way out."),
        ),
        Mood.SCORCHING to listOf(
            l("It's *{t}°*. Too hot.", "Britain was not designed for this."),
            l("*Roasting*.", "Even the pigeons are sweating."),
        ),
        Mood.HOT to listOf(
            l("It's *warm*. Properly warm.", "Sun cream. Yes, you."),
            l("*Beer garden* weather.", "{t}° and climbing."),
        ),
        Mood.FREEZING to listOf(
            l("It's *freezing*.", "{t}°. Scrape the car."),
            l("*Icy*. Watch your step.", "The pavements are basically ice rinks."),
        ),
        Mood.COLD to listOf(
            l("It's *cold*.", "Big coat day."),
            l("*Nippy* out.", "{t}°. Hat, scarf, gloves."),
        ),
        Mood.WINDY to listOf(
            l("*Windy*. Very windy.", "Gusts up to {g} mph. Hold onto your hat."),
            l("*Blowy* out there.", "Bring the bins in."),
        ),
        Mood.FOG to listOf(
            l("*Foggy*.", "Visibility: what visibility?"),
            l("Proper *pea-souper*.", "Fog lights on."),
        ),
        Mood.LOVELY to listOf(
            l("It's *lovely*.", "Get outside."),
            l("*Sunny*. Honestly.", "Rare as hen's teeth."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* night.", "Have a look at the stars."),
            l("*Still* and clear.", "Might get chilly later."),
        ),
        Mood.GREY to listOf(
            l("*Grey*.", "Standard issue British sky."),
            l("*Overcast*. Again.", "Not raining, at least."),
        ),
        Mood.MEH to listOf(
            l("It's *alright*.", "{t}°. Nothing to report."),
            l("*Fine*. Just fine.", "Weather is happening."),
        ),
    )

    private val swearyLines: Map<Mood, List<Line>> = mapOf(
        Mood.THUNDER to listOf(
            l("It's *thundering*. Shit the bed.", "Stay off the golf course."),
            l("Fucking *lightning*.", "Zeus is having an absolute mare."),
            l("*Storms*. Big angry fuckers.", "Unplug the telly and hide."),
        ),
        Mood.SNOW_NOW to listOf(
            l("It's fucking *snowing*.", "The whole country is about to lose its shit."),
            l("*Snow*. Britain's fucked.", "Three centimetres and we're done."),
            l("Snowing like a *bastard*.", "Wrap up, you soft sod."),
        ),
        Mood.SNOW_SOON to listOf(
            l("Fucking *snow* in {m} minutes.", "Get the milk and bread, shit's going down."),
            l("*Snow* in {m}. Oh, bollocks.", "Trains are already cancelled. Probably."),
        ),
        Mood.RAIN_NOW to listOf(
            l("It's fucking *raining*.", "Of course it is."),
            l("Absolutely *pissing* it down.", "Your hair is ruined. Accept it."),
            l("It's *chucking* it down. Fuck's sake.", "Stay in. Kettle on."),
            l("Rain. *Again*. Fucking hell.", "This is why we can't have nice things."),
            l("It's *shitting* it down.", "Umbrellas are pointless. So is hope."),
            l("Wetter than an *otter's* pocket.", "Kettle on, stay in."),
        ),
        Mood.DRIZZLE to listOf(
            l("It's *spitting*. Calm the fuck down.", "It's barely rain."),
            l("Shitty *drizzle*.", "The worst kind of wet."),
            l("*Mizzling*. Bastard weather.", "Doesn't look like much. Soaks you anyway."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain fucks *off* in {m} minutes.", "Hold your nerve."),
            l("{m} more minutes of this *shite*.", "Then it's someone else's problem."),
            l("Nearly done *pissing* down. {m} mins.", "Patience, you damp bastard."),
        ),
        Mood.RAIN_SOON to listOf(
            l("Rain in *{m}* fucking minutes.", "Get the washing in, you muppet."),
            l("It's about to *piss* down. {m} mins.", "Don't say nobody warned you."),
            l("{m} minutes till it's *chucking* it down.", "Run, you absolute weapon."),
            l("Shit. *Rain* in {m}.", "And you left the windows open, didn't you."),
            l("Rain in {m}. *Typical* fucking Britain.", "Never fails."),
            l("Dry for now. *Rain* in {m}.", "Enjoy it while it lasts."),
        ),
        Mood.SCORCHING to listOf(
            l("It's hot as *fucking* shit.", "{t}° and no air con. Brilliant."),
            l("It's *{t}°*. Fuck this.", "Britain was not built for this bollocks."),
            l("Hotter than *Satan's* bollocks.", "Get in the shade, you lobster."),
            l("Fucking *roasting*.", "Taps aff. Dignity optional."),
            l("Sweating like a *bastard*.", "Drink some water, you melting idiot."),
            l("*Roasting*.", "Even the pigeons are sweating."),
        ),
        Mood.HOT to listOf(
            l("It's *hot* as fuck.", "Get to a beer garden immediately."),
            l("*Shorts* weather. Fuck yes.", "Show the world those pasty legs."),
            l("Bloody *scorchio*.", "Sun cream, you pasty bastard."),
            l("*Beer garden* weather.", "{t}° and climbing."),
        ),
        Mood.FREEZING to listOf(
            l("Fucking *Baltic* out there.", "{t}°. Nope."),
            l("Colder than a *witch's* tit.", "Wear everything you own."),
            l("Cold enough to *freeze* your bollocks off.", "{t}°. Stay in bed."),
            l("*Ice*. Everywhere. Shit.", "Walk like a penguin."),
        ),
        Mood.COLD to listOf(
            l("It's fucking *cold*.", "{t}°. Wrap up, you soft sod."),
            l("*Nippy* as shit.", "Big coat. No arguments."),
            l("Cold. *Grim*. Fuck.", "Typical British bollocks."),
            l("*Nippy* out.", "{t}°. Hat, scarf, gloves."),
        ),
        Mood.WINDY to listOf(
            l("Windy as *fuck*.", "Umbrella's a write-off. Gusts {g} mph."),
            l("Blowing a fucking *gale*.", "Hair: ruined. Bins: gone."),
            l("The *wind* is being a right twat.", "Gusts up to {g} mph."),
        ),
        Mood.FOG to listOf(
            l("Can't see *shit*.", "Proper pea-souper."),
            l("Fucking *fog*.", "Drive like you've got a brain."),
        ),
        Mood.LOVELY to listOf(
            l("It's actually fucking *lovely*.", "Go outside, you goblin."),
            l("*Sun's* out. Fuck yes.", "Make the most of it, it won't last."),
            l("Bloody *gorgeous* out.", "Rare as hen's teeth."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* as fuck tonight.", "Look up, you miserable git."),
            l("*Clear* night.", "Have a look at the stars."),
        ),
        Mood.GREY to listOf(
            l("*Grey* as shit.", "Standard British bollocks."),
            l("Miserable fucking *sky*.", "At least it's dry."),
            l("*Meh*. Grey. Whatever.", "The sky's having a sulk."),
        ),
        Mood.MEH to listOf(
            l("Nothing fucking *happening*.", "{t}°. Carry on."),
            l("It's *alright*, I guess.", "Not shit, not great."),
            l("*Fine*. Just fine.", "Weather is happening."),
        ),
    )

    /** Picks a line that stays stable for the hour, so it doesn't change on every refresh. */
    fun pick(mood: Mood, sweary: Boolean, minutes: Int?, tempC: Double, gustMph: Double, nowMillis: Long): Line {
        val pool = (if (sweary) swearyLines[mood] else clean[mood]) ?: clean.getValue(Mood.MEH)
        val seed = (nowMillis / 3_600_000L) * 31 + mood.ordinal
        val line = pool[Random(seed).nextInt(pool.size)]
        return Line(fill(line.headline, minutes, tempC, gustMph), fill(line.sub, minutes, tempC, gustMph))
    }

    fun fill(s: String, minutes: Int?, tempC: Double, gustMph: Double): String = s
        .replace("{m}", minutes?.coerceAtLeast(1)?.toString() ?: "a few")
        .replace("{t}", tempC.roundToInt().toString())
        .replace("{g}", gustMph.roundToInt().toString())

    fun plain(s: String) = s.replace("*", "")

    // ---------- Alerts ----------

    enum class AlertKind { RAIN, SNOW, HEAT, FROST, WIND, WARNING, TEST }

    private val alertClean: Map<AlertKind, List<Line>> = mapOf(
        AlertKind.RAIN to listOf(l("Rain in {m} min", "{i} rain from about {time}.")),
        AlertKind.SNOW to listOf(l("Snow in {m} min", "Snow from about {time}.")),
        AlertKind.HEAT to listOf(l("Hot one today: {t}°", "Sun cream and water.")),
        AlertKind.FROST to listOf(l("Frost tonight: {t}°", "The car will need scraping.")),
        AlertKind.WIND to listOf(l("Gusts up to {g} mph", "Bring the bins in.")),
        AlertKind.WARNING to listOf(l("{title}", "{body}")),
        AlertKind.TEST to listOf(l("Mizzle alerts are on", "You'll hear from me when the weather does something.")),
    )

    private val alertSweary: Map<AlertKind, List<Line>> = mapOf(
        AlertKind.RAIN to listOf(
            l("Rain in {m} min. Get the washing in.", "{i} rain from about {time}. Move your arse."),
            l("It's about to piss down", "{i} rain in {m} min, from about {time}."),
            l("Incoming wet shite: {m} min", "{i} rain from about {time}. Typical."),
        ),
        AlertKind.SNOW to listOf(
            l("Fucking snow in {m} min", "From about {time}. Britain's about to shit itself."),
            l("Snow incoming. Oh, bollocks.", "Starting around {time}."),
        ),
        AlertKind.HEAT to listOf(
            l("It's going to be hot as fucking shit: {t}°", "Britain isn't built for this. Drink water."),
            l("{t}° today. Fuck me.", "Sun cream, you pasty bastard."),
        ),
        AlertKind.FROST to listOf(
            l("Fucking Baltic tonight: {t}°", "Scraper. Gloves. Swearing."),
            l("{t}° tonight. Freeze your bollocks off.", "The car will need scraping."),
        ),
        AlertKind.WIND to listOf(
            l("Windy as fuck: {g} mph gusts", "Bring the bins in before they leave home."),
            l("Blowing a fucking gale: {g} mph", "Umbrella's a write-off."),
        ),
        AlertKind.WARNING to listOf(
            l("Heads up, shit's going down: {title}", "{body}"),
            l("Oh, for fuck's sake: {title}", "{body}"),
        ),
        AlertKind.TEST to listOf(l("Mizzle alerts are fucking on", "I'll shout when the sky does something stupid.")),
    )

    fun alert(kind: AlertKind, sweary: Boolean, vars: Map<String, String>, nowMillis: Long): Line {
        val pool = (if (sweary) alertSweary[kind] else alertClean[kind]) ?: alertClean.getValue(kind)
        val line = pool[Random(nowMillis / 60_000L).nextInt(pool.size)]
        fun sub(s: String) = vars.entries.fold(s) { acc, (k, v) -> acc.replace("{$k}", v) }
        return Line(sub(line.headline), sub(line.sub))
    }
}
