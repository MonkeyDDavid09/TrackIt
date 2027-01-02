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
 * Anime filler info (alpha13): Canon / Filler / Mixed / Recap badges.
 * Sources (keyless, one per show, labelled, never merged):
 * AnimeFillerList show pages first (4-way Manga/Anime Canon, Mixed,
 * Filler; recaps folded into Filler there), Jikan/MyAnimeList as
 * fallback (filler + recap booleans). Cached 30 days. Unknown
 * title/episode = no badge, never guessed.
 * Badge only — Rohit skips filler but marks it watched; nothing is
 * auto-skipped or deleted.
 */
enum class FillerType(val label: String) {
    CANON("Canon"), FILLER("Filler"), MIXED("Mixed"), RECAP("Recap"),
}

data class FillerInfo(
    val byAbsoluteEpisode: Map<Int, FillerType> = emptyMap(),
    val source: String = "AnimeFillerList",
    val url: String? = null,
) {
    val isEmpty get() = byAbsoluteEpisode.isEmpty()
    val total get() = byAbsoluteEpisode.size
    val fillerCount get() = byAbsoluteEpisode.values.count { it == FillerType.FILLER }
    val fillerPercent: Int
        get() = if (total == 0) 0 else (fillerCount * 100 + total / 2) / total
    fun typeFor(absoluteEpisode: Int): FillerType? = byAbsoluteEpisode[absoluteEpisode]
}

/** Parse "1-3, 5, 7-9" style ranges into episode numbers. */
fun parseEpisodeRanges(text: String): Set<Int> {
    val out = mutableSetOf<Int>()
    Regex("""(\d+)\s*[-–]\s*(\d+)|(\d+)""").findAll(text).forEach { match ->
        val (from, to, single) = match.destructured
        when {
            single.isNotEmpty() -> single.toIntOrNull()?.let { out += it }
            from.isNotEmpty() && to.isNotEmpty() -> {
                val a = from.toInt(); val b = to.toInt()
                if (b >= a && b - a < 5000) out += a..b
            }
        }
    }
    return out
}

/**
 * Parse an AnimeFillerList page (HTML or plain text). The site lists
 * sections like "Canon Episodes: 1-16, 18-..." / "Filler Episodes: ..."
 * / "Mixed Canon/Filler Episodes: ..." / "Recap Episodes: ...".
 * Returns empty when the shape isn't recognised — honest unknown.
 */
fun parseAnimeFillerList(html: String): Map<Int, FillerType> {
    val text = html
        .replace(Regex("(?is)<script.*?</script>"), " ")
        .replace(Regex("(?is)<style.*?</style>"), " ")
        .replace(Regex("(?s)<[^>]+>"), " ")
        .replace("&nbsp;", " ").replace("&amp;", "&")
        .replace(Regex("\\s+"), " ")
    val sections = listOf(
        FillerType.MIXED to listOf("Mixed Canon/Filler Episodes", "Mixed Episodes"),
        FillerType.CANON to listOf(
            "Manga Canon Episodes", "Anime Canon Episodes", "Canon Episodes",
        ),
        FillerType.FILLER to listOf("Filler Episodes"),
        FillerType.RECAP to listOf("Recap Episodes"),
    )
    val out = mutableMapOf<Int, FillerType>()
    for ((type, labels) in sections) {
        for (label in labels) {
            // Alpha14: anchor labels — plain indexOf("Filler Episodes")
            // matches inside "Mixed Canon/Filler Episodes", so pure
            // filler (Naruto 143-219) was never parsed.
            val idx = Regex(
                "(?<![\\w/])" + Regex.escape(label) + "\\s*:",
                RegexOption.IGNORE_CASE,
            ).find(text)?.range?.first ?: -1
            if (idx < 0) continue
            val rest = text.substring(idx + label.length).removePrefix(":")
            // Ranges run until the next section label or a sentence end
            // that isn't part of the range list.
            val cut = listOf(
                "Canon Episodes", "Filler Episodes", "Mixed Canon",
                "Recap Episodes", "Quick List", "Filler List",
            ).map { rest.indexOf(it, ignoreCase = true) }
                .filter { it > 0 }.minOrNull() ?: minOf(rest.length, 4000)
            // Leading range list only: "Anime Canon" is the last
            // section and its chunk otherwise swallows "Jump to:
            // 1 2 3 ..." + episode table = every ep as Canon,
            // blocking filler (Shippuden/One Piece 0% bug).
            val chunk = Regex("^\\s*:?\\s*([0-9][0-9,\\s\\-–]*)")
                .find(rest)?.groupValues?.get(1)
                ?: rest.substring(0, cut)
            parseEpisodeRanges(chunk).forEach { ep ->
                // Precedence Canon < Mixed < Filler/Recap.
                val existing = out[ep]
                if (existing == null || existing == FillerType.CANON ||
                    type == FillerType.FILLER || type == FillerType.RECAP
                ) out[ep] = type
            }
            if (type != FillerType.CANON) break
        }
    }
    // Episode table rows are the reliable structure on every AFL
    // page (Quick List lines are missing on some): "# Title Type
    // YYYY-MM-DD" with Type Manga Canon / Anime Canon / Mixed
    // Canon/Filler / Filler. Parse when Quick List gave little.
    if (out.size < 5) {
        val rowRe = Regex(
            """(\d{1,4})\s+.{1,120}?\s+""" +
                """(Manga Canon|Anime Canon|Mixed Canon/Filler|Filler)""" +
                """\s+\d{4}-\d{2}-\d{2}"""
        )
        rowRe.findAll(text).forEach { match ->
            val ep = match.groupValues[1].toIntOrNull() ?: return@forEach
            val type = when (match.groupValues[2]) {
                "Filler" -> FillerType.FILLER
                "Mixed Canon/Filler" -> FillerType.MIXED
                else -> FillerType.CANON
            }
            if (ep in 1..5000) out[ep] = type
        }
    }
    // Sanity: a real filler page covers a contiguous run from ep 1.
    if (out.isEmpty() || 1 !in out) return emptyMap()
    return out
}

fun animeFillerSlug(title: String): String {
    // AFL slug quirks verified live: stopwords sometimes dropped.
    when (title.trim().lowercase()) {
        "attack on titan" -> return "attack-titan"
        "boruto: naruto next generations", "boruto" -> return "boruto-naruto-next-generations"
        "naruto shippuden", "naruto: shippuden" -> return "naruto-shippuden"
    }
    return title.lowercase()
        .replace("&", "and")
        .replace(Regex("[^a-z0-9]+"), "-")
        .trim('-')
}

object FillerFetcher {
    private const val CACHE_MS = 30L * 24 * 60 * 60 * 1000
    private val http = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    suspend fun fetch(context: Context, item: MediaItem): FillerInfo? {
        if (!item.isShow) return null
        return guardedSection(context, "filler") { fetchInternal(context, item) }
    }

    private suspend fun fetchInternal(context: Context, item: MediaItem): FillerInfo? {
        val slug = animeFillerSlug(item.title)
        if (slug.isBlank()) return null
        // Bundled snapshot for big anime: instant, offline, exact.
        bundledFiller(slug)?.let { return it }
        if (slug == "boruto-naruto-next-generations") {
            bundledFiller("boruto")?.let { return it }
        }
        // Alpha21 bundled AnimeFillerList snapshot (40 anime in
        // assets/seed/filler.json): instant + offline, live fetch
        // still covers everything else.
        Seed.ensureLoaded(context)
        Seed.fillerFor(slug)?.let { return it }
        val prefs = context.getSharedPreferences("trackit_filler", Context.MODE_PRIVATE)
        runCatching { prefs.getString("$slug:v2", null) }.getOrNull()?.let { raw ->
            val o = runCatching { JsonParser.parseString(raw).asJsonObject }.getOrNull()
            if (o != null && System.currentTimeMillis() - o.l("ts") < CACHE_MS) {
                val map = o.o("eps")?.entrySet()?.mapNotNull { (k, v) ->
                    val ep = k.toIntOrNull() ?: return@mapNotNull null
                    val type = runCatching {
                        FillerType.valueOf(v.asString)
                    }.getOrNull() ?: return@mapNotNull null
                    ep to type
                }?.toMap() ?: emptyMap()
                return FillerInfo(map, source = o.s("source") ?: "AnimeFillerList", url = o.s("url"))
                    .takeIf { !it.isEmpty }
            }
        }
        val url = "https://www.animefillerlist.com/shows/$slug"
        val html = withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url)
                    .header(
                        "User-Agent",
                        "Mozilla/5.0 (Linux; Android 14; Pixel 8) " +
                            "AppleWebKit/537.36 (KHTML, like Gecko) " +
                            "Chrome/126.0 Mobile Safari/537.36",
                    )
                    .build()
                http.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) null else resp.body?.string()
                }
            }.getOrNull()
        }
        val map = html?.let { parseAnimeFillerList(it) } ?: emptyMap()
        if (map.isEmpty()) return fetchJikan(context, item)
        // Title sanity: page must mention the show title.
        val titleWords = item.title.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ").split(" ")
            .filter { it.length > 2 }
        val lower = html!!.lowercase()
        if (titleWords.isNotEmpty() && titleWords.none { it in lower }) return null
        runCatching {
            val o = JsonObject().apply {
                addProperty("ts", System.currentTimeMillis())
                addProperty("url", url)
                add("eps", JsonObject().apply {
                    map.forEach { (ep, type) -> addProperty(ep.toString(), type.name) }
                })
            }
            prefs.edit().putString("$slug:v2", o.toString()).apply()
        }
        return FillerInfo(map, url = url)
    }
    /**
     * Jikan (MyAnimeList, keyless) fallback: search by title, require
     * a clear title+year match, page episodes (100/page), map
     * filler/recap booleans; unflagged = Canon. Rate limit 3/sec —
     * calls are serial with gaps. Source labelled MyAnimeList.
     */
    private suspend fun fetchJikan(context: Context, item: MediaItem): FillerInfo? {
        fun norm(t: String) = t.lowercase()
            .replace(Regex("[^a-z0-9]+"), " ").trim()
        val query = java.net.URLEncoder.encode(item.title, "UTF-8")
        val search = getJson(
            "https://api.jikan.moe/v4/anime?q=$query&limit=10&type=tv"
        ) ?: return null
        val candidates = search.arr("data").mapNotNull { it.asJsonObject }
        val match = candidates.firstOrNull { c ->
            val titles = listOfNotNull(
                c.s("title"), c.s("title_english"),
            ) + c.arr("title_synonyms").mapNotNull {
                runCatching { it.asString }.getOrNull()
            }
            val yearOk = item.year == null || c.i("year") == 0 ||
                kotlin.math.abs(c.i("year") - (item.year ?: 0)) <= 1
            yearOk && titles.any { norm(it) == norm(item.title) }
        } ?: return null
        val malId = match.i("mal_id").takeIf { it > 0 } ?: return null
        val out = mutableMapOf<Int, FillerType>()
        var page = 1
        while (page <= 20) {
            val eps = getJson(
                "https://api.jikan.moe/v4/anime/$malId/episodes?page=$page"
            ) ?: break
            eps.arr("data").forEach { el ->
                val e = el.asJsonObject
                val num = e.i("mal_id")
                if (num > 0) out[num] = when {
                    e.b("recap") -> FillerType.RECAP
                    e.b("filler") -> FillerType.FILLER
                    else -> FillerType.CANON
                }
            }
            val hasNext = eps.o("pagination").b("has_next_page")
            if (!hasNext) break
            page++
            kotlinx.coroutines.delay(400)
        }
        if (out.isEmpty() || 1 !in out) return null
        val url = "https://myanimelist.net/anime/$malId"
        val prefs = context.getSharedPreferences(
            "trackit_filler", Context.MODE_PRIVATE,
        )
        runCatching {
            val o = JsonObject().apply {
                addProperty("ts", System.currentTimeMillis())
                addProperty("url", url)
                addProperty("source", "MyAnimeList")
                add("eps", JsonObject().apply {
                    out.forEach { (ep, type) ->
                        addProperty(ep.toString(), type.name)
                    }
                })
            }
            prefs.edit().putString(animeFillerSlug(item.title) + ":v2", o.toString())
                .apply()
        }
        return FillerInfo(out, source = "MyAnimeList", url = url)
    }

    // Jikan hangs ~20s then empty-replies (live-verified); cap it
    // at 5s so it can never stall the filler section.
    private val jikanHttp = OkHttpClient.Builder().dispatcher(okhttp3.Dispatcher().apply { maxRequests = 24; maxRequestsPerHost = 6 })
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(5, TimeUnit.SECONDS)
        .build()

    private suspend fun getJson(url: String): JsonObject? =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = Request.Builder().url(url)
                    .header("User-Agent", "trackit/2.0")
                    .build()
                jikanHttp.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) null
                    else resp.body?.string()?.let {
                        JsonParser.parseString(it).asJsonObject
                    }
                }
            }.getOrNull()
        }

}

/**
 * Absolute episode number from Trakt season/episode using per-season
 * episode counts (specials excluded). Anime filler lists use absolute
 * numbering; Trakt splits some anime into seasons.
 */
fun absoluteEpisode(
    season: Int, episode: Int, seasonEpisodeCounts: Map<Int, Int>,
): Int {
    if (season <= 1) return episode
    var offset = 0
    for (s in 1 until season) offset += seasonEpisodeCounts[s] ?: 0
    return offset + episode
}
