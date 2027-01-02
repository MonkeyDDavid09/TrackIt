package io.github.monkeyddavid09.trackit.data

import java.text.Normalizer

/**
 * Direct-page rating parsers (alpha10, live-tested 2027-01-02):
 *
 *  - Letterboxd: letterboxd.com/film/{slug}/ carries JSON-LD
 *    aggregateRating (e.g. Aakasamlo Oka Tara 3.47/5) and
 *    og:title "Aakasamlo Oka Tara (2026)".
 *  - Rotten Tomatoes: rottentomatoes.com/m/{snake_slug} embeds
 *    audienceScore.scorePercent (Aakasamlo 96%) and, when reviewed,
 *    criticsScore.scorePercent. When critics have no % the critics
 *    pill hides — a % is never computed from an average.
 *
 * Both validate og:title against the detail title/year before any
 * score is accepted (wrong-match guard, same rule as Streamx slugs).
 * Pure functions — unit-tested with sample page text.
 */

/** Title -> URL slug ("Aakasamlo Oka Tara" -> "aakasamlo-oka-tara",
 *  separator "_" for Rotten Tomatoes snake slugs). */
fun titleSlug(title: String, separator: String = "-"): String {
    val ascii = Normalizer.normalize(title, Normalizer.Form.NFD)
        .replace(Regex("\\p{Mn}+"), "")
    return ascii.lowercase()
        .replace("&", " and ")
        .replace("'", "")
        .replace(Regex("[^a-z0-9]+"), separator)
        .trim(separator.first())
}

/** Letterboxd slug candidates: Wikidata P6127 first (when known),
 *  then title, then title-year (Aavesham -> aavesham-2024). */
fun letterboxdSlugCandidates(item: MediaItem, wikidataSlug: String? = null): List<String> {
    val base = titleSlug(item.title)
    val out = mutableListOf<String>()
    wikidataSlug?.let { out.add(normalizeLbSlug(it)) }
    if (base.isNotBlank()) {
        out.add(base)
        item.year?.let { out.add("$base-$it") }
    }
    return out.filter { it.isNotBlank() }.distinct()
}

/** P6127 values arrive as "the-chaser", "film/the-chaser/" etc. */
fun normalizeLbSlug(raw: String): String =
    raw.trim().trim('/').removePrefix("film/").trim('/')

/** RT path candidates: Wikidata P1258 first (e.g. "m/the_chaser"),
 *  then m/{snake}, then m/{snake}_{year}. Shows use tv/. */
fun rtPathCandidates(item: MediaItem, wikidataPath: String? = null): List<String> {
    val kind = if (item.isShow) "tv" else "m"
    val base = titleSlug(item.title, "_")
    val out = mutableListOf<String>()
    wikidataPath?.let { out.add(it.trim().trim('/')) }
    if (base.isNotBlank()) {
        out.add("$kind/$base")
        item.year?.let { out.add("$kind/${base}_$it") }
    }
    return out.filter { it.isNotBlank() }.distinct()
}

/** og:title content, either attribute order, entities decoded. */
fun ogTitle(html: String): String? {
    val patterns = listOf(
        Regex(
            """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE,
        ),
        Regex(
            """<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:title["']""",
            RegexOption.IGNORE_CASE,
        ),
    )
    val raw = patterns.firstNotNullOfOrNull { it.find(html)?.groupValues?.get(1) }
        ?: return null
    return raw.replace("&amp;", "&").replace("&#x27;", "'")
        .replace("&quot;", "\"").trim()
}

/**
 * Validate an og:title against the item. Letterboxd form is exactly
 * "Title (Year)"; RT form is "Title | Rotten Tomatoes" (year optional).
 * A parenthesised year that disagrees always rejects.
 */
fun ogTitleMatches(item: MediaItem, og: String?, exactYear: Boolean): Boolean {
    if (og.isNullOrBlank()) return false
    var titlePart = og.substringBefore(" | ").trim()
    val yearMatch = Regex("""\((\d{4})\)\s*$""").find(titlePart)
    val ogYear = yearMatch?.groupValues?.get(1)?.toIntOrNull()
    if (yearMatch != null) titlePart = titlePart.removeRange(yearMatch.range).trim()
    if (RatingsFetcher.normTitle(titlePart) != RatingsFetcher.normTitle(item.title)) {
        return false
    }
    if (exactYear && item.year != null && ogYear != item.year) return false
    if (ogYear != null && item.year != null && ogYear != item.year) return false
    return true
}

/**
 * Letterboxd average from JSON-LD aggregateRating.ratingValue (/5).
 * Returns null unless og:title validates as "Title (Year)".
 */
fun parseLetterboxdRating(html: String, item: MediaItem): Double? {
    if (!ogTitleMatches(item, ogTitle(html), exactYear = true)) return null
    val idx = html.indexOf("aggregateRating")
    if (idx < 0) return null
    val window = html.substring(idx, minOf(html.length, idx + 400))
    val value = Regex(""""ratingValue"\s*:\s*"?([\d]+(?:\.[\d]+)?)""")
        .find(window)?.groupValues?.get(1)?.toDoubleOrNull() ?: return null
    return value.takeIf { it in 0.5..5.0 }
}

data class RtDirectScores(val criticsPercent: Int? = null, val audiencePercent: Int? = null)

/**
 * RT critics/audience % from the embedded score JSON. Each % is read
 * from its own score object window; a missing critics % stays null
 * (never derived from an average). og:title must validate.
 */
fun parseRtDirectScores(html: String, item: MediaItem): RtDirectScores? {
    if (!ogTitleMatches(item, ogTitle(html), exactYear = false)) return null
    fun scorePercent(key: String): Int? {
        val idx = html.indexOf("\"$key\"")
        if (idx < 0) return null
        val window = html.substring(idx, minOf(html.length, idx + 500))
        // Stop at the next score object so critics/audience can't bleed.
        val cut = listOf("\"criticsScore\"", "\"audienceScore\"")
            .map { window.indexOf(it, startIndex = key.length + 2) }
            .filter { it > 0 }.minOrNull() ?: window.length
        val scoped = window.substring(0, cut)
        return Regex(""""scorePercent"\s*:\s*"?(\d{1,3})""")
            .find(scoped)?.groupValues?.get(1)?.toIntOrNull()
            ?.takeIf { it in 0..100 }
    }
    val critics = scorePercent("criticsScore")
    val audience = scorePercent("audienceScore")
    if (critics == null && audience == null) return null
    return RtDirectScores(critics, audience)
}
