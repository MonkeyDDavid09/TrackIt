package io.github.monkeyddavid09.trackit.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter

class Store(context: Context) {
    val secure = SecureStore(context)
    val trakt = TraktClient(secure)
    private val db = TrackItDb.get(context)
    private val prefs = context.getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
    val scope = CoroutineScope(Dispatchers.Main)

    var loggedIn by mutableStateOf(trakt.isLoggedIn)
    var loading by mutableStateOf(false)
    var loaded by mutableStateOf(false)
    var syncStatus by mutableStateOf<String?>(null)
    var imagesVersion by mutableStateOf(0)
    var error by mutableStateOf<String?>(null)
    var profile by mutableStateOf<UserProfile?>(null)

    val watchedMovies = mutableStateListOf<MediaItem>()
    val watchedShows = mutableStateListOf<MediaItem>()
    val watchlistMovies = mutableStateListOf<MediaItem>()
    val watchlistShows = mutableStateListOf<MediaItem>()
    val droppedShows = mutableStateListOf<MediaItem>()
    val droppedMovies = mutableStateListOf<MediaItem>()
    val favoriteMovies = mutableStateListOf<MediaItem>()
    val favoriteShows = mutableStateListOf<MediaItem>()
    val history = mutableStateListOf<HistoryEntry>()
    val calendarShows = mutableStateListOf<CalendarEntry>()
    val calendarMovies = mutableStateListOf<CalendarEntry>()
    val lists = mutableStateListOf<TraktList>()
    val trendingMovies = mutableStateListOf<MediaItem>()
    val trendingShows = mutableStateListOf<MediaItem>()

    private val ratings = mutableMapOf<String, Int>()
    val ratingsCount: Int get() = ratings.size
    var ratingsVersion by mutableStateOf(0)
    var progressVersion by mutableStateOf(0)
    // Last-good totals persisted across launches: never paint zeros while a
    // sync is incomplete or a fetch failed (alpha4 regression).
    var historyLoaded by mutableStateOf(false)
    var lastEpisodes by mutableStateOf(prefs.getInt("lg_episodes", 0))
    var lastShowMinutes by mutableStateOf(prefs.getLong("lg_show_min", 0))
    var lastMovieMinutes by mutableStateOf(prefs.getLong("lg_movie_min", 0))
    var lastHistoryCount by mutableStateOf(prefs.getInt("lg_history", 0))
    /** True while a background/pull refresh runs (UI already painted). */
    val refreshing: Boolean get() = loading && loaded
    var lastSyncAt by mutableStateOf(prefs.getLong("last_sync_at", 0L))
    private var coreNetworkUsed = false
    var watchingSort by mutableStateOf(
        runCatching { WatchingSort.valueOf(prefs.getString("watching_sort", "") ?: "") }
            .getOrDefault(WatchingSort.RECENTLY_AIRED)
    )
    var droppedKeys by mutableStateOf(
        (prefs.getString("dropped_keys", "") ?: "").split(",").filter { it.isNotBlank() }.toSet()
    )

    // settings (persisted)
    var defaultTab by mutableStateOf(prefs.getString("default_tab", "library") ?: "library")
    var showSpecials by mutableStateOf(prefs.getBoolean("show_specials", true))
    var hideCaughtUp by mutableStateOf(prefs.getBoolean("hide_caught_up", false))
    var accentName by mutableStateOf(prefs.getString("accent", "Blue") ?: "Blue")
    var notifications by mutableStateOf(prefs.getBoolean("notifications", false))
    var crashReports by mutableStateOf(prefs.getBoolean("crash_reports", false))
    var use24h by mutableStateOf(prefs.getBoolean("use24h", false))

    fun savePref(key: String, value: Any) {
        val e = prefs.edit()
        when (value) {
            is Boolean -> e.putBoolean(key, value)
            is String -> e.putString(key, value)
        }
        e.apply()
    }

    fun ratingOf(item: MediaItem): Int = ratings[item.key] ?: item.userRating

    /** Persisted + live dropped keys: a failed dropped fetch must never
     *  resurrect dropped shows in Home/Watching (alpha6). */
    val droppedKeySet: Set<String>
        get() = droppedKeys + droppedShows.map { it.key } + droppedMovies.map { it.key }

    fun isDropped(item: MediaItem): Boolean = item.key in droppedKeySet

    /**
     * The one in-progress definition used by Home Up Next AND Library
     * Watching: started, not dropped, and aired unwatched episodes remain.
     * Caught-up shows (watched == aired, e.g. 60/60) are excluded — they
     * belong in Calendar, not Watching. A future next-episode air date also
     * means nothing aired is left to watch.
     */
    fun inProgressShows(sort: WatchingSort = watchingSort): List<MediaItem> {
        val dropped = droppedKeySet
        val now = java.time.OffsetDateTime.now()
        val behind = watchedShows.filter { show ->
            // Started (plays or exact progress), not dropped, aired
            // unwatched episodes remain. A future next-episode date only
            // excludes the show when nothing aired is left (caught up);
            // if counts say behind, it stays even if Trakt's next_episode
            // points at an unaired premiere (skipped aired episodes).
            show.key !in dropped && (show.watchedEps > 0 || show.plays > 0) &&
                show.totalEps > 0 && show.watchedEps < show.totalEps &&
                show.watchedEps > 0
        }
        return when (sort) {
            WatchingSort.RECENTLY_AIRED -> behind.sortedWith(
                compareByDescending<MediaItem> { it.nextAired ?: "" }
                    .thenByDescending { it.lastWatchedAt ?: "" })
            WatchingSort.LAST_WATCHED -> behind.sortedByDescending { it.lastWatchedAt ?: "" }
            WatchingSort.TITLE -> behind.sortedBy { it.title.lowercase() }
            WatchingSort.MOST_REMAINING -> behind.sortedByDescending {
                it.totalEps - it.watchedEps
            }
            WatchingSort.PROGRESS -> behind.sortedByDescending {
                if (it.totalEps > 0) it.watchedEps.toFloat() / it.totalEps else 0f
            }
        }
    }

    fun updateWatchingSort(sort: WatchingSort) {
        watchingSort = sort
        prefs.edit().putString("watching_sort", sort.name).apply()
    }

    private fun applyRating(item: MediaItem): MediaItem {
        item.userRating = ratings[item.key] ?: 0
        return item
    }

    fun findItem(type: String, id: Long): MediaItem? {
        val all = watchedMovies + watchedShows + watchlistMovies + watchlistShows +
            favoriteMovies + favoriteShows + droppedMovies + droppedShows +
            trendingMovies + trendingShows
        return all.firstOrNull { it.type == type && it.traktId == id }
    }

    // ---------- device-code login ----------
    var deviceUserCode by mutableStateOf<String?>(null)
    var deviceUrl by mutableStateOf("https://trakt.tv/activate")
    var loginBusy by mutableStateOf(false)
    var loginError by mutableStateOf<String?>(null)
    private var deviceCode: String? = null
    private var pollInterval = 5

    fun startDeviceLogin() {
        if (loginBusy) return
        loginBusy = true; loginError = null
        scope.launch {
            val body = JsonObject().apply { addProperty("client_id", TraktConfig.CLIENT_ID) }
            val res = trakt.request("POST", "/oauth/device/code", body, auth = false)
            val obj = res.body as? JsonObject
            if (obj == null) {
                loginBusy = false
                loginError = "Could not reach Trakt (${res.code}). Check your connection and try again."
                return@launch
            }
            deviceCode = obj.s("device_code")
            deviceUserCode = obj.s("user_code")
            deviceUrl = obj.s("verification_url") ?: "https://trakt.tv/activate"
            pollInterval = obj.i("interval").takeIf { it > 0 } ?: 5
            val expiresIn = obj.i("expires_in").takeIf { it > 0 } ?: 600
            val deadline = System.currentTimeMillis() + expiresIn * 1000L
            while (System.currentTimeMillis() < deadline && deviceCode != null) {
                delay(pollInterval * 1000L)
                val pollBody = JsonObject().apply {
                    addProperty("code", deviceCode)
                    addProperty("client_id", TraktConfig.CLIENT_ID)
                }
                val poll = trakt.request("POST", "/oauth/device/token", pollBody, auth = false)
                val pObj = poll.body as? JsonObject
                when (poll.code) {
                    200 -> {
                        trakt.accessToken = pObj.s("access_token")
                        trakt.refreshToken = pObj.s("refresh_token")
                        deviceCode = null; deviceUserCode = null; loginBusy = false
                        loggedIn = true
                        loadAll(force = true)
                        return@launch
                    }
                    400 -> { /* pending */ }
                    404 -> { loginError = "Code not found. Tap Login to get a new code."; break }
                    409 -> { loginError = "Code already used. Tap Login to get a new code."; break }
                    410 -> { loginError = "Code expired. Tap Login to get a new code."; break }
                    418 -> { loginError = "Login was denied on Trakt."; break }
                    429 -> delay(5000)
                    else -> { /* keep polling */ }
                }
            }
            loginBusy = false
            if (!loggedIn && loginError == null) loginError = "Code expired. Tap Login to get a new code."
            deviceUserCode = null
        }
    }

    fun logout() {
        trakt.accessToken = null; trakt.refreshToken = null
        secure.clear()
        loggedIn = false; loaded = false; profile = null
        listOf(watchedMovies, watchedShows, watchlistMovies, watchlistShows, droppedShows,
            droppedMovies, favoriteMovies, favoriteShows, history, calendarShows,
            calendarMovies, lists).forEach { it.clear() }
        scope.launch { withContext(Dispatchers.IO) { db.cacheDao().clear() } }
    }

    // ---------- loading ----------
    /** GET with retry/backoff on 429/5xx/network (alpha4 added ~90 extra
     *  calls with no retry, so Trakt rate-limiting silently emptied
     *  history/dropped/posters/progress). */
    private suspend fun getWithRetry(path: String): ApiResult {
        var last = ApiResult(-1, null, emptyMap())
        for (attempt in 0..3) {
            last = trakt.request("GET", path)
            if (last.code in 200..299) return last
            if (last.code != 429 && last.code < 500 && last.code != -1) return last
            if (attempt < 3) {
                val retryAfter = last.headers.entries
                    .firstOrNull { it.key.equals("retry-after", true) }
                    ?.value?.toLongOrNull()
                syncStatus = "Syncing (retrying)…"
                delay(((retryAfter ?: (2L shl attempt)) * 1000).coerceIn(1000, 20000))
            }
        }
        return last
    }

    // Chunked cache: a single Room row holding the combined history JSON
    // (6,700 entries, extended=full,images) blows Android's ~2MB
    // CursorWindow on read. Store JSON in 400k-char rows instead.
    private suspend fun cacheRead(
        key: String, maxAgeMs: Long = 6 * 3600_000L,
    ): String? = withContext(Dispatchers.IO) {
        runCatching {
            val meta = db.cacheDao().get("$key#meta") ?: return@runCatching null
            if (System.currentTimeMillis() - meta.updatedAt >= maxAgeMs) return@runCatching null
            val n = meta.json.toIntOrNull() ?: return@runCatching null
            val sb = StringBuilder()
            for (i in 0 until n) {
                sb.append(db.cacheDao().get("$key#$i")?.json ?: return@runCatching null)
            }
            sb.toString()
        }.getOrNull()
    }

    private suspend fun cacheWrite(key: String, json: String) {
        withContext(Dispatchers.IO) {
            runCatching {
                val chunks = json.chunked(400_000)
                chunks.forEachIndexed { i, c ->
                    db.cacheDao().put(CacheEntity("$key#$i", c, System.currentTimeMillis()))
                }
                db.cacheDao().put(CacheEntity("$key#meta", chunks.size.toString(), System.currentTimeMillis()))
                db.cacheDao().delete(key) // drop any legacy oversized single row
            }
        }
    }

    /** Drop cached responses (after writes) so nothing paints stale. */
    suspend fun cacheInvalidate(prefix: String) {
        withContext(Dispatchers.IO) { runCatching { db.cacheDao().deleteLike(prefix) } }
    }

    /** Cached Trakt GET for detail sections (parallel, non-blocking). */
    suspend fun cachedTrakt(
        path: String, maxAgeMs: Long = 12 * 3600_000L,
    ): com.google.gson.JsonElement? = cachedGet(path, force = false, maxAgeMs = maxAgeMs)

    private suspend fun cachedGet(
        path: String, force: Boolean, maxAgeMs: Long = 6 * 3600_000L,
    ): com.google.gson.JsonElement? {
        if (!force) {
            cacheRead(path, maxAgeMs)?.let {
                runCatching { com.google.gson.JsonParser.parseString(it) }.getOrNull()
                    ?.let { el -> return el }
            }
        }
        val res = getWithRetry(path)
        val fresh = if (res.code in 200..299) res.body else null
        if (fresh != null) cacheWrite(path, fresh.toString())
        return fresh
    }

    private suspend fun cachedArray(
        path: String, force: Boolean, maxAgeMs: Long = 6 * 3600_000L,
    ): List<com.google.gson.JsonElement> =
        (cachedGet(path, force, maxAgeMs) as? JsonArray)?.toList() ?: emptyList()

    /**
     * Fetch EVERY page of a Trakt list endpoint. Returns null on failure so
     * callers keep last-good data instead of painting empty/zeros.
     */
    private suspend fun pagedArray(
        path: String, force: Boolean, label: String,
        maxAgeMs: Long = 6 * 3600_000L,
    ): List<com.google.gson.JsonElement>? {
        val cacheKey = "paged:$path"
        if (!force) {
            cacheRead(cacheKey, maxAgeMs)?.let {
                val arr = runCatching {
                    com.google.gson.JsonParser.parseString(it) as? JsonArray
                }.getOrNull()
                if (arr != null) return arr.toList()
            }
        }
        val sep = if (path.contains('?')) "&" else "?"
        val all = JsonArray()
        var page = 1
        var pageCount = 1
        while (page <= pageCount && page <= 30) {
            syncStatus = "Syncing $label" + if (pageCount > 1) " ($page of $pageCount)" else ""
            val res = getWithRetry("$path${sep}limit=1000&page=$page")
            val arr = res.body as? JsonArray ?: return null // failure: keep last-good
            coreNetworkUsed = true
            arr.forEach { all.add(it) }
            pageCount = res.headers.entries
                .firstOrNull { it.key.equals("x-pagination-page-count", true) }
                ?.value?.toIntOrNull() ?: if (arr.size() >= 1000) page + 1 else page
            if (arr.size() == 0) break
            page++
        }
        if (page > pageCount) cacheWrite(cacheKey, all.toString())
        return all.toList()
    }

    /** Pull-to-refresh / resume / after-write refresh of tracking data
     *  only (no trending/profile/poster-backfill detour). */
    fun refresh() {
        if (!loggedIn || loading) return
        loadAll(force = true, trackingOnly = true)
    }

    /** Refresh on app resume when the last network sync is stale, so
     *  episodes marked in Cinopsys show up without a manual sync. */
    fun onResumeRefresh() {
        if (!loggedIn || !loaded || loading) return
        if (System.currentTimeMillis() - lastSyncAt > 5 * 60_000L) refresh()
    }

    fun loadAll(force: Boolean = false, trackingOnly: Boolean = false) {
        if (loading) return
        loading = true; error = null
        coreNetworkUsed = false
        scope.launch {
            try {
                // trending works without login too
                if (!trackingOnly) async {
                    val tm = trakt.getArray("/movies/trending?limit=30&extended=full,images")
                    val ts = trakt.getArray("/shows/trending?limit=30&extended=full,images")
                    trendingMovies.clear(); trendingMovies.addAll(tm.mapNotNull {
                        val o = it as? JsonObject ?: return@mapNotNull null
                        o.o("movie")?.let { m -> parseMedia("movie", m).apply { watchers = o.i("watchers") } }
                    })
                    trendingShows.clear(); trendingShows.addAll(ts.mapNotNull {
                        val o = it as? JsonObject ?: return@mapNotNull null
                        o.o("show")?.let { m -> parseMedia("show", m).apply { watchers = o.i("watchers") } }
                    })
                }
                if (!loggedIn) { loading = false; loaded = true; return@launch }

                val me = if (trackingOnly) null
                    else cachedGet("/users/me?extended=full", force) as? JsonObject
                if (me != null) {
                    profile = UserProfile(
                        username = me.s("username") ?: "",
                        name = me.s("name") ?: "",
                        avatar = imgUrl(me.o("images").o("avatar").s("full")),
                        joinedAt = me.s("joined_at"),
                        location = me.s("location"),
                        about = me.s("about"),
                        vip = me.get("vip")?.takeIf { !it.isJsonNull }?.asBoolean ?: false,
                    )
                    // real social counts from Trakt
                    val fol = async { cachedArray("/users/me/followers?limit=1000", force).size }
                    val fing = async { cachedArray("/users/me/following?limit=1000", force).size }
                    val fr = async { cachedArray("/users/me/friends?limit=1000", force).size }
                    profile = profile?.copy(
                        followers = fol.await(), following = fing.await(), friends = fr.await(),
                    )
                }

                // ratings first so rows can show user rating badges
                syncStatus = "Syncing ratings"
                val ratingJobs = listOf("movies", "shows", "seasons", "episodes").map { kind ->
                    async { pagedArray("/sync/ratings/$kind", force, "ratings") }
                }
                val ratingArrs = ratingJobs.awaitAll()
                if (ratingArrs.all { it != null }) ratings.clear()
                ratingArrs.filterNotNull().forEach { arr ->
                    arr.forEach { el ->
                        val o = el as? JsonObject ?: return@forEach
                        val type = o.s("type") ?: return@forEach
                        val media = o.o(type) ?: return@forEach
                        val id = media.o("ids").l("trakt")
                        ratings["$type:$id"] = o.i("rating")
                    }
                }
                ratingsVersion++

                val wm = async { pagedArray("/sync/watched/movies?extended=full,images", force, "movies") }
                val ws = async { pagedArray("/sync/watched/shows?extended=full,images", force, "shows") }
                val wlm = async { pagedArray("/sync/watchlist/movies?extended=full,images", force, "watchlist") }
                val wls = async { pagedArray("/sync/watchlist/shows?extended=full,images", force, "watchlist") }
                val fm = async { pagedArray("/sync/favorites/movies?extended=full,images", force, "favourites") }
                val fs = async { pagedArray("/sync/favorites/shows?extended=full,images", force, "favourites") }
                val dr = async { pagedArray("/users/hidden/dropped?extended=full,images", force, "dropped") }
                val myLists = async {
                    if (trackingOnly) emptyList() else cachedArray("/users/me/lists", force)
                }

                val oldMovies = watchedMovies.associateBy { it.key }
                val wmArr = wm.await()
                if (wmArr != null) { watchedMovies.clear()
                watchedMovies.addAll(wmArr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val m = o.o("movie") ?: return@mapNotNull null
                    parseMedia("movie", m).apply {
                        watched = true; plays = o.i("plays")
                        lastWatchedAt = o.s("last_watched_at"); lastUpdatedAt = o.s("last_updated_at")
                        // Watched endpoints return no images: keep learned
                        // posters across refreshes instead of repainting grey.
                        oldMovies[key]?.let { old ->
                            if (poster.isNullOrBlank()) poster = old.poster
                            if (fanart.isNullOrBlank()) fanart = old.fanart
                            if (thumb.isNullOrBlank()) thumb = old.thumb
                        }
                        applyRating(this)
                    }
                }.sortedByDescending { it.lastWatchedAt ?: "" }) }

                val oldShows = watchedShows.associateBy { it.key }
                val wsArr = ws.await()
                if (wsArr != null) { watchedShows.clear()
                watchedShows.addAll(wsArr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val m = o.o("show") ?: return@mapNotNull null
                    parseMedia("show", m).apply {
                        watched = true; plays = o.i("plays")
                        lastWatchedAt = o.s("last_watched_at"); lastUpdatedAt = o.s("last_updated_at")
                        // NOTE: /sync/watched/shows returns NO seasons array
                        // (verified live alpha4/alpha8 audit); plays = episode
                        // play count incl. rewatches/specials. Seed from
                        // plays, progress endpoint gives exact counts.
                        totalEps = airedEpisodes
                        watchedEps = if (totalEps > 0) minOf(plays, totalEps) else plays
                        oldShows[key]?.let { old ->
                            if (poster.isNullOrBlank()) poster = old.poster
                            if (fanart.isNullOrBlank()) fanart = old.fanart
                            if (thumb.isNullOrBlank()) thumb = old.thumb
                            if (old.progressLoaded) {
                                // Keep exact progress/next-episode until the
                                // fresh progress fetch lands (no generic
                                // "Next episode" flash on refresh).
                                if (old.totalEps > 0) totalEps = maxOf(totalEps, old.totalEps)
                                watchedEps = old.watchedEps
                                nextSeason = old.nextSeason; nextEpisode = old.nextEpisode
                                nextTitle = old.nextTitle; nextAired = old.nextAired
                                seasonProgress = old.seasonProgress
                                completedEps = old.completedEps
                                progressLoaded = true
                            }
                        }
                        applyRating(this)
                    }
                }.sortedByDescending { it.lastWatchedAt ?: "" }) }
                applyPersistedProgress()

                fun parseListed(arr: List<com.google.gson.JsonElement>, type: String): List<MediaItem> =
                    arr.mapNotNull { el ->
                        val o = el as? JsonObject ?: return@mapNotNull null
                        val m = o.o(type) ?: return@mapNotNull null
                        parseMedia(type, m).apply { listedAt = o.s("listed_at"); applyRating(this) }
                    }.sortedByDescending { it.listedAt ?: "" }

                wlm.await()?.let { watchlistMovies.clear(); watchlistMovies.addAll(parseListed(it, "movie")) }
                wls.await()?.let { watchlistShows.clear(); watchlistShows.addAll(parseListed(it, "show")) }
                fm.await()?.let { favoriteMovies.clear(); favoriteMovies.addAll(parseListed(it, "movie").onEach { i -> i.favorite = true }) }
                fs.await()?.let { favoriteShows.clear(); favoriteShows.addAll(parseListed(it, "show").onEach { i -> i.favorite = true }) }

                val drArr = dr.await()
                if (drArr != null) { droppedShows.clear(); droppedMovies.clear() }
                drArr?.forEach { el ->
                    val o = el as? JsonObject ?: return@forEach
                    val type = o.s("type") ?: return@forEach
                    val m = o.o(type) ?: return@forEach
                    val item = parseMedia(type, m).apply { droppedAt = o.s("hidden_at"); applyRating(this) }
                    if (type == "show") droppedShows.add(item) else droppedMovies.add(item)
                }
                if (drArr != null) {
                    droppedKeys = (droppedShows + droppedMovies).map { it.key }.toSet()
                    prefs.edit().putString("dropped_keys", droppedKeys.joinToString(",")).apply()
                }
                applyPersistedPosters()

                if (!trackingOnly) { lists.clear()
                lists.addAll(myLists.await().mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    TraktList(
                        traktId = o.o("ids").l("trakt"),
                        name = o.s("name") ?: "",
                        description = o.s("description") ?: "",
                        itemCount = o.i("item_count"),
                        privacy = o.s("privacy") ?: "",
                    )
                }) }

                // mark watched flags on watchlist/favorites
                val watchedKeys = (watchedMovies + watchedShows).map { it.key }.toSet()
                (watchlistMovies + watchlistShows + favoriteMovies + favoriteShows).forEach {
                    if (it.key in watchedKeys) it.watched = true
                }

                // History is part of first sync: totals (episodes, watch time,
                // streak, stats) are wrong until it lands, so don't paint
                // "final" numbers before it. Progress shows in syncStatus.
                // Each stage isolated: one failure must not kill the rest
                // (alpha4: history failure left posters grey + progress stale).
                runCatching { loadHistory(force) }
                loaded = true
                syncStatus = null
                // Tracking first: exact next-episode progress must not wait
                // behind the poster backfill (alpha7: up to 400 poster
                // fetches ran before progress, so Watching sat generic).
                runCatching { loadProgress() }
                val calJob = async { runCatching { loadCalendar(force) } }
                if (!trackingOnly) runCatching { backfillPosters() }
                calJob.await()
                if (coreNetworkUsed || force) {
                    lastSyncAt = System.currentTimeMillis()
                    prefs.edit().putLong("last_sync_at", lastSyncAt).apply()
                }
            } catch (e: Exception) {
                error = "Could not load your library. Pull to retry."
            } finally {
                loading = false
                if (loaded) syncStatus = null
            }
            // Painted from cache and the last network sync is stale:
            // refresh tracking in the background (marks made in Cinopsys
            // must appear; alpha7 sat on a 6h cache with no refresh path).
            if (!force && !trackingOnly && loggedIn && loaded &&
                System.currentTimeMillis() - lastSyncAt > 10 * 60_000L
            ) refresh()
        }
    }

    private suspend fun loadCalendar(force: Boolean) {
        // Trakt caps a calendar window (~44 days live-verified): alpha3 asked
        // for today-90 + 180 days and only got the past, so Upcoming was
        // empty. Fetch -30d..+90d in 30-day chunks and merge/dedupe.
        // (/calendars/my/watchlist 404s on current API — verified live;
        // my/shows + my/movies are the available sources.)
        val today = LocalDate.now()
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE
        val starts = listOf(-30L, 0L, 30L, 60L).map { today.plusDays(it) }

        val showEntries = mutableListOf<CalendarEntry>()
        val seenShows = mutableSetOf<String>()
        for (start in starts) {
            val arr = cachedArray(
                "/calendars/my/shows/${start.format(fmt)}/30?extended=full,images", force,
            )
            arr.forEach { el ->
                val o = el as? JsonObject ?: return@forEach
                val show = o.o("show") ?: return@forEach
                val ep = o.o("episode")
                val item = parseMedia("show", show).also { applyRating(it) }
                val key = "${item.traktId}:${ep.i("season")}:${ep.i("number")}:${o.s("first_aired")}"
                if (!seenShows.add(key)) return@forEach
                val localDate = runCatching {
                    java.time.OffsetDateTime.parse(o.s("first_aired"))
                        .atZoneSameInstant(java.time.ZoneId.systemDefault()).toLocalDate()
                }.getOrNull()
                showEntries.add(CalendarEntry(
                    date = localDate?.toString() ?: (o.s("first_aired") ?: "").take(10),
                    type = "show", item = item,
                    season = ep.i("season"), episode = ep.i("number"),
                    episodeTitle = ep.s("title"), firstAired = o.s("first_aired"),
                ))
            }
        }
        calendarShows.clear()
        calendarShows.addAll(showEntries.sortedBy { it.firstAired ?: "" })

        val movieEntries = mutableListOf<CalendarEntry>()
        val seenMovies = mutableSetOf<String>()
        for (start in starts) {
            val arr = cachedArray(
                "/calendars/my/movies/${start.format(fmt)}/30?extended=full,images", force,
            )
            arr.forEach { el ->
                val o = el as? JsonObject ?: return@forEach
                val movie = o.o("movie") ?: return@forEach
                val item = parseMedia("movie", movie).also { applyRating(it) }
                val key = "${item.traktId}:${o.s("released")}"
                if (!seenMovies.add(key)) return@forEach
                movieEntries.add(CalendarEntry(
                    date = o.s("released") ?: "", type = "movie", item = item,
                    firstAired = o.s("released"),
                ))
            }
        }
        calendarMovies.clear()
        calendarMovies.addAll(movieEntries.sortedBy { it.date })
    }

    private suspend fun loadHistory(force: Boolean) {
        // Slim history (no extended): alpha3/4 fetched extended=full,images
        // for 6,704 entries — a multi-MB payload per sync and an oversized
        // single-row Room cache. Runtime/genres/poster come from the
        // already-loaded library instead.
        val arr = pagedArray("/sync/history", force, "history") ?: return // keep last-good
        val libByKey = (watchedMovies + watchedShows).associateBy { it.key }
        val all = mutableListOf<HistoryEntry>()
        arr.forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val type = o.s("type") ?: return@forEach
            val watchedAt = o.s("watched_at") ?: return@forEach
            val mediaType = if (type == "movie") "movie" else "show"
            val m = o.o(mediaType) ?: return@forEach
            val id = m.o("ids").l("trakt")
            val lib = libByKey["$mediaType:$id"]
            val ep = o.o("episode")
            all.add(HistoryEntry(
                watchedAt = watchedAt, type = type, traktId = id,
                title = lib?.title ?: m.s("title") ?: "",
                year = lib?.year ?: m.i("year").takeIf { it > 0 },
                poster = lib?.poster, thumb = lib?.fanart ?: lib?.poster,
                season = ep?.i("season"), episode = ep?.i("number"),
                episodeTitle = ep?.s("title"),
                runtime = lib?.runtime ?: 0,
                genres = lib?.genres ?: emptyList(),
            ))
        }
        if (all.isEmpty() && lastHistoryCount > 0) return // suspicious empty: keep last-good
        history.clear(); history.addAll(all.sortedByDescending { it.watchedAt })
        historyLoaded = true
        lastEpisodes = history.count { it.type == "episode" }
        lastShowMinutes = history.filter { it.type == "episode" }.sumOf { it.runtime.toLong() }
        lastMovieMinutes = history.filter { it.type == "movie" }.sumOf { it.runtime.toLong() }
        lastHistoryCount = history.size
        prefs.edit()
            .putInt("lg_episodes", lastEpisodes)
            .putLong("lg_show_min", lastShowMinutes)
            .putLong("lg_movie_min", lastMovieMinutes)
            .putInt("lg_history", lastHistoryCount)
            .apply()
    }

    /**
     * Some watched/watchlist entries come back without poster images even with
     * extended=images. Batch-fetch those titles' details and fill the gaps so
     * rails never sit on permanent grey boxes.
     */
    /** Poster URLs learned from earlier backfills, persisted so Watching
     *  never repaints grey after an update (watched endpoints return no
     *  images at all — verified live). */
    fun applyPersistedPosters() {
        val raw = prefs.getString("poster_map", null) ?: return
        val map = runCatching {
            val o = com.google.gson.JsonParser.parseString(raw) as? JsonObject
            o?.entrySet()?.associate { it.key to it.value.asString } ?: emptyMap()
        }.getOrDefault(emptyMap())
        if (map.isEmpty()) return
        (watchedMovies + watchedShows + watchlistMovies + watchlistShows +
            favoriteMovies + favoriteShows + droppedMovies + droppedShows).forEach { item ->
            if (item.poster.isNullOrBlank()) map[item.key]?.let { item.poster = it }
        }
        history.forEach { h ->
            if (h.poster == null) {
                h.poster = map["${if (h.type == "movie") "movie" else "show"}:${h.traktId}"]
                if (h.thumb == null) h.thumb = h.poster
            }
        }
    }

    private suspend fun backfillPosters() {
        val allItems = watchedMovies + watchedShows + watchlistMovies + watchlistShows +
            favoriteMovies + favoriteShows + droppedMovies + droppedShows
        // Watching candidates first so the Watching tab fills first.
        val watchingKeys = watchedShows
            .filter { it.key !in droppedKeys && it.plays > 0 }
            .sortedByDescending { it.lastWatchedAt ?: "" }
            .map { it.key }.toSet()
        val missing = allItems.filter { it.poster.isNullOrBlank() }
            .distinctBy { it.key }
            .sortedByDescending { it.key in watchingKeys }
            .take(400)
        if (missing.isEmpty()) return
        syncStatus = "Syncing posters"
        var filled = 0
        missing.chunked(4).forEach { batch ->
            batch.map { item ->
                scope.async {
                    val kind = if (item.isShow) "shows" else "movies"
                    val res = getWithRetry("/$kind/${item.traktId}?extended=full,images")
                    val obj = res.body as? JsonObject ?: return@async
                    val fresh = parseMedia(item.type, obj)
                    if (!fresh.poster.isNullOrBlank()) {
                        allItems.filter { it.key == item.key }.forEach {
                            it.poster = fresh.poster
                            if (it.fanart.isNullOrBlank()) it.fanart = fresh.fanart
                            if (it.thumb.isNullOrBlank()) it.thumb = fresh.thumb
                        }
                        filled++
                        if (filled % 12 == 0) imagesVersion++ // paint progressively
                    }
                }
            }.awaitAll()
        }
        syncStatus = null
        if (filled > 0) {
            // persist learned posters
            val map = runCatching {
                val o = com.google.gson.JsonParser.parseString(
                    prefs.getString("poster_map", "{}")
                ) as? JsonObject ?: JsonObject()
                allItems.forEach { if (!it.poster.isNullOrBlank()) o.addProperty(it.key, it.poster) }
                o.toString()
            }.getOrNull()
            if (map != null) prefs.edit().putString("poster_map", map).apply()
            applyPersistedPosters()
            imagesVersion++
            listOf(watchedMovies, watchedShows, watchlistMovies, watchlistShows,
                favoriteMovies, favoriteShows).forEach { list ->
                val copy = list.toList(); list.clear(); list.addAll(copy)
            }
        }
    }

    /**
     * Fetch (Room-cached 6h) /shows/{id}/progress/watched and apply exact
     * completed/aired, next episode, per-season progress and the completed
     * episode set to [show] and any matching library copy.
     */
    suspend fun fetchProgress(
        show: MediaItem, force: Boolean = false, maxAgeMs: Long = 6 * 3600_000L,
    ): Boolean {
        if (!show.isShow) return false
        val obj = cachedGet(
            "/shows/${show.traktId}/progress/watched?extended=full", force, maxAgeMs,
        ) as? JsonObject ?: return false
        val next = obj.o("next_episode")
        var aired = obj.i("aired"); var completed = obj.i("completed")
        val prog = mutableMapOf<Int, Pair<Int, Int>>()
        val done = mutableSetOf<String>()
        obj.arr("seasons").forEach { sEl ->
            val so = sEl as? JsonObject ?: return@forEach
            val sn = so.i("number")
            prog[sn] = so.i("completed") to so.i("aired")
            so.arr("episodes").forEach { eEl ->
                val eo = eEl as? JsonObject ?: return@forEach
                val isDone = eo.get("completed")?.takeIf { !it.isJsonNull }
                    ?.let { runCatching { it.asBoolean }.getOrNull() } ?: false
                if (isDone) done.add("$sn:${eo.i("number")}")
            }
        }
        // Specials (S00) never count toward progress/next: recompute from
        // regular seasons when Trakt includes a specials row.
        if (prog.containsKey(0)) {
            val regular = prog.filterKeys { it > 0 }
            if (regular.isNotEmpty()) {
                aired = regular.values.sumOf { it.second }
                completed = regular.values.sumOf { it.first }
            }
        }
        // Next episode: Trakt's next_episode, unless it is missing, a
        // special, or unaired while aired episodes remain unwatched
        // (skipped episodes) — then derive the first unwatched aired one
        // so Watching never shows generic "Next episode" or gets stuck.
        var nextSeason = next?.i("season")?.takeIf { it > 0 }
        var nextEp = next?.i("number")?.takeIf { it > 0 }
        var nextTitle = next?.s("title")
        var nextAired = next?.s("first_aired")
        val nextFuture = nextAired?.let {
            runCatching {
                java.time.OffsetDateTime.parse(it).isAfter(java.time.OffsetDateTime.now())
            }.getOrDefault(false)
        } ?: false
        if ((nextEp == null || nextFuture) && completed < aired) {
            val derived = deriveNextEpisode(prog, done)
            if (derived != null && (nextEp == null || derived != (nextSeason to nextEp))) {
                nextSeason = derived.first; nextEp = derived.second
                val epObj = cachedGet(
                    "/shows/${show.traktId}/seasons/$nextSeason/episodes/$nextEp?extended=full", force,
                ) as? JsonObject
                nextTitle = epObj?.s("title")
                nextAired = epObj?.s("first_aired")
            }
        }
        val targets = (listOf(show) +
            (watchedShows + watchlistShows + favoriteShows + droppedShows)
                .filter { it.key == show.key }).distinct()
        targets.forEach { t ->
            if (aired > 0) { t.totalEps = aired; t.watchedEps = completed }
            t.nextSeason = nextSeason
            t.nextEpisode = nextEp
            t.nextTitle = nextTitle
            t.nextAired = nextAired
            if (prog.isNotEmpty()) t.seasonProgress = prog
            t.completedEps = done
            t.progressLoaded = true
        }
        persistProgress()
        progressVersion++
        return true
    }

    /** Persist exact progress/next-episode per show so Watching paints
     *  correctly on cold start before any network fetch lands. */
    private fun persistProgress() {
        runCatching {
            val o = JsonObject()
            watchedShows.filter { it.progressLoaded }.forEach { sh ->
                o.add(sh.key, JsonObject().apply {
                    addProperty("w", sh.watchedEps); addProperty("t", sh.totalEps)
                    sh.nextSeason?.let { addProperty("ns", it) }
                    sh.nextEpisode?.let { addProperty("ne", it) }
                    sh.nextTitle?.let { addProperty("nt", it) }
                    sh.nextAired?.let { addProperty("na", it) }
                })
            }
            prefs.edit().putString("progress_map", o.toString()).apply()
        }
    }

    fun applyPersistedProgress() {
        val raw = prefs.getString("progress_map", null) ?: return
        val map = runCatching {
            com.google.gson.JsonParser.parseString(raw) as? JsonObject
        }.getOrNull() ?: return
        watchedShows.forEach { sh ->
            if (sh.progressLoaded) return@forEach
            val o = map.o(sh.key) ?: return@forEach
            val t = o.i("t"); val w = o.i("w")
            // Only trust the snapshot when it agrees with the fresh seed
            // totals; a new aired episode changes totalEps and the seed.
            if (t > 0 && t >= sh.totalEps) {
                sh.totalEps = t
                if (w in 0..t) sh.watchedEps = w
                sh.nextSeason = o.i("ns").takeIf { it > 0 }
                sh.nextEpisode = o.i("ne").takeIf { it > 0 }
                sh.nextTitle = o.s("nt"); sh.nextAired = o.s("na")
            }
        }
    }

    /** Episodes of one season, lazy-loaded on expand (detail page must not
     *  download every episode of a 1,100-episode show up front). */
    suspend fun seasonEpisodes(showId: Long, season: Int): List<com.google.gson.JsonElement> =
        cachedArray(
            "/shows/$showId/seasons/$season/episodes?extended=full,images",
            force = false, maxAgeMs = 12 * 3600_000L,
        )

    /**
     * Next-episode progress for Watching candidates: not dropped, started,
     * behind on aired episodes. Caught-up shows are excluded from Watching
     * (alpha6) so they need no progress fetch here; detail fetches on open.
     */
    private suspend fun loadProgress() {
        val droppedKeys = droppedKeySet
        // Behind by seed counts, unknown totals, or plays > aired
        // (rewatches/specials can hide a behind show behind the seed).
        // No arbitrary cap: alpha7 capped at 80 and silently skipped rest.
        val behind = watchedShows.filter { show ->
            show.key !in droppedKeys && show.plays > 0 &&
                (show.totalEps == 0 || show.watchedEps < show.totalEps ||
                    show.plays > show.totalEps)
        }.sortedByDescending { it.lastWatchedAt ?: "" }
        behind.chunked(8).forEach { batch ->
            batch.map { show -> scope.async { fetchProgress(show) } }.awaitAll()
        }
        // Rotating verification of "caught up" shows: seed counts can lie
        // (rewatch + missed episode = plays == aired but behind). Verify
        // a batch whose progress cache is >24h old each sync.
        val verify = watchedShows.filter { show ->
            show.key !in droppedKeys && show.plays > 0 && show.totalEps > 0 &&
                show.watchedEps >= show.totalEps && show !in behind
        }.sortedByDescending { it.lastWatchedAt ?: "" }.take(30)
        verify.chunked(8).forEach { batch ->
            batch.map { show ->
                scope.async { fetchProgress(show, maxAgeMs = 24 * 3600_000L) }
            }.awaitAll()
        }
        // trigger recomposition of lists
        val copy = watchedShows.toList(); watchedShows.clear(); watchedShows.addAll(copy)
        progressVersion++
    }

    /**
     * Toggle one episode watched/unwatched: optimistic local update, Trakt
     * history add/remove, then exact progress refresh. No full reload.
     */
    fun toggleEpisode(item: MediaItem, season: Int, episode: Int, watched: Boolean, done: (Boolean) -> Unit = {}) {
        // Guard double-taps: marking an already-completed episode again
        // (next label hadn't advanced yet) must not double-count.
        if (watched && "$season:$episode" in item.completedEps && item.progressLoaded) {
            done(true); return
        }
        scope.launch {
            val key = "$season:$episode"
            // A show started from watchlist/search/detail must join
            // Watching immediately, not after the next full sync.
            if (watched && watchedShows.none { it.key == item.key }) {
                item.watched = true
                if (item.totalEps == 0) item.totalEps = item.airedEpisodes
                watchedShows.add(0, item)
            }
            val targets = (listOf(item) +
                (watchedShows + watchlistShows + favoriteShows)
                    .filter { it.key == item.key }).distinct()
            // Snapshot for revert if the Trakt write fails.
            val snapshot = targets.map { t ->
                t to listOf(t.completedEps, t.watchedEps, t.seasonProgress, t.plays,
                    t.nextSeason, t.nextEpisode, t.nextTitle, t.nextAired, t.lastWatchedAt)
            }
            val nowIso = java.time.OffsetDateTime.now()
                .format(java.time.format.DateTimeFormatter.ISO_OFFSET_DATE_TIME)
            targets.forEach { t ->
                t.completedEps = if (watched) t.completedEps + key else t.completedEps - key
                if (season > 0) {
                    t.watchedEps = (t.watchedEps + if (watched) 1 else -1)
                        .coerceIn(0, maxOf(t.totalEps, t.watchedEps + 1))
                }
                val sp = t.seasonProgress.toMutableMap()
                sp[season]?.let { (c, a) ->
                    sp[season] = (c + if (watched) 1 else -1).coerceAtLeast(0) to a
                }
                t.seasonProgress = sp
                t.plays = (t.plays + if (watched) 1 else -1).coerceAtLeast(0)
                if (watched) t.lastWatchedAt = nowIso
                // Advance the next-episode label INSTANTLY from local
                // progress (alpha7 waited for the network round-trip, so
                // mark-next looked broken / re-marked the same episode).
                val derived = deriveNextEpisode(t.seasonProgress, t.completedEps)
                if (derived != null) {
                    if (derived != (t.nextSeason to t.nextEpisode)) {
                        t.nextSeason = derived.first; t.nextEpisode = derived.second
                        t.nextTitle = null; t.nextAired = null
                    }
                } else if (t.seasonProgress.isNotEmpty() && t.watchedEps >= t.totalEps) {
                    t.nextSeason = null; t.nextEpisode = null
                    t.nextTitle = null; t.nextAired = null
                }
            }
            progressVersion++
            val entry = idsJson(item).apply {
                add("seasons", JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("number", season)
                        add("episodes", JsonArray().apply {
                            add(JsonObject().apply { addProperty("number", episode) })
                        })
                    })
                })
            }
            val body = JsonObject().apply {
                add("shows", JsonArray().apply { add(entry) })
            }
            val res = trakt.post(if (watched) "/sync/history" else "/sync/history/remove", body)
            val ok = res.code in 200..299
            if (!ok) {
                snapshot.forEach { (t, v) ->
                    @Suppress("UNCHECKED_CAST")
                    t.completedEps = v[0] as Set<String>
                    t.watchedEps = v[1] as Int
                    @Suppress("UNCHECKED_CAST")
                    t.seasonProgress = v[2] as Map<Int, Pair<Int, Int>>
                    t.plays = v[3] as Int
                    t.nextSeason = v[4] as Int?; t.nextEpisode = v[5] as Int?
                    t.nextTitle = v[6] as String?; t.nextAired = v[7] as String?
                    t.lastWatchedAt = v[8] as String?
                }
                progressVersion++
            }
            if (ok) {
                cacheInvalidate("/shows/${item.traktId}/progress")
                cacheInvalidate("paged:/sync/history")
                cacheInvalidate("paged:/sync/watched/shows")
                lastEpisodes = (lastEpisodes + if (watched) 1 else -1).coerceAtLeast(0)
                lastShowMinutes = (lastShowMinutes +
                    (if (watched) item.runtime else -item.runtime)).coerceAtLeast(0)
                lastHistoryCount = (lastHistoryCount + if (watched) 1 else -1).coerceAtLeast(0)
                // keep history/totals in step without a full resync
                if (watched) {
                    history.add(0, HistoryEntry(
                        watchedAt = java.time.OffsetDateTime.now().toString(),
                        type = "episode", traktId = item.traktId, title = item.title,
                        year = item.year, poster = item.poster, thumb = item.fanart,
                        season = season, episode = episode,
                        runtime = item.runtime, genres = item.genres,
                    ))
                } else {
                    val idx = history.indexOfFirst {
                        it.traktId == item.traktId && it.season == season && it.episode == episode
                    }
                    if (idx >= 0) history.removeAt(idx)
                }
            }
            // Exact next-episode/counts from Trakt either way (also reverts
            // the optimistic change if the write failed).
            fetchProgress(item, force = true)
            val copy = watchedShows.toList(); watchedShows.clear(); watchedShows.addAll(copy)
            progressVersion++
            done(ok)
        }
    }

    // ---------- writes ----------
    private fun idsJson(item: MediaItem): JsonObject = JsonObject().apply {
        add("ids", JsonObject().apply { addProperty("trakt", item.traktId) })
    }

    fun markWatched(item: MediaItem, season: Int? = null, episode: Int? = null, done: (Boolean) -> Unit = {}) {
        if (item.isShow && season != null && episode != null) {
            toggleEpisode(item, season, episode, watched = true, done = done)
            return
        }
        scope.launch {
            val entry = idsJson(item)
            if (item.isShow && season != null && episode != null) {
                entry.add("seasons", JsonArray().apply {
                    add(JsonObject().apply {
                        addProperty("number", season)
                        add("episodes", JsonArray().apply {
                            add(JsonObject().apply { addProperty("number", episode) })
                        })
                    })
                })
            }
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(entry) })
            }
            val res = trakt.post("/sync/history", body)
            val ok = res.code in 200..299
            if (ok) {
                item.watched = true
                cacheInvalidate("paged:/sync/history")
                cacheInvalidate("paged:/sync/watched")
                refresh()
            }
            done(ok)
        }
    }

    fun removeWatched(item: MediaItem, done: (Boolean) -> Unit = {}) {
        scope.launch {
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(idsJson(item)) })
            }
            val res = trakt.post("/sync/history/remove", body)
            val ok = res.code in 200..299
            if (ok) {
                item.watched = false
                cacheInvalidate("paged:/sync/history")
                cacheInvalidate("paged:/sync/watched")
                refresh()
            }
            done(ok)
        }
    }

    fun setWatchlist(item: MediaItem, add: Boolean, done: (Boolean) -> Unit = {}) {
        scope.launch {
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(idsJson(item)) })
            }
            val res = trakt.post(if (add) "/sync/watchlist" else "/sync/watchlist/remove", body)
            val ok = res.code in 200..299
            if (ok) {
                cacheInvalidate("paged:/sync/watchlist")
                refresh()
            }
            done(ok)
        }
    }

    fun setFavorite(item: MediaItem, add: Boolean, done: (Boolean) -> Unit = {}) {
        scope.launch {
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(idsJson(item)) })
            }
            val res = trakt.post(if (add) "/sync/favorites" else "/sync/favorites/remove", body)
            val ok = res.code in 200..299
            if (ok) {
                item.favorite = add
                cacheInvalidate("paged:/sync/favorites")
                refresh()
            }
            done(ok)
        }
    }

    fun rate(item: MediaItem, rating: Int, done: (Boolean) -> Unit = {}) {
        scope.launch {
            val entry = idsJson(item).apply { addProperty("rating", rating) }
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(entry) })
            }
            val res = trakt.post("/sync/ratings", body)
            val ok = res.code in 200..299
            if (ok) { ratings[item.key] = rating; item.userRating = rating; ratingsVersion++ }
            done(ok)
        }
    }

    fun dropShow(item: MediaItem, done: (Boolean) -> Unit = {}) {
        // Optimistic: disappears from Watching/Home immediately.
        droppedKeys = droppedKeys + item.key
        prefs.edit().putString("dropped_keys", droppedKeys.joinToString(",")).apply()
        progressVersion++
        scope.launch {
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(idsJson(item)) })
            }
            val res = trakt.post("/users/hidden/dropped", body)
            val ok = res.code in 200..299
            if (ok) {
                cacheInvalidate("paged:/users/hidden/dropped")
                refresh()
            } else {
                droppedKeys = droppedKeys - item.key
                prefs.edit().putString("dropped_keys", droppedKeys.joinToString(",")).apply()
                progressVersion++
            }
            done(ok)
        }
    }

    fun exportJson(): String {
        fun items(list: List<MediaItem>) = list.map {
            mapOf("type" to it.type, "trakt" to it.traktId, "title" to it.title,
                "year" to it.year, "rating" to ratingOf(it), "plays" to it.plays,
                "last_watched_at" to it.lastWatchedAt)
        }
        return Gson().newBuilder().setPrettyPrinting().create().toJson(
            mapOf(
                "app" to "TrackIt", "version" to 2,
                "watched_movies" to items(watchedMovies),
                "watched_shows" to items(watchedShows),
                "watchlist_movies" to items(watchlistMovies),
                "watchlist_shows" to items(watchlistShows),
                "history_count" to history.size,
            )
        )
    }
}


enum class WatchingSort(val label: String) {
    RECENTLY_AIRED("Recently aired"),
    LAST_WATCHED("Last watched"),
    TITLE("Title A–Z"),
    MOST_REMAINING("Most remaining"),
    PROGRESS("Progress"),
}
