package io.github.monkeyddavid09.trackit.data

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume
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
 * Alpha10 route: moctale.in sits behind a Cloudflare JS challenge that
 * blocks plain HTTP fetches, so the page is loaded in a hidden WebView
 * (JS enabled, like a browser — the challenge passes the same way),
 * then document.body.innerText is extracted and parsed. Direct fetch
 * remains as fallback. Only on detail-page open, never prefetched.
 * Timeout/failure shows an honest link-out section, never fake data.
 * The JSON-LD aggregate is only ever a labelled single score, never
 * dressed up as the four-category meter.
 */
data class MoctaleMeter(
    val perfection: Int, val goForIt: Int, val timepass: Int, val skip: Int,
    val votesFor: Int = 0, val votesTotal: Int = 0,
    val url: String,
    /** JSON-LD aggregate fallback: single % with NO category breakdown. */
    val singleScore: Int? = null,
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
    if (raw.trim() == "<1") -1 else (raw.trim().toIntOrNull() ?: 0).coerceIn(0, 100)

/** Parse the meter from page HTML/text. Returns null when absent,
 *  "No Reviews Yet", or all-zero. Pure function (unit-tested). */
fun parseMoctaleMeter(html: String, url: String): MoctaleMeter? {
    // Strip tags + collapse whitespace; also unescape the RSC flight
    // payload quoting so the same pattern matches embedded JSON text.
    val text = html
        // Protect literal "<1%" (WebView innerText) from the tag stripper.
        .replace("<1%", "\u0001%")
        .replace(Regex("<script[\\s\\S]*?</script>"), " ")
        .replace(Regex("<style[\\s\\S]*?</style>"), " ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#x27;", "'").replace("&nbsp;", " ")
        .replace("\\\"", "\"")
        .replace("\u0001%", "<1%")
        .replace(Regex("\\s+"), " ")
    if (text.contains("Just a moment", ignoreCase = true) &&
        text.contains("Cloudflare", ignoreCase = true)
    ) return null
    val re = Regex(
        """Moctale Meter,?\s*(?:(<1|\d+)%\s*,\s*([\d,]+)\s*/\s*([\d,]+)\s*Votes|No Reviews Yet)\s*,?\s*Perfection\s*(<1|\d+)%\s*,?\s*Go for it\s*(<1|\d+)%\s*,?\s*Timepass\s*(<1|\d+)%\s*,?\s*Skip\s*(<1|\d+)%""",
        RegexOption.IGNORE_CASE,
    )
    // Loose form for rendered innerText (labels/values on separate
    // lines, punctuation varies): same fields, \D* between them.
    val loose = Regex(
        """Moctale Meter\D*?(<1|\d+)%\D*?([\d,]+)\s*/\s*([\d,]+)\s*Votes\D*?Perfection\D*?(<1|\d+)%\D*?Go for it\D*?(<1|\d+)%\D*?Timepass\D*?(<1|\d+)%\D*?Skip\D*?(<1|\d+)%""",
        RegexOption.IGNORE_CASE,
    )
    val m = re.find(text) ?: loose.find(text) ?: return null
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

/**
 * JSON-LD aggregateRating fallback: a single score % (ratingValue
 * against bestRating when present, else /100), labelled as such in
 * the UI — never presented as the four-category meter.
 */
fun parseMoctaleSingleScore(html: String, url: String): MoctaleMeter? {
    val idx = html.indexOf("aggregateRating")
    if (idx < 0) return null
    val window = html.substring(idx, minOf(html.length, idx + 500))
    val value = Regex(""""ratingValue"\s*:\s*"?([\d]+(?:\.[\d]+)?)""")
        .find(window)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
    val best = Regex(""""bestRating"\s*:\s*"?([\d]+(?:\.[\d]+)?)""")
        .find(window)?.groupValues?.get(1)?.toDoubleOrNull()
    val pct = when {
        best != null && best > 0 -> Math.round(value / best * 100).toInt()
        value in 1.0..100.0 -> Math.round(value).toInt()
        else -> return null
    }
    if (pct !in 1..100) return null
    return MoctaleMeter(0, 0, 0, 0, 0, 0, url, singleScore = pct)
}

/** Title/year guard for WebView innerText (no <title>/og tags). */
fun moctaleTextMatches(text: String, item: MediaItem): Boolean {
    val norm = { t: String ->
        t.lowercase().replace("&", "and").replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ").trim().removePrefix("the ")
    }
    val want = norm(item.title)
    if (want.isBlank() || !norm(text).contains(want)) return false
    val year = item.year
    if (year != null && !text.contains(year.toString())) return false
    return true
}

object MoctaleFetcher {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val POSITIVE_CACHE_MS = 7L * 24 * 60 * 60 * 1000
    private const val NEGATIVE_CACHE_MS = 24L * 60 * 60 * 1000

    suspend fun fetch(context: Context, item: MediaItem): MoctaleMeter? =
        guardedSection(context, "moctale") { fetchInternal(context, item) }

    private suspend fun fetchInternal(context: Context, item: MediaItem): MoctaleMeter? {
        val url = moctaleUrl(item) ?: return null
        val prefs = context.getSharedPreferences("trackit_moctale", Context.MODE_PRIVATE)
        val key = item.key
        prefs.getString(key, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                val age = System.currentTimeMillis() - o.l("ts")
                if ((o.has("perfection") || o.has("singleScore")) &&
                    age < POSITIVE_CACHE_MS
                ) {
                    return MoctaleMeter(
                        o.i("perfection"), o.i("goForIt"), o.i("timepass"), o.i("skip"),
                        o.i("votesFor"), o.i("votesTotal"), o.s("url") ?: url,
                        singleScore = o.i("singleScore").takeIf { it > 0 },
                    )
                }
                if (!o.has("perfection") && !o.has("singleScore") &&
                    age < NEGATIVE_CACHE_MS
                ) return null
            }
        }

        // 1) Hidden WebView (JS challenge passes like a browser).
        // 2) Direct fetch fallback. Either way title/year validated.
        var meter = fetchViaWebView(context, item, url)
        if (meter == null) {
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
            meter = html?.takeIf { moctalePageMatches(it, item) }?.let {
                parseMoctaleMeter(it, url) ?: parseMoctaleSingleScore(it, url)
            }
        }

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
                it.singleScore?.let { score -> addProperty("singleScore", score) }
            }
        }
        prefs.edit().putString(key, o.toString()).apply()
        return meter
    }

    /**
     * Load the Moctale page in a hidden WebView and extract the meter
     * from document.body.innerText. Polls a few times after load (the
     * Cloudflare challenge reloads the page once it passes), validates
     * title/year from document.title + og:title + body text, always
     * destroys the WebView, and times out honestly (null -> link-out).
     */
    private suspend fun fetchViaWebView(
        context: Context, item: MediaItem, url: String,
    ): MoctaleMeter? = withTimeoutOrNull(30_000L) {
        suspendCancellableCoroutine { cont ->
            val handler = Handler(Looper.getMainLooper())
            var webView: WebView? = null
            var finished = false
            var attempts = 0

            fun finish(meter: MoctaleMeter?) {
                if (finished) return
                finished = true
                handler.post {
                    runCatching {
                        webView?.stopLoading()
                        webView?.loadUrl("about:blank")
                        webView?.destroy()
                    }
                    webView = null
                }
                if (cont.isActive) cont.resume(meter)
            }

            fun extract() {
                val wv = webView ?: return finish(null)
                if (finished) return
                attempts++
                val js = "(function(){var og=document.querySelector(" +
                    "'meta[property=\"og:title\"]');" +
                    "return JSON.stringify({title:document.title||''," +
                    "og:og?og.content:''," +
                    "html:document.documentElement?document.documentElement.innerHTML:''," +
                    "text:document.body?document.body.innerText:''});})()"
                runCatching {
                    wv.evaluateJavascript(js) { raw ->
                        if (finished) return@evaluateJavascript
                        val payload = runCatching {
                            val inner = JsonParser.parseString(raw ?: "null")
                                .takeIf { it.isJsonPrimitive }?.asString
                            inner?.let { JsonParser.parseString(it).asJsonObject }
                        }.getOrNull()
                        val text = payload?.s("text") ?: ""
                        val title = payload?.s("title") ?: ""
                        val og = payload?.s("og") ?: ""
                        val html = payload?.s("html") ?: ""
                        val titleOk = moctaleTextMatches("$title $og $text", item)
                        val meter = if (titleOk) {
                            parseMoctaleMeter(text, url)
                                ?: parseMoctaleMeter(html, url)
                                ?: parseMoctaleSingleScore(html, url)
                        } else {
                            null
                        }
                        when {
                            meter != null -> finish(meter)
                            // Challenge page or still rendering: poll again.
                            attempts < 6 -> handler.postDelayed({ extract() }, 2500)
                            else -> finish(null)
                        }
                    }
                }.onFailure {
                    if (attempts < 6) handler.postDelayed({ extract() }, 2500)
                    else finish(null)
                }
            }

            cont.invokeOnCancellation { finish(null) }
            handler.post {
                runCatching {
                    CookieManager.getInstance().setAcceptCookie(true)
                    val wv = WebView(context)
                    webView = wv
                    wv.settings.javaScriptEnabled = true
                    wv.settings.domStorageEnabled = true
                    wv.settings.blockNetworkImage = true
                    wv.settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                    wv.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, pageUrl: String?) {
                            // Let the meter render / challenge settle.
                            handler.postDelayed({ extract() }, 2000)
                        }

                        // Alpha12: a WebView renderer death must NEVER
                        // close the app (default behaviour kills the
                        // process). Report failure, section link-outs.
                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: android.webkit.RenderProcessGoneDetail?,
                        ): Boolean {
                            finish(null)
                            return true
                        }

                        override fun onReceivedError(
                            view: WebView?, request: WebResourceRequest?,
                            error: WebResourceError?,
                        ) {
                            if (request?.isForMainFrame == true && attempts >= 2) {
                                finish(null)
                            }
                        }
                    }
                    wv.loadUrl(url)
                }.onFailure { finish(null) }
            }
        }
    }
}
