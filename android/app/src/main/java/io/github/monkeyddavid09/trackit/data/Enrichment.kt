package io.github.monkeyddavid09.trackit.data

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Alpha11 detail enrichment — availability, box office, franchise.
 * All keyless (no API key for Rohit), fetched async in parallel after
 * the detail page has already painted, cached per source. Routes
 * verified live 2027-01-02 (see SPEC Alpha11 research notes):
 *  - JustWatch GraphQL apis.justwatch.com/graphql (graphql.* is dead),
 *    country from the region setting (default IN). Streamx streaming
 *    endpoint only as fallback when JustWatch has no match.
 *  - Box office: Wikipedia infobox primary (QID via Wikidata
 *    haswbstatement:P345), Wikidata P2142/P2130 fallback, Sacnilk for
 *    Indian-origin titles (preferred worldwide figure, labelled).
 *  - Franchise: Wikidata P179/P527+P1545, reverse haswbstatement
 *    search for universe members, P155/P156 chain fallback. No SPARQL
 *    (429s). Watch order = release order, labelled as such.
 * Nothing is invented: unknown values hide, currencies are never
 * stripped, every figure carries its source label.
 */

private val enrichHttp = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(30, TimeUnit.SECONDS)
    .build()

private const val UA = "TrackIt/2.0 (Android; https://github.com/MonkeyDDavid09/TrackIt)"

private suspend fun httpText(
    url: String, postJson: String? = null, browserUa: Boolean = false,
    timeoutSec: Long = 0,
): String? = withContext(Dispatchers.IO) {
    val client = if (timeoutSec > 0) {
        enrichHttp.newBuilder()
            .connectTimeout(timeoutSec, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS).build()
    } else enrichHttp
    // Alpha14: retry 429/5xx (Wikimedia rate-limits bursts; alpha13
    // single-shot fetches silently returned null -> "no box office").
    var result: String? = null
    for (attempt in 0..2) {
        if (attempt > 0) Thread.sleep(800L * attempt)
        val outcome = runCatching {
            val b = Request.Builder().url(url)
                .header(
                    "User-Agent",
                    if (browserUa) {
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 " +
                            "(KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                    } else UA,
                )
                .header("Accept", "application/json,text/html;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "en-IN,en;q=0.9")
            if (postJson != null) {
                b.post(postJson.toRequestBody("application/json".toMediaType()))
            }
            client.newCall(b.build()).execute().use { resp ->
                resp.code to if (resp.isSuccessful) {
                    resp.body?.string()?.takeIf { it.isNotBlank() }
                } else null
            }
        }.getOrNull()
        if (outcome?.second != null) { result = outcome.second; break }
        val code = outcome?.first ?: 0
        if (code != 429 && code !in 500..599 && code != 0) break
    }
    result
}

private suspend fun httpJson(url: String, postJson: String? = null): JsonObject? =
    httpText(url, postJson)?.let {
        runCatching { JsonParser.parseString(it).takeIf { e -> e.isJsonObject }?.asJsonObject }
            .getOrNull()
    }

private fun enc(s: String): String = URLEncoder.encode(s, "UTF-8")

/** Small JSON-in-SharedPreferences cache with per-entry TTL. */
private object EnrichCache {
    fun read(context: Context, file: String, key: String): JsonObject? {
        val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val raw = runCatching { prefs.getString(key, null) }.getOrNull() ?: return null
        val o = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
            ?: return null
        val ttl = o.l("ttl")
        if (ttl > 0 && System.currentTimeMillis() - o.l("ts") > ttl) return null
        return o
    }

    /** Raw entry incl. expired (stale-while-revalidate, alpha17). */
    fun readRaw(context: Context, file: String, key: String): JsonObject? {
        val prefs = context.getSharedPreferences(file, Context.MODE_PRIVATE)
        val raw = runCatching { prefs.getString(key, null) }.getOrNull() ?: return null
        return runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
    }

    fun write(context: Context, file: String, key: String, data: JsonObject, ttlMs: Long) {
        val o = JsonObject().apply {
            addProperty("ts", System.currentTimeMillis())
            addProperty("ttl", ttlMs)
            add("data", data)
        }
        runCatching {
            context.getSharedPreferences(file, Context.MODE_PRIVATE)
                .edit().putString(key, o.toString()).apply()
        }
    }
}

// ---------------------------------------------------------------------
// Availability (Where to watch)
// ---------------------------------------------------------------------

data class ProviderOffer(
    val provider: String,
    val logoUrl: String? = null,
    val price: String? = null,       // e.g. "₹129" — only when source gives one
    val quality: String? = null,     // HD / 4K / SD when known
    val url: String? = null,
    val monetization: String = "",   // FLATRATE/ADS/RENT/BUY/CINEMA/FREE
)

data class OfferGroup(val label: String, val offers: List<ProviderOffer>)

data class Availability(
    val groups: List<OfferGroup> = emptyList(),
    val source: String = "JustWatch",
    val country: String = "IN",
) {
    val isEmpty get() = groups.all { it.offers.isEmpty() }
}

fun regionCountryCode(region: String): String = when (region) {
    "United States" -> "US"
    "United Kingdom" -> "GB"
    "Canada" -> "CA"
    "Australia" -> "AU"
    "UAE" -> "AE"
    "Singapore" -> "SG"
    else -> "IN" // India + default
}

private fun qualityRank(q: String?): Int = when (q?.uppercase()?.replace("_", "")) {
    "4K", "UHD" -> 3
    "HD" -> 2
    "SD" -> 1
    else -> 0
}

private fun qualityLabel(q: String?): String? = when (q?.uppercase()?.replace("_", "")) {
    "4K", "UHD" -> "4K"
    "HD" -> "HD"
    "SD" -> "SD"
    else -> null
}

/**
 * Dedupe + group raw offers. Same package+monetization collapses:
 * subscription/free/cinema keep the best quality; rent/buy keep the
 * cheapest and (when different) the HD offer, each labelled, because
 * prices differ by quality.
 */
fun groupOffers(raw: List<ProviderOffer>): List<OfferGroup> {
    val byKey = raw.groupBy { it.provider.lowercase() to it.monetization }
    val kept = mutableListOf<ProviderOffer>()
    for ((_, offers) in byKey) {
        val type = offers.first().monetization
        if (type == "RENT" || type == "BUY") {
            val priced = offers.filter { it.price != null }
            if (priced.isEmpty()) {
                offers.maxByOrNull { qualityRank(it.quality) }?.let { kept += it }
            } else {
                val cheapest = priced.minByOrNull {
                    it.price?.filter { c -> c.isDigit() || c == '.' }?.toDoubleOrNull()
                        ?: Double.MAX_VALUE
                } ?: continue
                kept += cheapest
                val hd = priced.firstOrNull {
                    qualityLabel(it.quality) == "HD" && it.price != cheapest.price
                }
                if (hd != null) kept += hd
            }
        } else {
            offers.maxByOrNull { qualityRank(it.quality) }?.let { kept += it }
        }
    }
    fun group(label: String, types: Set<String>) =
        OfferGroup(label, kept.filter { it.monetization in types }
            .sortedWith(compareBy({ it.provider.lowercase() }, { it.price ?: "" })))
    return listOf(
        group("Free", setOf("ADS", "FREE")),
        group("Stream", setOf("FLATRATE")),
        group("Rent", setOf("RENT")),
        group("Buy", setOf("BUY")),
        group("In cinemas", setOf("CINEMA")),
    ).filter { it.offers.isNotEmpty() }
}

/** Parse a JustWatch GraphQL response; exact type+year+title match only. */
fun parseJustWatch(root: JsonObject?, item: MediaItem, country: String): Availability? {
    val edges = root.o("data").o("popularTitles").arr("edges")
    val wantType = if (item.isShow) "SHOW" else "MOVIE"
    val node = edges.mapNotNull { (it as? JsonObject).o("node") }.firstOrNull { n ->
        if (n.s("objectType") != wantType) return@firstOrNull false
        val content = n.o("content")
        val year = content.i("originalReleaseYear").takeIf { it > 0 }
        if (item.year != null && year != null && year != item.year) return@firstOrNull false
        val title = content.s("title") ?: return@firstOrNull false
        RatingsFetcher.normTitle(title) == RatingsFetcher.normTitle(item.title)
    } ?: return null
    val fullPath = node.o("content").s("fullPath")
    val jwUrl = fullPath?.let { "https://www.justwatch.com$it" }
    val offers = node.arr("offers").mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val pkg = o.o("package") ?: return@mapNotNull null
        val name = pkg.s("clearName") ?: pkg.s("shortName") ?: return@mapNotNull null
        val icon = pkg.s("icon")?.replace("{format}", "webp")
        val logo = icon?.let {
            if (it.startsWith("http")) it else "https://images.justwatch.com$it"
        }
        ProviderOffer(
            provider = name,
            logoUrl = logo,
            price = o.s("retailPrice")?.takeIf { it.isNotBlank() },
            quality = qualityLabel(o.s("presentationType")),
            url = o.s("deeplinkURL")?.takeIf { it.isNotBlank() }
                ?: o.s("standardWebURL")?.takeIf { it.isNotBlank() }
                ?: jwUrl,
            monetization = o.s("monetizationType")?.uppercase() ?: "",
        )
    }.filter { it.monetization.isNotBlank() }
    return Availability(groups = groupOffers(offers), source = "JustWatch", country = country)
}

/** Tolerant Streamx streaming fallback (no prices/logos expected). */
fun parseStreamxStreaming(root: JsonObject?, country: String): Availability? {
    if (root == null) return null
    val offers = mutableListOf<ProviderOffer>()
    fun typeOf(s: String?): String = when (s?.lowercase()) {
        "flatrate", "stream", "subscription" -> "FLATRATE"
        "free", "ads" -> "FREE"
        "rent" -> "RENT"
        "buy" -> "BUY"
        "cinema" -> "CINEMA"
        else -> ""
    }
    fun addOffer(el: JsonElement, defaultType: String) {
        when {
            el.isJsonPrimitive -> {
                val name = runCatching { el.asString }.getOrNull()
                if (!name.isNullOrBlank() && defaultType.isNotBlank()) {
                    offers += ProviderOffer(name, monetization = defaultType)
                }
            }
            el.isJsonObject -> {
                val o = el.asJsonObject
                val name = o.s("provider") ?: o.s("name") ?: o.s("service")
                    ?: o.s("provider_name") ?: return
                val type = typeOf(o.s("type") ?: o.s("monetizationType"))
                    .ifBlank { defaultType }
                if (type.isBlank()) return
                offers += ProviderOffer(
                    provider = name,
                    price = o.s("price")?.takeIf { it.isNotBlank() },
                    url = o.s("url") ?: o.s("link"),
                    monetization = type,
                )
            }
        }
    }
    for ((key, type) in listOf(
        "flatrate" to "FLATRATE", "stream" to "FLATRATE", "free" to "FREE",
        "ads" to "FREE", "rent" to "RENT", "buy" to "BUY", "cinema" to "CINEMA",
    )) {
        root.arr(key).forEach { addOffer(it, type) }
        root.o("providers")?.arr(key)?.forEach { addOffer(it, type) }
    }
    for (key in listOf("providers", "streaming", "offers", "results")) {
        root.arr(key).forEach { addOffer(it, "") }
    }
    if (offers.isEmpty()) return null
    return Availability(groups = groupOffers(offers), source = "Streamx", country = country)
}

object AvailabilityFetcher {
    private const val POSITIVE_MS = 24L * 60 * 60 * 1000
    private const val NEGATIVE_MS = 6L * 60 * 60 * 1000
    private const val RUNNING_MS = 3L * 60 * 60 * 1000 // alpha17 running films

    private fun toJson(a: Availability): JsonObject = JsonObject().apply {
        addProperty("source", a.source)
        addProperty("country", a.country)
        add("groups", JsonArray().apply {
            a.groups.forEach { g ->
                add(JsonObject().apply {
                    addProperty("label", g.label)
                    add("offers", JsonArray().apply {
                        g.offers.forEach { o ->
                            add(JsonObject().apply {
                                addProperty("provider", o.provider)
                                o.logoUrl?.let { addProperty("logo", it) }
                                o.price?.let { addProperty("price", it) }
                                o.quality?.let { addProperty("quality", it) }
                                o.url?.let { addProperty("url", it) }
                                addProperty("type", o.monetization)
                            })
                        }
                    })
                })
            }
        })
    }

    private fun fromJson(o: JsonObject): Availability = Availability(
        source = o.s("source") ?: "JustWatch",
        country = o.s("country") ?: "IN",
        groups = o.arr("groups").mapNotNull { el ->
            val g = el as? JsonObject ?: return@mapNotNull null
            OfferGroup(
                label = g.s("label") ?: return@mapNotNull null,
                offers = g.arr("offers").mapNotNull { oe ->
                    val x = oe as? JsonObject ?: return@mapNotNull null
                    ProviderOffer(
                        provider = x.s("provider") ?: return@mapNotNull null,
                        logoUrl = x.s("logo"), price = x.s("price"),
                        quality = x.s("quality"), url = x.s("url"),
                        monetization = x.s("type") ?: "",
                    )
                },
            )
        },
    )

    /** Alpha12: guarded — failure = honest empty section, never a crash. */
    suspend fun fetch(context: Context, item: MediaItem, region: String): Availability =
        guardedSection(context, "availability") { fetchInternal(context, item, region) }
            ?: Availability(country = regionCountryCode(region))

    private suspend fun fetchInternal(context: Context, item: MediaItem, region: String): Availability {
        val country = regionCountryCode(region)
        val key = "${item.type}:${item.imdb ?: RatingsFetcher.normTitle(item.title)}:" +
            "${item.year ?: 0}:$country"
        EnrichCache.read(context, "trackit_availability", key)?.o("data")?.let {
            return fromJson(it)
        }
        val query = """
            query GetSuggestedTitles(${'$'}country: Country!, ${'$'}language: Language!,
              ${'$'}first: Int!, ${'$'}filter: TitleFilter) {
              popularTitles(country: ${'$'}country, first: ${'$'}first, filter: ${'$'}filter) {
                edges { node {
                  id objectType objectId
                  content(country: ${'$'}country, language: ${'$'}language) {
                    title originalReleaseYear fullPath }
                  offers(country: ${'$'}country, platform: WEB) {
                    monetizationType presentationType
                    retailPrice(language: ${'$'}language) retailPriceValue currency
                    standardWebURL deeplinkURL(platform: ANDROID)
                    package { packageId clearName shortName technicalName
                      icon(profile: S100) }
                  }
                } }
              }
            }
        """.trimIndent()
        val body = JsonObject().apply {
            addProperty("operationName", "GetSuggestedTitles")
            add("variables", JsonObject().apply {
                addProperty("country", country)
                addProperty("language", "en")
                addProperty("first", 8)
                add("filter", JsonObject().apply {
                    addProperty("searchQuery", item.title)
                })
            })
            addProperty("query", query)
        }
        var result = parseJustWatch(
            httpJson("https://apis.justwatch.com/graphql", body.toString()), item, country,
        )
        if (result == null && !item.imdb.isNullOrBlank()) {
            // Fallback only when JustWatch has no match at all.
            val type = if (item.isShow) "show" else "movie"
            result = parseStreamxStreaming(
                httpJson(
                    "https://api.streamx.qzz.io/streaming/$type/${item.imdb}?country=$country"
                ),
                country,
            )
        }
        val availability = result ?: Availability(country = country)
        EnrichCache.write(
            context, "trackit_availability", key, toJson(availability),
            if (availability.isEmpty) NEGATIVE_MS else POSITIVE_MS,
        )
        return availability
    }
}

// ---------------------------------------------------------------------
// Wikidata helpers (shared by box office + franchise; no SPARQL)
// ---------------------------------------------------------------------

/** Resolve a Wikidata QID from an IMDb id via CirrusSearch. */
suspend fun wikidataQidForImdb(imdb: String): String? {
    val url = "https://www.wikidata.org/w/api.php?action=query&list=search" +
        "&srsearch=${enc("haswbstatement:P345=$imdb")}&format=json&srlimit=5"
    val root = httpJson(url) ?: return null
    return root.o("query").arr("search")
        .mapNotNull { (it as? JsonObject)?.s("title") }
        .firstOrNull { it.matches(Regex("Q\\d+")) }
}

/** QIDs whose P179 (part of the series) points at [seriesQid]. */
suspend fun wikidataReverseSeries(seriesQid: String): List<String> {
    val url = "https://www.wikidata.org/w/api.php?action=query&list=search" +
        "&srsearch=${enc("haswbstatement:P179=$seriesQid")}&format=json&srlimit=200"
    val root = httpJson(url) ?: return emptyList()
    return root.o("query").arr("search")
        .mapNotNull { (it as? JsonObject)?.s("title") }
        .filter { it.matches(Regex("Q\\d+")) }
}

/** Batch entity fetch (claims + en label + sitelinks), 50 at a time. */
suspend fun wikidataEntities(qids: List<String>): Map<String, JsonObject> {
    val out = mutableMapOf<String, JsonObject>()
    for (chunk in qids.distinct().chunked(50)) {
        val url = "https://www.wikidata.org/w/api.php?action=wbgetentities" +
            "&ids=${chunk.joinToString("|")}&props=claims|labels|sitelinks" +
            "&languages=en&format=json"
        val entities = httpJson(url)?.o("entities") ?: continue
        for (qid in chunk) entities.o(qid)?.let { out[qid] = it }
    }
    return out
}

fun JsonObject?.claims(prop: String): List<JsonObject> =
    this.o("claims").arr(prop).mapNotNull { it as? JsonObject }

fun JsonObject.claimEntityId(): String? =
    o("mainsnak").o("datavalue").o("value").s("id")

fun JsonObject.claimString(): String? =
    o("mainsnak").o("datavalue").s("value")

fun JsonObject.qualifierString(prop: String): String? =
    o("qualifiers").arr(prop).firstOrNull()
        ?.let { (it as? JsonObject).o("datavalue").s("value") }

fun JsonObject.qualifierEntityId(prop: String): String? =
    o("qualifiers").arr(prop).firstOrNull()
        ?.let { (it as? JsonObject).o("datavalue").o("value").s("id") }

fun JsonObject?.entityLabel(): String? =
    o("labels").o("en").s("value")

fun JsonObject?.entityYear(): Int? =
    claims("P577").mapNotNull {
        it.o("mainsnak")?.o("datavalue")?.o("value")?.s("time")
            ?.take(5)?.filter { c -> c.isDigit() }?.toIntOrNull()
    }.minOrNull()

// ---------------------------------------------------------------------
// Box office (movies only)
// ---------------------------------------------------------------------

data class MoneyFigure(
    val display: String,          // formatted, currency kept: "$2.94B" / "₹135.92 cr"
    val currency: String,         // USD / INR
    val amount: Double = 0.0,     // base units (dollars / rupees), 0 if range-only
)

data class BoxOffice(
    val budget: MoneyFigure? = null,
    val gross: MoneyFigure? = null,       // worldwide
    val indiaNet: MoneyFigure? = null,
    val opening: MoneyFigure? = null,
    val grossSource: String? = null,      // TMDB / Wikipedia / Wikidata / Sacnilk
    val budgetSource: String? = null,
    val note: String? = null,             // honest empty state, never blank
    val indiaGross: MoneyFigure? = null,
    val overseas: MoneyFigure? = null,
    val sacnilk: SacnilkLive? = null,     // alpha17 live Sacnilk section
) {
    val isEmpty get() = budget == null && gross == null &&
        indiaNet == null && opening == null && sacnilk == null
}

/** One Sacnilk day-wise row (India net/gross, all languages). */
data class SacnilkDay(
    val day: Int,
    val dateLabel: String,          // "Fri 1 Jan"
    val net: MoneyFigure?,
    val gross: MoneyFigure?,
    val estimated: Boolean = false, // Sacnilk marked it est.
)

/** Alpha17 live Sacnilk block: regularly-updated India figures. */
data class SacnilkLive(
    val indiaNet: MoneyFigure? = null,
    val indiaGross: MoneyFigure? = null,
    val worldwide: MoneyFigure? = null,
    val overseas: MoneyFigure? = null,
    val opening: MoneyFigure? = null,
    val latestDay: Int? = null,
    val latestNet: MoneyFigure? = null,
    val dayCount: Int? = null,
    val days: List<SacnilkDay> = emptyList(), // recent days, newest last
    val verdict: String? = null,
    val updatedLabel: String? = null,         // "2 Jan 2027, 3:03 PM IST"
    val estimatedLatest: Boolean = false,
    val url: String? = null,
)

private fun trimNum(v: Double): String {
    val s = String.format("%.2f", v)
    return s.trimEnd('0').trimEnd('.')
}

/** Format a base-unit amount; currency is never stripped. */
fun formatMoney(currency: String, amount: Double): String = when (currency) {
    "INR" -> when {
        amount >= 1e7 -> "₹${trimNum(amount / 1e7)} cr"
        amount >= 1e5 -> "₹${trimNum(amount / 1e5)} lakh"
        else -> "₹${trimNum(amount)}"
    }
    else -> when { // USD
        amount >= 1e9 -> "$${trimNum(amount / 1e9)}B"
        amount >= 1e6 -> "$${trimNum(amount / 1e6)}M"
        amount >= 1e3 -> "$${trimNum(amount / 1e3)}K"
        else -> "$${trimNum(amount)}"
    }
}

private fun scaleOf(word: String?): Double = when (word?.lowercase()) {
    "crore", "crores", "cr" -> 1e7
    "lakh", "lakhs" -> 1e5
    "billion", "bn" -> 1e9
    "million", "mn" -> 1e6
    "thousand" -> 1e3
    else -> 1.0
}

/**
 * Parse one infobox money value: {{INR|35}} crore, {{USD|356}} million,
 * $356–400 million, ₹135.92 crore, US$2.943 billion, est. ranges, refs.
 * Returns null when no currency+number pair is genuinely present.
 */
fun parseInfoboxMoney(raw: String?): MoneyFigure? {
    if (raw.isNullOrBlank()) return null
    var text = raw
        .substringBefore("{{efn")
        .replace("&nbsp;", " ").replace("&#160;", " ")
        .replace(Regex("\\{\\{\\s*(ndash|mdash)\\s*}}"), "–")
        .replace(Regex("\\{\\{\\s*nbsp\\s*}}"), " ")
        .replace(Regex("\\[\\[([^\\]|]*)\\|([^\\]]*)]]"), "$2")
        .replace(Regex("\\[\\[([^\\]]*)]]"), "$1")
        .replace(Regex("<ref[^>]*/>"), " ")
        .replace(Regex("<ref.*?</ref>", RegexOption.DOT_MATCHES_ALL), " ")
        .replace(Regex("\\{\\{(?:efn|note|small|nowrap)[^}]*}}"), " ")
    // Currency from template or symbol — required, never assumed.
    val currency = when {
        Regex("\\{\\{\\s*(INR|Rs\\.?|rupee)", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
            text.contains("₹") || Regex("\\bRs\\.?\\s*[\\d]").containsMatchIn(text) -> "INR"
        Regex("\\{\\{\\s*(USD|US\\$|dollar)", RegexOption.IGNORE_CASE).containsMatchIn(text) ||
            text.contains("$") -> "USD"
        else -> return null
    }
    // Expand money templates to "number scale" text: {{INR|35|crore}},
    // {{INR|35 crore}}, {{USD|2.943|billion}}, {{INRConvert|...}} skipped.
    text = Regex("\\{\\{\\s*(?:INR|USD|US\\$)\\s*\\|([^}]*)}}", RegexOption.IGNORE_CASE)
        .replace(text) { m ->
            m.groupValues[1].split("|").joinToString(" ") { it.trim() }
        }
    text = text.replace(Regex("\\{\\{[^}]*}}"), " ")
        .replace("₹", " ").replace("$", " ")
        .replace(Regex("(?i)\\b(US|Rs\\.?|INR|USD|est\\.?|estimated|approx\\.?|around)\\b"), " ")
    val numRe = Regex("([\\d][\\d,]*\\.?\\d*)\\s*(crores?|cr|lakhs?|billions?|bn|millions?|mn|thousands?)?",
        RegexOption.IGNORE_CASE)
    val matches = numRe.findAll(text).toList()
    if (matches.isEmpty()) return null
    val first = matches[0]
    val firstVal = first.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
    var scale = scaleOf(first.groupValues[2].takeIf { it.isNotBlank() })
    // Range: "356–400 million" / "356 to 400 million" — scale trails.
    val between = if (matches.size > 1) {
        text.substring(first.range.last + 1, matches[1].range.first)
    } else ""
    val isRange = matches.size > 1 &&
        (between.contains("–") || between.contains("-") ||
            between.contains("to", ignoreCase = true))
    if (isRange) {
        val second = matches[1]
        val secondVal = second.groupValues[1].replace(",", "").toDoubleOrNull()
        val secondScale = scaleOf(second.groupValues[2].takeIf { it.isNotBlank() })
        if (secondVal != null && secondVal > firstVal) {
            if (scale == 1.0) scale = secondScale
            val lo = firstVal * scale
            val hi = secondVal * if (secondScale != 1.0) secondScale else scale
            val display = when (currency) {
                "INR" -> "₹${trimNum(lo / 1e7)}–${trimNum(hi / 1e7)} cr"
                else -> if (hi >= 1e9) {
                    "$${trimNum(lo / 1e9)}–${trimNum(hi / 1e9)}B"
                } else {
                    "$${trimNum(lo / 1e6)}–${trimNum(hi / 1e6)}M"
                }
            }
            if (hi < if (currency == "INR") 1e5 else 1000.0) return null
            return MoneyFigure(display, currency, hi)
        }
    }
    val amount = firstVal * scale
    // Sanity: garbage parses (₹3.5, $1.71) must return null so the
    // Wikidata fallback can fire instead of being blocked.
    if (amount <= 0) return null
    if (currency == "INR" && amount < 1e5) return null
    if (currency == "USD" && amount < 1000) return null
    return MoneyFigure(formatMoney(currency, amount), currency, amount)
}

/** Extract |budget= / |gross= from infobox wikitext (section 0). */
fun parseInfobox(wikitext: String?): Pair<MoneyFigure?, MoneyFigure?> {
    if (wikitext.isNullOrBlank()) return null to null
    fun field(name: String): String? {
        // [ \t]* not \s*: an EMPTY field (The Chaser budget) must not
        // swallow the next line's value as its own (alpha12 fix).
        val re = Regex(
            "(?im)^\\s*\\|\\s*$name\\s*=[ \t]*((?:[^\\n]|\\n(?!\\s*\\|)(?!}}))+?)" +
                "(?=\\n\\s*\\||\\n}}|\\z)",
        )
        return re.find(wikitext)?.groupValues?.get(1)?.trim()
    }
    return parseInfoboxMoney(field("budget")) to parseInfoboxMoney(field("gross"))
}

/** Wikidata P2142 (box office) / P2130 (cost) fallback figures. */
fun parseWikidataMoney(entity: JsonObject?, prop: String): MoneyFigure? {
    val claims = entity.claims(prop)
    if (claims.isEmpty()) return null
    data class Q(val amount: Double, val currency: String, val worldwide: Boolean, val preferred: Boolean)
    val parsed = claims.mapNotNull { c ->
        val v = c.o("mainsnak").o("datavalue").o("value") ?: return@mapNotNull null
        val amount = v.s("amount")?.replace("+", "")?.toDoubleOrNull()
            ?: return@mapNotNull null
        val unit = v.s("unit")?.substringAfterLast("/") ?: return@mapNotNull null
        val currency = when (unit) {
            "Q4917" -> "USD"
            "Q80524" -> "INR"
            else -> return@mapNotNull null
        }
        Q(
            amount, currency,
            worldwide = c.qualifierEntityId("P3005") == "Q13780930",
            preferred = c.s("rank") == "preferred",
        )
    }
    if (parsed.isEmpty()) return null
    // Preferred rank first, then worldwide, then max within one currency
    // (never compare across currencies).
    val pick = parsed.firstOrNull { it.preferred }
        ?: parsed.firstOrNull { it.worldwide }
        ?: parsed.groupBy { it.currency }.values
            .maxByOrNull { group -> group.maxOf { it.amount } }
            ?.maxByOrNull { it.amount }
        ?: return null
    return MoneyFigure(formatMoney(pick.currency, pick.amount), pick.currency, pick.amount)
}

/** Title variants for box-office lookup (alpha16). Trakt titles
 *  often carry a subtitle Wikipedia/Sacnilk don't use:
 *  "Ramayana: Rise of a Legend" is Wikipedia "Ramayana (2026 film)"
 *  and Sacnilk "Ramayana_Part_1_2026" (both verified live
 *  2027-01-02). Variants: full, subtitle-drop, Part 1/One/I
 *  spellings of the base, part-strip. */
fun boxOfficeTitleVariants(title: String): List<String> {
    val variants = linkedSetOf<String>()
    val full = title.trim()
    variants += full
    val base = full.substringBefore(":").trim()
    variants += base
    // Part-number spellings on full + base ("Part One" <-> "Part 1")
    for (v in listOf(full, base)) {
        variants += v.replace(Regex("(?i)\\bpart\\s*(one|i)\\b"), "Part 1")
        variants += v.replace(Regex("(?i)\\bpart\\s*(two|ii)\\b"), "Part 2")
        variants += v.replace(Regex("(?i)\\bpart\\s*1\\b"), "Part One")
        variants += v.replace(Regex("(?i)\\bpart\\s*2\\b"), "Part Two")
    }
    // Subtitle-drop + part suffix: Ramayana -> Ramayana Part 1
    if (base.isNotBlank() && !Regex("(?i)\\bpart\\b").containsMatchIn(base)) {
        variants += "$base Part 1"
        variants += "$base Part One"
    }
    variants += full.replace(
        Regex("(?i)[:\\-]?\\s*part\\s*(1|2|one|two|i|ii)\\b"), "",
    ).trim()
    variants += full.replace(":", "").trim()
    return variants.filter { it.isNotBlank() }
}

/** Sacnilk slug candidates: title variants x with/without year.
 *  "Ramayana: Rise of a Legend" -> Ramayana_Part_1_2026 (verified
 *  live); "Avengers: Doomsday" -> Avengers_Doomsday. */
fun sacnilkCandidates(item: MediaItem): List<String> {
    fun slug(title: String): String = title
        .replace(Regex("[^A-Za-z0-9 ]"), " ")
        .split(Regex("\\s+")).filter { it.isNotBlank() }
        .joinToString("_") { w -> w.replaceFirstChar { it.uppercase() } }
    val suffix = "_Box_Office_Collection_Day_Wise_Worldwide"
    val out = mutableListOf<String>()
    for (variant in boxOfficeTitleVariants(item.title)) {
        val words = slug(variant)
        if (words.isBlank()) continue
        item.year?.let { out += "https://www.sacnilk.com/news/${words}_$it$suffix" }
        out += "https://www.sacnilk.com/news/$words$suffix"
    }
    return out.distinct()
}

data class SacnilkFigures(
    val worldwide: MoneyFigure? = null,
    val indiaNet: MoneyFigure? = null,
    val opening: MoneyFigure? = null,
)

/** Parse Sacnilk summary figures. Alpha14: anchored to the real
 *  summary sentences with mandatory ₹ + Cr — alpha13 matched nav
 *  menu text ("India net collection. Top 10") and invented ₹10 cr. */
fun parseSacnilk(html: String?, item: MediaItem): SacnilkFigures? {
    if (html.isNullOrBlank()) return null
    val text = html
        .replace(Regex("(?is)<script.*?</script>"), " ")
        .replace(Regex("(?is)<style.*?</style>"), " ")
        .replace(Regex("<[^>]+>"), " ")
        .replace("&nbsp;", " ").replace("&amp;", "&")
        .replace(Regex("\\s+"), " ")
    val normText = RatingsFetcher.normTitle(text)
    // Alpha16: Sacnilk page says "Ramayana Part 1", Trakt title is
    // "Ramayana: Rise of a Legend" — accept any title variant.
    val titleOk = boxOfficeTitleVariants(item.title).any { variant ->
        val n = RatingsFetcher.normTitle(variant)
        n.length >= 4 && normText.contains(n)
    }
    if (!titleOk) return null
    // Year guard: Drishyam 2013 must not accept the 2015 Sacnilk page.
    if (item.year != null && !text.contains(item.year.toString())) return null
    fun cr(pattern: String): MoneyFigure? {
        val m = Regex(pattern, RegexOption.IGNORE_CASE).find(text) ?: return null
        val v = m.groupValues[1].replace(",", "").toDoubleOrNull() ?: return null
        if (v <= 0) return null
        val amount = v * 1e7
        return MoneyFigure(formatMoney("INR", amount), "INR", amount)
    }
    val figures = SacnilkFigures(
        worldwide = cr("worldwide (?:gross|collection)[^₹]{0,80}₹\\s*([\\d,]+\\.?\\d*)\\s*Cr")
            ?: cr("₹\\s*([\\d,]+\\.?\\d*)\\s*Cr[^.]{0,40}worldwide"),
        indiaNet = cr("\\(\\s*₹\\s*([\\d,]+\\.?\\d*)\\s*Cr net\\)")
            ?: cr("india net[^₹]{0,60}₹\\s*([\\d,]+\\.?\\d*)\\s*Cr"),
        opening = cr("opening day[^₹]{0,60}₹\\s*([\\d,]+\\.?\\d*)\\s*Cr")
            ?: cr("day 1\\s+(?:mon|tue|wed|thu|fri|sat|sun)\\b[^₹]{0,80}₹\\s*([\\d,]+\\.?\\d*)\\s*Cr"),
    )
    return figures.takeIf {
        it.worldwide != null || it.indiaNet != null || it.opening != null
    }
}

/** Does a Wikipedia candidate title match this movie? Accepts the
 *  full title, any variant, or the subtitle-dropped base
 *  ("Ramayana (2026 film)" for "Ramayana: Rise of a Legend"),
 *  with a year guard when the candidate carries "(YYYY film)". */
fun wikipediaTitleMatches(candidate: String, item: MediaItem): Boolean {
    if (Regex("(?i)soundtrack|marketing|production|encore|list of|disambiguation")
            .containsMatchIn(candidate)) return false
    val candYear = Regex("\\((\\d{4})\\s+film\\)").find(candidate)
        ?.groupValues?.get(1)?.toIntOrNull()
    if (candYear != null && item.year != null &&
        kotlin.math.abs(candYear - item.year) > 1) return false
    val norm = RatingsFetcher.normTitle(candidate.substringBefore("("))
    if (norm.isBlank()) return false
    return boxOfficeTitleVariants(item.title).any { variant ->
        val n = RatingsFetcher.normTitle(variant)
        n.length >= 4 && (norm == n || norm.startsWith(n))
    }
}


/**
 * TMDB budget/revenue from a TMDB-derived meta payload (alpha17
 * primary source). Live check 2027-01-02: Streamx meta, Cinemeta
 * and tmdb.elfhosted.com meta expose moviedb_id but NO budget/
 * revenue fields today, and themoviedb.org pages 403 / api needs
 * a key — so this returns null until a mirror carries the fields,
 * and Wikipedia/Sacnilk fill in. Never invented.
 */
fun parseTmdbMoney(meta: JsonObject?): Pair<MoneyFigure?, MoneyFigure?> {
    if (meta == null) return null to null
    fun figure(vararg keys: String): MoneyFigure? {
        for (k in keys) {
            val v = meta.d(k)
            if (v >= 1000) return MoneyFigure(formatMoney("USD", v), "USD", v)
        }
        return null
    }
    return figure("budget", "budget_usd") to figure("revenue", "revenue_usd")
}

private fun sacnilkText(html: String): String = html
    .replace(Regex("(?is)<script.*?</script>"), " ")
    .replace(Regex("(?is)<style.*?</style>"), " ")
    .replace(Regex("<[^>]+>"), " ")
    .replace("&nbsp;", " ").replace("&amp;", "&")
    .replace("&#039;", "'").replace("&middot;", "·")
    .replace(Regex("\\s+"), " ")

/** ₹ figure in Cr or L (lakh) -> MoneyFigure INR. */
private fun sacnilkMoney(value: String?, unit: String?): MoneyFigure? {
    val v = value?.replace(",", "")?.toDoubleOrNull() ?: return null
    if (v <= 0) return null
    val amount = v * if (unit?.startsWith("L", true) == true) 1e5 else 1e7
    return MoneyFigure(formatMoney("INR", amount), "INR", amount)
}

/**
 * Parse the live Sacnilk block (alpha17). Summary sentence shape
 * verified live 2027-01-02 on Doomsday/Ramayana/King/Dhurandhar/
 * Drishyam: "X's worldwide gross after N days is ₹A Cr : India
 * gross ₹B Cr ( ₹C Cr net) and overseas ₹D Cr. Day N added ₹E
 * net" + "Updated: <date> at <time> IST" + day-wise table rows
 * "Day N <Www d MMM> · shows · occ% ₹net ₹gross".
 */
fun parseSacnilkLive(html: String?, item: MediaItem, url: String? = null): SacnilkLive? {
    if (html.isNullOrBlank()) return null
    val text = sacnilkText(html)
    val normText = RatingsFetcher.normTitle(text)
    val titleOk = boxOfficeTitleVariants(item.title).any { variant ->
        val n = RatingsFetcher.normTitle(variant)
        n.length >= 4 && normText.contains(n)
    }
    if (!titleOk) return null
    // Year guard when the page/slug carries a year at all: a slug
    // with a different year, or no year anywhere for an old title,
    // must not silently accept another film's page. Pages for
    // recent films always carry release/update years.
    val slugYear = url?.let { Regex("_(\\d{4})_Box_Office").find(it) }
        ?.groupValues?.get(1)?.toIntOrNull()
    if (slugYear != null && item.year != null && slugYear != item.year) return null
    if (item.year != null && slugYear == null &&
        !text.contains(item.year.toString()) &&
        (item.year ?: 0) >= 2020) return null

    fun cr(pattern: String): MoneyFigure? {
        val m = Regex(pattern, RegexOption.IGNORE_CASE).find(text) ?: return null
        return sacnilkMoney(m.groupValues[1], m.groupValues.getOrNull(2))
    }
    val money = "₹\\s*([\\d,]+\\.?\\d*)\\s*(Cr|L)\\b"
    val worldwide = cr("worldwide gross after \\d+ days is $money")
    val indiaGross = cr("India gross $money")
    val indiaNet = cr("\\(\\s*$money net\\)")
    val overseas = cr("and overseas $money")
    val dayCount = Regex("worldwide gross after (\\d+) days", RegexOption.IGNORE_CASE)
        .find(text)?.groupValues?.get(1)?.toIntOrNull()
    val latestMatch = Regex(
        "Day (\\d+) added $money(\\s*net)?(\\s*\\(?est\\.?)?",
        RegexOption.IGNORE_CASE,
    ).find(text)
    val latestDay = latestMatch?.groupValues?.get(1)?.toIntOrNull()
    val latestNet = latestMatch?.let {
        sacnilkMoney(it.groupValues[2], it.groupValues[3])
    }
    val estimatedLatest = latestMatch?.groupValues?.getOrNull(5)
        ?.contains("est", true) == true
    val updated = Regex(
        "Updated:\\s*([A-Za-z]+ \\d{1,2}, \\d{4} at [\\d:]+ [AP]M IST)",
    ).find(text)?.groupValues?.get(1)
    val verdict = Regex(
        "(?i)verdict\\s*[:\\-]\\s*([A-Za-z][A-Za-z &\\-]{2,40}?)(?=\\s*(?:\\.|\\||Budget|Box office|$))",
    ).find(text)?.groupValues?.get(1)?.trim()
        ?.takeIf { it.length in 3..40 }

    // Day-wise rows from the FIRST (all-languages) table only:
    // stop at its "Total · N days" row so per-language tables
    // that follow never pollute the list.
    val tableStart = text.indexOf("Day-wise collection", ignoreCase = true)
    val tableText = if (tableStart >= 0) {
        val rest = text.substring(tableStart)
        val totalIdx = rest.indexOf("Total ·", ignoreCase = true)
        if (totalIdx > 0) rest.substring(0, totalIdx) else rest.take(20000)
    } else ""
    val rowRe = Regex(
        "Day (\\d+) ((?:Mon|Tue|Wed|Thu|Fri|Sat|Sun) \\d{1,2} [A-Za-z]{3})" +
            "[^₹]{0,60}?$money\\s*$money",
    )
    val daysByNumber = linkedMapOf<Int, SacnilkDay>()
    for (m in rowRe.findAll(tableText)) {
        val day = m.groupValues[1].toIntOrNull() ?: continue
        if (day in daysByNumber) continue
        daysByNumber[day] = SacnilkDay(
            day = day,
            dateLabel = m.groupValues[2],
            net = sacnilkMoney(m.groupValues[3], m.groupValues[4]),
            gross = sacnilkMoney(m.groupValues[5], m.groupValues[6]),
            estimated = tableText.substring(
                m.range.first, minOf(m.range.last + 12, tableText.length),
            ).contains("est", true),
        )
    }
    val days = daysByNumber.values.sortedBy { it.day }
    val opening = days.firstOrNull { it.day == 1 }?.net
    if (worldwide == null && indiaNet == null && days.isEmpty()) return null
    return SacnilkLive(
        indiaNet = indiaNet,
        indiaGross = indiaGross,
        worldwide = worldwide,
        overseas = overseas,
        opening = opening,
        latestDay = latestDay ?: days.lastOrNull()?.day,
        latestNet = latestNet ?: days.lastOrNull()?.net,
        dayCount = dayCount ?: days.lastOrNull()?.day,
        days = days.takeLast(14),
        verdict = verdict,
        updatedLabel = updated,
        estimatedLatest = estimatedLatest,
        url = url,
    )
}

object BoxOfficeFetcher {
    private const val CACHE_MS = 24L * 60 * 60 * 1000
    private const val NEGATIVE_MS = 6L * 60 * 60 * 1000
    private const val RUNNING_MS = 3L * 60 * 60 * 1000 // alpha17 running films

    private fun moneyJson(m: MoneyFigure?): JsonObject? = m?.let {
        JsonObject().apply {
            addProperty("display", it.display)
            addProperty("currency", it.currency)
            addProperty("amount", it.amount)
        }
    }

    private fun moneyFrom(o: JsonObject?): MoneyFigure? {
        val display = o.s("display") ?: return null
        return MoneyFigure(display, o.s("currency") ?: "USD", o.d("amount"))
    }

    private fun toJson(b: BoxOffice): JsonObject = JsonObject().apply {
        moneyJson(b.budget)?.let { add("budget", it) }
        moneyJson(b.gross)?.let { add("gross", it) }
        moneyJson(b.indiaNet)?.let { add("indiaNet", it) }
        moneyJson(b.opening)?.let { add("opening", it) }
        b.grossSource?.let { addProperty("grossSource", it) }
        b.budgetSource?.let { addProperty("budgetSource", it) }
        b.note?.let { addProperty("note", it) }
        moneyJson(b.indiaGross)?.let { add("indiaGross", it) }
        moneyJson(b.overseas)?.let { add("overseas", it) }
        b.sacnilk?.let { live ->
            add("sacnilk", JsonObject().apply {
                moneyJson(live.indiaNet)?.let { add("indiaNet", it) }
                moneyJson(live.indiaGross)?.let { add("indiaGross", it) }
                moneyJson(live.worldwide)?.let { add("worldwide", it) }
                moneyJson(live.overseas)?.let { add("overseas", it) }
                moneyJson(live.opening)?.let { add("opening", it) }
                live.latestDay?.let { addProperty("latestDay", it) }
                moneyJson(live.latestNet)?.let { add("latestNet", it) }
                live.dayCount?.let { addProperty("dayCount", it) }
                live.verdict?.let { addProperty("verdict", it) }
                live.updatedLabel?.let { addProperty("updatedLabel", it) }
                addProperty("estimatedLatest", live.estimatedLatest)
                live.url?.let { addProperty("url", it) }
                add("days", JsonArray().apply {
                    live.days.forEach { d ->
                        add(JsonObject().apply {
                            addProperty("day", d.day)
                            addProperty("dateLabel", d.dateLabel)
                            moneyJson(d.net)?.let { add("net", it) }
                            moneyJson(d.gross)?.let { add("gross", it) }
                            addProperty("estimated", d.estimated)
                        })
                    }
                })
            })
        }
    }

    private fun fromJson(o: JsonObject): BoxOffice = BoxOffice(
        budget = moneyFrom(o.o("budget")),
        gross = moneyFrom(o.o("gross")),
        indiaNet = moneyFrom(o.o("indiaNet")),
        opening = moneyFrom(o.o("opening")),
        grossSource = o.s("grossSource"),
        budgetSource = o.s("budgetSource"),
        note = o.s("note"),
        indiaGross = moneyFrom(o.o("indiaGross")),
        overseas = moneyFrom(o.o("overseas")),
        sacnilk = o.o("sacnilk")?.let { live ->
            SacnilkLive(
                indiaNet = moneyFrom(live.o("indiaNet")),
                indiaGross = moneyFrom(live.o("indiaGross")),
                worldwide = moneyFrom(live.o("worldwide")),
                overseas = moneyFrom(live.o("overseas")),
                opening = moneyFrom(live.o("opening")),
                latestDay = live.i("latestDay").takeIf { it > 0 },
                latestNet = moneyFrom(live.o("latestNet")),
                dayCount = live.i("dayCount").takeIf { it > 0 },
                days = live.arr("days").mapNotNull { el ->
                    val d = el as? JsonObject ?: return@mapNotNull null
                    SacnilkDay(
                        day = d.i("day"),
                        dateLabel = d.s("dateLabel") ?: "",
                        net = moneyFrom(d.o("net")),
                        gross = moneyFrom(d.o("gross")),
                        estimated = d.b("estimated"),
                    )
                },
                verdict = live.s("verdict"),
                updatedLabel = live.s("updatedLabel"),
                estimatedLatest = live.b("estimatedLatest"),
                url = live.s("url"),
            )
        },
    )

    /**
     * Alpha17: TMDB primary (budget/revenue via TMDB-derived meta
     * mirrors when they carry the fields), Wikipedia infobox
     * fallback, Sacnilk live India figures merged, Wikidata last.
     * Cache: 3h for running films, 24h otherwise,
     * stale-while-revalidate (stale paints via onPartial, fresh
     * replaces), pull-to-refresh passes forceRefresh.
     */
    suspend fun fetch(
        context: Context, item: MediaItem,
        forceRefresh: Boolean = false,
        onPartial: (BoxOffice) -> Unit = {},
    ): BoxOffice? =
        guardedSection(context, "box-office") {
            fetchInternal(context, item, forceRefresh, onPartial)
        }

    private fun cacheKey(item: MediaItem): String {
        val imdb = item.imdb?.takeIf { it.startsWith("tt") }
        return "movie:v18:" + (imdb ?: "${item.title}:${item.year}")
    }

    /** Running film = released within ~120 days (Sacnilk updates
     *  daily); older titles change rarely. */
    private fun cacheTtlMs(item: MediaItem, result: BoxOffice): Long {
        if (result.isEmpty) return NEGATIVE_MS
        val released = item.released?.take(10)
        val recent = released?.let {
            runCatching {
                java.time.LocalDate.parse(it)
                    .isAfter(java.time.LocalDate.now().minusDays(120))
            }.getOrDefault(false)
        } ?: false
        return if (recent) RUNNING_MS else CACHE_MS
    }

    private suspend fun fetchInternal(
        context: Context, item: MediaItem,
        forceRefresh: Boolean = false,
        onPartial: (BoxOffice) -> Unit = {},
    ): BoxOffice? {
        if (item.isShow) return null // movies only; section hides for shows
        val imdb = item.imdb?.takeIf { it.startsWith("tt") }
        val key = cacheKey(item)
        if (!forceRefresh) {
            val raw = EnrichCache.readRaw(context, "trackit_boxoffice", key)
            val cached = raw?.o("data")?.let { fromJson(it) }
            if (cached != null && raw != null) {
                val age = System.currentTimeMillis() - raw.l("ts")
                val ttl = raw.l("ttl").takeIf { it > 0 } ?: CACHE_MS
                if (age <= ttl) return cached
                // Stale-while-revalidate: paint stale now, refresh below.
                onPartial(cached)
            }
        }
        var anySourceResponded = false
        var budget: MoneyFigure? = null
        var gross: MoneyFigure? = null
        var budgetSource: String? = null
        var grossSource: String? = null

        // 1) TMDB API primary (alpha18, embedded token / own override):
        // budget/revenue straight from TMDB, labelled TMDB.
        val tmdbDetail = TmdbFetcher.fetchDetail(context, item)
        if (tmdbDetail != null) {
            anySourceResponded = true
            if (tmdbDetail.budgetUsd > 0) {
                budget = MoneyFigure(
                    formatMoney("USD", tmdbDetail.budgetUsd.toDouble()),
                    "USD", tmdbDetail.budgetUsd.toDouble(),
                ); budgetSource = "TMDB"
            }
            if (tmdbDetail.revenueUsd > 0) {
                gross = MoneyFigure(
                    formatMoney("USD", tmdbDetail.revenueUsd.toDouble()),
                    "USD", tmdbDetail.revenueUsd.toDouble(),
                ); grossSource = "TMDB"
            }
            if (budget != null || gross != null) {
                onPartial(BoxOffice(
                    budget, gross, null, null, grossSource, budgetSource, null,
                ))
            }
        }
        // 1b) Keyless TMDB-derived mirrors only if API gave nothing.
        if ((budget == null || gross == null) && (imdb != null || item.tmdb != null)) {
            val metas = coroutineScope {
                val jobs = mutableListOf<kotlinx.coroutines.Deferred<JsonObject?>>()
                if (imdb != null) {
                    jobs += async {
                        httpJson("https://api.streamx.qzz.io/meta/movie/$imdb").o("meta")
                    }
                    jobs += async {
                        httpJson("https://v3-cinemeta.strem.io/meta/movie/$imdb.json").o("meta")
                    }
                }
                item.tmdb?.let { tmdbId ->
                    jobs += async {
                        httpJson("https://tmdb.elfhosted.com/meta/movie/tmdb:$tmdbId.json").o("meta")
                    }
                }
                jobs.map { it.await() }
            }
            if (metas.any { it != null }) anySourceResponded = true
            for (meta in metas) {
                // Validate identity before trusting figures.
                val metaImdb = meta.s("imdb_id") ?: meta.s("id")
                if (imdb != null && metaImdb != null &&
                    metaImdb.startsWith("tt") && metaImdb != imdb) continue
                val (b, g) = parseTmdbMoney(meta)
                if (budget == null && b != null) { budget = b; budgetSource = "TMDB" }
                if (gross == null && g != null) { gross = g; grossSource = "TMDB" }
            }
            if (budget != null || gross != null) {
                onPartial(BoxOffice(
                    budget, gross, null, null, grossSource, budgetSource, null,
                ))
            }
        }

        // 1c) Alpha21 bundled TMDB box-office snapshot: instant,
        // offline, exact for seed titles when live TMDB is down.
        if (budget == null || gross == null) {
            Seed.ensureLoaded(context)
            Seed.boxOfficeFor(item.tmdb)?.let { (b, g) ->
                if (budget == null && b > 0) {
                    budget = MoneyFigure(
                        formatMoney("USD", b.toDouble()), "USD", b.toDouble(),
                    ); budgetSource = "TMDB"
                }
                if (gross == null && g > 0) {
                    gross = MoneyFigure(
                        formatMoney("USD", g.toDouble()), "USD", g.toDouble(),
                    ); grossSource = "TMDB"
                }
                if (budget != null || gross != null) {
                    anySourceResponded = true
                    onPartial(BoxOffice(
                        budget, gross, null, null, grossSource, budgetSource, null,
                    ))
                }
            }
        }

        // 2) Wikipedia infobox fallback for missing figures.
        val (entity, searchedTitle) = coroutineScope {
            val entityDeferred = async {
                val qid = imdb?.let { wikidataQidForImdb(it) }
                qid?.let { wikidataEntities(listOf(it))[it] }
            }
            val titleDeferred = async {
                if (budget == null || gross == null) wikipediaTitleFor(item) else null
            }
            entityDeferred.await() to titleDeferred.await()
        }
        if (entity != null) anySourceResponded = true
        if (budget == null || gross == null) {
            val wikiTitle = entity.o("sitelinks").o("enwiki").s("title")
                ?.takeIf { it.isNotBlank() } ?: searchedTitle
            if (!wikiTitle.isNullOrBlank()) {
                val url = "https://en.wikipedia.org/w/api.php?action=parse" +
                    "&page=${enc(wikiTitle)}&prop=wikitext&section=0&format=json"
                val wikitext = httpJson(url).o("parse").o("wikitext").s("*")
                if (!wikitext.isNullOrBlank()) anySourceResponded = true
                val (b, g) = parseInfobox(wikitext)
                if (budget == null && b != null) { budget = b; budgetSource = "Wikipedia" }
                if (gross == null && g != null) { gross = g; grossSource = "Wikipedia" }
            }
        }
        // 4) Wikidata last for whichever figure is still missing.
        if (budget == null) {
            parseWikidataMoney(entity, "P2130")?.let {
                budget = it; budgetSource = "Wikidata"
            }
        }
        if (gross == null) {
            parseWikidataMoney(entity, "P2142")?.let {
                gross = it; grossSource = "Wikidata"
            }
        }
        if (budget != null || gross != null) {
            onPartial(BoxOffice(
                budget, gross, null, null, grossSource, budgetSource, null,
            ))
        }

        // 3) Sacnilk live: India nett/gross, worldwide, overseas,
        // opening, latest day, day-wise table. Slug variants in
        // parallel; first validated live parse wins (richest days).
        val indianOrigin = item.country?.lowercase() == "in" ||
            gross?.currency == "INR" || budget?.currency == "INR" ||
            entity.claims("P495").any { it.claimEntityId() == "Q668" }
        val sacnilkResults = coroutineScope {
            sacnilkCandidates(item).take(8).map { candidate ->
                async {
                    val html = httpText(candidate, browserUa = true, timeoutSec = 8)
                    parseSacnilkLive(html, item, candidate)
                        ?: parseSacnilk(html, item)?.let { old ->
                            SacnilkLive(
                                indiaNet = old.indiaNet,
                                worldwide = old.worldwide,
                                opening = old.opening,
                                url = candidate,
                            )
                        }
                }
            }.map { it.await() }
        }
        val sacnilk = sacnilkResults.filterNotNull()
            .maxByOrNull { it.days.size * 10 + (it.dayCount ?: 0) }
        if (sacnilk != null) anySourceResponded = true
        var indiaNet = sacnilk?.indiaNet
        var opening = sacnilk?.opening
        val indiaGross = sacnilk?.indiaGross
        val overseas = sacnilk?.overseas
        // Sacnilk "worldwide" for Hollywood titles is India gross
        // only (Doomsday), so it replaces worldwide only for
        // Indian-origin films or when nothing else exists AND the
        // page carries overseas (true worldwide split).
        if (sacnilk?.worldwide != null &&
            (indianOrigin || (gross == null && overseas != null))) {
            gross = sacnilk.worldwide; grossSource = "Sacnilk"
        }
        val upcoming = isUpcoming(item)
        val note = when {
            gross != null || indiaNet != null -> null
            upcoming -> "Box office after release" +
                (item.released?.let { " · releases $it" } ?: "")
            budget != null -> "No box office data yet"
            else -> "No budget or box office data yet"
        }
        val result = BoxOffice(
            budget, gross, indiaNet, opening, grossSource, budgetSource, note,
            indiaGross = indiaGross, overseas = overseas, sacnilk = sacnilk,
        )
        if (!result.isEmpty || anySourceResponded) {
            EnrichCache.write(
                context, "trackit_boxoffice", key, toJson(result),
                cacheTtlMs(item, result),
            )
        }
        return result
    }

    private fun isUpcoming(item: MediaItem): Boolean {
        val released = item.released?.take(10) ?: return false
        val today = java.time.LocalDate.now().toString()
        return released > today
    }

    /** Wikipedia article title by search, validated against title
     *  variants. Alpha16: "Ramayana: Rise of a Legend" must match
     *  "Ramayana (2026 film)" — alpha15 required the candidate to
     *  start with the FULL subtitled title and rejected it. */
    private suspend fun wikipediaTitleFor(item: MediaItem): String? {
        val variants = boxOfficeTitleVariants(item.title)
        val queries = variants.take(4).map {
            "$it ${item.year ?: ""} film".trim()
        }.distinct()
        val results = mutableListOf<String>()
        for (query in queries) {
            val url = "https://en.wikipedia.org/w/api.php?action=query" +
                "&list=search&srsearch=${enc(query)}&format=json&srlimit=5"
            results += httpJson(url).o("query").arr("search")
                .mapNotNull { (it as? JsonObject)?.s("title") }
            if (results.any { wikipediaTitleMatches(it, item) }) break
        }
        val clean = results.distinct().filter { candidate ->
            !Regex(
                "(?i)soundtrack|marketing|production|encore|list of|disambiguation",
            ).containsMatchIn(candidate)
        }
        // Exact variant match first, then base-title match.
        return clean.firstOrNull { candidate ->
            val norm = RatingsFetcher.normTitle(candidate.substringBefore("("))
            variants.any { RatingsFetcher.normTitle(it) == norm }
        } ?: clean.firstOrNull { wikipediaTitleMatches(it, item) }
    }

}

// ---------------------------------------------------------------------
// Franchise / cinematic universe
// ---------------------------------------------------------------------

data class FranchiseMember(
    val qid: String,            // unique key: Wikidata QID or IMDb id / slug
    val title: String,
    val year: Int? = null,
    val imdb: String? = null,
    val ordinal: Int? = null,   // P1545 series ordinal when known
    val type: String = "movie", // movie | show | special
    val group: String = "",     // phase / saga / era grouping in explorer
    val releaseOrder: Int? = null, // curated explicit release order
    val chronoOrder: Int? = null,  // curated chronological order, if known
    val note: String? = null,   // e.g. "Upcoming · 18 Dec 2026"
) {
    val poster: String? get() = MetadataFetcher.metahubPoster(imdb)
    val isShow get() = type == "show"
    val upcoming get() = note?.startsWith("Upcoming") == true
}

data class FranchiseRail(
    val name: String,
    val members: List<FranchiseMember>,
    val id: String = "",
    val subtitle: String = "",
    val source: String = "Wikidata",
) {
    val chronoAvailable get() = members.count { it.chronoOrder != null } >= 2
}

data class Franchise(
    val rails: List<FranchiseRail> = emptyList(),
) {
    val isEmpty get() = rails.all { it.members.size < 2 }
}

/**
 * Release-order sort (alpha13 fix): explicit curated release order first;
 * otherwise YEAR is primary. Alpha11 sorted by Wikidata P1545 ordinal
 * first, which put Avengers: Doomsday right after Endgame (Avengers
 * series ordinal) instead of after Thunderbolts/Fantastic Four era.
 * Ordinal is now only a same-year tiebreak.
 */
fun sortFranchiseMembers(members: List<FranchiseMember>): List<FranchiseMember> =
    members.distinctBy { it.qid }.sortedWith(
        compareBy(
            { it.releaseOrder ?: Int.MAX_VALUE },
            { it.year ?: Int.MAX_VALUE },
            { it.ordinal ?: Int.MAX_VALUE },
            { it.title.lowercase() },
        )
    )

/** Chronological order; members without a chrono slot keep release tail. */
fun sortChronoMembers(members: List<FranchiseMember>): List<FranchiseMember> =
    members.distinctBy { it.qid }.sortedWith(
        compareBy(
            { it.chronoOrder ?: Int.MAX_VALUE },
            { it.releaseOrder ?: Int.MAX_VALUE },
            { it.year ?: Int.MAX_VALUE },
            { it.title.lowercase() },
        )
    )

/** Members of a series entity from its P527 claims (+P1545 ordinals). */
fun seriesMemberOrdinals(seriesEntity: JsonObject?): Map<String, Int?> =
    seriesEntity.claims("P527").mapNotNull { c ->
        val qid = c.claimEntityId() ?: return@mapNotNull null
        qid to c.qualifierString("P1545")?.filter { it.isDigit() }?.toIntOrNull()
    }.toMap()

/** Build a member from a batched entity; null when not a film. */
fun franchiseMember(
    qid: String, entity: JsonObject?, ordinal: Int?, requireFilm: Boolean,
): FranchiseMember? {
    if (entity == null) return null
    val title = entity.entityLabel() ?: return null
    if (requireFilm) {
        val isFilm = entity.claims("P31").any { it.claimEntityId() == "Q11424" }
        if (!isFilm) return null
    }
    return FranchiseMember(
        qid = qid,
        title = title,
        year = entity.entityYear(),
        imdb = entity.claims("P345").firstOrNull()?.claimString(),
        ordinal = ordinal,
    )
}

object FranchiseFetcher {
    private const val CACHE_MS = 30L * 24 * 60 * 60 * 1000
    private const val NEGATIVE_MS = 7L * 24 * 60 * 60 * 1000

    private fun toJson(f: Franchise): JsonObject = JsonObject().apply {
        add("rails", JsonArray().apply {
            f.rails.forEach { rail ->
                add(JsonObject().apply {
                    addProperty("name", rail.name)
                    addProperty("id", rail.id)
                    addProperty("subtitle", rail.subtitle)
                    addProperty("source", rail.source)
                    add("members", JsonArray().apply {
                        rail.members.forEach { m ->
                            add(JsonObject().apply {
                                addProperty("qid", m.qid)
                                addProperty("title", m.title)
                                m.year?.let { addProperty("year", it) }
                                m.imdb?.let { addProperty("imdb", it) }
                                m.ordinal?.let { addProperty("ordinal", it) }
                                addProperty("type", m.type)
                                addProperty("group", m.group)
                                m.releaseOrder?.let { addProperty("releaseOrder", it) }
                                m.chronoOrder?.let { addProperty("chronoOrder", it) }
                                m.note?.let { addProperty("note", it) }
                            })
                        }
                    })
                })
            }
        })
    }

    private fun fromJson(o: JsonObject): Franchise = Franchise(
        rails = o.arr("rails").mapNotNull { el ->
            val r = el as? JsonObject ?: return@mapNotNull null
            FranchiseRail(
                name = r.s("name") ?: return@mapNotNull null,
                members = r.arr("members").mapNotNull { me ->
                    val m = me as? JsonObject ?: return@mapNotNull null
                    FranchiseMember(
                        qid = m.s("qid") ?: return@mapNotNull null,
                        title = m.s("title") ?: return@mapNotNull null,
                        year = m.i("year").takeIf { it > 0 },
                        imdb = m.s("imdb"),
                        ordinal = m.i("ordinal").takeIf { it > 0 },
                        type = m.s("type") ?: "movie",
                        group = m.s("group") ?: "",
                        releaseOrder = m.i("releaseOrder").takeIf { it > 0 },
                        chronoOrder = m.i("chronoOrder").takeIf { it > 0 },
                        note = m.s("note"),
                    )
                },
                id = r.s("id") ?: "",
                subtitle = r.s("subtitle") ?: "",
                source = r.s("source") ?: "Wikidata",
            )
        },
    )

    private suspend fun buildRail(
        seriesQid: String, seriesEntity: JsonObject?, selfQid: String,
    ): FranchiseRail? {
        val ordinals = seriesMemberOrdinals(seriesEntity).toMutableMap()
        // Universe members often only point AT the series (P179) without
        // being listed in its P527 — merge the reverse search.
        val reverse = wikidataReverseSeries(seriesQid)
        reverse.forEach { if (it !in ordinals) ordinals[it] = null }
        if (ordinals.size < 2) return null
        val entities = wikidataEntities(ordinals.keys.toList().take(240))
        // Ordinals can also live on the member's own P179 claim.
        fun memberOrdinal(qid: String): Int? = ordinals[qid]
            ?: entities[qid].claims("P179")
                .firstOrNull { it.claimEntityId() == seriesQid }
                ?.qualifierString("P1545")?.filter { it.isDigit() }?.toIntOrNull()
        var members = ordinals.keys.mapNotNull { qid ->
            franchiseMember(qid, entities[qid], memberOrdinal(qid), requireFilm = true)
        }
        if (members.size < 2) {
            // Series of non-film items (e.g. TV): keep unfiltered rather
            // than hiding a real franchise.
            members = ordinals.keys.mapNotNull { qid ->
                franchiseMember(qid, entities[qid], memberOrdinal(qid), requireFilm = false)
            }
        }
        if (members.size < 2 || members.none { it.qid == selfQid }) return null
        val name = seriesEntity.entityLabel() ?: return null
        return FranchiseRail(name, sortFranchiseMembers(members))
    }

    private suspend fun chainFallback(
        selfQid: String, entity: JsonObject,
    ): FranchiseRail? {
        // P155 (follows) / P156 (followed by) walk, e.g. Drishyam -> 2.
        val before = mutableListOf<String>()
        var cursor: JsonObject? = entity
        repeat(12) {
            val prev = cursor.claims("P155").firstOrNull()?.claimEntityId()
                ?: return@repeat
            if (prev in before || prev == selfQid) return@repeat
            before += prev
            cursor = wikidataEntities(listOf(prev))[prev]
        }
        val after = mutableListOf<String>()
        cursor = entity
        repeat(12) {
            val next = cursor.claims("P156").firstOrNull()?.claimEntityId()
                ?: return@repeat
            if (next in after || next == selfQid) return@repeat
            after += next
            cursor = wikidataEntities(listOf(next))[next]
        }
        val ordered = before.reversed() + selfQid + after
        if (ordered.size < 2) return null
        val entities = wikidataEntities(ordered)
        val members = ordered.mapIndexedNotNull { i, qid ->
            franchiseMember(qid, entities[qid], i + 1, requireFilm = false)
        }
        if (members.size < 2) return null
        val base = members.first().title
        return FranchiseRail("$base series", sortFranchiseMembers(members))
    }

    suspend fun fetch(context: Context, item: MediaItem): Franchise? =
        guardedSection(context, "franchise") { fetchInternal(context, item) }

    private suspend fun fetchInternal(context: Context, item: MediaItem): Franchise? {
        // Alpha13: curated universes win over Wikidata. Wikidata mixes
        // DC continuities (every Batman film in one series) and caps /
        // mis-orders the MCU; curated mapping shows ONLY the universe
        // this project belongs to, with correct full watch order.
        Universes.curatedFor(item)?.let { return Franchise(listOf(it)) }
        val imdb = item.imdb?.takeIf { it.startsWith("tt") } ?: return null
        val key = "${item.type}:$imdb"
        EnrichCache.read(context, "trackit_franchise", "$key:v13")?.o("data")?.let {
            return fromJson(it).takeIf { f -> !f.isEmpty }
        }
        val qid = wikidataQidForImdb(imdb)
        val entity = qid?.let { wikidataEntities(listOf(it))[it] }
        var franchise = Franchise()
        if (qid != null && entity != null) {
            val seriesQids = entity.claims("P179")
                .mapNotNull { it.claimEntityId() }.distinct()
            if (seriesQids.isNotEmpty()) {
                val seriesEntities = wikidataEntities(seriesQids)
                val rails = coroutineScope {
                    seriesQids.map { sq ->
                        async { buildRail(sq, seriesEntities[sq], qid) }
                    }.mapNotNull { it.await() }
                }.sortedBy { it.members.size }
                // Narrow series rail first; universe rail second when it
                // is a genuinely larger set (MCU-style), not a duplicate.
                val picked = mutableListOf<FranchiseRail>()
                rails.firstOrNull()?.let { picked += it }
                rails.lastOrNull()?.let { universe ->
                    val narrow = picked.firstOrNull()
                    if (narrow != null && universe.name != narrow.name &&
                        universe.members.size >= narrow.members.size + 4
                    ) {
                        picked += universe
                    }
                }
                franchise = Franchise(picked)
            }
            if (franchise.isEmpty) {
                chainFallback(qid, entity)?.let { franchise = Franchise(listOf(it)) }
            }
        }
        EnrichCache.write(
            context, "trackit_franchise", "$key:v13", toJson(franchise),
            if (franchise.isEmpty) NEGATIVE_MS else CACHE_MS,
        )
        return franchise.takeIf { !it.isEmpty }
    }
}
