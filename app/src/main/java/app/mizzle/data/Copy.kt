package app.mizzle.data

import kotlin.math.roundToInt
import kotlin.random.Random

/**
 * Headlines. Wrap the accent word in *asterisks*; the UI colours it.
 * Placeholders: {m} minutes, {t} temperature, {g} gust mph.
 */
data class Line(
    val headline: String,
    val sub: String,
    /** The pieces the headline was built from (unfilled), so each can be banned. */
    val parts: List<String> = listOf(headline),
    /** The line before {placeholders} were filled in. */
    val template: Line? = null,
)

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
            l("*Snow* in {m}. Oh, bugger.", "Trains are already cancelled. Probably."),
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
            l("Soggy *shite* weather.", "Don't bother with your hair."),
            l("The sky's *pissing* on you again.", "Take it personally."),
        ),
        Mood.DRIZZLE to listOf(
            l("It's *spitting*. Calm the fuck down.", "It's barely rain."),
            l("Shitty *drizzle*.", "The worst kind of wet."),
            l("*Mizzling*. Bastard weather.", "Doesn't look like much. Soaks you anyway."),
            l("That fine *pissy* rain.", "Ruins your glasses, not worth an umbrella."),
            l("Drizzle. *Meh*. Shite.", "Damp, grey, quietly shit."),
            l("It's sort of *raining*. Can't be arsed, mind.", "The sky's half-hearted too."),
            l("*Spitting*, like a petulant little shit.", "Hood up, you'll live."),
            l("Fine rain. Fucking *pointless*.", "Too light for a brolly, heavy enough to annoy."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain fucks *off* in {m} minutes.", "Hold your nerve."),
            l("{m} more minutes of this *shite*.", "Then it's someone else's problem."),
            l("Nearly done *pissing* down. {m} mins.", "Patience, you damp bastard."),
            l("Rain buggers *off* in {m}.", "Then out you go."),
            l("{m} minutes till this *shit* stops.", "Put the kettle on and wait."),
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
            l("It's *{t}°*. Fuck this.", "Britain was not built for this guff."),
            l("Hotter than *Satan's* arse.", "Get in the shade, you lobster."),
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
            l("Cold enough to *freeze* your arse off.", "{t}°. Stay in bed."),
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
            l("*Brrr*. Shite.", "{t}°. Big coat."),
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
            l("*Murky* shite.", "Visibility: shite."),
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
            l("*Grey* as shit.", "Standard British crap."),
            l("Miserable fucking *sky*.", "At least it's dry."),
            l("Fifty shades of *shite*.", "Grey. Obviously."),
            l("*Overcast*. Shite.", "The sun's fucked off again."),
            l("Dull as *dishwater*. Fuck.", "Not raining though. Small mercies."),
            l("*Grey*. Bloody grey.", "Like living inside a Tupperware lid."),
            l("The sky's sulking like a *twat*.", "No rain, no sun, no fun."),
            l("*Bleak*. Absolutely fucking bleak.", "Classic British shite."),
        ),
        Mood.MEH to listOf(
            l("Nothing fucking *happening*.", "{t}°. Carry on."),
            l("It's *alright*, I guess. Shit.", "Not shit, not great."),
            l("*Meh*. Whatever. Fuck it.", "Weather's doing fuck all."),
            l("Perfectly *average* shit.", "{t}°. Nothing to see here."),
            l("*Bang* average. Fuck.", "Not worth swearing about. Fuck."),
            l("Weather's *fine*. Fucking shocking.", "Don't get used to it."),
        ),
    )

    // More variety: extra pools merged with the base lines above.
    private val extraClean: Map<Mood, List<Line>> = mapOf(
        Mood.GREY to listOf(
            l("*Dreary*.", "Dry, at least."),
            l("*Cloud* from edge to edge.", "Not a drop, mind."),
            l("*Beige* skies.", "Standard issue."),
            l("*Overcast*, and staying that way.", "No sun. No rain. No news."),
            l("A *blanket* of cloud.", "Cosy, if you squint."),
            l("*Dull* but dry.", "Take the win."),
            l("*Murky* up there.", "Lights on at noon."),
            l("Sky's *pewter* today.", "Dry as a bone."),
            l("A *featureless* sky.", "Not even trying."),
            l("*Moody*, but dry.", "Sulking, quietly."),
            l("*Cloudy*, with a chance of nothing.", "Right. Carry on."),
            l("*Flat* light today.", "Photographs: bad. Rain: none."),
            l("*Porridge* sky.", "Thick, grey, dry."),
            l("Another *grey* one.", "No umbrella needed."),
            l("*Gloomy*, but you'll survive.", "Brighter tomorrow, maybe."),
            l("The sun's *hiding*.", "Try again later."),
            l("Everything's *grey*.", "Even the pigeons."),
            l("*Wintry* grey.", "Soup weather."),
            l("*Grey* on grey.", "Dry enough for a walk."),
            l("The sky's on *mute*.", "Nothing falling. Nothing shining."),
            l("*Tupperware* sky.", "Sealed in, but dry."),
            l("A *dishwater* day.", "No rain on the radar."),
            l("*Cloud*, cloud, cloud.", "Still dry, mind."),
            l("Not *bright*, not wet.", "The middle of the road."),
        ),
        Mood.MEH to listOf(
            l("*Nowt* much happening.", "{t}°. Carry on."),
            l("*Unremarkable*.", "{t}°. Weather exists."),
            l("It's *okay*, really.", "{t}°. Passable."),
            l("*Ordinary*.", "{t}°. Nothing to report."),
            l("A *so-so* sort of day.", "{t}°. Could be worse."),
            l("*Mild*-ish.", "{t}°. No complaints."),
            l("*Nothing* to see.", "{t}°. Move along."),
            l("*Fair* enough.", "{t}°. Fine."),
            l("*Tolerable*.", "{t}°. It'll do."),
            l("*Quiet* weather.", "{t}°. Back to your day."),
            l("Weather's *clocked* off.", "{t}°. Back tomorrow."),
            l("A *neutral* kind of day.", "{t}°. No drama."),
            l("Nothing *special*.", "{t}°. Weather doing its thing."),
            l("Just *weather*.", "{t}°. That's all."),
        ),
        Mood.COLD to listOf(
            l("*Nippy* out.", "{t}°. Coat on."),
            l("Properly *cold*.", "{t}°. Gloves, ideally."),
            l("*Crisp* and cold.", "{t}°. Scarf weather."),
            l("*Chilly*.", "{t}°. Cuppa to hand."),
            l("*Raw* out there.", "{t}°. Damp cold, the sneaky kind."),
            l("*Bitter* today.", "{t}°. Mind your fingers."),
            l("A *cold* one.", "{t}°. Layer up."),
            l("*Brisk*.", "{t}°. Pep in your step."),
            l("Wrap up, it's *parky*.", "{t}°. Hat on."),
            l("Proper *winter* chill.", "{t}°. Hot drinks mandatory."),
        ),
        Mood.DRIZZLE to listOf(
            l("*Mizzle*.", "Fine, damp and sneaky."),
            l("A bit of *drizzle*.", "Hood up, brolly optional."),
            l("*Spitting*.", "Barely rain, mostly annoying."),
            l("*Dreich*.", "Damp, grey, quiet."),
            l("Light *rain*, hardly worth mentioning.", "Hair will survive."),
            l("Damp *air*.", "Fine rain, drifting about."),
            l("*Misty* and wet.", "Frizz weather."),
            l("*Sprinkling*.", "Not much. Enough."),
        ),
        Mood.RAIN_NOW to listOf(
            l("It's *pouring*.", "Wellies on."),
            l("*Heavy* rain out there.", "Take the long way. Under cover."),
            l("*Rain*, steady and sure.", "Proper British weather."),
            l("*Soaking* out there.", "Brolly up."),
            l("*Lashing* down.", "Wait it out if you can."),
            l("A proper *downpour*.", "Puddles everywhere."),
            l("It's *tipping* it down.", "Waterproofs."),
            l("*Rain* all round.", "Kettle's on."),
        ),
        Mood.RAIN_SOON to listOf(
            l("*Rain* in {m} minutes.", "Get the washing in."),
            l("Shower on the way. *{m}* min.", "Brolly time."),
            l("Wet *weather* due in {m}.", "Pack a coat."),
            l("*{m}* minutes until it rains.", "Get yourself covered."),
            l("*Showers* in {m} min.", "Don't say I didn't warn you."),
            l("*Drops* soon. {m} min.", "Quick, hurry."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain *easing* in {m} min.", "Nearly dry."),
            l("*Clearing* up in {m}.", "Hold tight."),
            l("Dry *soon*. {m} min.", "Nearly there."),
            l("*Brightening* up in {m}.", "Almost over."),
            l("Rain's *ending* in {m} min.", "Wait, then go."),
        ),
        Mood.FOG to listOf(
            l("*Foggy* out there.", "Take it slow."),
            l("Thick *mist* about.", "Lights on."),
            l("*Murky* and damp.", "Visibility's poor."),
            l("A proper *pea-souper*.", "Mind the road."),
            l("*Misty* morning.", "Mind how you go."),
            l("*Fog* until further notice.", "Drive carefully."),
        ),
        Mood.WINDY to listOf(
            l("*Blustery*.", "Gusts to {g} mph. Hold your hat."),
            l("*Gusty* out there.", "{g} mph. Secure the bins."),
            l("Wind's *up*.", "Gusts to {g} mph."),
            l("A bit *breezy*? No, properly windy.", "{g} mph gusts."),
            l("*Blowy* today.", "Mind the umbrella."),
            l("*Gale*-ish.", "Gusts up to {g} mph."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* skies tonight.", "Look up."),
            l("*Stars* out.", "Worth a minute outside."),
            l("A *crisp* clear night.", "Might get chilly."),
            l("*Moonlit* and clear.", "Lovely."),
        ),
        Mood.LOVELY to listOf(
            l("*Sunshine*.", "Make the most of it."),
            l("*Proper* nice out.", "Get outside."),
            l("A *glorious* one.", "Don't waste it."),
            l("*Bright* and warm.", "Sunglasses weather."),
            l("A *belter* of a day.", "Go on, out you go."),
        ),
    )

    private val extraSweary: Map<Mood, List<Line>> = mapOf(
        Mood.GREY to listOf(
            l("*Grey*. Fucking grey.", "Same as yesterday. Same as tomorrow."),
            l("Sky's the colour of *shite*.", "Dry, though. Cheer up."),
            l("*Gloomy* as fuck.", "Lights on at noon. Brilliant."),
            l("Sky's a grey *bastard* today.", "At least it's not pissing down."),
            l("*Murky* as a pub carpet. Shite.", "Dry, if that's any comfort."),
            l("Grey. *Again*. For fuck's sake.", "Someone find the sun."),
            l("The sun's fucked *off* again.", "Dry though. Small mercies."),
            l("*Dull* as shite.", "Not a drop on the radar."),
            l("Bollocks-grey *sky*.", "No rain, no sun, no fun."),
            l("Another *shite* grey day.", "Britain, ladies and gentlemen."),
            l("The sun's *fucked* off on holiday.", "Didn't even tell anyone."),
            l("*Dreary* as shit.", "Nothing falling, nothing shining."),
            l("A big grey *arse* of a sky.", "Don't look up. It won't help."),
            l("*Drab*. Fucking drab.", "Beige, but the sky."),
            l("Cloudy as *balls*.", "Dry, mind. Don't say I never give you anything."),
            l("It's all a bit *shit* up there.", "Lid's on. Dry for now."),
            l("*Murky* grey shite.", "Zero personality, this weather."),
            l("Wall-to-wall *cloud*. Fuck's sake.", "Vitamin D? Never heard of her."),
            l("Sky like a wet *dishcloth*. Bugger.", "Wrung out and hung over the town."),
            l("*Dismal*. Bloody dismal.", "At least it's not pissing it down."),
            l("Grey as a *tax* inspector's arse.", "Dry, though."),
            l("Lovely. More fucking *cloud*.", "Thrilling stuff."),
            l("Flat grey *shite* out there.", "Like someone turned the contrast down."),
            l("Sun? *Fuck* off. Cloud's here.", "Moved in. Brought its mates."),
            l("The sky's gone *beige*. Bloody hell.", "Magnolia, if we're being generous."),
            l("Glum as *fuck* out there.", "Even the pigeons look fed up."),
            l("Dull as a *bastard*.", "Nothing to see. Nothing to get wet in."),
            l("Another *shitty* overcast day.", "Honestly, why do we live here?"),
            l("A *nothing* sky. Bollocks.", "Not even trying."),
            l("Sky's *knackered*. So am I. Shit.", "Both running on fumes."),
            l("*Overcast* and fucking proud of it.", "Smug little clouds."),
            l("Cloud cover: *total*. Mood: shit.", "Dry, at least."),
            l("It's a *porridge* sky. Bloody lovely.", "Lumpy and grey."),
            l("Like the inside of a *bin* lid. Fuck.", "Dry, but spiritually soggy."),
            l("*Mediocre* sky. Sod it.", "Nobody's getting wet. Nobody's getting happy."),
            l("Not raining. *Nothing* else to say. Fuck.", "Small mercies."),
            l("Grey. *Again*. For fuck's sake.", "The sky has one setting."),
            l("*Bleak* as a bank holiday. Shit.", "Dry, but you'd never know."),
            l("*Moody* sky. Fucking teenager.", "Sulking in grey."),
            l("Sky's *clocked* off. Fuck all on.", "Back tomorrow, probably still grey."),
            l("Just *cloud*. Wall to wall. Shit.", "Nothing to see here."),
        ),
        Mood.MEH to listOf(
            l("*Nowt* going on. Fuck all.", "{t}°. The weather's on a tea break."),
            l("It's *fine*. Don't fucking jinx it.", "{t}°. Leave it alone."),
            l("{t}° and *bog standard* bollocks.", "Nothing to write home about."),
            l("*Unremarkable*. Fuck all to report.", "Carry on."),
            l("Weather's *shrugging*. Bloody typical.", "{t}°. Whatever."),
            l("Sod all *happening* outside.", "{t}°. Move along."),
            l("*Passable*. Don't get excited, you twat.", "{t}°. It'll do."),
            l("A *so-so* sort of shit day.", "{t}°. Could be worse. Probably will be."),
            l("{t}°. *Nothing*. Absolutely bugger all.", "Weather's doing the bare minimum."),
            l("Neither *here* nor there. Shite.", "{t}°. Beige weather."),
            l("*Ordinary* as fuck.", "{t}°. Nobody's complaining. Nobody's cheering."),
            l("*Fine* enough, I suppose. Shit.", "{t}°. Don't expect a parade."),
            l("Not good, not bad, just *arse*.", "{t}°. Weather for people with no plans."),
            l("A *beige* day. Fuck me.", "{t}°. Magnolia skies."),
            l("*Lukewarm* weather. Bit shit.", "{t}°. Room temperature, outdoors."),
            l("The weather's *phoning* it in. Bastard.", "{t}°. Zero effort."),
            l("Half-arsed *weather* today.", "{t}°. Doing its best. Its best is shit."),
            l("*Meh*. Whatever. Piss off.", "{t}°. Next."),
            l("*Tolerable*. Bloody tolerable.", "{t}°. Gold star for effort. Not a good one."),
            l("*Nothing* to see here. Sod it.", "{t}°. Go about your day."),
        ),
        Mood.COLD to listOf(
            l("*Brass monkeys* out. Fuck.", "{t}°. Balls will be involved."),
            l("Bloody *baltic* out there.", "{t}°. Wrap up."),
            l("It's *taters*. Fucking taters.", "{t}°. Coat on, you muppet."),
            l("Cold as a witch's *tit*.", "{t}°. Gloves."),
            l("*Chuffing* cold. Bloody hell.", "{t}°. Hat. Now."),
            l("*Bitter* as fuck.", "{t}°. The wind's got teeth."),
            l("*Raw* out there. Shit.", "{t}°. Damp cold, the worst kind."),
            l("Cold enough to *freeze* your tits off.", "{t}°. Layers."),
            l("*Jumper* weather, you sod.", "{t}°. Get a scarf on."),
            l("Fingers: *numb*. Mood: shit.", "{t}°. Gloves, you idiot."),
            l("*Nithering*. Fuck that.", "{t}°. Back inside."),
            l("It's not *crisp*, it's fucking cold.", "{t}°. Stop pretending it's nice."),
            l("Proper *wintry* shite.", "{t}°. Radiator hugging weather."),
            l("A *nip* in the air. Bastard.", "{t}°. Cold nose, cold toes."),
            l("*Parky*. Bloody parky.", "{t}°. Pockets. Hands in them."),
        ),
        Mood.DRIZZLE to listOf(
            l("*Mizzle*. Fucking mizzle.", "Wet air, wet face, no point."),
            l("Not rain, not dry: just *shit*.", "The sky can't commit."),
            l("*Spitting* in your face. Cheeky bastard.", "Not enough to justify a brolly."),
            l("*Dreich*. Fucking dreich.", "Grey and wet and shite."),
            l("The air's *wet*. Fuck off.", "Everything damp, nothing soaked."),
            l("*Bastard* drizzle again.", "Sneaky wet."),
            l("A light sprinkling of *shite*.", "Annoying, not terrible."),
            l("*Misty* piss. Lovely.", "Floats about like it's got nowhere to be."),
            l("Damp as a *wet* weekend. Shit.", "Frizz hair incoming."),
            l("*Clinging* damp, the bastard.", "It's everywhere. It's nowhere."),
        ),
        Mood.RAIN_NOW to listOf(
            l("*Bucketing* it down. Fuck.", "Wellies, you wally."),
            l("Biblical *bollocks* out there.", "Build an ark."),
            l("*Sheeting* down. Shit.", "Visibility: poor. Mood: poorer."),
            l("It's *pelting* it. Bastard.", "Dodge what you can."),
            l("The heavens have *opened*. Fuck me.", "Every drain in town is crying."),
            l("*Hammering* it down, you arse.", "Hope you've got a hood."),
            l("Coming down like *shit* off a shovel.", "Charming, but accurate."),
            l("Soaked in *seconds* out there. Bloody hell.", "Don't even try."),
            l("*Torrential* piss.", "It's a shower. In a very big bathroom."),
            l("Another *wet* bastard of a day.", "Kettle on."),
            l("*Raining*. Fucking obviously.", "What else is new?"),
            l("*Stair-rods*. Bloody stair-rods.", "Take cover."),
            l("*Rain*, rain, fuck off.", "Come again some other day. Never."),
            l("Drowned *rat* weather. Shit.", "Hair: gone."),
            l("It's *tipping* it down. Bugger.", "Puddles the size of lakes."),
        ),
        Mood.RAIN_SOON to listOf(
            l("*Rain* in {m} minutes. Shit.", "Washing in. Now."),
            l("Wet *shit* in {m} min.", "Brolly up, or get soaked."),
            l("{m} minutes till the *piss* starts.", "You've been warned."),
            l("Heads up: *rain*, you twat. {m} min.", "Fetch a coat."),
            l("Get in, *bloody* rain's due in {m}.", "Run for it."),
            l("The sky's about to *piss* on you. {m} min.", "Brace."),
            l("Rain in {m}. *Fuck's* sake.", "Of course it is."),
            l("*Wet* shit incoming: {m} min.", "Don't say I didn't warn you."),
            l("Washing in. *Now*. Bastard rain in {m}.", "Move it."),
            l("Clouds loading *shite*: {m} min.", "Pack the brolly."),
            l("{m} min. Then *wet* arse o'clock.", "Run, you fool."),
        ),
        Mood.RAIN_STOPPING to listOf(
            l("Rain *buggering* off in {m} min.", "Don't go out yet. Wait for it."),
            l("Sky's nearly *finished* pissing. {m} min.", "Hang on a bit."),
            l("Dry in {m}. *Fucking* finally.", "About bloody time."),
            l("{m} min and the *shite* stops.", "Almost there."),
            l("Rain's *fucking off*. Nearly.", "{m} minutes and it's done."),
            l("Nearly dry, you soggy *sod*. {m} min.", "Hold your nerve."),
            l("*Ease* off, you bastard. {m} min.", "Almost over."),
            l("Wet *bollocks* nearly over.", "Back to grey in {m} minutes."),
        ),
        Mood.FOG to listOf(
            l("Proper *pea-souper*. Bloody hell.", "Can't see a thing."),
            l("Thick as *shit* out there.", "Fog lights, you muppet."),
            l("Can't see my *arse*.", "Slow down."),
            l("*Misty* as balls.", "Mind how you go."),
            l("Visibility: *bugger* all.", "Drive like you've got a brain."),
            l("*Foggy* bastard.", "Everything looks like a horror film."),
            l("*Fog*. Fucking fog. Again.", "Soup out there."),
            l("Murk and *shite*.", "Don't expect a view."),
        ),
        Mood.WINDY to listOf(
            l("*Gusting* like a bastard.", "Up to {g} mph. Hold on."),
            l("Wind's proper *shite*.", "{g} mph. Hair: wrecked."),
            l("Hold onto your *tits*.", "Gusts to {g} mph."),
            l("Blustery *shite*.", "{g} mph of nonsense."),
            l("*Gale* force bullshit.", "Gusts {g} mph. Bin's gone."),
            l("Wind's up, *arse* first.", "{g} mph. Everything's flying."),
            l("Hair: *wrecked*. Fuck.", "Gusts up to {g} mph."),
            l("Blowing a *hooley*. Bloody hell.", "{g} mph. Mind your hat."),
        ),
        Mood.CLEAR_NIGHT to listOf(
            l("*Clear* sky, cold arse.", "Frost might happen."),
            l("Stars out. *Sod* the telly.", "Go and look."),
            l("Not a *cloud*. Fuck me.", "Rare. Enjoy it."),
            l("*Starry* as fuck.", "Look up, you muppet."),
            l("*Moon's* out. Bloody beautiful.", "Go on, step outside."),
            l("Look *up*, you twat.", "Clear skies. Rare."),
        ),
        Mood.LOVELY to listOf(
            l("*Sunshine*! Fuck me.", "Rare as hen's teeth. Go."),
            l("Out you go, you *lucky* bastard.", "It's actually nice."),
            l("Proper *nice* out. Bloody hell.", "Don't waste it."),
            l("Sun's out. *Cancel* everything, fuck it.", "You'll thank me."),
            l("*Bloody* lovely, this.", "Stop reading, go outside."),
            l("Beer garden *weather*. Fucking finally.", "Get your coat off."),
        ),
    )

    /** Headlines change every half hour, and whenever [Words.shuffle] goes up. */
    private const val SLOT_MS = 30 * 60_000L

    fun pick(
        mood: Mood, sweary: Boolean, minutes: Int?, tempC: Double, gustMph: Double, nowMillis: Long, words: Words = Words(),
    ): Line {
        fun <T> allowed(list: List<T>, text: (T) -> String) = list.filter { text(it) !in words.banned }.ifEmpty { list }
        val base = if (sweary) swearyLines[mood].orEmpty() + extraSweary[mood].orEmpty() + MoreLines.sweary[mood].orEmpty()
        else clean[mood].orEmpty() + extraClean[mood].orEmpty() + MoreLines.clean[mood].orEmpty()
        val salt = mood.ordinal * 7L + if (sweary) 3 else 0
        val decks = Decks(
            base = allowed(base) { it.headline },
            cores = allowed((Combos.cores[mood].orEmpty() + MoreLines.cores[mood].orEmpty()).distinct()) { it },
            starts = allowed(if (sweary) MoreLines.swearyStarts else MoreLines.cleanStarts) { it },
            tails = allowed(if (sweary) Combos.sweary else Combos.clean) { it },
            subs = (base.map { it.sub } + if (sweary) MoreLines.swearySubs else MoreLines.cleanSubs).distinct(),
            loved = words.favourites(mood, sweary),
        )
        val slot = Math.floorDiv(nowMillis, SLOT_MS) + words.shuffle
        fun raw(n: Long) = lineFor(n, salt, decks)
        // A hand-written line can match a combo word for word; re-deal rather than show it twice running.
        fun shown(n: Long): Line { val l = raw(n); return if (l.headline == raw(n - 1).headline) raw(n + 104_729) else l }
        var chosen = shown(slot)
        if (chosen.headline == shown(slot - 1).headline) chosen = raw(slot + 209_459)
        return Line(
            fill(chosen.headline, minutes, tempC, gustMph), fill(chosen.sub, minutes, tempC, gustMph),
            parts = chosen.parts, template = chosen,
        )
    }

    private class Decks(
        val base: List<Line>, val cores: List<String>, val starts: List<String>, val tails: List<String>,
        val subs: List<String>, val loved: List<Line>,
    )

    /** Longest headline that may still have an ending added to its start. */
    private const val MAX_THREE_PART = 46

    /**
     * Roughly a third each of hand-written lines, opener + ending, and start + opener (+ ending if it's short).
     * Every fourth slot goes to a favourite, if there are any for this weather.
     * Each part is dealt from its own shuffled deck, so no line, opener, ending or subtitle
     * comes round again until the rest of its pool has had a turn.
     */
    private fun lineFor(slot: Long, salt: Long, d: Decks): Line {
        if (d.loved.isNotEmpty() && Math.floorMod(slot, 4L) == 1L) return deal(d.loved, Math.floorDiv(slot, 4L), salt * 11 + 5)
        val roll = Math.floorMod(mix(slot * 0x9E37 + salt), 100L)
        if (d.cores.isEmpty() || roll < 34) return deal(d.base, slot, salt * 11 + 1)
        val core = deal(d.cores, slot, salt * 11 + 2)
        val tail = deal(d.tails, slot, salt * 11 + 3)
        val sub = deal(d.subs, slot, salt * 11 + 4)
        val parts = if (roll < 67) listOf(core, tail) else {
            val start = deal(d.starts, slot, salt * 11 + 6)
            listOf(start, core) + if (start.length + core.length + tail.length <= MAX_THREE_PART) listOf(tail) else emptyList()
        }.filter { it.isNotEmpty() }
        val said = parts.filter { it.isNotEmpty() }
        return Line(said.joinToString(" "), sub, said)
    }

    /** The [slot]th card of an endless run of shuffled decks; a new deck never starts with the card the last one ended on. */
    internal fun <T> deal(list: List<T>, slot: Long, salt: Long): T {
        val n = list.size
        if (n == 1) return list[0]
        val cycle = Math.floorDiv(slot, n.toLong())
        val pos = Math.floorMod(slot, n.toLong()).toInt()
        val deck = order(n, cycle, salt)
        if (pos <= 1 && deck[0] == order(n, cycle - 1, salt)[n - 1]) {
            return list[deck[1 - pos]]
        }
        return list[deck[pos]]
    }

    private fun order(n: Int, cycle: Long, salt: Long): List<Int> = (0 until n).shuffled(Random(mix(cycle * 1_000_003L + salt)))

    /** SplitMix64 finaliser: neighbouring seeds give unrelated results (raw Random(seed) doesn't). */
    internal fun mix(x: Long): Long {
        var z = x + -0x61c8864680b583ebL
        z = (z xor (z ushr 30)) * -0x40a7b892e31b1a47L
        z = (z xor (z ushr 27)) * -0x6b2fb644ecceee15L
        return z xor (z ushr 31)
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
        AlertKind.DAILY to listOf(
            l("Today: {max}° / {min}°", "{summary}"),
            l("Morning. {max}° today, down to {min}°", "{summary}"),
            l("Your forecast: {max}° / {min}°", "{summary}"),
            l("Here's today: high of {max}°, low of {min}°", "{summary}"),
        ),
        AlertKind.RAIN to listOf(
            l("Rain in {m} min", "{i} rain from about {time}."),
            l("Washing in. Rain in {m} min", "{i} rain from about {time}."),
            l("Brolly time: {m} min", "{i} rain from about {time}."),
            l("It's about to rain", "{i} rain in {m} min, from about {time}."),
            l("{m} minutes of dry left", "{i} rain after that, from about {time}."),
        ),
        AlertKind.SNOW to listOf(
            l("Snow in {m} min", "Snow from about {time}."),
            l("Flakes on the way: {m} min", "Starting around {time}. Gloves at the ready."),
            l("It's about to snow", "{m} min to go, from about {time}. Mind the roads."),
        ),
        AlertKind.THUNDER to listOf(
            l("Thunderstorms nearby", "Storms possible around {time}. Stay off the golf course."),
            l("Rumbles on the way", "Thunderstorms possible around {time}. Unplug the telly."),
            l("Storms around {time}", "Best watched from indoors."),
        ),
        AlertKind.UMBRELLA to listOf(
            l("Take an umbrella", "{p}% chance of rain today, most likely around {time}."),
            l("Brolly by the door", "{p}% chance of rain, probably around {time}."),
            l("You'll want a coat with a hood", "{p}% chance of rain today, around {time}."),
        ),
        AlertKind.FROST to listOf(
            l("Frost tonight: {t}°", "The car will need scraping."),
            l("Down to {t}° tonight", "Find the scraper and bring the plants in."),
            l("A frosty one tonight: {t}°", "Allow five more minutes in the morning."),
        ),
        AlertKind.FREEZING_DAY to listOf(
            l("Freezing all day: {t}°", "It won't get above freezing. Layers."),
            l("Below zero all day: {t}°", "Hat, scarf, gloves, and mind the pavements."),
            l("{t}° at best today", "A thermals sort of day."),
        ),
        AlertKind.WIND to listOf(
            l("Gusts up to {g} mph", "Around {time}. Bring the bins in."),
            l("Hold on to your hat: {g} mph", "Strongest around {time}."),
            l("Blowy later: {g} mph gusts", "Around {time}. Check the trampoline."),
        ),
        AlertKind.HOT_DAY to listOf(
            l("Hot one today: {t}°", "Sun cream and water."),
            l("{t}° today", "Curtains shut, windows open later, ice lolly now."),
            l("Phew. {t}° today", "Find some shade and drink plenty."),
        ),
        AlertKind.HEATWAVE to listOf(
            l("Heatwave from {day}", "{n} days in a row at {t}° or more. Fans at the ready."),
            l("Hot spell coming on {day}", "{n} days at {t}° or more. Stock up on ice."),
            l("{n} hot days from {day}", "{t}° or more each day. Look in on the neighbours."),
        ),
        AlertKind.SUNSCREEN to listOf(
            l("UV {uv} today", "Sun cream on, especially around {time}."),
            l("Sun cream day: UV {uv}", "Strongest around {time}. Don't forget your ears."),
            l("Strong sun today: UV {uv}", "Hat and shade around {time}."),
        ),
        AlertKind.AIR to listOf(
            l("Air quality: {label}", "AQI {aqi} around {time}. Take it easy outdoors if you're sensitive."),
            l("The air's {label} today", "AQI {aqi} around {time}. Maybe save the run for later."),
        ),
        AlertKind.SNOW_DAY to listOf(
            l("Snow tomorrow: {cm} cm", "Might settle. Check before travelling."),
            l("{cm} cm of snow due tomorrow", "Find the sledge, and check the trains."),
            l("Wake up to snow? {cm} cm tomorrow", "It might settle. Leave extra time."),
        ),
        AlertKind.WARNING to listOf(
            l("{title}", "{body}"),
            l("Heads up: {title}", "{body}"),
        ),
        AlertKind.RAIN_STOP to listOf(
            l("Rain stops in {m} min", "Should be dry from about {time}."),
            l("Dry soon", "The rain should ease off around {time}."),
            l("Nearly over: {m} min", "Dry from about {time}."),
            l("Hold on, it's clearing", "Rain should stop in {m} min, around {time}."),
        ),
        AlertKind.POLLEN to listOf(
            l("Pollen: {level}", "{type} pollen is {level} around {time}. Antihistamines, maybe."),
            l("Hay fever alert", "{level} {type} pollen today."),
            l("Tissues at the ready", "{level} {type} pollen around {time}."),
        ),
        AlertKind.CUSTOM to listOf(
            l("{name}", "{detail}"),
        ),
        AlertKind.TEST to listOf(
            l("Mizzle alerts are on", "You'll hear from me when the weather does something."),
            l("Testing, testing", "Alerts are working. The sky has my full attention."),
        ),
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
            l("Snow incoming. Oh, bugger.", "Starting around {time}."),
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
            l("{t}° tonight. Freeze your arse off.", "The car will need scraping."),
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
            l("Hotter than Satan's arse today: {t}°", "Shade. Water. Don't be a hero."),
        ),
        AlertKind.HEATWAVE to listOf(
            l("Heatwave from {day}. Fuck me.", "{n} days at {t}°+. Britain is not ready."),
            l("Incoming heatwave shite from {day}", "{n} days of {t}°+. Hide the pasty bits."),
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
        val line = pool[Random(mix(nowMillis / 60_000L * 31 + kind.ordinal)).nextInt(pool.size)]
        fun sub(s: String) = vars.entries.fold(s) { acc, (k, v) -> acc.replace("{$k}", v) }
        return Line(sub(line.headline), sub(line.sub))
    }
}
