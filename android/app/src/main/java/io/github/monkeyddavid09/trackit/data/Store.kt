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
    private suspend fun cachedGet(path: String, force: Boolean): com.google.gson.JsonElement? {
        if (!force) {
            val hit = withContext(Dispatchers.IO) { db.cacheDao().get(path) }
            if (hit != null && System.currentTimeMillis() - hit.updatedAt < 6 * 3600_000L) {
                return runCatching { com.google.gson.JsonParser.parseString(hit.json) }.getOrNull()
            }
        }
        val fresh = trakt.get(path)
        if (fresh != null) {
            withContext(Dispatchers.IO) {
                db.cacheDao().put(CacheEntity(path, fresh.toString(), System.currentTimeMillis()))
            }
        }
        return fresh
    }

    private suspend fun cachedArray(path: String, force: Boolean): List<com.google.gson.JsonElement> =
        (cachedGet(path, force) as? JsonArray)?.toList() ?: emptyList()

    /**
     * Fetch EVERY page of a Trakt list endpoint (limit=1000/page, following
     * X-Pagination-Page-Count). Alpha2 fetched page 1 only, so totals were
     * capped at Trakt's default page size. Combined result is Room-cached.
     * [path] must not contain page/limit params.
     */
    private suspend fun pagedArray(
        path: String, force: Boolean, label: String,
    ): List<com.google.gson.JsonElement> {
        val cacheKey = "paged:$path"
        if (!force) {
            val hit = withContext(Dispatchers.IO) { db.cacheDao().get(cacheKey) }
            if (hit != null && System.currentTimeMillis() - hit.updatedAt < 6 * 3600_000L) {
                val arr = runCatching {
                    com.google.gson.JsonParser.parseString(hit.json) as? JsonArray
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
            val res = trakt.request("GET", "$path${sep}limit=1000&page=$page")
            val arr = res.body as? JsonArray ?: break
            arr.forEach { all.add(it) }
            pageCount = res.headers.entries
                .firstOrNull { it.key.equals("x-pagination-page-count", true) }
                ?.value?.toIntOrNull() ?: if (arr.size() >= 1000) page + 1 else page
            if (arr.size() == 0) break
            page++
        }
        // Only cache a complete fetch; never cache a partial page run.
        if (all.size() > 0 && page > pageCount) {
            withContext(Dispatchers.IO) {
                db.cacheDao().put(CacheEntity(cacheKey, all.toString(), System.currentTimeMillis()))
            }
        }
        return all.toList()
    }

    fun loadAll(force: Boolean = false) {
        if (loading) return
        loading = true; error = null
        scope.launch {
            try {
                // trending works without login too
                async {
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

                val me = cachedGet("/users/me?extended=full", force) as? JsonObject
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
                ratings.clear()
                ratingJobs.awaitAll().forEach { arr ->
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
                val myLists = async { cachedArray("/users/me/lists", force) }

                watchedMovies.clear()
                watchedMovies.addAll(wm.await().mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val m = o.o("movie") ?: return@mapNotNull null
                    parseMedia("movie", m).apply {
                        watched = true; plays = o.i("plays")
                        lastWatchedAt = o.s("last_watched_at"); lastUpdatedAt = o.s("last_updated_at")
                        applyRating(this)
                    }
                }.sortedByDescending { it.lastWatchedAt ?: "" })

                watchedShows.clear()
                watchedShows.addAll(ws.await().mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val m = o.o("show") ?: return@mapNotNull null
                    parseMedia("show", m).apply {
                        watched = true; plays = o.i("plays")
                        lastWatchedAt = o.s("last_watched_at"); lastUpdatedAt = o.s("last_updated_at")
                        // NOTE: /sync/watched/shows returns NO seasons array
                        // (verified live alpha4); plays = episode play count.
                        // Seed from plays, progress endpoint gives exact counts.
                        totalEps = airedEpisodes
                        watchedEps = if (totalEps > 0) minOf(plays, totalEps) else plays
                        applyRating(this)
                    }
                }.sortedByDescending { it.lastWatchedAt ?: "" })

                fun parseListed(arr: List<com.google.gson.JsonElement>, type: String): List<MediaItem> =
                    arr.mapNotNull { el ->
                        val o = el as? JsonObject ?: return@mapNotNull null
                        val m = o.o(type) ?: return@mapNotNull null
                        parseMedia(type, m).apply { listedAt = o.s("listed_at"); applyRating(this) }
                    }.sortedByDescending { it.listedAt ?: "" }

                watchlistMovies.clear(); watchlistMovies.addAll(parseListed(wlm.await(), "movie"))
                watchlistShows.clear(); watchlistShows.addAll(parseListed(wls.await(), "show"))
                favoriteMovies.clear(); favoriteMovies.addAll(parseListed(fm.await(), "movie").onEach { it.favorite = true })
                favoriteShows.clear(); favoriteShows.addAll(parseListed(fs.await(), "show").onEach { it.favorite = true })

                droppedShows.clear(); droppedMovies.clear()
                dr.await().forEach { el ->
                    val o = el as? JsonObject ?: return@forEach
                    val type = o.s("type") ?: return@forEach
                    val m = o.o(type) ?: return@forEach
                    val item = parseMedia(type, m).apply { droppedAt = o.s("hidden_at"); applyRating(this) }
                    if (type == "show") droppedShows.add(item) else droppedMovies.add(item)
                }

                lists.clear()
                lists.addAll(myLists.await().mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    TraktList(
                        traktId = o.o("ids").l("trakt"),
                        name = o.s("name") ?: "",
                        description = o.s("description") ?: "",
                        itemCount = o.i("item_count"),
                        privacy = o.s("privacy") ?: "",
                    )
                })

                // mark watched flags on watchlist/favorites
                val watchedKeys = (watchedMovies + watchedShows).map { it.key }.toSet()
                (watchlistMovies + watchlistShows + favoriteMovies + favoriteShows).forEach {
                    if (it.key in watchedKeys) it.watched = true
                }

                // History is part of first sync: totals (episodes, watch time,
                // streak, stats) are wrong until it lands, so don't paint
                // "final" numbers before it. Progress shows in syncStatus.
                loadHistory(force)
                loaded = true
                syncStatus = null
                loadCalendar(force)
                loadProgress()
                backfillPosters()
            } catch (e: Exception) {
                error = "Could not load your library. Pull to retry."
            } finally {
                loading = false
                if (loaded) syncStatus = null
            }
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
        val arr = pagedArray("/sync/history?extended=full,images", force, "history")
        val all = mutableListOf<HistoryEntry>()
        arr.forEach { el ->
            val o = el as? JsonObject ?: return@forEach
            val type = o.s("type") ?: return@forEach
            val watchedAt = o.s("watched_at") ?: return@forEach
            if (type == "movie") {
                val m = o.o("movie") ?: return@forEach
                val item = parseMedia("movie", m)
                all.add(HistoryEntry(watchedAt, type, item.traktId, item.title, item.year,
                    item.poster, item.thumb, runtime = item.runtime, genres = item.genres))
            } else {
                val m = o.o("show") ?: return@forEach
                val ep = o.o("episode")
                val item = parseMedia("show", m)
                all.add(HistoryEntry(watchedAt, type, item.traktId, item.title, item.year,
                    item.poster, ep?.let { parseImages(it, "screenshot") } ?: item.fanart,
                    season = ep.i("season"), episode = ep.i("number"),
                    episodeTitle = ep.s("title"),
                    runtime = ep.i("runtime").takeIf { it > 0 } ?: item.runtime,
                    genres = item.genres))
            }
        }
        // Fill any missing history posters from the watched library.
        val posterByKey = (watchedMovies + watchedShows).associate { it.key to it.poster }
        all.forEach { h ->
            if (h.poster == null) {
                h.poster = posterByKey["${if (h.type == "movie") "movie" else "show"}:${h.traktId}"]
            }
        }
        history.clear(); history.addAll(all.sortedByDescending { it.watchedAt })
    }

    /**
     * Some watched/watchlist entries come back without poster images even with
     * extended=images. Batch-fetch those titles' details and fill the gaps so
     * rails never sit on permanent grey boxes.
     */
    private suspend fun backfillPosters() {
        val allItems = watchedMovies + watchedShows + watchlistMovies + watchlistShows +
            favoriteMovies + favoriteShows + droppedMovies + droppedShows
        val missing = allItems.filter { it.poster.isNullOrBlank() }
            .distinctBy { it.key }.take(240)
        if (missing.isEmpty()) return
        var filled = 0
        missing.chunked(8).forEach { batch ->
            batch.map { item ->
                scope.async {
                    val kind = if (item.isShow) "shows" else "movies"
                    val obj = trakt.getObject("/$kind/${item.traktId}?extended=full,images")
                        ?: return@async
                    val fresh = parseMedia(item.type, obj)
                    if (!fresh.poster.isNullOrBlank()) {
                        allItems.filter { it.key == item.key }.forEach {
                            it.poster = fresh.poster
                            if (it.fanart.isNullOrBlank()) it.fanart = fresh.fanart
                            if (it.thumb.isNullOrBlank()) it.thumb = fresh.thumb
                        }
                        filled++
                    }
                }
            }.awaitAll()
        }
        if (filled > 0) {
            val posterByKey = allItems.associate { it.key to it.poster }
            history.forEach { h ->
                if (h.poster == null) {
                    h.poster = posterByKey["${if (h.type == "movie") "movie" else "show"}:${h.traktId}"]
                }
            }
            imagesVersion++
            // Nudge snapshot lists so rails recompose with the new posters.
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
    suspend fun fetchProgress(show: MediaItem, force: Boolean = false): Boolean {
        if (!show.isShow) return false
        val obj = cachedGet("/shows/${show.traktId}/progress/watched?extended=full", force)
            as? JsonObject ?: return false
        val next = obj.o("next_episode")
        val aired = obj.i("aired"); val completed = obj.i("completed")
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
        val targets = (listOf(show) + watchedShows.filter { it.key == show.key }).distinct()
        targets.forEach { t ->
            if (aired > 0) { t.totalEps = aired; t.watchedEps = completed }
            t.nextSeason = next?.i("season")?.takeIf { it >= 0 }
            t.nextEpisode = next?.i("number")?.takeIf { it > 0 }
            t.nextTitle = next?.s("title")
            t.nextAired = next?.s("first_aired")
            if (prog.isNotEmpty()) t.seasonProgress = prog
            t.completedEps = done
            t.progressLoaded = true
        }
        progressVersion++
        return true
    }

    /**
     * Next-episode progress for Watching candidates: not dropped, started,
     * and either behind on aired episodes or a returning show (caught-up
     * shows still have a next episode, e.g. Harry Potter / Apothecary).
     */
    private suspend fun loadProgress() {
        val droppedKeys = droppedShows.map { it.key }.toSet()
        val candidates = watchedShows.filter { show ->
            show.key !in droppedKeys && show.plays > 0 && (
                show.totalEps == 0 || show.watchedEps < show.totalEps ||
                    show.status in setOf("returning series", "in production", "planned")
                )
        }.sortedByDescending { it.lastWatchedAt ?: "" }.take(80)
        candidates.chunked(8).forEach { batch ->
            batch.map { show -> scope.async { fetchProgress(show) } }.awaitAll()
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
        scope.launch {
            val key = "$season:$episode"
            val targets = (listOf(item) + watchedShows.filter { it.key == item.key }).distinct()
            targets.forEach { t ->
                t.completedEps = if (watched) t.completedEps + key else t.completedEps - key
                t.watchedEps = (t.watchedEps + if (watched) 1 else -1).coerceAtLeast(0)
                val sp = t.seasonProgress.toMutableMap()
                sp[season]?.let { (c, a) ->
                    sp[season] = (c + if (watched) 1 else -1).coerceAtLeast(0) to a
                }
                t.seasonProgress = sp
                t.plays = (t.plays + if (watched) 1 else -1).coerceAtLeast(0)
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
            if (ok) {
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
            if (ok) loadAll(force = true)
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
            if (ok) loadAll(force = true)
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
            if (ok) loadAll(force = true)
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
            if (ok) loadAll(force = true)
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
        scope.launch {
            val body = JsonObject().apply {
                add(if (item.isShow) "shows" else "movies", JsonArray().apply { add(idsJson(item)) })
            }
            val res = trakt.post("/users/hidden/dropped", body)
            val ok = res.code in 200..299
            if (ok) loadAll(force = true)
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
