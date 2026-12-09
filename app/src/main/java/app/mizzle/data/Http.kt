package app.mizzle.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.AbstractCoroutineContextElement
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.coroutineContext

class HttpException(val code: Int, message: String) : IOException(message)

/** Per-load behaviour: cap how old a cached answer may be, or never touch the network. */
class HttpPolicy(val maxTtlMs: Long = Long.MAX_VALUE, val cacheOnly: Boolean = false) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<HttpPolicy>
    /** Time of the oldest cached answer used because the network failed (0 = none). */
    val staleSince = AtomicLong(0)
    fun noteStale(t: Long) { staleSince.updateAndGet { if (it == 0L || t < it) t else it } }
}

object Http {
    private const val USER_AGENT = "Mizzle/1.0 (personal Android weather app)"
    private const val MAX_STALE_MS = 3 * 60 * 60_000L
    private var dir: File? = null

    fun init(ctx: Context) {
        dir = File(ctx.cacheDir, "http").also { it.mkdirs() }
    }

    private fun file(url: String): File? {
        val d = dir ?: return null
        val h = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(d, h)
    }

    /**
     * GET with an on-disk cache. A cached copy younger than [ttlMs] is returned without touching the network.
     * If the network fails (after a retry), a cached copy up to 3 hours old is returned instead of an error.
     */
    suspend fun get(url: String, ttlMs: Long = 0): String {
        val policy = coroutineContext[HttpPolicy]
        val f = if (ttlMs > 0 || policy?.cacheOnly == true) file(url) else null
        val now = System.currentTimeMillis()
        val cachedAt = if (f != null && f.exists()) f.lastModified() else 0L
        val ttl = minOf(ttlMs, policy?.maxTtlMs ?: Long.MAX_VALUE)
        if (f != null && cachedAt > 0) {
            if (policy?.cacheOnly == true) return read(f)
            if (now - cachedAt < ttl) return read(f)
        }
        if (policy?.cacheOnly == true) throw IOException("not cached")
        var last: Exception? = null
        for (attempt in 0..1) {
            try {
                val body = fetch(url)
                if (f != null) runCatching { f.writeText(body) }
                return body
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (e is HttpException && e.code in 400..499) break // retrying won't help
                if (attempt == 0) delay(800)
            }
        }
        if (f != null && cachedAt > 0 && now - cachedAt < MAX_STALE_MS) {
            policy?.noteStale(cachedAt)
            return read(f)
        }
        throw last ?: IOException("request failed")
    }

    private suspend fun read(f: File): String = withContext(Dispatchers.IO) { f.readText() }

    private suspend fun fetch(url: String): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json, application/xml, */*")
            val code = conn.responseCode
            if (code !in 200..299) {
                val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw HttpException(code, "HTTP $code: ${body.take(200)}")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
