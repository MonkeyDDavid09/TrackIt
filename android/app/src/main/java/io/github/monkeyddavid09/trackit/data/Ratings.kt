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
 * External ratings (IMDb / Metacritic / Rotten Tomatoes) with NO api key.
 *
 * Sources (verified live 2027-01-01):
 *  - Streamx scores: GET https://api.streamx.qzz.io/scores/{movie|show}/{imdb_id}
 *    -> imdb.rating, metacritic.critics.score,
 *       rottenTomatoes.critics {score (% or null), averageRating}
 *  - Cinemeta fallback for IMDb:
 *    GET https://v3-cinemeta.strem.io/meta/{movie|series}/{imdb_id}.json
 *    -> meta.imdbRating
 *
 * IMDb id comes from Trakt ids. RT/Metacritic are only shown when the
 * returned title/year match the detail title/year (wrong-match guard).
 * RT shows its % only when the source gives one; otherwise the average
 * rating /10 — a % is never invented. Results cache per title for 7 days.
 */
data class ExternalRatings(
    val imdb: Double? = null,
    val imdbUrl: String? = null,
    val metacritic: Int? = null,
    val metacriticUrl: String? = null,
    val rtScore: Int? = null,        // Tomatometer % when the source has one
    val rtAverage: Double? = null,   // average rating /10 otherwise
    val rtUrl: String? = null,
) {
    val isEmpty get() = imdb == null && metacritic == null && rtScore == null && rtAverage == null
}

object RatingsFetcher {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private const val CACHE_MS = 7L * 24 * 60 * 60 * 1000

    private fun normTitle(t: String): String =
        t.lowercase()
            .replace("&", "and")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .removePrefix("the ")

    /** Title/year guard for RT/Metacritic (slug-matched upstream, can mismatch). */
    private fun matches(item: MediaItem, title: String?, year: Int?): Boolean {
        if (title.isNullOrBlank()) return false
        if (normTitle(title) != normTitle(item.title)) return false
        val iy = item.year
        if (iy != null && year != null && year > 0 && kotlin.math.abs(iy - year) > 1) return false
        return true
    }

    private suspend fun getJson(url: String): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder().url(url)
                .header("User-Agent", "TrackIt/2.0.0-alpha7 (Android)")
                .build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val text = resp.body?.string().orEmpty()
                if (text.isBlank()) null
                else JsonParser.parseString(text).takeIf { it.isJsonObject }?.asJsonObject
            }
        }.getOrNull()
    }

    private fun JsonObject?.dOrNull(k: String): Double? =
        this?.get(k)?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asDouble }.getOrNull() }?.takeIf { it > 0 }
    private fun JsonObject?.iOrNull(k: String): Int? =
        this?.get(k)?.takeIf { !it.isJsonNull }
            ?.let { runCatching { it.asInt }.getOrNull() }?.takeIf { it > 0 }

    suspend fun fetch(context: Context, item: MediaItem): ExternalRatings {
        val imdbId = item.imdb?.takeIf { it.startsWith("tt") } ?: return ExternalRatings()
        val prefs = context.getSharedPreferences("trackit_ratings", Context.MODE_PRIVATE)
        val cacheKey = "${item.type}:$imdbId"
        prefs.getString(cacheKey, null)?.let { raw ->
            runCatching {
                val o = JsonParser.parseString(raw).asJsonObject
                if (System.currentTimeMillis() - o.l("ts") < CACHE_MS) {
                    return ExternalRatings(
                        imdb = o.dOrNull("imdb"), imdbUrl = o.s("imdbUrl"),
                        metacritic = o.iOrNull("metacritic"), metacriticUrl = o.s("metacriticUrl"),
                        rtScore = o.iOrNull("rtScore"), rtAverage = o.dOrNull("rtAverage"),
                        rtUrl = o.s("rtUrl"),
                    )
                }
            }
        }

        var result = ExternalRatings()
        var anySourceOk = false

        // 1) Streamx: IMDb + Metacritic + RT in one keyless call.
        val sxType = if (item.isShow) "show" else "movie"
        val sx = getJson("https://api.streamx.qzz.io/scores/$sxType/$imdbId")
        if (sx != null && sx.get("ok")?.takeIf { !it.isJsonNull }?.asBoolean == true &&
            sx.s("id") == imdbId
        ) {
            anySourceOk = true
            val imdbObj = sx.o("imdb")
            result = result.copy(
                imdb = imdbObj.dOrNull("rating"),
                imdbUrl = imdbObj.s("url") ?: "https://www.imdb.com/title/$imdbId/",
            )
            if (matches(item, sx.s("title"), sx.i("year").takeIf { it > 0 })) {
                val meta = sx.o("metacritic")
                val rt = sx.o("rottenTomatoes")
                result = result.copy(
                    metacritic = meta.o("critics").iOrNull("score"),
                    metacriticUrl = meta.s("url"),
                    rtScore = rt.o("critics").iOrNull("score"),
                    rtAverage = rt.o("critics").dOrNull("averageRating"),
                    rtUrl = rt.s("url"),
                )
            }
        }

        // 2) Cinemeta fallback for IMDb only.
        if (result.imdb == null) {
            val cmType = if (item.isShow) "series" else "movie"
            val cm = getJson("https://v3-cinemeta.strem.io/meta/$cmType/$imdbId.json")?.o("meta")
            if (cm != null && cm.s("imdb_id") == imdbId) {
                anySourceOk = true
                val year = cm.s("year")?.take(4)?.toIntOrNull()
                if (matches(item, cm.s("name"), year)) {
                    result = result.copy(
                        imdb = cm.s("imdbRating")?.toDoubleOrNull()?.takeIf { it > 0 },
                        imdbUrl = "https://www.imdb.com/title/$imdbId/",
                    )
                }
            }
        }

        // Cache only when a source actually answered — a transient network
        // failure must not blank ratings for 7 days.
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
            }
            prefs.edit().putString(cacheKey, o.toString()).apply()
        }
        return result
    }
}
