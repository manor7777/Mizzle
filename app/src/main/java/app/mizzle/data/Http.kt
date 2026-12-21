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

/** Like runCatching, but never swallows coroutine cancellation. */
inline fun <T> attempt(block: () -> T): Result<T> = try {
    Result.success(block())
} catch (e: CancellationException) {
    throw e
} catch (e: Throwable) {
    Result.failure(e)
}

class HttpException(val code: Int, message: String) : IOException(message)

/** Per-load behaviour: cap how old a cached answer may be, or never touch the network. */
class HttpPolicy(val maxTtlMs: Long = Long.MAX_VALUE, val cacheOnly: Boolean = false) : AbstractCoroutineContextElement(Key) {
    companion object Key : CoroutineContext.Key<HttpPolicy>
    /** Time of the oldest cached answer used because the network failed (0 = none). */
    val staleSince = AtomicLong(0)
    /** Set once any answer has come over the network. */
    @Volatile var usedNetwork = false
    /** The last network error that forced a cached answer or a failure, for the background log. */
    @Volatile var lastError: String? = null
    fun noteStale(t: Long) { staleSince.updateAndGet { if (it == 0L || t < it) t else it } }
}

object Http {
    private const val USER_AGENT = "Mizzle/1.0 (personal Android weather app)"
    private const val MAX_STALE_MS = 3 * 60 * 60_000L
    private var dir: File? = null

    fun init(ctx: Context) {
        val d = File(ctx.cacheDir, "http").also { it.mkdirs() }
        dir = d
        // Drop cache files nobody could use any more (older than the stale limit).
        Thread {
            val cutoff = System.currentTimeMillis() - 24 * 60 * 60_000L
            d.listFiles()?.forEach { if (it.lastModified() < cutoff) it.delete() }
        }.start()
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
    suspend fun get(url: String, ttlMs: Long = 0, headers: Map<String, String> = emptyMap()): String {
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
        for (attempt in 0..2) {
            try {
                val body = fetch(url, headers)
                policy?.usedNetwork = true
                if (f != null) withContext(Dispatchers.IO) { runCatching { writeAtomically(f, body) } }
                return body
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                last = e
                if (e is HttpException && e.code in 400..499) break // retrying won't help
                // Right after the phone wakes, Wi-Fi can take a few seconds to come back, so back off a little.
                if (attempt < 2) delay(if (attempt == 0) 1_000L else 2_500L)
            }
        }
        policy?.lastError = "${last?.javaClass?.simpleName}: ${last?.message?.take(80)}"
        if (f != null && cachedAt > 0 && now - cachedAt < MAX_STALE_MS) {
            policy?.noteStale(cachedAt)
            return read(f)
        }
        throw last ?: IOException("request failed")
    }

    private suspend fun read(f: File): String = withContext(Dispatchers.IO) { f.readText() }

    /**
     * The app and the widget job can read the same cache file at once. Write to a temp file in the same
     * directory and rename it over the old one, so a reader sees either the old copy or the new one, never half.
     */
    private fun writeAtomically(f: File, text: String) {
        val tmp = File.createTempFile(f.name, ".tmp", f.parentFile)
        try {
            tmp.writeText(text)
            if (!tmp.renameTo(f)) throw IOException("rename failed")
        } finally {
            tmp.delete() // no-op once renamed
        }
    }

    private suspend fun fetch(url: String, headers: Map<String, String>): String = withContext(Dispatchers.IO) {
        val conn = URL(url).openConnection() as HttpURLConnection
        try {
            conn.connectTimeout = 10_000
            conn.readTimeout = 15_000
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.setRequestProperty("Accept", "application/json, application/xml, */*")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val body = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw HttpException(code, "HTTP $code: ${body.take(200)}")
            }
            val text = conn.inputStream.bufferedReader().use { it.readText() }
            // A Wi-Fi sign-in page comes back as a "success"; don't cache or parse it.
            val head = text.trimStart().take(15).lowercase()
            if (head.startsWith("<!doctype html") || head.startsWith("<html")) throw IOException("Unexpected web page")
            text
        } finally {
            conn.disconnect()
        }
    }
}
