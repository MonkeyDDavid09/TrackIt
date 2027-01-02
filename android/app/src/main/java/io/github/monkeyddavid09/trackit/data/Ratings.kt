package io.github.monkeyddavid09.trackit.data

import android.content.Context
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
 * External ratings with NO api key, fetched in PARALLEL (alpha8: alpha7
 * was sequential Streamx-then-Cinemeta and cached partial results for
 * 7 days, so many titles showed only Trakt).
 *
 * Sources (keyless; verified live 2027-01-01/02 where reachable):
 *  - Streamx scores: api.streamx.qzz.io/scores/{movie|show}/{imdb_id}
 *    -> IMDb + Metacritic + Rotten Tomatoes.
 *  - Cinemeta: v3-cinemeta.strem.io/meta/{movie|series}/{imdb_id}.json
 *    -> IMDb rating (always fetched in parallel, not just fallback).
 *  - TVMaze (shows): api.tvmaze.com/lookup/shows?imdb={id} -> rating.average
 *    (verified: 12 Monkeys 7.7).
 *  - AniList (anime): graphql.anilist.co averageScore % — blocked from the
 *    build VM's IP (403), may work on device; hides gracefully if not.
 *  - Wikidata: search haswbstatement:P345={imdb} -> entity claims P444
 *    review scores qualified by P459 method (Q108403393 Tomatometer,
 *    Q106515043 Metascore, Q108403540 RT average), P1258/P1712 slugs
 *    for source URLs. (Verified live: The Chaser Tomatometer 82%,
 *    Metascore 64; Shawshank 89%/82; Interstellar 73%/74. Sparse for
 *    Indian titles — bonus pill, never blocks UI.)
 *
 *  - Letterboxd (alpha10): letterboxd.com/film/{slug}/ JSON-LD
 *    aggregateRating /5, og:title "Title (Year)" validated; slug
 *    candidates title, title-year, Wikidata P6127 first when known.
 *    (Aakasamlo Oka Tara 3.47/5 — IMDb/Metacritic genuinely absent
 *    upstream for it; those pills hide, nothing is invented.)
 *  - Rotten Tomatoes direct (alpha10): rottentomatoes.com/m/{snake}
 *    embedded audienceScore/criticsScore scorePercent, og:title
 *    validated. Critics % only when the page has one (Aakasamlo:
 *    audience 96%, no critics % -> critics pill hides).
 *  - Wikidata SPARQL resolver (alpha10): P1258/P6127/P1712 slugs by
 *    P345 IMDb id, IDs only (never scores), cached hard.
 *
 * IMDb id comes from Trakt ids. RT/Metacritic only show when title/year
 * (or source-URL slug) match — wrong-match guard. RT % only when the
 * source gives one, else average/10; never invented. Positive cache 7d,
 * empty/negative 24h, transient failures not cached as empty-for-week.
 */
data class ExternalRatings(
    val imdb: Double? = null,
    val imdbUrl: String? = null,
    val metacritic: Int? = null,
    val metacriticUrl: String? = null,
    val rtScore: Int? = null,        // Tomatometer % when the source has one
    val rtAverage: Double? = null,   // average rating /10 otherwise
    val rtUrl: String? = null,
    val anilist: Int? = null,        // AniList averageScore %
    val anilistUrl: String? = null,
    val tvmaze: Double? = null,
    val tvmazeUrl: String? = null,
    val letterboxd: Double? = null,  // Letterboxd average /5
    val letterboxdUrl: String? = null,
    val rtAudience: Int? = null,     // RT audience score % (direct page)
    // AniList title variants for the anime-title-language setting.
    val animeRomaji: String? = null,
    val animeEnglish: String? = null,
    val animeNative: String? = null,
) {
    val isEmpty get() = imdb == null && metacritic == null && rtScore == null &&
        rtAverage == null && anilist == null && tvmaze == null &&
        letterboxd == null && rtAudience == null
}

object RatingsFetcher {
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val POSITIVE_CACHE_MS = 7L * 24 * 60 * 60 * 1000
    private const val NEGATIVE_CACHE_MS = 24L * 60 * 60 * 1000

    fun normTitle(t: String): String =
        t.lowercase()
            .replace("&", "and")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removePrefix("the ")

    /** Title/year guard for slug-matched sources (can mismatch upstream).
     *  Also accepts when the source URL slug matches the title slug. */
    private fun matches(
        item: MediaItem, title: String?, year: Int?, url: String? = null,
    ): Boolean {
        val iy = item.year
        if (iy != null && year != null && year > 0 && kotlin.math.abs(iy - year) > 1) {
            return false
        }
        if (!title.isNullOrBlank() && normTitle(title) == normTitle(item.title)) return true
        if (!url.isNullOrBlank()) {
            val slug = normTitle(item.title).replace(" ", "-")
            val urlNorm = url.lowercase().replace("_", "-")
            if (slug.length >= 3 && urlNorm.contains(slug)) return true
        }
        return false
    }

    /** Per-source URL-slug guard (alpha9): Streamx returns a default
     *  wrong Metacritic page ("//movie/pendulum/", 33) for Indian titles
     *  with no Wikidata slug — verified identical for 5 unrelated films.
     *  RT/Metacritic only show when their OWN url slug contains the
     *  title slug; Streamx's title field alone proves nothing. */
    fun slugMatches(item: MediaItem, url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        val slug = normTitle(item.title).replace(" ", "-")
        if (slug.length < 3) return false
        val urlNorm = url.lowercase().replace("_", "-")
        return urlNorm.contains(slug) || urlNorm.contains(slug.replace("-the-", "-"))
    }

    private fun isAnime(item: MediaItem): Boolean =
        "anime" in item.genres ||
            (item.country?.lowercase() in setOf("jp", "kr", "cn") &&
                "animation" in item.genres)

    private suspend fun getJson(url: String, postBody: String? = null): JsonObject? =
        withContext(Dispatchers.IO) {
            runCatching {
                val builder = Request.Builder().url(url)
                    .header("User-Agent", "TrackIt/2.0 (Android)")
                    .header("Accept", "application/json")
                if (postBody != null) {
                    builder.post(postBody.toRequestBody("application/json".toMediaType()))
                }
                http.newCall(builder.build()).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val text = resp.body?.string().orEmpty()
                    if (text.isBlank()) null
                    else JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject
                }
            }.getOrNull()
        }

    /** HTML page fetch for Letterboxd/RT direct pages. */
    private suspend fun getText(url: String): String? =
        withContext(Dispatchers.IO) {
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

    private fun JsonObject?.dOrNull(k: String): Double? =
        this?.get(k)?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asDouble }.getOrNull() }?.takeIf { it > 0 }
    private fun JsonObject?.iOrNull(k: String): Int? =
        this?.get(k)?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asInt }.getOrNull() }?.takeIf { it > 0 }

    suspend fun fetch(context: Context, item: MediaItem): ExternalRatings =
        guardedSection(context, "ratings") { fetchInternal(context, item) }
            ?: ExternalRatings()

    private suspend fun fetchInternal(context: Context, item: MediaItem): ExternalRatings {
        val imdbId = item.imdb?.takeIf { it.startsWith("tt") }
        val prefs = context.getSharedPreferences("trackit_ratings", Context.MODE_PRIVATE)
        // v4 key: alpha9 caches lack Letterboxd/RT-audience (7d) and
        // must not hide the new pills; v3 dropped the bogus M33 pill.
        val cacheKey = "v4:${item.type}:${imdbId ?: item.traktId}"
        prefs.getString(cacheKey, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                val age = System.currentTimeMillis() - o.l("ts")
                val cached = ExternalRatings(
                    imdb = o.dOrNull("imdb"), imdbUrl = o.s("imdbUrl"),
                    metacritic = o.iOrNull("metacritic"), metacriticUrl = o.s("metacriticUrl"),
                    rtScore = o.iOrNull("rtScore"), rtAverage = o.dOrNull("rtAverage"),
                    rtUrl = o.s("rtUrl"),
                    anilist = o.iOrNull("anilist"), anilistUrl = o.s("anilistUrl"),
                    tvmaze = o.dOrNull("tvmaze"), tvmazeUrl = o.s("tvmazeUrl"),
                    letterboxd = o.dOrNull("letterboxd"),
                    letterboxdUrl = o.s("letterboxdUrl"),
                    rtAudience = o.iOrNull("rtAudience"),
                    animeRomaji = o.s("animeRomaji"), animeEnglish = o.s("animeEnglish"),
                    animeNative = o.s("animeNative"),
                )
                // IMDb missing = short TTL even when other pills exist, so
                // a Cinemeta backfill (recent Indian titles) shows in a day.
                if (!cached.isEmpty && cached.imdb != null && age < POSITIVE_CACHE_MS) return cached
                if (age < NEGATIVE_CACHE_MS) return cached
            }
        }

        var anySourceOk = false
        var result = ExternalRatings()

        coroutineScope {
            val streamxJob = async {
                if (imdbId == null) null else {
                    val sxType = if (item.isShow) "show" else "movie"
                    getJson("https://api.streamx.qzz.io/scores/$sxType/$imdbId")
                }
            }
            val cinemetaJob = async {
                if (imdbId == null) null else {
                    val cmType = if (item.isShow) "series" else "movie"
                    getJson("https://v3-cinemeta.strem.io/meta/$cmType/$imdbId.json")?.o("meta")
                }
            }
            val tvmazeJob = async {
                if (!item.isShow || imdbId == null) null
                else getJson("https://api.tvmaze.com/lookup/shows?imdb=$imdbId")
            }
            val anilistJob = async {
                if (!isAnime(item)) null else {
                    val query = "query(\$s:String){Page(perPage:10){media(search:\$s," +
                        "type:ANIME,sort:SEARCH_MATCH){id averageScore weightedScore " +
                        "seasonYear format synonyms title{romaji english native}}}}"
                    val body = JsonObject().apply {
                        addProperty("query", query)
                        add("variables", JsonObject().apply { addProperty("s", item.title) })
                    }
                    getJson("https://graphql.anilist.co", body.toString())
                }
            }
            val wikidataJob = async {
                if (imdbId == null) null else fetchWikidata(imdbId)
            }
            // Wikidata SPARQL slug resolver (IDs only, cached hard).
            val wikidataIdsJob = async {
                if (imdbId == null) null else fetchWikidataIds(context, imdbId)
            }
            // Letterboxd (movies): title slugs immediately, Wikidata
            // P6127 slug as the extra candidate when it lands.
            val letterboxdJob = async {
                if (item.isShow) null else fetchLetterboxd(item, wikidataIdsJob)
            }
            // Rotten Tomatoes direct page: audience % + critics %.
            val rtDirectJob = async { fetchRtDirect(item, wikidataIdsJob) }
            // Extra IMDb-rating route for titles Cinemeta hasn't backfilled
            // (recent Indian releases). Unreachable from build VM; parsed
            // defensively + title/year validated, hides if it fails.
            val imdbApiJob = async {
                if (imdbId == null) null
                else getJson("https://api.imdbapi.dev/titles/$imdbId")
            }

            // Streamx: IMDb + Metacritic + RT.
            val sx = streamxJob.await()
            if (sx != null && runCatching { sx.get("ok")?.takeIf { !it.isJsonNull }?.asBoolean }.getOrNull() == true &&
                sx.s("id") == imdbId
            ) {
                anySourceOk = true
                val imdbObj = sx.o("imdb")
                result = result.copy(
                    imdb = imdbObj.dOrNull("rating"),
                    imdbUrl = imdbObj.s("url") ?: "https://www.imdb.com/title/$imdbId/",
                )
                val meta = sx.o("metacritic")
                val rt = sx.o("rottenTomatoes")
                // Each source validated by its own URL slug (alpha9 M33 bug).
                if (slugMatches(item, meta.s("url"))) {
                    result = result.copy(
                        metacritic = meta.o("critics").iOrNull("score"),
                        metacriticUrl = meta.s("url"),
                    )
                }
                if (slugMatches(item, rt.s("url"))) {
                    result = result.copy(
                        rtScore = rt.o("critics").iOrNull("score"),
                        rtAverage = rt.o("critics").dOrNull("averageRating"),
                        rtUrl = rt.s("url"),
                    )
                }
            }

            // Cinemeta: IMDb (parallel, fills gaps / Streamx misses).
            val cm = cinemetaJob.await()
            if (cm != null && cm.s("imdb_id") == imdbId) {
                anySourceOk = true
                if (result.imdb == null) {
                    val year = cm.s("year")?.take(4)?.toIntOrNull()
                    if (matches(item, cm.s("name"), year)) {
                        result = result.copy(
                            imdb = cm.s("imdbRating")?.toDoubleOrNull()?.takeIf { it > 0 },
                            imdbUrl = "https://www.imdb.com/title/$imdbId/",
                        )
                    }
                }
            }

            // TVMaze: shows.
            val tv = tvmazeJob.await()
            if (tv != null && tv.o("externals").s("imdb") == imdbId) {
                anySourceOk = true
                val avg = tv.o("rating").dOrNull("average")
                if (avg != null) {
                    result = result.copy(tvmaze = avg, tvmazeUrl = tv.s("url"))
                }
            }

            // AniList: anime score %.
            val al = anilistJob.await()
            val media = al?.o("data").o("Page").arr("media")
            if (media.isNotEmpty()) {
                anySourceOk = true
                // AniList has one entry per season/cour: exact title match,
                // format must fit (TV for shows, MOVIE for movies), year
                // must match first-air year; earliest exact match wins.
                val best = media.mapNotNull { it as? JsonObject }
                    .filter { m ->
                        val titles = listOfNotNull(
                            m.o("title").s("romaji"), m.o("title").s("english"),
                        ) + m.arr("synonyms").mapNotNull {
                            runCatching { it.asString }.getOrNull()
                        }
                        val formatOk = if (item.isShow) {
                            m.s("format") in setOf("TV", "TV_SHORT", null)
                        } else {
                            m.s("format") in setOf("MOVIE", null)
                        }
                        val yearOk = item.year == null || m.i("seasonYear") == 0 ||
                            kotlin.math.abs(m.i("seasonYear") - (item.year ?: 0)) <= 1
                        formatOk && yearOk &&
                            titles.any { normTitle(it) == normTitle(item.title) }
                    }
                    .sortedBy { it.i("seasonYear").takeIf { y -> y > 0 } ?: Int.MAX_VALUE }
                    .firstOrNull()
                val score = best?.iOrNull("weightedScore") ?: best?.iOrNull("averageScore")
                if (best != null) {
                    result = result.copy(
                        anilist = score ?: result.anilist,
                        anilistUrl = "https://anilist.co/anime/${best.i("id")}",
                        animeRomaji = best.o("title").s("romaji"),
                        animeEnglish = best.o("title").s("english"),
                        animeNative = best.o("title").s("native"),
                    )
                }
            }

            // imdbapi.dev fallback when Cinemeta/Streamx have no IMDb yet.
            val ia = imdbApiJob.await()
            if (ia != null && result.imdb == null) {
                val iaTitle = ia.s("primaryTitle") ?: ia.s("title") ?: ia.s("name")
                val iaYear = ia.i("startYear").takeIf { it > 0 }
                    ?: ia.i("year").takeIf { it > 0 }
                val ratingObj = ia.o("rating") ?: ia.o("ratings")
                val value = ratingObj.dOrNull("aggregateRating")
                    ?: ratingObj.dOrNull("averageRating")
                    ?: ia.dOrNull("imdbRating") ?: ia.dOrNull("rating")
                if (value != null && value in 1.0..10.0 &&
                    (ia.s("id") == imdbId || ia.s("imdbId") == imdbId ||
                        matches(item, iaTitle, iaYear))
                ) {
                    anySourceOk = true
                    result = result.copy(
                        imdb = value,
                        imdbUrl = "https://www.imdb.com/title/$imdbId/",
                    )
                }
            }

            // Wikidata: RT/Metacritic review scores when still missing.
            val wd = wikidataJob.await()
            if (wd != null) {
                anySourceOk = true
                if (result.rtScore == null && result.rtAverage == null && wd.rt != null) {
                    result = result.copy(
                        rtScore = wd.rt.first, rtAverage = wd.rt.second, rtUrl = wd.rtUrl,
                    )
                }
                if (result.metacritic == null && wd.metacritic != null) {
                    result = result.copy(
                        metacritic = wd.metacritic, metacriticUrl = wd.metacriticUrl,
                    )
                }
            }

            // Letterboxd average /5 (og:title validated in parser).
            val lb = letterboxdJob.await()
            if (lb != null) {
                anySourceOk = true
                result = result.copy(letterboxd = lb.first, letterboxdUrl = lb.second)
            }

            // RT direct: audience % always its own pill; critics % from
            // the page wins over Streamx/Wikidata when present. No
            // critics % on the page = critics pill stays as-is/hidden,
            // never computed from an average.
            val rtDirect = rtDirectJob.await()
            if (rtDirect != null) {
                anySourceOk = true
                result = result.copy(
                    rtScore = rtDirect.first.criticsPercent ?: result.rtScore,
                    rtAudience = rtDirect.first.audiencePercent ?: result.rtAudience,
                    rtUrl = rtDirect.second,
                )
            }
        }

        if (anySourceOk) {
            val o = JsonObject().apply {
                addProperty("ts", System.currentTimeMillis())
                result.imdb?.let { addProperty("imdb", it) }
                result.imdbUrl?.let { addProperty("imdbUrl", it) }
                result.metacritic?.let { addProperty("metacritic", it) }
                result.metacriticUrl?.let { addProperty("metacriticUrl", it) }
                result.rtScore?.let { addProperty("rtScore", it) }
                result.rtAverage?.let { addProperty("rtAverage", it) }
                result.rtUrl?.let { addProperty("rtUrl", it) }
                result.anilist?.let { addProperty("anilist", it) }
                result.anilistUrl?.let { addProperty("anilistUrl", it) }
                result.tvmaze?.let { addProperty("tvmaze", it) }
                result.tvmazeUrl?.let { addProperty("tvmazeUrl", it) }
                result.letterboxd?.let { addProperty("letterboxd", it) }
                result.letterboxdUrl?.let { addProperty("letterboxdUrl", it) }
                result.rtAudience?.let { addProperty("rtAudience", it) }
                result.animeRomaji?.let { addProperty("animeRomaji", it) }
                result.animeEnglish?.let { addProperty("animeEnglish", it) }
                result.animeNative?.let { addProperty("animeNative", it) }
            }
            prefs.edit().putString(cacheKey, o.toString()).apply()
        }
        return result
    }

    private data class WikidataScores(
        val rt: Pair<Int?, Double?>? = null, val rtUrl: String? = null,
        val metacritic: Int? = null, val metacriticUrl: String? = null,
    )

    private suspend fun fetchWikidata(imdbId: String): WikidataScores? {
        val searchUrl = "https://www.wikidata.org/w/api.php?action=query&list=search" +
            "&format=json&srsearch=" +
            URLEncoder.encode("haswbstatement:P345=$imdbId", "UTF-8")
        val search = getJson(searchUrl) ?: return null
        val qid = (search.o("query").arr("search").firstOrNull() as? JsonObject)
            ?.s("title")?.takeIf { it.startsWith("Q") } ?: return WikidataScores()
        val entity = getJson("https://www.wikidata.org/wiki/Special:EntityData/$qid.json")
            ?.o("entities").o(qid) ?: return null
        val claims = entity.o("claims") ?: return WikidataScores()

        fun claimValue(prop: String): String? =
            (claims.arr(prop).firstOrNull() as? JsonObject)
                ?.o("mainsnak").o("datavalue").s("value")

        val rtSlug = claimValue("P1258")
        val metaSlug = claimValue("P1712")
        var rt: Pair<Int?, Double?>? = null
        var metacritic: Int? = null
        // P444 review scores are qualified by P459 determination method:
        // Q108403393 = Tomatometer %, Q106515043 = Metascore,
        // Q108403540 = RT average of rated reviews (average fallback).
        // (Verified live: The Chaser Tomatometer 82%, Metascore 64/100.)
        // Multiple statements over time: latest point-in-time (P585) wins.
        val statements = claims.arr("P444").mapNotNull { it as? JsonObject }
            .sortedBy { claim ->
                (claim.o("qualifiers").arr("P585").firstOrNull() as? JsonObject)
                    ?.o("datavalue").o("value").s("time") ?: ""
            }
        statements.forEach { claim ->
            val value = claim.o("mainsnak").o("datavalue").s("value") ?: return@forEach
            val method = (claim.o("qualifiers").arr("P459").firstOrNull() as? JsonObject)
                ?.o("datavalue").o("value").s("id")
            when (method) {
                "Q108403393" -> { // Tomatometer
                    value.removeSuffix("%").trim().toIntOrNull()
                        ?.takeIf { it in 1..100 }?.let { rt = it to rt?.second }
                }
                "Q108403540" -> { // RT average /10
                    val avg = value.substringBefore("/").trim().toDoubleOrNull()
                    if (avg != null) rt = (rt?.first) to avg
                }
                "Q106515043" -> { // Metascore
                    metacritic = value.substringBefore("/").trim().toIntOrNull()
                        ?.takeIf { it in 1..100 } ?: metacritic
                }
            }
        }
        return WikidataScores(
            rt = rt,
            rtUrl = rtSlug?.let { "https://www.rottentomatoes.com/$it" },
            metacritic = metacritic,
            metacriticUrl = metaSlug?.let { "https://www.metacritic.com/$it" },
        )
    }

    /** External-site slugs resolved from Wikidata (IDs only, no scores). */
    data class WikidataIds(
        val rtPath: String? = null,       // P1258, e.g. "m/the_chaser"
        val letterboxdSlug: String? = null, // P6127
        val metacriticPath: String? = null, // P1712
    )

    /**
     * SPARQL resolver: P1258/P6127/P1712 by P345 (IMDb id). Cached hard
     * (90d positive / 7d negative) — slugs don't change. UA identifies
     * the app per Wikidata policy.
     */
    private suspend fun fetchWikidataIds(context: Context, imdbId: String): WikidataIds? {
        val prefs = context.getSharedPreferences("trackit_wikidata_ids", Context.MODE_PRIVATE)
        prefs.getString(imdbId, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                val age = System.currentTimeMillis() - o.l("ts")
                val ids = WikidataIds(o.s("rt"), o.s("lb"), o.s("meta"))
                val ttl = if (ids.rtPath != null || ids.letterboxdSlug != null ||
                    ids.metacriticPath != null
                ) 90L * 24 * 3600_000 else 7L * 24 * 3600_000
                if (age < ttl) return ids
            }
        }
        val query = "SELECT ?rt ?lb ?meta WHERE { ?item wdt:P345 \"$imdbId\" . " +
            "OPTIONAL { ?item wdt:P1258 ?rt } " +
            "OPTIONAL { ?item wdt:P6127 ?lb } " +
            "OPTIONAL { ?item wdt:P1712 ?meta } }"
        val url = "https://query.wikidata.org/sparql?format=json&query=" +
            URLEncoder.encode(query, "UTF-8")
        val json = withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder().url(url)
                    .header("User-Agent", "TrackIt/1.0 (Android; github MonkeyDDavid09)")
                    .header("Accept", "application/sparql-results+json")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null
                    else resp.body?.string()?.let {
                        JsonParser.parseString(it).takeIf { e -> e.isJsonObject }?.asJsonObject
                    }
                }
            }.getOrNull()
        } ?: return null // transient: don't cache
        val binding = json.o("results").arr("bindings")
            .firstOrNull() as? JsonObject
        fun value(key: String): String? =
            binding?.o(key)?.s("value")?.takeIf { it.isNotBlank() }
        val ids = WikidataIds(value("rt"), value("lb"), value("meta"))
        val o = JsonObject().apply {
            addProperty("ts", System.currentTimeMillis())
            ids.rtPath?.let { addProperty("rt", it) }
            ids.letterboxdSlug?.let { addProperty("lb", it) }
            ids.metacriticPath?.let { addProperty("meta", it) }
        }
        prefs.edit().putString(imdbId, o.toString()).apply()
        return ids
    }

    /** Letterboxd /5: title slug, title-year, then P6127 slug. */
    private suspend fun fetchLetterboxd(
        item: MediaItem,
        idsJob: kotlinx.coroutines.Deferred<WikidataIds?>,
    ): Pair<Double, String>? {
        val tried = mutableSetOf<String>()
        suspend fun trySlugs(slugs: List<String>): Pair<Double, String>? {
            for (slug in slugs) {
                if (!tried.add(slug)) continue
                val url = "https://letterboxd.com/film/$slug/"
                val html = getText(url) ?: continue
                val rating = parseLetterboxdRating(html, item)
                if (rating != null) return rating to url
            }
            return null
        }
        trySlugs(letterboxdSlugCandidates(item))?.let { return it }
        val wdSlug = runCatching { idsJob.await() }.getOrNull()?.letterboxdSlug
        if (wdSlug != null) {
            trySlugs(letterboxdSlugCandidates(item, wdSlug))?.let { return it }
        }
        return null
    }

    /** RT direct page: m/{snake} (+year), then P1258 path. */
    private suspend fun fetchRtDirect(
        item: MediaItem,
        idsJob: kotlinx.coroutines.Deferred<WikidataIds?>,
    ): Pair<RtDirectScores, String>? {
        val tried = mutableSetOf<String>()
        suspend fun tryPaths(paths: List<String>): Pair<RtDirectScores, String>? {
            for (path in paths) {
                if (!tried.add(path)) continue
                val url = "https://www.rottentomatoes.com/$path"
                val html = getText(url) ?: continue
                val scores = parseRtDirectScores(html, item)
                if (scores != null) return scores to url
            }
            return null
        }
        tryPaths(rtPathCandidates(item))?.let { return it }
        val wdPath = runCatching { idsJob.await() }.getOrNull()?.rtPath
        if (wdPath != null) {
            tryPaths(rtPathCandidates(item, wdPath))?.let { return it }
        }
        return null
    }
}
