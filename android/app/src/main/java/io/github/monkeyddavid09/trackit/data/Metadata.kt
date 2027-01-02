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
 * TMDB-derived primary metadata, NO api key (alpha9; Rohit: Cinopsys
 * "Use Trakt for metadata" OFF — Trakt is library/tracking only).
 *
 * Sources (keyless, verified live 2027-01-02 on Indian + intl sample):
 *  - Streamx meta: api.streamx.qzz.io/meta/{movie|show}/{imdb_id}
 *    Cinemeta fields + externalIds/images. name/description/poster/
 *    background/logo/genres/runtime("159 min")/cast(3)/director/year.
 *  - Cinemeta: v3-cinemeta.strem.io/meta/{movie|series}/{imdb_id}.json
 *    Same core fields; artwork via images.metahub.space (TMDB-derived).
 *
 * Validation is strict: Streamx meta for the WRONG type returned a
 * different film while still claiming the requested imdb_id (verified:
 * /meta/movie/tt3148266 -> "On the Comet" 1970), so name + year + type
 * must all match before any field is applied. Wiki extract is NOT used
 * (wrong film for Drishyam 2015 / 12 Monkeys — verified).
 */
data class TmdbMetadata(
    val title: String? = null,
    val overview: String? = null,
    val poster: String? = null,
    val backdrop: String? = null,
    val logo: String? = null,
    val genres: List<String> = emptyList(),
    val runtimeMin: Int = 0,
    val castNames: List<String> = emptyList(),
    val directors: List<String> = emptyList(),
    val year: Int? = null,
)

object MetadataFetcher {
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private const val CACHE_MS = 7L * 24 * 60 * 60 * 1000

    private suspend fun getJson(url: String): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url)
                .header("User-Agent", "TrackIt/2.0 (Android)")
                .header("Accept", "application/json")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) null
                else resp.body?.string()?.takeIf { it.isNotBlank() }
                    ?.let { JsonParser.parseString(it).takeIf { e -> e.isJsonObject }?.asJsonObject }
            }
        }.getOrNull()
    }

    private fun parseMeta(meta: JsonObject?, item: MediaItem): TmdbMetadata? {
        if (meta == null) return null
        val imdbId = item.imdb
        if (!imdbId.isNullOrBlank() && meta.s("imdb_id") != imdbId) return null
        // Type must fit (wrong-type hazard above).
        val metaType = meta.s("type")
        if (item.isShow && metaType != null && metaType != "series") return null
        if (!item.isShow && metaType != null && metaType != "movie") return null
        // Name + year must match the tracked title.
        val name = meta.s("name")
        if (name.isNullOrBlank() ||
            RatingsFetcher.normTitle(name) != RatingsFetcher.normTitle(item.title)
        ) return null
        val year = (meta.s("year") ?: meta.s("releaseInfo"))?.take(4)?.toIntOrNull()
        if (item.year != null && year != null && kotlin.math.abs(item.year - year) > 1) return null
        val runtime = meta.s("runtime")?.filter { it.isDigit() }?.toIntOrNull() ?: 0
        return TmdbMetadata(
            title = name,
            overview = meta.s("description")?.takeIf { it.isNotBlank() },
            poster = meta.s("poster")?.takeIf { it.startsWith("http") },
            backdrop = meta.s("background")?.takeIf { it.startsWith("http") },
            logo = meta.s("logo")?.takeIf { it.startsWith("http") },
            genres = meta.arr("genres").mapNotNull {
                runCatching { it.asString.lowercase().replace(" ", "-") }.getOrNull()
            }.ifEmpty {
                meta.arr("genre").mapNotNull {
                    runCatching { it.asString.lowercase().replace(" ", "-") }.getOrNull()
                }
            },
            runtimeMin = runtime,
            castNames = meta.arr("cast").mapNotNull {
                runCatching { it.asString }.getOrNull()
            },
            directors = when (val d = meta.get("director")) {
                null -> emptyList()
                else -> if (d.isJsonArray) d.asJsonArray.mapNotNull {
                    runCatching { it.asString }.getOrNull()
                } else listOfNotNull(runCatching { d.asString }.getOrNull())
            },
            year = year,
        )
    }

    suspend fun fetch(context: Context, item: MediaItem): TmdbMetadata? =
        guardedSection(context, "metadata") { fetchInternal(context, item) }

    private suspend fun fetchInternal(context: Context, item: MediaItem): TmdbMetadata? {
        val imdbId = item.imdb?.takeIf { it.startsWith("tt") } ?: return null
        val prefs = context.getSharedPreferences("trackit_metadata", Context.MODE_PRIVATE)
        val key = "${item.type}:$imdbId"
        prefs.getString(key, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                if (System.currentTimeMillis() - o.l("ts") < CACHE_MS && o.has("title")) {
                    return TmdbMetadata(
                        title = o.s("title"), overview = o.s("overview"),
                        poster = o.s("poster"), backdrop = o.s("backdrop"), logo = o.s("logo"),
                        genres = o.arr("genres").mapNotNull { runCatching { it.asString }.getOrNull() },
                        runtimeMin = o.i("runtime"),
                        castNames = o.arr("cast").mapNotNull { runCatching { it.asString }.getOrNull() },
                        directors = o.arr("directors").mapNotNull { runCatching { it.asString }.getOrNull() },
                        year = o.i("year").takeIf { it > 0 },
                    )
                }
            }
        }
        val sxType = if (item.isShow) "show" else "movie"
        val cmType = if (item.isShow) "series" else "movie"
        val meta = parseMeta(
            getJson("https://api.streamx.qzz.io/meta/$sxType/$imdbId")?.o("meta"), item,
        ) ?: parseMeta(
            getJson("https://v3-cinemeta.strem.io/meta/$cmType/$imdbId.json")?.o("meta"), item,
        ) ?: return null
        val o = JsonObject().apply {
            addProperty("ts", System.currentTimeMillis())
            meta.title?.let { addProperty("title", it) }
            meta.overview?.let { addProperty("overview", it) }
            meta.poster?.let { addProperty("poster", it) }
            meta.backdrop?.let { addProperty("backdrop", it) }
            meta.logo?.let { addProperty("logo", it) }
            add("genres", com.google.gson.JsonArray().apply { meta.genres.forEach { add(it) } })
            addProperty("runtime", meta.runtimeMin)
            add("cast", com.google.gson.JsonArray().apply { meta.castNames.forEach { add(it) } })
            add("directors", com.google.gson.JsonArray().apply { meta.directors.forEach { add(it) } })
            meta.year?.let { addProperty("year", it) }
        }
        prefs.edit().putString(key, o.toString()).apply()
        return meta
    }

    /** Metahub (TMDB-derived) poster by IMDb id — library artwork when
     *  Trakt metadata is off. URL pattern verified in Cinemeta payloads. */
    fun metahubPoster(imdbId: String?): String? =
        imdbId?.takeIf { it.startsWith("tt") }
            ?.let { "https://images.metahub.space/poster/medium/$it/img" }
}
