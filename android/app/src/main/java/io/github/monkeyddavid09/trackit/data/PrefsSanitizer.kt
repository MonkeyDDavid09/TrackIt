package io.github.monkeyddavid09.trackit.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri

/**
 * Defensive startup sanitizer (alpha10 launch-crash fix).
 *
 * Root cause of the alpha9 crash loop: the key "notif_watchlist" was used
 * BOTH as the Boolean "Watchlist not started" toggle AND as the String
 * snapshot of stale watchlist titles written by Store.persistSnapshots()
 * after every sync. The snapshot overwrote the toggle, so the next cold
 * start crashed in getBoolean() with a ClassCastException — forever.
 * AMOLED theme and Liquid Glass were innocent (plain string/boolean).
 *
 * Alpha10 renames the keys (toggle: notif_watchlist_enabled, snapshot:
 * notif_watchlist_titles) and runs this sanitizer BEFORE any typed pref
 * read — MainActivity, Store init, both workers and the widget — so a
 * broken alpha9 install recovers on update with no data loss.
 *
 * Rules: type-check every known key (wrong type -> drop that key only,
 * the typed default then applies), allowlist choice strings, orders are
 * filtered + de-duplicated + missing entries appended, content_hidden
 * always leaves at least one of Movies/Shows visible, widget_opacity is
 * finite and coerced, backup_folder must parse as a content:// URI.
 * Unknown keys are left untouched. Prefs are NEVER cleared and tokens
 * (separate secure prefs) are never touched.
 */
object PrefsSanitizer {

    /** Default orders — single source of truth for Store + sanitizer. */
    val ORDER_DEFAULTS: Map<String, List<String>> = mapOf(
        "order_content" to listOf("Movies", "Shows", "Lists"),
        "order_actions" to listOf("Rate", "Lists", "Comments", "More"),
        "order_progress_tabs" to listOf("Watching", "Watchlist", "Watched", "Calendar", "Dropped"),
        "order_profile" to listOf(
            "Statistics", "Ratings", "Watch History", "Watched", "Watchlist", "Favourites",
        ),
        "order_ratings" to listOf(
            "Trakt", "IMDb", "Letterboxd", "Metacritic", "Rotten Tomatoes",
            "RT Audience", "AniList", "TVmaze", "You",
        ),
        // Alpha11: "In lists" removed entirely (saved orders drop it via
        // the filter below); availability near the top like Cinopsys,
        // box office + franchise lower.
        "order_detail" to listOf(
            "Where to watch", "Community ratings", "Cast & Crew", "Seasons",
            "Release Dates", "Box office", "Franchise",
            "More like this", "Videos", "Images",
        ),
    )

    private val BOOLEAN_KEYS = setOf(
        "show_specials", "hide_caught_up", "notifications", "crash_reports",
        "use24h", "liquid_glass", "bg_gradients", "haptics", "badge_rating",
        "badge_check", "badge_bookmark", "badge_heart", "ignore_articles",
        "confirm_deletions", "instant_sync", "sync_deletions", "auto_backup",
        "use_trakt_metadata", "btn_stremio", "btn_nuvio", "btn_plex",
        "inapp_trailer", "notif_episodes", "notif_movies", "notif_onhold",
        "notif_watchlist_enabled", "notif_availability", "notif_followed",
        "notif_nowplaying", "analytics",
    )

    private val INT_KEYS = setOf(
        "lg_episodes", "lg_history", "widget_inprogress_count",
    )

    private val LONG_KEYS = setOf(
        "lg_show_min", "lg_movie_min", "last_sync_at", "last_backup_at",
        "last_write_at",
    )

    /** Choice strings: key -> (allowed values, default). */
    private val CHOICE_KEYS: Map<String, Pair<Set<String>, String>> = mapOf(
        "theme" to (setOf("Light", "Dark", "AMOLED", "System") to "Dark"),
        "accent" to (setOf(
            "Blue", "Purple", "Pink", "Green", "Orange", "Red", "Teal",
            "Trakt", "IMDb", "Moctale", "Wallpaper",
        ) to "Blue"),
        "seasonal_theme" to (
            setOf("Off", "Auto", "Diwali", "Christmas", "Halloween", "Spring") to "Off"
            ),
        // Icon variants removed in alpha10 (they broke launch on Realme):
        // any saved variant falls back to Default.
        "app_icon" to (setOf("Default") to "Default"),
        "default_tab" to (setOf("home", "library", "search", "profile") to "library"),
        "default_category" to (setOf("Movies", "Shows") to "Shows"),
        "language" to (setOf(
            "English", "Hindi", "Tamil", "Telugu", "Malayalam", "Kannada",
            "Bengali", "Marathi",
        ) to "English"),
        "region" to (setOf(
            "India", "United States", "United Kingdom", "Canada",
            "Australia", "UAE", "Singapore",
        ) to "India"),
        "anime_title_lang" to (setOf("English", "Romaji", "Native") to "English"),
        "track_progress_as" to (setOf("Episodes", "Percentage") to "Episodes"),
        "backup_freq" to (setOf("Daily", "Weekly", "Monthly") to "Weekly"),
        "notify_time" to (
            setOf("8:00 AM", "9:00 AM", "12:00 PM", "6:00 PM", "9:00 PM") to "9:00 AM"
            ),
        "watching_sort" to (
            setOf(
                "RECENTLY_AIRED", "LAST_WATCHED", "TITLE",
                "MOST_REMAINING", "PROGRESS",
            ) to "RECENTLY_AIRED"
            ),
    )

    /** Free-form string keys (snapshots/maps): wrong type -> drop. */
    private val STRING_KEYS = setOf(
        "dropped_keys", "poster_map", "progress_map", "notif_calendar",
        "notif_inprogress", "notif_watchlist_titles", "widget_upnext",
        "backup_snapshot", "content_hidden",
    )

    /**
     * Pure sanitization over a raw pref map. Returns the cleaned map;
     * keys absent from the result must be removed from prefs. Unknown
     * keys pass through untouched. Unit-tested with poisoned matrices.
     */
    fun sanitizeMap(raw: Map<String, Any?>): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        // Unknown keys first (untouched), known keys rewritten below.
        for ((k, v) in raw) {
            if (k !in BOOLEAN_KEYS && k !in INT_KEYS && k !in LONG_KEYS &&
                k !in CHOICE_KEYS && k !in STRING_KEYS && k !in ORDER_DEFAULTS &&
                k != "widget_opacity" && k != "backup_folder" &&
                k != "notif_watchlist" && !k.startsWith("notif_sent_")
            ) {
                out[k] = v
            }
        }

        // --- alpha9 crash-key migration ---
        // String under the old shared key = stale-titles snapshot.
        // Boolean under it = the toggle. Either way the old key goes.
        when (val old = raw["notif_watchlist"]) {
            is String -> {
                if (raw["notif_watchlist_titles"] !is String) {
                    out["notif_watchlist_titles"] = old
                }
            }
            is Boolean -> {
                if (raw["notif_watchlist_enabled"] !is Boolean) {
                    out["notif_watchlist_enabled"] = old
                }
            }
            else -> Unit // wrong/absent type: drop
        }

        for (k in BOOLEAN_KEYS) {
            val v = raw[k]
            if (v is Boolean && k !in out) out[k] = v
            // wrong type -> dropped; typed default applies
        }
        for (k in INT_KEYS) {
            val v = raw[k]
            if (v is Int) out[k] = v.coerceAtLeast(0)
        }
        for (k in LONG_KEYS) {
            val v = raw[k]
            if (v is Long) out[k] = v.coerceAtLeast(0L)
            else if (v is Int) out[k] = v.toLong().coerceAtLeast(0L)
        }
        for ((k, spec) in CHOICE_KEYS) {
            val (allowed, default) = spec
            val v = raw[k]
            out[k] = if (v is String && v in allowed) v else default
        }
        for (k in STRING_KEYS) {
            val v = raw[k]
            if (v is String && k !in out) out[k] = v
        }
        // Worker once-per-day stamps: strings only.
        for ((k, v) in raw) {
            if (k.startsWith("notif_sent_") && v is String) out[k] = v
        }

        // Orders: filter to known, distinct, append missing defaults.
        for ((k, default) in ORDER_DEFAULTS) {
            val v = raw[k]
            val saved = if (v is String) {
                v.split(",").map { it.trim() }.filter { it.isNotBlank() }
            } else {
                emptyList()
            }
            out[k] = cleanOrder(saved, default).joinToString(",")
        }

        // content_hidden: known types only, and at least one of
        // Movies/Shows must stay visible.
        run {
            val v = raw["content_hidden"]
            val hidden = if (v is String) {
                v.split(",").map { it.trim() }
                    .filter { it in ORDER_DEFAULTS.getValue("order_content") }
                    .distinct().toMutableSet()
            } else {
                mutableSetOf()
            }
            if ("Movies" in hidden && "Shows" in hidden) {
                // Unhide whichever comes first in the content order.
                val order = (out["order_content"] as String).split(",")
                val first = order.firstOrNull { it == "Movies" || it == "Shows" }
                    ?: "Shows"
                hidden.remove(first)
            }
            out["content_hidden"] = hidden.joinToString(",")
        }

        // Widget opacity: finite + coerced into the slider range.
        run {
            val v = raw["widget_opacity"]
            val f = when (v) {
                is Float -> v
                is Int -> v.toFloat()
                is Long -> v.toFloat()
                else -> null
            }
            out["widget_opacity"] =
                if (f != null && f.isFinite()) f.coerceIn(0.1f, 1f) else 0.92f
        }

        // Backup folder: only a parseable content:// tree URI survives.
        run {
            val v = raw["backup_folder"]
            if (v is String && isContentUri(v)) out["backup_folder"] = v
            // else dropped (no folder chosen) — never crash on parse
        }

        return out
    }

    /**
     * Repair a saved order: drop unknown entries (e.g. alpha11's removed
     * "In lists"), de-duplicate, and insert missing defaults at their
     * default-relative position — a newly added section lands where it
     * belongs, not dumped at the end of an old saved order.
     */
    fun cleanOrder(saved: List<String>, default: List<String>): List<String> {
        val cleaned = saved.filter { it in default }.distinct().toMutableList()
        for ((index, name) in default.withIndex()) {
            if (name in cleaned) continue
            // Insert after the nearest preceding default already present.
            var insertAt = 0
            for (prev in default.subList(0, index)) {
                val at = cleaned.indexOf(prev)
                if (at >= insertAt) insertAt = at + 1
            }
            cleaned.add(insertAt, name)
        }
        return cleaned
    }

    // Pure check (no android.net.Uri) so poisoned-matrix logic tests run
    // on the JVM: scheme content, non-blank authority, no whitespace.
    // Uri.parse at use sites is additionally runCatching-guarded.
    private fun isContentUri(raw: String): Boolean {
        if (raw.any { it.isWhitespace() }) return false
        val rest = raw.removePrefix("content://")
        if (rest == raw) return false
        val authority = rest.substringBefore('/').substringBefore('?')
        return authority.isNotBlank() && runCatching {
            Uri.parse(raw).scheme == "content"
        }.getOrDefault(true)
    }

    /** Sanitize trackit_prefs in place. Safe to call repeatedly. */
    fun sanitize(prefs: SharedPreferences) {
        runCatching {
            val raw: Map<String, Any?> = prefs.all
            val clean = sanitizeMap(raw)
            val editor = prefs.edit()
            var changed = false
            for (k in raw.keys) {
                if (k !in clean) {
                    editor.remove(k); changed = true
                }
            }
            for ((k, v) in clean) {
                if (raw[k] != v) {
                    changed = true
                    when (v) {
                        is Boolean -> editor.putBoolean(k, v)
                        is String -> editor.putString(k, v)
                        is Int -> editor.putInt(k, v)
                        is Long -> editor.putLong(k, v)
                        is Float -> editor.putFloat(k, v)
                        null -> editor.remove(k)
                        else -> Unit // unknown type: leave as-is
                    }
                }
            }
            // commit(), not apply(): the fix must be durable before any
            // other process (worker/widget) reads prefs after a crash.
            if (changed) editor.commit()
        }
    }

    /**
     * Entry point for MainActivity / Store / workers / widget. Also
     * drops non-String entries from the string-only cache prefs files
     * so their getString() calls can never ClassCast either. Secure
     * token prefs are deliberately not touched.
     */
    fun sanitize(context: Context) {
        val app = context.applicationContext
        sanitize(app.getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE))
        for (name in listOf(
            "trackit_ratings", "trackit_moctale", "trackit_metadata",
            "trackit_availability", "trackit_boxoffice", "trackit_franchise",
        )) {
            runCatching {
                val p = app.getSharedPreferences(name, Context.MODE_PRIVATE)
                val bad = p.all.filterValues { it !is String }.keys
                if (bad.isNotEmpty()) {
                    val e = p.edit()
                    bad.forEach { e.remove(it) }
                    e.commit()
                }
            }
        }
    }
}
