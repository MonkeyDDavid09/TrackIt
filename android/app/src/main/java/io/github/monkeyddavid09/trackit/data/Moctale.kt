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
import kotlinx.coroutines.sync.withLock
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

/** Moctale site search — the only link-out used when no content URL
 *  has been validated (a guessed slug can land on content-not-found). */
fun moctaleSearchUrl(item: MediaItem): String =
    "https://www.moctale.in/search?q=" +
        java.net.URLEncoder.encode(item.title, "UTF-8")

private val NUMERAL_WORDS = mapOf(
    "1" to "one", "2" to "two", "3" to "three", "4" to "four",
    "5" to "five", "6" to "six", "7" to "seven", "8" to "eight",
    "9" to "nine", "10" to "ten",
)

/**
 * Slug variants (alpha13 fix): Moctale spells part numbers out
 * ("Ramayana: Part 1" -> ramayana-part-one-2026, verified live),
 * drops "&" (mummy-me-2010) and apostrophes (schindlers-list-1993),
 * keeps articles (the-death-of-robin-hood-2026) but not always.
 * Generate every plausible form; each is title/year-validated
 * before acceptance, and the corrected slug is cached.
 */
fun moctaleSlugVariants(item: MediaItem): List<String> {
    val titles = linkedSetOf(item.title)
    // Hyphen kept as word break: X-Men -> x-men (base slug joins it).
    titles += item.title.replace("-", " ")
    titles += item.title.substringBefore(":").trim()
    if (item.slug.isNotBlank()) {
        titles += item.slug.replace("-", " ")
            .replace(Regex("-\\d{4}$"), "")
    }
    val out = linkedSetOf<String>()
    for (title in titles) {
        val base = moctaleSlug(title, item.year) ?: continue
        val stem = base.removeSuffix("-${item.year}")
        val stems = linkedSetOf(stem)
        // Numeral <-> word swaps (part 1 <-> part one, chapter 2...).
        for ((digit, word) in NUMERAL_WORDS) {
            if (stem.split("-").contains(digit)) {
                stems += stem.split("-")
                    .joinToString("-") { if (it == digit) word else it }
            }
            if (stem.split("-").contains(word)) {
                stems += stem.split("-")
                    .joinToString("-") { if (it == word) digit else it }
            }
        }
        // "&" as "and" (base drops it) and article dropped/kept.
        if (title.contains("&")) {
            moctaleSlug(title.replace("&", "and"), item.year)
                ?.removeSuffix("-${item.year}")?.let { stems += it }
        }
        stems.toList().forEach { st ->
            if (st.startsWith("the-")) stems += st.removePrefix("the-")
        }
        for (st in stems) {
            out += "$st-${item.year}"
            // Moctale year can differ by one (Aakasamlo: Trakt 2025,
            // Moctale slug -2026) — alpha14.
            item.year?.let { y -> out += "$st-${y + 1}"; out += "$st-${y - 1}" }
            out += st
        }
    }
    return out.toList()
}

fun moctaleUrlVariants(item: MediaItem): List<String> =
    moctaleSlugVariants(item).map { "https://www.moctale.in/content/$it" }

/** Extract /content/ slugs from a Moctale search page, best first:
 *  slug must contain the title words (numerals normalised) and,
 *  when present, the year. */
fun parseMoctaleSearchSlugs(html: String, item: MediaItem): List<String> {
    val slugs = Regex("""/content/([a-z0-9][a-z0-9\-]*)""")
        .findAll(html).map { it.groupValues[1] }.distinct().toList()
    fun normWords(t: String): List<String> = t.lowercase()
        .replace("&", " and ").replace(Regex("[^a-z0-9 ]"), " ")
        .split(Regex("\\s+")).filter { it.isNotBlank() && it != "the" }
        .map { w -> NUMERAL_WORDS.entries.firstOrNull { it.value == w }?.key ?: w }
    val want = normWords(item.title)
    if (want.isEmpty()) return emptyList()
    return slugs.filter { slug ->
        val words = normWords(slug.replace("-", " "))
        want.all { it in words } &&
            (item.year == null || item.year.toString() in words ||
                slug == want.joinToString("-"))
    }.sortedByDescending { slug ->
        (if (item.year != null && slug.endsWith("-${item.year}")) 2 else 0) +
            (if (slug.split("-").size == want.size + 1) 1 else 0)
    }
}

/** "<1%" is kept as -1 so the UI can show <1% instead of a fake 0%. */
private fun pctValue(raw: String): Int =
    if (raw.trim() == "<1") -1 else (raw.trim().toIntOrNull() ?: 0).coerceIn(0, 100)

/** Parse one meter snippet, order-independent, comma format:
 *  "Moctale Meter, 87%, 9375/10787 Votes, Perfection, 87%,
 *   Go for it, 13%, Timepass, <1%, Skip, <1%" (real format,
 *  verified from search index 2027-01-02). Alpha13 regex required
 *  "Perfection 87%" (no comma) in visible text only — the canonical
 *  string lives in an aria-label / RSC script payload, which the
 *  old tag/script stripping destroyed. That is why NO item loaded. */
fun parseMoctaleSnippet(snippet: String, url: String): MoctaleMeter? {
    val t = snippet.replace("\\u003c", "<").replace("\\u003e", ">")
        .replace("\\u0026", "&").replace("\\/", "/")
        .replace("\\\"", "\"")
        .replace("&lt;", "<").replace("&amp;", "&")
    if (!t.contains("Moctale Meter", ignoreCase = true)) return null
    fun cat(label: String): Int? = Regex(
        label + "[^0-9<]{0,10}(<1|\\d+)\\s*%", RegexOption.IGNORE_CASE,
    ).find(t)?.groupValues?.get(1)?.let { pctValue(it) }
    val perfection = cat("Perfection") ?: return null
    val goForIt = cat("Go for it") ?: return null
    val timepass = cat("Timepass") ?: return null
    val skip = cat("Skip") ?: return null
    if (maxOf(perfection, goForIt, timepass, skip) <= 0) return null
    val votes = Regex("([\\d,]+)\\s*/\\s*([\\d,]+)\\s*Votes", RegexOption.IGNORE_CASE)
        .find(t)
    val votesFor = votes?.groupValues?.get(1)?.replace(",", "")?.toIntOrNull() ?: 0
    val votesTotal = votes?.groupValues?.get(2)?.replace(",", "")?.toIntOrNull() ?: 0
    // Alpha15: votes are NOT required for a breakdown. Some pages
    // render the four categories before/without the "x/y Votes"
    // string in the extracted snippet; requiring votes made the
    // parser reject a real breakdown and fall back to the JSON-LD
    // headline ("97% on Moctale, breakdown unavailable" — Iron Man 2).
    // Accept when categories sum to ~100 ( <1% counts as 0 ).
    val sum = listOf(perfection, goForIt, timepass, skip)
        .sumOf { it.coerceAtLeast(0) }
    if (votesTotal <= 0 && sum !in 90..110) return null
    return MoctaleMeter(perfection, goForIt, timepass, skip, votesFor, votesTotal, url)
}

/** Parse the meter from page HTML/text: raw snippets first
 *  (aria-label / RSC script / JSON), stripped visible text second. */
fun parseMoctaleMeter(html: String, url: String): MoctaleMeter? {
    var idx = 0
    while (true) {
        val at = html.indexOf("Moctale Meter", idx, ignoreCase = true)
        if (at < 0) break
        val snippet = html.substring(at, minOf(html.length, at + 900))
        parseMoctaleSnippet(snippet, url)?.let { return it }
        idx = at + 12
    }
    val text = html
        .replace("<1%", "\u0001%")
        .replace(Regex("<script[\\s\\S]*?</script>"), " ")
        .replace(Regex("<style[\\s\\S]*?</style>"), " ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
        .replace("&quot;", "\"").replace("&#x27;", "'").replace("&nbsp;", " ")
        .replace("\\\"", "\"")
        .replace("\u0001%", "<1%")
        .replace(Regex("\\s+"), " ")
    if (text.contains("Just a moment", ignoreCase = true)) return null
    val at = text.indexOf("Moctale Meter", ignoreCase = true)
    if (at < 0) return null
    return parseMoctaleSnippet(
        text.substring(at, minOf(text.length, at + 900)), url,
    )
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
            .split(Regex("\\s+")).filter { it.isNotBlank() }
            .joinToString(" ") { w ->
                NUMERAL_WORDS.entries.firstOrNull { it.value == w }?.key ?: w
            }
            .removePrefix("the ")
    }
    val want = norm(item.title)
    if (want.isBlank() || !norm(text).contains(want)) return false
    val year = item.year
    if (year != null && !text.contains(year.toString())) return false
    return true
}

object MoctaleFetcher {
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val POSITIVE_CACHE_MS = 14L * 24 * 60 * 60 * 1000 // alpha16: successes cached long
    private const val NEGATIVE_CACHE_MS = 15L * 60 * 1000 // alpha16: failures retry soon

    suspend fun fetch(context: Context, item: MediaItem): MoctaleMeter? =
        guardedSection(context, "moctale") { fetchInternal(context, item) }

    /** Validated content URL from cache, if a previous fetch found
     *  the real slug. Link-out uses this or site search — never a
     *  guessed slug (content-not-found bug). */
    fun cachedUrl(context: Context, item: MediaItem): String? {
        val prefs = context.getSharedPreferences(
            "trackit_moctale", Context.MODE_PRIVATE,
        )
        val raw = prefs.getString(item.key, null) ?: return null
        return runCatching {
            JsonParser.parseString(raw).asJsonObject.s("url")
        }.getOrNull()?.takeIf { it.contains("/content/") }
    }

    private suspend fun fetchInternal(context: Context, item: MediaItem): MoctaleMeter? {
        val variants = moctaleUrlVariants(item)
        if (variants.isEmpty()) return null
        val prefs = context.getSharedPreferences("trackit_moctale", Context.MODE_PRIVATE)
        val key = item.key
        var cachedValidatedUrl: String? = null
        prefs.getString(key, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                val age = System.currentTimeMillis() - o.l("ts")
                cachedValidatedUrl = o.s("url")
                // Alpha15: a cached headline-only result must NOT
                // stick for 7 days — refetch for the breakdown.
                if (o.has("perfection") && o.i("perfection") + o.i("goForIt") +
                    o.i("timepass") + o.i("skip") > 0 &&
                    age < POSITIVE_CACHE_MS
                ) {
                    return MoctaleMeter(
                        o.i("perfection"), o.i("goForIt"), o.i("timepass"), o.i("skip"),
                        o.i("votesFor"), o.i("votesTotal"),
                        o.s("url") ?: variants.first(),
                        singleScore = o.i("singleScore").takeIf { it > 0 },
                    )
                }
                if (!o.has("perfection") && !o.has("singleScore") &&
                    age < NEGATIVE_CACHE_MS && o.i("v") >= 16
                ) return null
            }
        }

        // Alpha14: direct fetch is Cloudflare-challenged (403
        // Cf-Mitigated) for every UA — one probe only, then straight
        // to the attached WebView which can pass the challenge.
        // Slug discovery happens INSIDE the cleared WebView (search
        // page), because plain-HTTP search always 403s (alpha13 bug).
        val candidates = (listOfNotNull(cachedValidatedUrl) + variants)
            .distinct()
        var meter: MoctaleMeter? = null
        var validatedUrl: String? = cachedValidatedUrl
        val probe = directFetch(candidates.first())
        if (probe != null && moctalePageMatches(probe, item)) {
            validatedUrl = candidates.first()
            meter = parseMoctaleMeter(probe, candidates.first())
            // Headline-only from direct fetch: keep hunting breakdown
            // in the WebView; single score is last resort only.
        }
        if (meter == null) {
            meter = fetchViaWebView(context, item, candidates)
            if (meter != null) validatedUrl = meter.url
        }
        val o = JsonObject().apply {
            addProperty("ts", System.currentTimeMillis())
            addProperty("v", 16)
            (meter?.url ?: validatedUrl)?.let { addProperty("url", it) }
            meter?.let {
                addProperty("perfection", it.perfection)
                addProperty("goForIt", it.goForIt)
                addProperty("timepass", it.timepass)
                addProperty("skip", it.skip)
                addProperty("votesFor", it.votesFor)
                addProperty("votesTotal", it.votesTotal)
                it.singleScore?.let { score -> addProperty("singleScore", score) }
            }
        }
        prefs.edit().putString(key, o.toString()).apply()
        return meter
    }

    private suspend fun directFetch(url: String): String? =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url)
                    .header("Accept", "text/html,application/xhtml+xml")
                    .header("Accept-Language", "en-IN,en;q=0.9")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull()
        }

    /**
     * Alpha16 persistent warmed WebView session. Alpha14/15 created
     * and DESTROYED a WebView per title: every detail open repaid
     * the Cloudflare challenge from scratch, and on Jio that often
     * timed out — hit-or-miss. Now ONE WebView lives for the
     * process, attached alpha=0 (exactly invisible; 0.02f ghosted
     * the login page over detail), clearance cookie + warmed
     * session reused across titles, fetches serialised by mutex,
     * slug variants retried in the same cleared session, site
     * search fallback, then a second pass on the first candidate.
     * Renderer death drops the session; next fetch recreates it.
     */
    private val sessionMutex = kotlinx.coroutines.sync.Mutex()
    private var sessionWebView: WebView? = null
    private var sessionWarmed = false

    /** Prefetch/warm on detail open: start clearance early. */
    fun warmUp(context: Context) {
        if (sessionWarmed) return
        Handler(Looper.getMainLooper()).post {
            runCatching { obtainWebView(context)?.loadUrl("https://www.moctale.in/") }
        }
    }

    private fun obtainWebView(context: Context): WebView? {
        val activity = context as? android.app.Activity ?: return sessionWebView
        val decor = activity.window?.decorView as? android.view.ViewGroup
            ?: return sessionWebView
        var wv = sessionWebView
        if (wv == null) {
            val cm = CookieManager.getInstance()
            cm.setAcceptCookie(true)
            wv = WebView(activity)
            cm.setAcceptThirdPartyCookies(wv, true)
            wv.settings.javaScriptEnabled = true
            wv.settings.domStorageEnabled = true
            wv.settings.blockNetworkImage = false
            wv.settings.userAgentString = wv.settings.userAgentString
                .replace("; wv", "")
            sessionWebView = wv
        }
        // Exactly invisible, never touchable/focusable/a11y-visible.
        wv.alpha = 0f
        wv.setBackgroundColor(android.graphics.Color.TRANSPARENT)
        wv.isClickable = false
        wv.isFocusable = false
        wv.importantForAccessibility =
            android.view.View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if (wv.parent !== decor) {
            (wv.parent as? android.view.ViewGroup)?.removeView(wv)
            decor.addView(wv, android.view.ViewGroup.LayoutParams(720, 1280))
        }
        return wv
    }

    private suspend fun fetchViaWebView(
        context: Context, item: MediaItem, candidates: List<String>,
    ): MoctaleMeter? = sessionMutex.withLock {
        withTimeoutOrNull(75_000L) {
            suspendCancellableCoroutine { cont ->
                val handler = Handler(Looper.getMainLooper())
                var finished = false
                var candidateIdx = 0
                var searched = false
                var secondPass = false
                var realPagePolls = 0
                var pendingSingle: MoctaleMeter? = null
                var currentUrl = candidates.firstOrNull()
                    ?: return@suspendCancellableCoroutine
                val maxCandidates = minOf(candidates.size, 6)

                fun finish(meter: MoctaleMeter?) {
                    if (finished) return
                    finished = true
                    handler.post {
                        runCatching {
                            CookieManager.getInstance().flush()
                            // Keep the warmed session alive for the
                            // next title; only stop this load.
                            sessionWebView?.stopLoading()
                            if (meter != null) sessionWarmed = true
                        }
                    }
                    if (cont.isActive) cont.resume(meter)
                }

                fun loadNext() {
                    candidateIdx++
                    realPagePolls = 0
                    if (candidateIdx >= maxCandidates) {
                        if (!secondPass && pendingSingle == null) {
                            // Clearance may have landed during the
                            // variant hunt: retry first candidate.
                            secondPass = true
                            candidateIdx = 0
                            currentUrl = candidates[0]
                            sessionWebView?.loadUrl(currentUrl)
                            return
                        }
                        finish(pendingSingle); return
                    }
                    currentUrl = candidates[candidateIdx]
                    sessionWebView?.loadUrl(currentUrl)
                }

                fun extract() {
                    val wv = sessionWebView ?: return finish(pendingSingle)
                    if (finished) return
                    val js = "(function(){var out={url:location.href," +
                        "title:document.title||'',labels:[],ld:[],snips:[],links:[]};" +
                        "document.querySelectorAll('[aria-label],[title]')" +
                        ".forEach(function(e){var v=e.getAttribute('aria-label')||" +
                        "e.getAttribute('title')||'';" +
                        "if(/Moctale Meter|Perfection/i.test(v))out.labels.push(v);});" +
                        "document.querySelectorAll('script[type=\"application/ld+json\"]')" +
                        ".forEach(function(s){out.ld.push(s.textContent.slice(0,2500));});" +
                        "function grab(t){var i=0;while(out.snips.length<24){" +
                        "var j=t.indexOf('Moctale Meter',i);if(j<0)break;" +
                        "out.snips.push(t.slice(Math.max(0,j-30),j+700));i=j+12;}" +
                        "var k=t.indexOf('Perfection');" +
                        "if(k>=0)out.snips.push('Moctale Meter '+t.slice(k,k+500));}" +
                        "grab(document.body?document.body.textContent:'');" +
                        "document.querySelectorAll('script')" +
                        ".forEach(function(s){grab(s.textContent);});" +
                        "document.querySelectorAll('a[href*=\"/content/\"]')" +
                        ".forEach(function(a){out.links.push(a.getAttribute('href'));});" +
                        "var t=document.body?document.body.textContent:'';" +
                        "out.head=t.slice(0,1500);return JSON.stringify(out);})()"
                    runCatching {
                        wv.evaluateJavascript(js) { raw ->
                            if (finished) return@evaluateJavascript
                            val payload = runCatching {
                                val inner = JsonParser.parseString(raw ?: "null")
                                    .takeIf { it.isJsonPrimitive }?.asString
                                inner?.let { JsonParser.parseString(it).asJsonObject }
                            }.getOrNull()
                            val title = payload?.s("title") ?: ""
                            val pageUrl = payload?.s("url") ?: currentUrl
                            val challenge = title.contains("Just a moment", true) ||
                                pageUrl.contains("challenges.cloudflare.com")
                            if (challenge) {
                                handler.postDelayed({ extract() }, 1500)
                                return@evaluateJavascript
                            }
                            if (pageUrl.contains("moctale.in")) {
                                sessionWarmed = true
                            }
                            val labels = payload.arr("labels").mapNotNull {
                                runCatching { it.asString }.getOrNull()
                            }
                            val snips = payload.arr("snips").mapNotNull {
                                runCatching { it.asString }.getOrNull()
                            }
                            val head = payload?.s("head") ?: ""
                            val titleOk = moctaleTextMatches("$title $head", item) ||
                                labels.isNotEmpty()
                            var meter: MoctaleMeter? = null
                            if (titleOk) {
                                for (snip in labels + snips) {
                                    meter = parseMoctaleSnippet(snip, pageUrl)
                                    if (meter != null) break
                                }
                                if (meter == null && pendingSingle == null) {
                                    for (ld in payload.arr("ld")) {
                                        val ldText = runCatching { ld.asString }
                                            .getOrNull() ?: continue
                                        pendingSingle =
                                            parseMoctaleSingleScore(ldText, pageUrl)
                                        if (pendingSingle != null) break
                                    }
                                }
                            }
                            when {
                                meter != null -> finish(meter)
                                pageUrl.contains("/search") -> {
                                    val hrefs = payload.arr("links")
                                        .joinToString(" ") {
                                            runCatching { it.asString }
                                                .getOrNull() ?: ""
                                        }
                                    val slug = parseMoctaleSearchSlugs(hrefs, item)
                                        .firstOrNull()
                                    if (slug != null) {
                                        currentUrl =
                                            "https://www.moctale.in/content/$slug"
                                        realPagePolls = 0
                                        wv.loadUrl(currentUrl)
                                        handler.postDelayed({ extract() }, 2500)
                                    } else {
                                        loadNext()
                                        if (!finished) {
                                            handler.postDelayed({ extract() }, 2500)
                                        }
                                    }
                                }
                                else -> {
                                    realPagePolls++
                                    when {
                                        realPagePolls < 12 ->
                                            handler.postDelayed({ extract() }, 1500)
                                        pendingSingle != null && searched ->
                                            finish(pendingSingle)
                                        !searched -> {
                                            searched = true
                                            realPagePolls = 0
                                            wv.loadUrl(moctaleSearchUrl(item))
                                            handler.postDelayed({ extract() }, 3000)
                                        }
                                        else -> {
                                            loadNext()
                                            if (!finished) {
                                                handler.postDelayed({ extract() }, 2500)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }.onFailure {
                        handler.postDelayed({ extract() }, 2000)
                    }
                }

                cont.invokeOnCancellation { finish(null) }
                handler.post {
                    runCatching {
                        val wv = obtainWebView(context)
                            ?: return@runCatching finish(null)
                        wv.webViewClient = object : WebViewClient() {
                            override fun onRenderProcessGone(
                                view: WebView?,
                                detail: android.webkit.RenderProcessGoneDetail?,
                            ): Boolean {
                                // Drop dead session; next fetch recreates.
                                runCatching {
                                    (view?.parent as? android.view.ViewGroup)
                                        ?.removeView(view)
                                    view?.destroy()
                                }
                                if (sessionWebView === view) {
                                    sessionWebView = null
                                    sessionWarmed = false
                                }
                                finish(pendingSingle)
                                return true
                            }
                        }
                        wv.loadUrl(currentUrl)
                        handler.postDelayed({ extract() }, 3000)
                    }.onFailure { finish(null) }
                }
            }
        }
    }

}
