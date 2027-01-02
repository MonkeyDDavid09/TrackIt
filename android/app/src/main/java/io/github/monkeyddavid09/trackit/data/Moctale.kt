package io.github.monkeyddavid09.trackit.data

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.text.Normalizer
import java.util.concurrent.TimeUnit

/**
 * Moctale Meter (moctale.in) — Perfection / Go For It / Timepass / Skip %.
 *
 * Public page: https://www.moctale.in/content/{slug}-{year}
 * Meter text pattern (verified from search-index extracts 2027-01-02):
 *   "Moctale Meter, 80%, 6510/8136 Votes, Perfection 80%, Go for it 20%,
 *    Timepass <1%, Skip 0%"
 * Leading % is the largest category (not always Perfection).
 *
 * Honesty: moctale.in sits behind a Cloudflare managed challenge that
 * blocked every fetch from the build VM (403 "Just a moment…"). A phone on
 * Indian mobile data may pass; if it does not, the meter hides gracefully
 * and only a "Moctale ↗" link-out pill shows. Data is NEVER faked and the
 * structured-data aggregate (Rating: X/100) is never presented as meter.
 */
data class MoctaleMeter(
    val perfection: Int, val goForIt: Int, val timepass: Int, val skip: Int,
    val votesFor: Int = 0, val votesTotal: Int = 0,
    val url: String,
) {
    val leadingLabel: String
        get() = listOf(
            "Perfection" to perfection, "Go For It" to goForIt,
            "Timepass" to timepass, "Skip" to skip,
        ).maxByOrNull { it.second }?.first ?: "Perfection"
    val leadingPct: Int
        get() = maxOf(perfection, goForIt, timepass, skip)
}

/** Moctale slug rules (observed): lowercase, spaces->hyphens, articles
 *  kept, punctuation dropped (not verbalised), numbers kept, year suffix. */
fun moctaleSlug(title: String, year: Int?): String? {
    if (title.isBlank() || year == null || year <= 0) return null
    val ascii = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    val slug = ascii.lowercase()
        .replace("&", " ")
        .replace(Regex("[^a-z0-9 ]"), "")
        .trim()
        .replace(Regex("\\s+"), "-")
    if (slug.isBlank()) return null
    return "$slug-$year"
}

fun moctaleUrl(item: MediaItem): String? =
    moctaleSlug(item.title, item.year)?.let { "https://www.moctale.in/content/$it" }

/** "<1%" is kept as -1 so the UI can show <1% instead of a fake 0%. */
private fun pctValue(raw: String): Int =
    if (raw.trim() == "<1") -1 else raw.trim().toIntOrNull() ?: 0

/** Parse the meter from page HTML/text. Returns null when absent,
 *  "No Reviews Yet", or all-zero. Pure function (unit-tested). */
fun parseMoctaleMeter(html: String, url: String): MoctaleMeter? {
    // Strip tags + collapse whitespace; also unescape the RSC flight
    // payload quoting so the same pattern matches embedded JSON text.
    val text = html
        .replace(Regex("<script[\\s\\S]*?</script>"), " ")
        .replace(Regex("<style[\\s\\S]*?</style>"), " ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#x27;", "'").replace("&nbsp;", " ")
        .replace("\\\"", "\"")
        .replace(Regex("\\s+"), " ")
    if (text.contains("Just a moment", ignoreCase = true) &&
        text.contains("Cloudflare", ignoreCase = true)
    ) return null
    val re = Regex(
        """Moctale Meter,?\s*(?:(<1|\d+)%\s*,\s*([\d,]+)\s*/\s*([\d,]+)\s*Votes|No Reviews Yet)\s*,?\s*Perfection\s*(<1|\d+)%\s*,?\s*Go for it\s*(<1|\d+)%\s*,?\s*Timepass\s*(<1|\d+)%\s*,?\s*Skip\s*(<1|\d+)%""",
        RegexOption.IGNORE_CASE,
    )
    val m = re.find(text) ?: return null
    val perfection = pctValue(m.groupValues[4])
    val goForIt = pctValue(m.groupValues[5])
    val timepass = pctValue(m.groupValues[6])
    val skip = pctValue(m.groupValues[7])
    if (maxOf(perfection, goForIt, timepass, skip) <= 0) return null
    val votesFor = m.groupValues[2].replace(",", "").toIntOrNull() ?: 0
    val votesTotal = m.groupValues[3].replace(",", "").toIntOrNull() ?: 0
    if (votesTotal <= 0) return null // "No Reviews Yet" state = no data
    return MoctaleMeter(perfection, goForIt, timepass, skip, votesFor, votesTotal, url)
}

/** Title/year guard: the fetched page must actually be this title
 *  (slug collisions exist, e.g. same title different year). */
fun moctalePageMatches(html: String, item: MediaItem): Boolean {
    val titleTag = Regex("<title[^>]*>([\\s\\S]*?)</title>", RegexOption.IGNORE_CASE)
        .find(html)?.groupValues?.get(1)
        ?: Regex(
            """property=["']og:title["'][^>]*content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        ).find(html)?.groupValues?.get(1)
        ?: return false
    val norm = { t: String ->
        t.lowercase().replace("&", "and").replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ").trim().removePrefix("the ")
    }
    val pageTitle = norm(titleTag)
    val want = norm(item.title)
    if (want.isBlank() || !pageTitle.contains(want)) return false
    val year = item.year
    if (year != null && !titleTag.contains(year.toString()) &&
        !html.take(20000).contains(year.toString())
    ) return false
    return true
}

object MoctaleFetcher {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val POSITIVE_CACHE_MS = 7L * 24 * 60 * 60 * 1000
    private const val NEGATIVE_CACHE_MS = 24L * 60 * 60 * 1000

    suspend fun fetch(context: Context, item: MediaItem): MoctaleMeter? {
        val url = moctaleUrl(item) ?: return null
        val prefs = context.getSharedPreferences("trackit_moctale", Context.MODE_PRIVATE)
        val key = item.key
        prefs.getString(key, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                val age = System.currentTimeMillis() - o.l("ts")
                if (o.has("perfection") && age < POSITIVE_CACHE_MS) {
                    return MoctaleMeter(
                        o.i("perfection"), o.i("goForIt"), o.i("timepass"), o.i("skip"),
                        o.i("votesFor"), o.i("votesTotal"), o.s("url") ?: url,
                    )
                }
                if (!o.has("perfection") && age < NEGATIVE_CACHE_MS) return null
            }
        }

        val html = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36",
                    )
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "en-IN,en;q=0.9")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull()
        }

        val meter = html?.takeIf { moctalePageMatches(it, item) }
            ?.let { parseMoctaleMeter(it, url) }

        // Cache positive 7d; blocked/missing 1d (no retry storm on 403).
        val o = JsonObject().apply {
            addProperty("ts", System.currentTimeMillis())
            meter?.let {
                addProperty("perfection", it.perfection)
                addProperty("goForIt", it.goForIt)
                addProperty("timepass", it.timepass)
                addProperty("skip", it.skip)
                addProperty("votesFor", it.votesFor)
                addProperty("votesTotal", it.votesTotal)
                addProperty("url", it.url)
            }
        }
        prefs.edit().putString(key, o.toString()).apply()
        return meter
    }
}
