package app.mizzle.data

import android.util.Xml
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader

/** Met Office National Severe Weather Warnings (UK-wide RSS feed). */
object Warnings {
    private const val UK_FEED = "https://www.metoffice.gov.uk/public/data/PWSCache/WarningsRSS/Region/UK"

    suspend fun fetch(): List<Warning> = parse(Http.get(UK_FEED, 15 * 60_000L))

    internal fun parse(xml: String): List<Warning> {
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))
        val out = ArrayList<Warning>()
        var inItem = false
        var tag: String? = null
        var title = ""; var desc = ""; var link = ""; var guid = ""
        while (parser.eventType != XmlPullParser.END_DOCUMENT) {
            when (parser.eventType) {
                XmlPullParser.START_TAG -> {
                    tag = parser.name
                    if (tag == "item") { inItem = true; title = ""; desc = ""; link = ""; guid = "" }
                }
                XmlPullParser.TEXT, XmlPullParser.CDSECT -> if (inItem) {
                    val t = parser.text.orEmpty()
                    when (tag) {
                        "title" -> title += t
                        "description" -> desc += t
                        "link" -> link += t
                        "guid" -> guid += t
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "item") {
                        inItem = false
                        val level = levelOf(title)
                        val id = guid.ifBlank { link.ifBlank { title } }.trim()
                        out += Warning(id, title.trim(), stripHtml(desc), level, link.trim().ifBlank { null })
                    }
                    tag = null
                }
            }
            parser.next()
        }
        return out
    }

    private val RED = Regex("\\bred\\b", RegexOption.IGNORE_CASE)
    private val AMBER = Regex("\\bamber\\b", RegexOption.IGNORE_CASE)

    /** Match whole words, so "scattered" or "considered" aren't mistaken for a red warning. */
    internal fun levelOf(title: String): WarningLevel {
        val t = title.trim().lowercase()
        return when {
            t.startsWith("red") -> WarningLevel.RED
            t.startsWith("amber") -> WarningLevel.AMBER
            t.startsWith("yellow") -> WarningLevel.YELLOW
            RED.containsMatchIn(t) -> WarningLevel.RED
            AMBER.containsMatchIn(t) -> WarningLevel.AMBER
            else -> WarningLevel.YELLOW
        }
    }

    private fun stripHtml(s: String) =
        s.replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
}
