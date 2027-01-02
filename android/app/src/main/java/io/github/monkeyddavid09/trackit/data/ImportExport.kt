package io.github.monkeyddavid09.trackit.data

import com.google.gson.JsonObject
import com.google.gson.JsonParser

/**
 * Import/export in real interchange formats (alpha9 settings parity).
 * Parsers are pure functions (unit-tested): Letterboxd CSV, IMDb CSV,
 * TV Time / Simkl / Trakt / TrackIt JSON, and a generic CSV/JSON fallback
 * for "any file". Export: Letterboxd CSV, spreadsheet CSV, backup JSON.
 */
data class ImportEntry(
    val title: String,
    val year: Int? = null,
    val type: String = "movie", // movie | show
    val rating: Int = 0,        // 1-10, 0 = unrated
    val watched: Boolean = true,
    val watchlist: Boolean = false,
    val imdb: String? = null,
    val traktId: Long = 0,
    val watchedAt: String? = null,
)

object ImportExport {

    /** Minimal RFC-4180 CSV reader (quoted fields, embedded commas/newlines). */
    fun parseCsv(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        var field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                inQuotes && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    field.append('"'); i++
                }
                c == '"' -> inQuotes = !inQuotes
                !inQuotes && c == ',' -> { row.add(field.toString()); field = StringBuilder() }
                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row.add(field.toString()); field = StringBuilder()
                    if (row.any { it.isNotBlank() }) rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(c)
            }
            i++
        }
        row.add(field.toString())
        if (row.any { it.isNotBlank() }) rows.add(row)
        return rows
    }

    private fun csvEscape(v: String): String =
        if (v.any { it == ',' || it == '"' || it == '\n' }) "\"" + v.replace("\"", "\"\"") + "\"" else v

    /** Detect format and parse. Returns (format label, entries). */
    fun parseImport(text: String, fileName: String = ""): Pair<String, List<ImportEntry>> {
        val trimmed = text.trim()
        if (trimmed.startsWith("{") || trimmed.startsWith("[")) {
            return parseJsonImport(trimmed)
        }
        val rows = parseCsv(text)
        if (rows.size < 2) return "Unknown" to emptyList()
        val header = rows.first().map { it.trim().lowercase() }
        fun idx(vararg names: String): Int =
            header.indexOfFirst { h -> names.any { h == it } }
        val entries = mutableListOf<ImportEntry>()
        when {
            // Letterboxd watched/ratings/watchlist CSV:
            // Date,Name,Year,Letterboxd URI[,Rating,Watched Date]
            idx("name") >= 0 && header.any { it.contains("letterboxd") } -> {
                val nameI = idx("name"); val yearI = idx("year")
                val ratingI = idx("rating"); val watchedI = idx("watched date", "date")
                val isWatchlist = fileName.contains("watchlist", true)
                rows.drop(1).forEach { r ->
                    val title = r.getOrNull(nameI)?.trim().orEmpty()
                    if (title.isBlank()) return@forEach
                    val stars = r.getOrNull(ratingI)?.toDoubleOrNull() ?: 0.0
                    entries.add(ImportEntry(
                        title = title,
                        year = r.getOrNull(yearI)?.toIntOrNull(),
                        rating = if (stars > 0) (stars * 2).toInt().coerceIn(1, 10) else 0,
                        watched = !isWatchlist, watchlist = isWatchlist,
                        watchedAt = r.getOrNull(watchedI)?.trim()?.takeIf { it.isNotBlank() },
                    ))
                }
                return "Letterboxd CSV" to entries
            }
            // IMDb ratings/watchlist CSV: Const,Title,Year,...,Your Rating
            idx("const") >= 0 && idx("title") >= 0 -> {
                val titleI = idx("title"); val yearI = idx("year")
                val ratingI = idx("your rating"); val typeI = idx("title type")
                val dateI = idx("date rated", "created")
                val isWatchlist = ratingI < 0 || fileName.contains("watchlist", true)
                rows.drop(1).forEach { r ->
                    val title = r.getOrNull(titleI)?.trim().orEmpty()
                    if (title.isBlank()) return@forEach
                    val typeRaw = r.getOrNull(typeI)?.lowercase().orEmpty()
                    entries.add(ImportEntry(
                        title = title,
                        year = r.getOrNull(yearI)?.toIntOrNull(),
                        type = if ("tv" in typeRaw || "series" in typeRaw) "show" else "movie",
                        rating = r.getOrNull(ratingI)?.toIntOrNull()?.coerceIn(1, 10) ?: 0,
                        watched = !isWatchlist, watchlist = isWatchlist,
                        imdb = r.getOrNull(idx("const"))?.trim()?.takeIf { it.startsWith("tt") },
                        watchedAt = r.getOrNull(dateI)?.trim()?.takeIf { it.isNotBlank() },
                    ))
                }
                return "IMDb CSV" to entries
            }
            else -> {
                // Generic CSV: first title-like column wins.
                val titleI = idx("title", "name", "movie", "show").takeIf { it >= 0 } ?: 0
                val yearI = idx("year", "release year", "release_year")
                val ratingI = idx("rating", "your rating", "score")
                rows.drop(1).forEach { r ->
                    val title = r.getOrNull(titleI)?.trim().orEmpty()
                    if (title.isBlank()) return@forEach
                    val rawRating = r.getOrNull(ratingI)?.toDoubleOrNull() ?: 0.0
                    entries.add(ImportEntry(
                        title = title,
                        year = r.getOrNull(yearI)?.take(4)?.toIntOrNull(),
                        rating = when {
                            rawRating <= 0 -> 0
                            rawRating <= 5 -> (rawRating * 2).toInt().coerceIn(1, 10)
                            else -> rawRating.toInt().coerceIn(1, 10)
                        },
                    ))
                }
                return "CSV" to entries
            }
        }
    }

    private fun parseJsonImport(text: String): Pair<String, List<ImportEntry>> {
        val root = runCatching { JsonParser.parseString(text) }.getOrNull()
            ?: return "Unknown JSON" to emptyList()
        val entries = mutableListOf<ImportEntry>()
        fun addFrom(obj: JsonObject, typeHint: String?, watchlist: Boolean) {
            // Nested Trakt style: {movie:{title,year,ids}, rating, watched_at}
            val media = obj.o("movie") ?: obj.o("show")
            val type = when {
                obj.o("show") != null -> "show"
                obj.o("movie") != null -> "movie"
                else -> typeHint ?: obj.s("type") ?: "movie"
            }
            val src = media ?: obj
            val title = src.s("title") ?: src.s("name") ?: return
            if (title.isBlank()) return
            val ids = src.o("ids")
            entries.add(ImportEntry(
                title = title,
                year = src.i("year").takeIf { it > 0 },
                type = if (type == "show" || type == "series" || type == "tv") "show" else "movie",
                rating = (obj.i("rating").takeIf { it > 0 } ?: src.i("rating"))
                    .coerceIn(0, 10),
                watched = !watchlist,
                watchlist = watchlist,
                imdb = ids.s("imdb") ?: src.s("imdb") ?: src.s("imdb_id"),
                traktId = ids.l("trakt").takeIf { it > 0 } ?: src.l("trakt") ,
                watchedAt = obj.s("watched_at") ?: obj.s("last_watched_at"),
            ))
        }
        fun walkArray(arr: List<com.google.gson.JsonElement>, typeHint: String?, watchlist: Boolean) {
            arr.forEach { el -> (el as? JsonObject)?.let { addFrom(it, typeHint, watchlist) } }
        }
        when {
            root.isJsonArray -> {
                walkArray(root.asJsonArray.toList(), null, false)
                return "JSON" to entries
            }
            root.isJsonObject -> {
                val o = root.asJsonObject
                val isTrackIt = o.s("app") == "TrackIt"
                // TrackIt backup / Trakt export shapes
                walkArray(o.arr("watched_movies"), "movie", false)
                walkArray(o.arr("watched_shows"), "show", false)
                walkArray(o.arr("watchlist_movies"), "movie", true)
                walkArray(o.arr("watchlist_shows"), "show", true)
                walkArray(o.arr("movies"), "movie", false)
                walkArray(o.arr("shows"), "show", false)
                walkArray(o.arr("history"), null, false)
                walkArray(o.arr("ratings"), null, false)
                walkArray(o.arr("watchlist"), null, true)
                // TV Time export: {shows:[{name,...}], movies:[...]} covered
                // above; Simkl backup: {movies:[{movie:{...}}], tv:[...]}
                walkArray(o.arr("tv"), "show", false)
                walkArray(o.arr("anime"), "show", false)
                val label = when {
                    isTrackIt -> "TrackIt backup JSON"
                    o.has("tv") || o.has("anime") -> "Simkl JSON"
                    else -> "Trakt / TV Time JSON"
                }
                return label to entries.distinctBy { "${it.type}:${it.title.lowercase()}:${it.year}" }
            }
            else -> return "Unknown JSON" to emptyList()
        }
    }

    /** Letterboxd-importable CSV (Name,Year,Rating,WatchedDate). */
    fun letterboxdCsv(store: Store): String {
        val sb = StringBuilder("Name,Year,Rating,WatchedDate\n")
        store.watchedMovies.sortedBy { it.title.lowercase() }.forEach { m ->
            val rating = store.ratingOf(m)
            sb.append(csvEscape(m.title)).append(',')
                .append(m.year?.toString() ?: "").append(',')
                .append(if (rating > 0) String.format("%.1f", rating / 2.0) else "").append(',')
                .append(m.lastWatchedAt?.take(10) ?: "").append('\n')
        }
        return sb.toString()
    }

    /** Spreadsheet CSV of the whole library. */
    fun spreadsheetCsv(store: Store): String {
        val sb = StringBuilder(
            "Title,Year,Type,Status,Your Rating,Trakt Rating,Votes,Runtime (min),Genres,Plays,Last Watched,IMDb ID,Trakt ID\n"
        )
        fun row(m: MediaItem, status: String) {
            sb.append(csvEscape(m.title)).append(',')
                .append(m.year?.toString() ?: "").append(',')
                .append(m.type).append(',').append(status).append(',')
                .append(store.ratingOf(m).takeIf { it > 0 }?.toString() ?: "").append(',')
                .append(String.format("%.1f", m.rating)).append(',')
                .append(m.votes).append(',').append(m.runtime).append(',')
                .append(csvEscape(m.genres.joinToString("; "))).append(',')
                .append(m.plays).append(',')
                .append(m.lastWatchedAt?.take(10) ?: "").append(',')
                .append(m.imdb ?: "").append(',').append(m.traktId).append('\n')
        }
        store.watchedMovies.forEach { row(it, "Watched") }
        store.watchedShows.forEach { row(it, "Watched") }
        store.watchlistMovies.forEach { row(it, "Watchlist") }
        store.watchlistShows.forEach { row(it, "Watchlist") }
        store.droppedMovies.forEach { row(it, "Dropped") }
        store.droppedShows.forEach { row(it, "Dropped") }
        return sb.toString()
    }
}
