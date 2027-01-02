package io.github.monkeyddavid09.trackit.data

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import com.google.gson.JsonElement
import com.google.gson.JsonObject

@Stable
data class MediaItem(
    val type: String, // movie | show
    val traktId: Long,
    val slug: String = "",
    val imdb: String? = null,
    val tmdb: Long? = null,
    val title: String = "",
    val year: Int? = null,
    val overview: String = "",
    val rating: Double = 0.0,
    val votes: Int = 0,
    val commentCount: Int = 0,
    val runtime: Int = 0,
    val genres: List<String> = emptyList(),
    val network: String? = null,
    val status: String? = null,
    val certification: String? = null,
    val released: String? = null,
    val firstAired: String? = null,
    val airedEpisodes: Int = 0,
    val trailer: String? = null,
    val homepage: String? = null,
    val language: String? = null,
    val country: String? = null,
    var poster: String? = null,
    var fanart: String? = null,
    var thumb: String? = null,
    var logo: String? = null,
    var userRating: Int = 0,
    var watched: Boolean = false,
    var plays: Int = 0, var watchers: Int = 0,
    var lastWatchedAt: String? = null,
    var lastUpdatedAt: String? = null,
    var listedAt: String? = null,
    var favorite: Boolean = false,
    var droppedAt: String? = null,
    var watchedEps: Int = 0,
    var totalEps: Int = 0,
    var nextSeason: Int? = null,
    var nextEpisode: Int? = null,
    var nextTitle: String? = null,
    var nextAired: String? = null,
    var seasonProgress: Map<Int, Pair<Int, Int>> = emptyMap(),
    var completedEps: Set<String> = emptySet(), // "season:episode" from progress endpoint
    var progressLoaded: Boolean = false,
) {
    val key get() = "$type:$traktId"
    val isShow get() = type == "show"
}

@Stable
data class EpisodeItem(
    val season: Int, val number: Int, val title: String = "",
    val overview: String = "", val rating: Double = 0.0,
    val firstAired: String? = null, val runtime: Int = 0,
    val thumb: String? = null, var watched: Boolean = false,
    val traktId: Long = 0,
)

@Stable
data class SeasonItem(
    val number: Int, val title: String = "", val rating: Double = 0.0,
    val episodeCount: Int = 0, val airedEpisodes: Int = 0,
    val poster: String? = null, val overview: String = "",
    var episodes: List<EpisodeItem> = emptyList(),
)

@Immutable
data class PersonItem(val name: String, val role: String, val headshot: String? = null, val traktId: Long = 0)

@Stable
data class HistoryEntry(
    val watchedAt: String, val type: String, val traktId: Long,
    val title: String, val year: Int? = null, var poster: String? = null,
    var thumb: String? = null, val season: Int? = null, val episode: Int? = null,
    val episodeTitle: String? = null, val runtime: Int = 0,
    val genres: List<String> = emptyList(),
)

@Stable
data class CalendarEntry(
    val date: String, val type: String, val item: MediaItem,
    val season: Int? = null, val episode: Int? = null,
    val episodeTitle: String? = null, val firstAired: String? = null,
)

@Immutable
data class UserProfile(
    val username: String = "", val name: String = "", val avatar: String? = null,
    val joinedAt: String? = null, val location: String? = null,
    val about: String? = null, val vip: Boolean = false,
    val followers: Int = 0, val following: Int = 0, val friends: Int = 0,
)

@Stable
data class TraktList(
    val traktId: Long, val name: String, val description: String = "",
    val itemCount: Int = 0, val privacy: String = "",
    var items: List<MediaItem> = emptyList(),
)

fun JsonObject?.s(k: String): String? =
    this?.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asString }.getOrNull() }
fun JsonObject?.i(k: String): Int =
    this?.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asInt }.getOrNull() } ?: 0
fun JsonObject?.l(k: String): Long =
    this?.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asLong }.getOrNull() } ?: 0L
fun JsonObject?.d(k: String): Double =
    this?.get(k)?.takeIf { !it.isJsonNull }?.let { runCatching { it.asDouble }.getOrNull() } ?: 0.0
fun JsonObject?.o(k: String): JsonObject? =
    this?.get(k)?.takeIf { it.isJsonObject }?.asJsonObject
fun JsonObject?.b(k: String): Boolean =
    runCatching { this?.get(k)?.asBoolean ?: false }.getOrDefault(false)

fun JsonObject?.arr(k: String): List<JsonElement> =
    this?.get(k)?.takeIf { it.isJsonArray }?.asJsonArray?.toList() ?: emptyList()

fun imgUrl(raw: String?): String? {
    if (raw.isNullOrBlank()) return null
    return if (raw.startsWith("http")) raw else "https://$raw"
}

fun parseImages(obj: JsonObject?, kind: String): String? {
    val images = obj.o("images") ?: return null
    val list = images.arr(kind)
    return imgUrl(list.firstOrNull()?.takeIf { !it.isJsonNull }?.asString)
}

/**
 * First unwatched AIRED regular episode from per-season progress
 * (season -> completed to aired) and the completed set ("season:episode").
 * Specials (season 0) never block the next episode. Returns
 * (season, episode) or null when caught up / unknown.
 */
fun deriveNextEpisode(
    seasonProgress: Map<Int, Pair<Int, Int>>,
    completedEps: Set<String>,
): Pair<Int, Int>? {
    for ((sn, pair) in seasonProgress.toSortedMap()) {
        if (sn == 0) continue
        val aired = pair.second
        if (aired <= 0) continue
        for (en in 1..aired) {
            if ("$sn:$en" !in completedEps) return sn to en
        }
    }
    return null
}

fun parseMedia(type: String, obj: JsonObject): MediaItem {
    val ids = obj.o("ids")
    return MediaItem(
        type = type,
        traktId = ids.l("trakt"),
        slug = ids.s("slug") ?: "",
        imdb = ids.s("imdb"),
        tmdb = ids.l("tmdb").takeIf { it > 0 },
        title = obj.s("title") ?: "",
        year = obj.i("year").takeIf { it > 0 },
        overview = obj.s("overview") ?: "",
        rating = obj.d("rating"),
        votes = obj.i("votes"),
        commentCount = obj.i("comment_count"),
        runtime = obj.i("runtime"),
        genres = obj.arr("genres").mapNotNull { runCatching { it.asString }.getOrNull() },
        network = obj.s("network"),
        status = obj.s("status"),
        certification = obj.s("certification"),
        released = obj.s("released"),
        firstAired = obj.s("first_aired"),
        airedEpisodes = obj.i("aired_episodes"),
        trailer = obj.s("trailer"),
        homepage = obj.s("homepage"),
        language = obj.s("language"),
        country = obj.s("country"),
        poster = parseImages(obj, "poster"),
        fanart = parseImages(obj, "fanart"),
        thumb = parseImages(obj, "thumb"),
        logo = parseImages(obj, "logo"),
    )
}
