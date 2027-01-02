package io.github.monkeyddavid09.trackit.data

import android.content.Context
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Simkl connect (alpha13) — beside Trakt, never instead of it.
 *
 * SAFETY RULES (Rohit: an empty Simkl must never sync back as 0 items):
 *  - Trakt is the primary source of truth. Simkl is additive only.
 *  - First connect = preview counts + explicit confirm, then UPLOAD
 *    TrackIt/Trakt history to Simkl. Nothing is replaced or deleted
 *    locally or on Trakt because of Simkl, ever.
 *  - An empty Simkl account is a no-op locally (upload fills it).
 *  - Ongoing sync is a union merge: marks/ratings/watchlist added on
 *    either side are added to the other. Deletions happen only from an
 *    explicit user action inside TrackIt.
 *  - A local backup file is written automatically before first sync.
 *  - Direction/status is shown plainly in Settings > Sync & backup.
 */
object SimklConfig {
    // Public client ID from the Simkl app registration (2027-01-02,
    // OAuth 2.0 app, redirect urn:ietf:wg:oauth:2.0:oob). Not a
    // secret. Live-verified: POST /oauth2/device returns a PIN;
    // legacy /oauth/pin rejects this ID as an OAuth 2.0 app.
    const val CLIENT_ID =
        "ce0fc64c896a2216cb5e4a389360bb854d99af36fb33611810cb2a467c513f97"
    const val BASE = "https://api.simkl.com"
    val ready get() = CLIENT_ID.isNotBlank()
}

data class SimklPreview(
    val moviesToUpload: Int = 0,
    val episodesToUpload: Int = 0,
    val ratingsToUpload: Int = 0,
    val watchlistToUpload: Int = 0,
    val simklMovies: Int = 0,
    val simklShows: Int = 0,
)

data class SimklSyncState(
    val connected: Boolean = false,
    val username: String = "",
    val status: String = "Not connected",
    val lastSyncAt: Long = 0,
    val progress: Float = -1f, // -1 idle, 0..1 uploading
)

/** Pure union-merge decision: what Simkl adds locally. Empty = no-op. */
fun simklUnionAdditions(
    localImdb: Set<String>, simklImdb: Set<String>,
): Set<String> = simklImdb - localImdb

class SimklClient(context: Context) {
    private val secure = SecureStore(context)
    private val prefs = context.getSharedPreferences("trackit_simkl", Context.MODE_PRIVATE)
    private val http = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(40, TimeUnit.SECONDS)
        .build()

    var accessToken: String?
        get() = secure.get("simkl_access_token")
        set(v) = secure.put("simkl_access_token", v)
    val isConnected get() = !accessToken.isNullOrBlank()
    var username: String
        get() = prefs.getString("username", "") ?: ""
        set(v) = prefs.edit().putString("username", v).apply()
    var lastSyncAt: Long
        get() = prefs.getLong("last_sync_at", 0)
        set(v) = prefs.edit().putLong("last_sync_at", v).apply()
    var initialUploadDone: Boolean
        get() = prefs.getBoolean("initial_upload_done", false)
        set(v) = prefs.edit().putBoolean("initial_upload_done", v).apply()

    var refreshToken: String?
        get() = secure.get("simkl_refresh_token")
        set(v) = secure.put("simkl_refresh_token", v)

    fun disconnect() {
        accessToken = null
        refreshToken = null
        prefs.edit().clear().apply()
    }

    data class Pin(
        val userCode: String, val verificationUrl: String,
        val expiresIn: Int, val deviceCode: String = "",
        val interval: Int = 5,
    )

    /**
     * Simkl Auth V2 device/PIN flow (V1 PIN retires ~Apr 2027):
     * POST /oauth2/device -> user_code for simkl.com/pin, then poll
     * POST /oauth2/token with the device_code. Access token 7 days,
     * refresh token 180 days sliding. Scope media:read media:write
     * must be requested explicitly or writes are rejected.
     */
    suspend fun requestPin(): Pin? {
        if (!SimklConfig.ready) return null
        val body = JsonObject().apply {
            addProperty("client_id", SimklConfig.CLIENT_ID)
            addProperty("scope", "media:read media:write")
        }
        val res = request("POST", "/oauth2/device", body, auth = false)
            ?: return null
        val code = res.s("user_code") ?: return null
        return Pin(
            userCode = code,
            verificationUrl = res.s("verification_uri_complete")
                ?: res.s("verification_uri") ?: "https://simkl.com/pin",
            expiresIn = res.i("expires_in").takeIf { it > 0 } ?: 900,
            deviceCode = res.s("device_code") ?: "",
            interval = res.i("interval").takeIf { it > 0 } ?: 5,
        )
    }

    /** Poll for tokens after the user approves at simkl.com/pin. */
    suspend fun pollToken(deviceCode: String): Boolean {
        if (!SimklConfig.ready || deviceCode.isBlank()) return false
        val body = JsonObject().apply {
            addProperty(
                "grant_type",
                "urn:ietf:params:oauth:grant-type:device_code",
            )
            addProperty("device_code", deviceCode)
            addProperty("client_id", SimklConfig.CLIENT_ID)
        }
        val res = request("POST", "/oauth2/token", body, auth = false)
            ?: return false
        return storeTokens(res)
    }

    private fun storeTokens(res: JsonObject): Boolean {
        val token = res.s("access_token")?.takeIf { it.isNotBlank() }
            ?: return false
        accessToken = token
        res.s("refresh_token")?.takeIf { it.isNotBlank() }
            ?.let { refreshToken = it }
        return true
    }

    /** Refresh the 7-day access token (180-day sliding refresh). */
    suspend fun refreshAccessToken(): Boolean {
        val refresh = refreshToken?.takeIf { it.isNotBlank() }
            ?: return false
        val body = JsonObject().apply {
            addProperty("grant_type", "refresh_token")
            addProperty("refresh_token", refresh)
            addProperty("client_id", SimklConfig.CLIENT_ID)
        }
        val res = request("POST", "/oauth2/token", body, auth = false)
            ?: return false
        return storeTokens(res)
    }

    suspend fun fetchUsername(): String? {
        val res = request("GET", "/users/settings") ?: return null
        val name = res.o("user").s("name") ?: res.o("account").s("name")
        if (!name.isNullOrBlank()) username = name
        return name
    }

    /** Counts currently on Simkl (for preview; never used to delete). */
    suspend fun fetchCounts(): Pair<Int, Int> {
        val movies = request("GET", "/sync/all-items/movies/all")
        val shows = request("GET", "/sync/all-items/shows/all")
        return countItems(movies, "movies") to countItems(shows, "shows")
    }

    private fun countItems(root: JsonObject?, key: String): Int =
        root.arr(key).size

    suspend fun uploadHistory(body: JsonObject): Boolean =
        request("POST", "/sync/history", body) != null

    suspend fun uploadRatings(body: JsonObject): Boolean =
        request("POST", "/sync/ratings", body) != null

    suspend fun addToWatchlist(body: JsonObject): Boolean =
        request("POST", "/sync/add-to-list", body) != null

    private suspend fun request(
        method: String, path: String, body: JsonObject? = null,
        auth: Boolean = true,
    ): JsonObject? = withContext(Dispatchers.IO) {
        runCatching {
            val builder = Request.Builder()
                .url(
                    SimklConfig.BASE + path +
                        (if ("?" in path) "&" else "?") +
                        "client_id=" + SimklConfig.CLIENT_ID +
                        "&app-name=trackit&app-version=2.0.0-alpha13"
                )
                .header("Content-Type", "application/json")
                .header("simkl-api-key", SimklConfig.CLIENT_ID)
                .header("User-Agent", "trackit/2.0.0-alpha13")
            if (auth) accessToken?.let {
                builder.header("Authorization", "Bearer $it")
            }
            when (method) {
                "POST" -> builder.post(
                    (body?.toString() ?: "{}")
                        .toRequestBody("application/json".toMediaType())
                )
                else -> builder.get()
            }
            http.newCall(builder.build()).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val text = resp.body?.string().orEmpty()
                if (text.isBlank()) JsonObject()
                else runCatching {
                    JsonParser.parseString(text).takeIf { it.isJsonObject }
                        ?.asJsonObject
                }.getOrNull()
            }
        }.getOrNull()
    }
}

/** Simkl ids block from a library item (imdb/tmdb/trakt, whichever exist). */
fun simklIds(item: MediaItem): JsonObject = JsonObject().apply {
    item.imdb?.takeIf { it.startsWith("tt") }?.let { addProperty("imdb", it) }
    item.tmdb?.let { addProperty("tmdb", it.toString()) }
    // Simkl accepts no numeric Trakt ID (only traktslug); imdb/tmdb
    // plus title+year resolve server-side.
}

fun simklHasIds(item: MediaItem): Boolean =
    !item.imdb.isNullOrBlank() || item.tmdb != null

/**
 * Build Simkl /sync/history bodies from the Trakt library, chunked.
 * Movies carry watched_at; episodes are grouped by show/season from
 * watch history so every episode keeps its real watched date.
 * Dedupe: Simkl ignores already-watched items on re-upload, and we
 * dedupe locally by imdb/trakt id before sending.
 */
fun simklHistoryBodies(store: Store, chunkSize: Int = 100): List<JsonObject> {
    val bodies = mutableListOf<JsonObject>()
    val movies = store.watchedMovies.filter(::simklHasIds)
        .distinctBy { it.imdb ?: "trakt:${it.traktId}" }
    movies.chunked(chunkSize).forEach { chunk ->
        bodies += JsonObject().apply {
            add("movies", JsonArray().apply {
                chunk.forEach { movie ->
                    add(JsonObject().apply {
                        addProperty("title", movie.title)
                        movie.year?.let { addProperty("year", it) }
                        movie.lastWatchedAt?.let { addProperty("watched_at", it) }
                        add("ids", simklIds(movie))
                    })
                }
            })
        }
    }
    // Episodes from history, grouped show -> season -> episodes.
    val showByTrakt = store.watchedShows.associateBy { it.traktId }
    val episodes = store.history.filter { it.type == "episode" && it.season != null }
    val byShow = episodes.groupBy { it.traktId }
    byShow.entries.chunked(20).forEach { chunk ->
        bodies += JsonObject().apply {
            add("shows", JsonArray().apply {
                chunk.forEach { (traktId, eps) ->
                    val show = showByTrakt[traktId]
                    add(JsonObject().apply {
                        addProperty("title", show?.title ?: eps.first().title)
                        (show?.year ?: eps.first().year)?.let { addProperty("year", it) }
                        add("ids", JsonObject().apply {
                            show?.imdb?.let { addProperty("imdb", it) }
                            show?.tmdb?.let { addProperty("tmdb", it.toString()) }
                        })
                        add("seasons", JsonArray().apply {
                            eps.groupBy { it.season!! }.toSortedMap()
                                .forEach { (season, seasonEps) ->
                                    add(JsonObject().apply {
                                        addProperty("number", season)
                                        add("episodes", JsonArray().apply {
                                            seasonEps.distinctBy { it.episode }
                                                .sortedBy { it.episode ?: 0 }
                                                .forEach { ep ->
                                                    add(JsonObject().apply {
                                                        addProperty("number", ep.episode ?: 0)
                                                        addProperty("watched_at", ep.watchedAt)
                                                    })
                                                }
                                        })
                                    })
                                }
                        })
                    })
                }
            })
        }
    }
    return bodies
}

fun simklRatingsBody(store: Store): JsonObject = JsonObject().apply {
    val movies = store.watchedMovies.filter { it.userRating > 0 && simklHasIds(it) }
    val shows = store.watchedShows.filter { it.userRating > 0 && simklHasIds(it) }
    if (movies.isNotEmpty()) add("movies", JsonArray().apply {
        movies.forEach { movie ->
            add(JsonObject().apply {
                addProperty("rating", movie.userRating)
                add("ids", simklIds(movie))
            })
        }
    })
    if (shows.isNotEmpty()) add("shows", JsonArray().apply {
        shows.forEach { show ->
            add(JsonObject().apply {
                addProperty("rating", show.userRating)
                add("ids", simklIds(show))
            })
        }
    })
}

fun simklWatchlistBody(store: Store): JsonObject = JsonObject().apply {
    fun entries(items: List<MediaItem>) = JsonArray().apply {
        items.filter(::simklHasIds).forEach { item ->
            add(JsonObject().apply {
                addProperty("to", "plantowatch")
                add("ids", simklIds(item))
            })
        }
    }
    if (store.watchlistMovies.isNotEmpty()) add("movies", entries(store.watchlistMovies))
    if (store.watchlistShows.isNotEmpty()) add("shows", entries(store.watchlistShows))
}

fun simklPreview(store: Store, simklMovies: Int, simklShows: Int): SimklPreview =
    SimklPreview(
        moviesToUpload = store.watchedMovies.count(::simklHasIds),
        episodesToUpload = store.history.count { it.type == "episode" },
        ratingsToUpload = (store.watchedMovies + store.watchedShows)
            .count { it.userRating > 0 },
        watchlistToUpload = store.watchlistMovies.size + store.watchlistShows.size,
        simklMovies = simklMovies,
        simklShows = simklShows,
    )

/** Automatic local backup before first Simkl sync. Returns file name. */
fun writePreSimklBackup(context: Context, store: Store): String? = runCatching {
    val dir = File(context.filesDir, "backups").apply { mkdirs() }
    val name = "trackit-pre-simkl-" +
        java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ENGLISH)
            .format(java.util.Date()) + ".json"
    File(dir, name).writeText(store.backupJson())
    name
}.getOrNull()
