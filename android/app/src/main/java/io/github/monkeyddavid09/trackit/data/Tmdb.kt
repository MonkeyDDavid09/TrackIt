package io.github.monkeyddavid09.trackit.data

import android.content.Context
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Alpha18: TMDB primary metadata (Rohit: "which data can we get
 * better from TMDB, get from there"). Embedded read-access token;
 * optional user override in Settings > Integrations. Trakt remains
 * tracking/library/sync/comments. Every TMDB failure returns null
 * and existing keyless/Trakt sources fill in — detail never blanks.
 * Live-verified 2027-01-02: Doomsday $400M/$1.68B, Odyssey
 * $250M/$1.81B, Ramayana, Iron Man 2, Drishyam, 12 Monkeys seasons,
 * Iron Man collection, IN watch providers.
 */
object TmdbConfig {
    const val EMBEDDED_TOKEN =
        "eyJhbGciOiJIUzI1NiJ9.eyJhdWQiOiJhNjc0NzZhZDExMmZlOWE0Y2RiNjA0YjQwZWRlZTU3MyIsIm5iZiI6MTc3OTMzNzM3MC4xMzEsInN1YiI6IjZhMGU4ODlhMTY3NmQ4ZmI0NGRmYWEwZSIsInNjb3BlcyI6WyJhcGlfcmVhZCJdLCJ2ZXJzaW9uIjoxfQ.1fbJqM-iqwEeLDIyOGqKvizHs_wInEhtWNUypVBsR1c"
    const val PREF_OVERRIDE = "tmdb_token_override"
    fun token(context: Context): String =
        context.getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
            .getString(PREF_OVERRIDE, null)?.takeIf { it.isNotBlank() }
            ?: EMBEDDED_TOKEN
}

fun tmdbImage(path: String?, size: String = "w500"): String? =
    path?.takeIf { it.isNotBlank() }?.let { "https://image.tmdb.org/t/p/$size$it" }

data class TmdbVideo(val name: String, val key: String, val site: String, val type: String) {
    val url: String get() = if (site.equals("YouTube", true))
        "https://www.youtube.com/watch?v=$key" else "https://vimeo.com/$key"
    val thumb: String? get() = if (site.equals("YouTube", true))
        "https://img.youtube.com/vi/$key/hqdefault.jpg" else null
}

data class TmdbRelease(val country: String, val date: String, val type: Int, val certification: String = "")

data class TmdbDetail(
    val tmdbId: Long,
    val title: String = "",
    val overview: String = "",
    val tagline: String = "",
    val runtimeMin: Int = 0,
    val genres: List<String> = emptyList(),
    val status: String = "",
    val companies: List<String> = emptyList(),
    val countries: List<String> = emptyList(),
    val languages: List<String> = emptyList(),
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val budgetUsd: Long = 0,
    val revenueUsd: Long = 0,
    val collectionId: Long? = null,
    val collectionName: String? = null,
    val cast: List<PersonItem> = emptyList(),
    val seasons: List<SeasonItem> = emptyList(),
    val videos: List<TmdbVideo> = emptyList(),
    val backdrops: List<String> = emptyList(),
    val posters: List<String> = emptyList(),
    val logos: List<String> = emptyList(),
    val releases: List<TmdbRelease> = emptyList(),
    val providers: Availability? = null,
    val related: List<MediaItem> = emptyList(),
    val keywords: List<String> = emptyList(),
    val imdbId: String? = null,
)

fun parseTmdbDetail(root: JsonObject?, item: MediaItem, region: String = "India"): TmdbDetail? {
    if (root == null) return null
    val id = root.l("id"); if (id <= 0) return null
    val credits = root.o("credits")
    val cast = mutableListOf<PersonItem>()
    credits?.arr("crew")?.forEach { el ->
        val o = el as? JsonObject ?: return@forEach
        val job = o.s("job") ?: ""
        if (job in setOf("Director", "Creator", "Executive Producer", "Writer", "Screenplay")) {
            cast += PersonItem(o.s("name") ?: "", job, tmdbImage(o.s("profile_path"), "w185"))
        }
    }
    credits?.arr("cast")?.take(40)?.forEach { el ->
        val o = el as? JsonObject ?: return@forEach
        cast += PersonItem(
            o.s("name") ?: "", o.s("character") ?: "",
            tmdbImage(o.s("profile_path"), "w185"),
        )
    }
    val seasons = root.arr("seasons").mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        SeasonItem(
            number = o.i("season_number"),
            title = o.s("name") ?: "Season ${o.i("season_number")}",
            rating = o.d("vote_average"),
            episodeCount = o.i("episode_count"),
            airedEpisodes = o.i("episode_count"),
            poster = tmdbImage(o.s("poster_path")),
            overview = o.s("overview") ?: "",
        )
    }
    val videos = root.o("videos")?.arr("results")?.mapNotNull { el ->
        val o = el as? JsonObject ?: return@mapNotNull null
        val key = o.s("key") ?: return@mapNotNull null
        TmdbVideo(o.s("name") ?: "Video", key, o.s("site") ?: "YouTube", o.s("type") ?: "")
    }?.sortedByDescending { it.type == "Trailer" } ?: emptyList()
    val images = root.o("images")
    fun imgs(kind: String, size: String) = images?.arr(kind)?.take(20)?.mapNotNull {
        tmdbImage((it as? JsonObject)?.s("file_path"), size)
    } ?: emptyList()
    val releases = root.o("release_dates")?.arr("results")?.flatMap { el ->
        val o = el as? JsonObject ?: return@flatMap emptyList()
        val cc = o.s("iso_3166_1") ?: ""
        o.arr("release_dates").mapNotNull { rEl ->
            val r = rEl as? JsonObject ?: return@mapNotNull null
            TmdbRelease(cc, (r.s("release_date") ?: "").take(10), r.i("type"), r.s("certification") ?: "")
        }
    }?.filter { it.date.isNotBlank() } ?: emptyList()
    // Watch providers for the user's region (TMDB/JustWatch data).
    val cc = regionCountryCode(region)
    val provRoot = root.o("watch/providers")?.o("results")?.o(cc)
    val providers = provRoot?.let { pr ->
        val link = pr.s("link")
        val offers = mutableListOf<ProviderOffer>()
        for ((key, type) in listOf(
            "flatrate" to "FLATRATE", "free" to "FREE", "ads" to "ADS",
            "rent" to "RENT", "buy" to "BUY",
        )) {
            pr.arr(key).forEach { el ->
                val o = el as? JsonObject ?: return@forEach
                offers += ProviderOffer(
                    provider = o.s("provider_name") ?: return@forEach,
                    logoUrl = tmdbImage(o.s("logo_path"), "w92"),
                    url = link, monetization = type,
                )
            }
        }
        if (offers.isEmpty()) null
        else Availability(groups = groupOffers(offers), source = "TMDB", country = cc)
    }
    fun relatedOf(kind: String): List<MediaItem> =
        root.o(kind)?.arr("results")?.take(20)?.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val date = o.s("release_date") ?: o.s("first_air_date") ?: ""
            MediaItem(
                type = item.type, traktId = 0,
                tmdb = o.l("id").takeIf { it > 0 },
                title = o.s("title") ?: o.s("name") ?: "",
                year = date.take(4).toIntOrNull(),
                overview = o.s("overview") ?: "",
                rating = o.d("vote_average"), votes = o.i("vote_count"),
                released = date.takeIf { it.isNotBlank() },
                poster = tmdbImage(o.s("poster_path")),
                fanart = tmdbImage(o.s("backdrop_path"), "original"),
            )
        } ?: emptyList()
    val related = (relatedOf("recommendations") + relatedOf("similar"))
        .distinctBy { it.tmdb ?: it.title }
    val keywords = (root.o("keywords")?.arr("keywords")
        ?: root.o("keywords")?.arr("results") ?: emptyList())
        .mapNotNull { (it as? JsonObject)?.s("name") }
    val runtime = root.i("runtime").takeIf { it > 0 }
        ?: root.arr("episode_run_time").firstOrNull()?.let {
            runCatching { it.asInt }.getOrNull()
        } ?: 0
    return TmdbDetail(
        tmdbId = id,
        title = root.s("title") ?: root.s("name") ?: "",
        overview = root.s("overview") ?: "",
        tagline = root.s("tagline") ?: "",
        runtimeMin = runtime,
        genres = root.arr("genres").mapNotNull { (it as? JsonObject)?.s("name") },
        status = root.s("status") ?: "",
        companies = root.arr("production_companies")
            .mapNotNull { (it as? JsonObject)?.s("name") },
        countries = root.arr("production_countries")
            .mapNotNull { (it as? JsonObject)?.s("name") },
        languages = root.arr("spoken_languages")
            .mapNotNull { (it as? JsonObject)?.s("english_name") },
        poster = tmdbImage(root.s("poster_path")),
        backdrop = tmdbImage(root.s("backdrop_path"), "original"),
        logo = imgs("logos", "w500").firstOrNull(),
        budgetUsd = root.l("budget"), revenueUsd = root.l("revenue"),
        collectionId = root.o("belongs_to_collection")?.l("id")?.takeIf { it > 0 },
        collectionName = root.o("belongs_to_collection")?.s("name"),
        cast = cast.distinctBy { it.name + it.role },
        seasons = seasons, videos = videos,
        backdrops = imgs("backdrops", "original"),
        posters = imgs("posters", "w500"),
        logos = imgs("logos", "w500"),
        releases = releases, providers = providers, related = related,
        keywords = keywords,
        imdbId = root.s("imdb_id") ?: root.o("external_ids")?.s("imdb_id"),
    )
}

/** Merge TMDB providers into JustWatch availability (dedupe by
 *  provider+monetization; JustWatch priced offers win). */
fun mergeAvailability(jw: Availability?, tmdb: Availability?): Availability? {
    if (jw == null || jw.isEmpty) return tmdb ?: jw
    if (tmdb == null || tmdb.isEmpty) return jw
    val raw = jw.groups.flatMap { it.offers } + tmdb.groups.flatMap { it.offers }
    return Availability(
        groups = groupOffers(raw),
        source = "JustWatch + TMDB", country = jw.country,
    )
}

object TmdbFetcher {
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS).build()
    private const val CACHE_MS = 24 * 60 * 60 * 1000L

    private suspend fun get(context: Context, path: String): JsonObject? =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("https://api.themoviedb.org/3$path")
                    .header("Authorization", "Bearer ${TmdbConfig.token(context)}")
                    .header("Accept", "application/json")
                    .header("User-Agent", "TrackIt/2.0 (Android)")
                    .build()
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) null
                    else resp.body?.string()?.let {
                        JsonParser.parseString(it).takeIf { e -> e.isJsonObject }?.asJsonObject
                    }
                }
            }.getOrNull()
        }

    /** Resolve TMDB id: item's own, else /find by IMDb id. */
    suspend fun resolveId(context: Context, item: MediaItem): Long? {
        item.tmdb?.let { return it }
        val imdb = item.imdb?.takeIf { it.startsWith("tt") } ?: return null
        val root = get(context, "/find/$imdb?external_source=imdb_id") ?: return null
        val arr = root.arr(if (item.isShow) "tv_results" else "movie_results")
        return (arr.firstOrNull() as? JsonObject)?.l("id")?.takeIf { it > 0 }
    }

    suspend fun fetchDetail(
        context: Context, item: MediaItem, region: String = "India",
    ): TmdbDetail? = guardedSection(context, "tmdb") {
        val id = resolveId(context, item) ?: return@guardedSection null
        val kind = if (item.isShow) "tv" else "movie"
        val cacheKey = "tmdb:v18:$kind:$id"
        val prefs = context.getSharedPreferences("trackit_tmdb", Context.MODE_PRIVATE)
        val raw = runCatching { prefs.getString(cacheKey, null) }.getOrNull()
        if (raw != null) {
            val o = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
            if (o != null && System.currentTimeMillis() - o.l("ts") <= CACHE_MS) {
                parseTmdbDetail(o.o("data"), item, region)?.let { return@guardedSection it }
            }
        }
        val append = "credits,videos,images,external_ids,keywords," +
            "watch/providers,recommendations,similar" +
            if (item.isShow) ",content_ratings" else ",release_dates"
        val root = get(context, "/$kind/$id?append_to_response=$append")
            ?: return@guardedSection null
        // Trim heavy arrays before caching (images can be hundreds).
        runCatching {
            val images = root.o("images")
            for (k in listOf("backdrops", "posters", "logos")) {
                val arr = images?.arr(k) ?: continue
                val trimmed = com.google.gson.JsonArray()
                arr.take(20).forEach { trimmed.add(it) }
                images?.add(k, trimmed)
            }
            val wrap = JsonObject().apply {
                addProperty("ts", System.currentTimeMillis()); add("data", root)
            }
            prefs.edit().putString(cacheKey, wrap.toString()).apply()
        }
        parseTmdbDetail(root, item, region)
    }

    /** TMDB season episodes (stills/runtimes/overviews) for merge. */
    suspend fun fetchSeasonEpisodes(
        context: Context, item: MediaItem, season: Int,
    ): List<EpisodeItem>? = guardedSection(context, "tmdb-season") {
        val id = resolveId(context, item) ?: return@guardedSection null
        val root = get(context, "/tv/$id/season/$season") ?: return@guardedSection null
        root.arr("episodes").mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            EpisodeItem(
                season = o.i("season_number"), number = o.i("episode_number"),
                title = o.s("name") ?: "", overview = o.s("overview") ?: "",
                rating = o.d("vote_average"), firstAired = o.s("air_date"),
                runtime = o.i("runtime"),
                thumb = tmdbImage(o.s("still_path")),
            )
        }
    }

    /** Collection members (franchise fallback) sorted by release. */
    suspend fun fetchCollection(
        context: Context, collectionId: Long,
    ): List<FranchiseMember>? = guardedSection(context, "tmdb-collection") {
        val root = get(context, "/collection/$collectionId") ?: return@guardedSection null
        root.arr("parts").mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val date = o.s("release_date") ?: ""
            FranchiseMember(
                qid = "tmdb:${o.l("id")}",
                title = o.s("title") ?: "",
                year = date.take(4).toIntOrNull(),
                releaseOrder = null,
                note = if (date > java.time.LocalDate.now().toString())
                    "Upcoming · $date" else null,
            )
        }.sortedBy { it.year ?: 9999 }
            .mapIndexed { i, m -> m.copy(releaseOrder = i + 1) }
    }
}
