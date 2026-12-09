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
            l("*Rumbles* overhead.", "Count the seconds between flash and bang."),
            l("*Lightning* nearby.", "Not a day for flying kites."),
        ),
        Mood.SNOW_NOW to listOf(
            l("It's *snowing*.", "Every train in the country has just been cancelled."),
            l("*Snow*. Actual snow.", "Wrap up and go and build something."),
            l("*Flurries*.", "Pretty, until you have to drive in it."),
            l("A proper *winter* day.", "Mind your step out there."),
        ),
        Mood.SNOW_SOON to listOf(
            l("*Snow* in {m} minutes.", "Go and panic-buy some bread."),
            l("Snow on the way. *{m}* mins.", "Gloves. Hat. Go."),
            l("Flakes incoming. *{m}* mins.", "Wrap up warm."),
        ),
        Mood.RAIN_NOW to listOf(
            l("It's *raining*.", "Proper British weather."),
            l("Wetter than an *otter's* pocket.", "Kettle on, stay in."),
            l("*Wet*. Very wet.", "Coat. Hood. Up."),
            l("Proper *downpour*.", "Find a doorway and wait it out."),
            l("It's *tipping* it down.", "Not one for the bike."),
        ),
        Mood.DRIZZLE to listOf(
            l("It's *spitting*.", "Not proper rain. Calm down."),
            l("*Mizzling*.", "That fine wet stuff that soaks you anyway."),
            l("*Damp*.", "Barely there, still gets you wet."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain *stopping* in {m} minutes.", "Hang in there."),
            l("Nearly *dry*. {m} more minutes.", "Hold your nerve."),
            l("*Clearing* in about {m}.", "Brighter after."),
        ),
        Mood.RAIN_SOON to listOf(
            l("Rain in *{m}* minutes.", "Plenty of time to get the washing in."),
            l("Dry for now. *Rain* in {m}.", "Enjoy it while it lasts."),
            l("*Wet* stuff incoming. {m} mins.", "Grab a brolly on the way out."),
            l("Rain in about *{m}* minutes.", "Time to head home."),
        ),
        Mood.SCORCHING to listOf(
            l("It's *{t}°*. Too hot.", "Britain was not designed for this."),
            l("*Roasting*.", "Even the pigeons are sweating."),
            l("*Sweltering*.", "{t}°. Shade, water, ice lolly."),
            l("Too *hot* to function.", "Fans on full."),
        ),
        Mood.HOT to listOf(
            l("It's *warm*. Properly warm.", "Sun cream. Yes, you."),
            l("*Beer garden* weather.", "{t}° and climbing."),
            l("*Proper* summer.", "{t}°. Make the most of it."),
        ),
        Mood.FREEZING to listOf(
            l("It's *freezing*.", "{t}°. Scrape the car."),
            l("*Icy*. Watch your step.", "The pavements are basically ice rinks."),
            l("*Bitter* out.", "{t}°. Every layer you own."),
        ),
        Mood.COLD to listOf(
            l("It's *cold*.", "Big coat day."),
            l("*Nippy* out.", "{t}°. Hat, scarf, gloves."),
            l("*Parky* out.", "{t}°. Coat on."),
        ),
        Mood.WINDY to listOf(
            l("*Windy*. Very windy.", "Gusts up to {g} mph. Hold onto your hat."),
            l("*Blowy* out there.", "Bring the bins in."),
            l("*Breezy*. Very breezy.", "Gusts up to {g} mph."),
        ),
        Mood.FOG to listOf(
            l("*Foggy*.", "Visibility: what visibility?"),
            l("Proper *pea-souper*.", "Fog lights on."),
            l("*Misty* out.", "Take it slow on the roads."),
        ),
        Mood.LOVELY to listOf(
            l("It's *lovely*.", "Get outside."),
            l("*Sunny*. Honestly.", "Rare as hen's teeth."),
            l("*Glorious*.", "Stop reading this and go outside."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* night.", "Have a look at the stars."),
            l("*Still* and clear.", "Might get chilly later."),
            l("*Starry* night.", "Clear skies above."),
        ),
        Mood.GREY to listOf(
            l("*Grey*.", "Standard issue British sky."),
            l("*Overcast*. Again.", "Not raining, at least."),
            l("*Meh*. Grey. Whatever.", "The sky's having a sulk."),
            l("*Cloudy*.", "Dry for now."),
        ),
        Mood.MEH to listOf(
            l("It's *alright*.", "{t}°. Nothing to report."),
            l("*Fine*. Just fine.", "Weather is happening."),
            l("*Average*.", "{t}°. Carry on."),
        ),
    )

    private val swearyLines: Map<Mood, List<Line>> = mapOf(
        Mood.THUNDER to listOf(
            l("It's *thundering*. Shit the bed.", "Stay off the golf course."),
            l("Fucking *lightning*.", "Zeus is having an absolute mare."),
            l("*Storms*. Big angry fuckers.", "Unplug the telly and hide."),
            l("The sky is fucking *kicking* off.", "Pets under the bed, you under the duvet."),
            l("*Thunder*. Bollocks.", "Count the seconds, then panic."),
            l("God's *bowling* again, the noisy bastard.", "Stay indoors."),
            l("It's going the fuck *off* up there.", "Not a day for flying a kite, you lunatic."),
            l("*Crash*, bang, fuck.", "Proper storm. Stay in."),
        ),
        Mood.SNOW_NOW to listOf(
            l("It's fucking *snowing*.", "The whole country is about to lose its shit."),
            l("*Snow*. Britain's fucked.", "Three centimetres and we're done."),
            l("Snowing like a *bastard*.", "Wrap up, you soft sod."),
            l("Bloody *snow*. Everywhere.", "Every train is cancelled. Every single one."),
            l("It's *snowing*. Act fucking surprised.", "The council has no grit. As usual."),
            l("White *shit* falling from the sky.", "Pretty for ten minutes, then grey slush forever."),
            l("*Snow*. Fetch the sodding sledge.", "And a hip flask, frankly."),
            l("Fucking *Narnia* out there.", "Minus the lion. Plus the potholes."),
        ),
        Mood.SNOW_SOON to listOf(
            l("Fucking *snow* in {m} minutes.", "Get the milk and bread, shit's going down."),
            l("*Snow* in {m}. Oh, bollocks.", "Trains are already cancelled. Probably."),
            l("{m} minutes till *snowmageddon*. Shit.", "Panic-buy everything, you absolute lemming."),
            l("Snow in {m}. Britain's about to *shit* itself.", "Find the de-icer, wherever the hell it is."),
            l("Brace yourself. *Snow* in {m} fucking minutes.", "Gloves. Hat. Swearing."),
        ),
        Mood.RAIN_NOW to listOf(
            l("It's fucking *raining*.", "Of course it is."),
            l("Absolutely *pissing* it down.", "Your hair is ruined. Accept it."),
            l("It's *chucking* it down. Fuck's sake.", "Stay in. Kettle on."),
            l("Rain. *Again*. Fucking hell.", "This is why we can't have nice things."),
            l("It's *shitting* it down.", "Umbrellas are pointless. So is hope."),
            l("*Wet* as fuck out there.", "Kettle on, telly on, world off."),
            l("It's *raining* cats and fucking dogs.", "Mind the puddles, you clumsy sod."),
            l("*Lashing* it down. Fucking brilliant.", "Said nobody, ever."),
            l("Rain. Proper *bastard* rain.", "The sideways kind."),
            l("*Pissing* it down. Obviously.", "Welcome to Britain."),
            l("Soggy *bollocks* weather.", "Don't bother with your hair."),
            l("The sky's *pissing* on you again.", "Take it personally."),
        ),
        Mood.DRIZZLE to listOf(
            l("It's *spitting*. Calm the fuck down.", "It's barely rain."),
            l("Shitty *drizzle*.", "The worst kind of wet."),
            l("*Mizzling*. Bastard weather.", "Doesn't look like much. Soaks you anyway."),
            l("That fine *pissy* rain.", "Ruins your glasses, not worth an umbrella."),
            l("Drizzle. *Meh*. Bollocks.", "Damp, grey, quietly shit."),
            l("It's sort of *raining*. Can't be arsed, mind.", "The sky's half-hearted too."),
            l("*Spitting*, like a petulant little shit.", "Hood up, you'll live."),
            l("Fine rain. Fucking *pointless*.", "Too light for a brolly, heavy enough to annoy."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain fucks *off* in {m} minutes.", "Hold your nerve."),
            l("{m} more minutes of this *shite*.", "Then it's someone else's problem."),
            l("Nearly done *pissing* down. {m} mins.", "Patience, you damp bastard."),
            l("Rain buggers *off* in {m}.", "Then out you go."),
            l("{m} minutes till this *bollocks* stops.", "Put the kettle on and wait."),
            l("Light at the end of the *fucking* tunnel. {m} mins.", "Dry soon. Ish."),
        ),
        Mood.RAIN_SOON to listOf(
            l("Rain in *{m}* fucking minutes.", "Get the washing in, you muppet."),
            l("It's about to *piss* down. {m} mins.", "Don't say nobody warned you."),
            l("{m} minutes till it's *chucking* it down. Shit.", "Run, you absolute weapon."),
            l("Shit. *Rain* in {m}.", "And you left the windows open, didn't you."),
            l("Rain in {m}. *Typical* fucking Britain.", "Never fails."),
            l("Wet *bollocks* incoming. {m} mins.", "Find a pub. Now."),
            l("*Leg* it, you sod. Rain in {m}.", "Faster than that, you lump."),
            l("Sky's about to *piss* everywhere. {m} minutes.", "Bins, washing, cat. In."),
            l("Rain in {m}. Your *hair*'s fucked.", "Hat. Hood. Paper bag. Whatever."),
            l("{m} minutes of dry left. *Use* them, dickhead.", "Then it's soggy bastard o'clock."),
        ),
        Mood.SCORCHING to listOf(
            l("It's hot as *fucking* shit.", "{t}° and no air con. Brilliant."),
            l("It's *{t}°*. Fuck this.", "Britain was not built for this bollocks."),
            l("Hotter than *Satan's* bollocks.", "Get in the shade, you lobster."),
            l("Fucking *roasting*.", "Taps aff. Dignity optional."),
            l("Sweating like a *bastard*.", "Drink some water, you melting idiot."),
            l("*{t}°*. My arse is sweating.", "Every fan in the country: sold out."),
            l("Too fucking *hot*.", "And the trains have melted again."),
            l("It's *{t}°* and nobody has fucking air con.", "This country is a fucking joke."),
            l("Hot as *balls*.", "Find shade. Stay there."),
            l("*Melting*. Literally fucking melting.", "Even the tarmac is giving up."),
            l("It's *{t}°*. Who the fuck ordered Spain?", "Not us. Send it back."),
        ),
        Mood.HOT to listOf(
            l("It's *hot* as fuck.", "Get to a beer garden immediately."),
            l("*Shorts* weather. Fuck yes.", "Show the world those pasty legs."),
            l("Bloody *scorchio*.", "Sun cream, you pasty bastard."),
            l("Fucking *glorious*.", "{t}° and the barbecue's calling."),
            l("Warm as *fuck*.", "Pub garden. Pint. Go."),
            l("*Sun's* out, guns out. Christ.", "Put them away, Dave."),
            l("{t}°. Bloody *lovely*.", "Enjoy it before it pisses down."),
            l("Hot enough for *shorts*, you pasty bastard.", "Sun cream. Yes, you."),
        ),
        Mood.FREEZING to listOf(
            l("Fucking *Baltic* out there.", "{t}°. Nope."),
            l("Colder than a *witch's* tit.", "Wear everything you own."),
            l("Cold enough to *freeze* your bollocks off.", "{t}°. Stay in bed."),
            l("*Ice*. Everywhere. Shit.", "Walk like a penguin."),
            l("*Fuck* me, it's cold.", "{t}°. Back to bed."),
            l("Brass *monkeys* out there. Shit.", "Hide your bits."),
            l("Cold as a *penguin's* arse.", "{t}°. Wear two coats."),
            l("*Freezing*. Absolutely fucking freezing.", "Scrape the car, swear, repeat."),
            l("It's *{t}°*. Fuck right off.", "The car is an ice block."),
        ),
        Mood.COLD to listOf(
            l("It's fucking *cold*.", "{t}°. Wrap up, you soft sod."),
            l("*Nippy* as shit.", "Big coat. No arguments."),
            l("Cold. *Grim*. Fuck.", "Typical British bollocks."),
            l("*Chilly* as shit.", "{t}°. Hands in pockets."),
            l("Cold enough to make you *swear*. Fuck.", "So swear. Fuck. There."),
            l("*Parky*, innit. Bloody hell.", "{t}°. Coat, you idiot."),
            l("Fucking *chilly*.", "Heating on, sod the bill."),
            l("*Brrr*. Bollocks.", "{t}°. Big coat."),
        ),
        Mood.WINDY to listOf(
            l("Windy as *fuck*.", "Umbrella's a write-off. Gusts {g} mph."),
            l("Blowing a fucking *gale*.", "Hair: ruined. Bins: gone."),
            l("The *wind* is being a right twat.", "Gusts up to {g} mph."),
            l("Wind's being a *bastard*.", "Gusts {g} mph. Hold onto something."),
            l("Blowing like *buggery*.", "Your bins are in the next postcode."),
            l("*Windy*. Your hair's fucked.", "Gusts up to {g} mph."),
            l("Fucking *hurricane* vibes.", "Fine, {g} mph. Still."),
            l("Wind's absolutely *howling*. Christ.", "Trampolines are airborne."),
        ),
        Mood.FOG to listOf(
            l("Can't see *shit*.", "Proper pea-souper."),
            l("Fucking *fog*.", "Drive like you've got a brain."),
            l("*Foggy* as fuck.", "Fog lights on, you muppet."),
            l("Silent *Hill* out there. Shit.", "Don't follow any weird noises."),
            l("*Murky* bollocks.", "Visibility: shite."),
            l("Where the fuck is *everything*?", "Lost in fog. Slow down."),
        ),
        Mood.LOVELY to listOf(
            l("It's actually fucking *lovely*.", "Go outside, you goblin."),
            l("*Sun's* out. Fuck yes.", "Make the most of it, it won't last."),
            l("Bloody *gorgeous* out.", "Rare as hen's teeth."),
            l("Fucking *beautiful* out.", "Stop reading this and go outside."),
            l("*Glorious*. Bloody glorious.", "Rare as hen's teeth."),
            l("It's *nice*. Don't fuck it up.", "Out you go."),
            l("Blue sky. No *shit*.", "Screenshot it for evidence."),
            l("*Sunny*. Who the fuck ordered this?", "Make the most of it."),
            l("Gorgeous *bastard* of a day.", "Get outside, you goblin."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* as fuck tonight.", "Look up, you miserable git."),
            l("Stars are *out*, mate. Fucking look.", "Go on, you cynical bastard."),
            l("*Clear* night. Cold arse incoming.", "It'll be nippy later."),
            l("No *clouds*. Fuck me.", "Rare. Enjoy."),
            l("Bloody *gorgeous* sky tonight.", "Get your head out of your phone."),
        ),
        Mood.GREY to listOf(
            l("*Grey* as shit.", "Standard British bollocks."),
            l("Miserable fucking *sky*.", "At least it's dry."),
            l("Fifty shades of *shite*.", "Grey. Obviously."),
            l("*Overcast*. Bollocks.", "The sun's fucked off again."),
            l("Dull as *dishwater*. Fuck.", "Not raining though. Small mercies."),
            l("*Grey*. Bloody grey.", "Like living inside a Tupperware lid."),
            l("The sky's sulking like a *twat*.", "No rain, no sun, no fun."),
            l("*Bleak*. Absolutely fucking bleak.", "Classic British shite."),
        ),
        Mood.MEH to listOf(
            l("Nothing fucking *happening*.", "{t}°. Carry on."),
            l("It's *alright*, I guess. Shit.", "Not shit, not great."),
            l("*Meh*. Whatever. Fuck it.", "Weather's doing fuck all."),
            l("Perfectly *average* bollocks.", "{t}°. Nothing to see here."),
            l("*Bang* average. Fuck.", "Not worth swearing about. Fuck."),
            l("Weather's *fine*. Fucking shocking.", "Don't get used to it."),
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
    // Placeholders are filled from the vars map: {m} {time} {i} {t} {g} {max} {min} {summary} {p}
    // {day} {n} {uv} {aqi} {label} {cm} {name} {detail} {title} {body}

    enum class AlertKind {
        DAILY, RAIN, SNOW, THUNDER, UMBRELLA, FROST, FREEZING_DAY, WIND, HOT_DAY, HEATWAVE,
        SUNSCREEN, AIR, SNOW_DAY, WARNING, CUSTOM, TEST, RAIN_STOP, POLLEN
    }

    private val alertClean: Map<AlertKind, List<Line>> = mapOf(
        AlertKind.DAILY to listOf(l("Today: {max}° / {min}°", "{summary}")),
        AlertKind.RAIN to listOf(l("Rain in {m} min", "{i} rain from about {time}.")),
        AlertKind.SNOW to listOf(l("Snow in {m} min", "Snow from about {time}.")),
        AlertKind.THUNDER to listOf(l("Thunderstorms nearby", "Storms possible around {time}. Stay off the golf course.")),
        AlertKind.UMBRELLA to listOf(l("Take an umbrella", "{p}% chance of rain today, most likely around {time}.")),
        AlertKind.FROST to listOf(l("Frost tonight: {t}°", "The car will need scraping.")),
        AlertKind.FREEZING_DAY to listOf(l("Freezing all day: {t}°", "It won't get above freezing. Layers.")),
        AlertKind.WIND to listOf(l("Gusts up to {g} mph", "Around {time}. Bring the bins in.")),
        AlertKind.HOT_DAY to listOf(l("Hot one today: {t}°", "Sun cream and water.")),
        AlertKind.HEATWAVE to listOf(l("Heatwave from {day}", "{n} days in a row at {t}° or more. Fans at the ready.")),
        AlertKind.SUNSCREEN to listOf(l("UV {uv} today", "Sun cream on, especially around {time}.")),
        AlertKind.AIR to listOf(l("Air quality: {label}", "AQI {aqi} around {time}. Take it easy outdoors if you're sensitive.")),
        AlertKind.SNOW_DAY to listOf(l("Snow tomorrow: {cm} cm", "Might settle. Check before travelling.")),
        AlertKind.WARNING to listOf(l("{title}", "{body}")),
        AlertKind.RAIN_STOP to listOf(
            l("Rain stops in {m} min", "Should be dry from about {time}."),
            l("Dry soon", "The rain should ease off around {time}."),
        ),
        AlertKind.POLLEN to listOf(
            l("Pollen: {level}", "{type} pollen is {level} around {time}. Antihistamines, maybe."),
            l("Hay fever alert", "{level} {type} pollen today."),
        ),
        AlertKind.CUSTOM to listOf(l("{name}", "{detail}")),
        AlertKind.TEST to listOf(l("Mizzle alerts are on", "You'll hear from me when the weather does something.")),
    )

    private val alertSweary: Map<AlertKind, List<Line>> = mapOf(
        AlertKind.DAILY to listOf(
            l("Morning. Today's shite: {max}° / {min}°", "{summary}"),
            l("Rise and fucking shine: {max}° today", "{summary}"),
            l("Here's your bloody forecast: {max}° / {min}°", "{summary}"),
            l("Today: {max}° / {min}°", "{summary}"),
        ),
        AlertKind.RAIN to listOf(
            l("Rain in {m} min. Get the washing in.", "{i} rain from about {time}. Move your arse."),
            l("Leg it. Rain in {m} fucking minutes.", "{i} rain from about {time}."),
            l("Sky's about to piss on you", "{i} rain in {m} min. Hood up, you muppet."),
            l("It's about to piss down", "{i} rain in {m} min, from about {time}."),
            l("Incoming wet shite: {m} min", "{i} rain from about {time}. Typical."),
        ),
        AlertKind.SNOW to listOf(
            l("Fucking snow in {m} min", "From about {time}. Britain's about to shit itself."),
            l("Snow incoming. Oh, bollocks.", "Starting around {time}."),
            l("Snow in {m} min. Shit's going down.", "From about {time}. Bread, milk, panic."),
        ),
        AlertKind.THUNDER to listOf(
            l("Thunder incoming. Shit the bed.", "Storms around {time}. Unplug the telly."),
            l("Zeus is about to kick off", "Thunderstorms around {time}."),
            l("Storms incoming, the noisy bastards", "Around {time}. Stay off the golf course."),
        ),
        AlertKind.UMBRELLA to listOf(
            l("Take a fucking umbrella", "{p}% chance of rain, around {time}. You've been told."),
            l("Brolly. Now. Don't argue.", "{p}% chance it pisses down around {time}."),
            l("It's going to piss down today", "{p}% chance, around {time}. Umbrella, dickhead."),
        ),
        AlertKind.FROST to listOf(
            l("Fucking Baltic tonight: {t}°", "Scraper. Gloves. Swearing."),
            l("{t}° tonight. Freeze your bollocks off.", "The car will need scraping."),
            l("Brass monkeys tonight: {t}°", "Find the bloody scraper now, not at 7am."),
        ),
        AlertKind.FREEZING_DAY to listOf(
            l("{t}° all day. Absolutely fucking Baltic.", "It won't get above freezing. Wear everything."),
            l("Freezing all bastard day: {t}°", "Layers, you soft sod."),
        ),
        AlertKind.WIND to listOf(
            l("Windy as fuck: {g} mph gusts", "Around {time}. Bring the bins in before they leave home."),
            l("Blowing a fucking gale: {g} mph", "Around {time}. Umbrella's a write-off."),
            l("Wind's being a right twat: {g} mph", "Around {time}. Tie down the trampoline."),
        ),
        AlertKind.HOT_DAY to listOf(
            l("It's going to be hot as fucking shit: {t}°", "Britain isn't built for this. Drink water."),
            l("{t}° today. Fuck me.", "Sun cream, you pasty bastard."),
            l("Hotter than Satan's bollocks today: {t}°", "Shade. Water. Don't be a hero."),
        ),
        AlertKind.HEATWAVE to listOf(
            l("Heatwave from {day}. Fuck me.", "{n} days at {t}°+. Britain is not ready."),
            l("Incoming heatwave bollocks from {day}", "{n} days of {t}°+. Hide the pasty bits."),
        ),
        AlertKind.SUNSCREEN to listOf(
            l("UV {uv}. Sun cream, you pasty bastard.", "Peaks around {time}. Don't be a lobster."),
            l("UV {uv} today. Fucking slap it on.", "Worst around {time}."),
            l("The sun's out to fuck you up: UV {uv}", "Peaks around {time}. Factor 50, you lobster."),
        ),
        AlertKind.AIR to listOf(
            l("The air's a bit shit today", "AQI {aqi} ({label}) around {time}. Maybe skip the run."),
            l("Air quality: fucking {label}", "AQI {aqi} around {time}."),
        ),
        AlertKind.RAIN_STOP to listOf(
            l("Rain's fucking off in {m} min", "Dry from about {time}. About bloody time."),
            l("The shitty rain stops in {m} min", "Should be dry by {time}. Don't get excited."),
            l("Rain buggering off around {time}", "{m} min and it's done. Finally."),
        ),
        AlertKind.POLLEN to listOf(
            l("Pollen's fucking {level}", "{type} pollen around {time}. Your eyes are going to hate you."),
            l("{level} pollen. Sneeze your tits off.", "{type} pollen today. Tissues, tablets, misery."),
            l("Hay fever's a right bastard today", "{level} {type} pollen. Brace yourself."),
        ),
        AlertKind.SNOW_DAY to listOf(
            l("Fucking snow tomorrow: {cm} cm", "The whole country is going to grind to a halt."),
            l("Snow day tomorrow, {cm} cm. Britain's fucked.", "Find the sledge. Forget the trains."),
            l("{cm} cm of snow tomorrow. Shit the bed.", "Bread. Milk. Panic. In that order."),
        ),
        AlertKind.WARNING to listOf(
            l("Heads up, shit's going down: {title}", "{body}"),
            l("Oh, for fuck's sake: {title}", "{body}"),
            l("Brace your arse: {title}", "{body}"),
        ),
        AlertKind.CUSTOM to listOf(
            l("{name}. Fucking hell.", "{detail}"),
            l("Oi! {name}", "{detail}"),
            l("{name}", "{detail}"),
        ),
        AlertKind.TEST to listOf(l("Mizzle alerts are fucking on", "I'll shout when the sky does something stupid.")),
    )

    fun alert(kind: AlertKind, sweary: Boolean, vars: Map<String, String>, nowMillis: Long): Line {
        val pool = (if (sweary) alertSweary[kind] else alertClean[kind]) ?: alertClean.getValue(kind)
        val line = pool[Random(nowMillis / 60_000L + kind.ordinal).nextInt(pool.size)]
        fun sub(s: String) = vars.entries.fold(s) { acc, (k, v) -> acc.replace("{$k}", v) }
        return Line(sub(line.headline), sub(line.sub))
    }
}
