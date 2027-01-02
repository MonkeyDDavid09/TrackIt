package io.github.monkeyddavid09.trackit.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.gson.JsonObject
import io.github.monkeyddavid09.trackit.data.Availability
import io.github.monkeyddavid09.trackit.data.AvailabilityFetcher
import io.github.monkeyddavid09.trackit.data.BoxOffice
import io.github.monkeyddavid09.trackit.data.CrashLog
import io.github.monkeyddavid09.trackit.data.BoxOfficeFetcher
import io.github.monkeyddavid09.trackit.data.EpisodeItem
import io.github.monkeyddavid09.trackit.data.Franchise
import io.github.monkeyddavid09.trackit.data.FranchiseFetcher
import io.github.monkeyddavid09.trackit.data.FillerFetcher
import io.github.monkeyddavid09.trackit.data.FillerInfo
import io.github.monkeyddavid09.trackit.data.FillerType
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.absoluteEpisode
import io.github.monkeyddavid09.trackit.data.ExternalRatings
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.RatingsFetcher
import io.github.monkeyddavid09.trackit.data.MetadataFetcher
import io.github.monkeyddavid09.trackit.data.MoctaleFetcher
import io.github.monkeyddavid09.trackit.data.MoctaleMeter
import io.github.monkeyddavid09.trackit.data.moctaleSearchUrl
import io.github.monkeyddavid09.trackit.data.PersonItem
import io.github.monkeyddavid09.trackit.data.SeasonItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.TmdbDetail
import io.github.monkeyddavid09.trackit.data.TmdbFetcher
import io.github.monkeyddavid09.trackit.data.mergeAvailability
import io.github.monkeyddavid09.trackit.data.arr
import io.github.monkeyddavid09.trackit.data.d
import io.github.monkeyddavid09.trackit.data.i
import io.github.monkeyddavid09.trackit.data.imgUrl
import io.github.monkeyddavid09.trackit.data.l
import io.github.monkeyddavid09.trackit.data.o
import io.github.monkeyddavid09.trackit.data.parseImages
import io.github.monkeyddavid09.trackit.data.parseMedia
import io.github.monkeyddavid09.trackit.data.s
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch


/**
 * Alpha12: every parallel detail fetch runs guarded. In alpha11.1 an
 * uncaught exception in any child launch{} of LaunchedEffect (ratings,
 * Moctale WebView, availability, box office, franchise, metadata, Trakt
 * full/people/related) propagated and closed the app on movie open.
 * Now a failing section records itself in CrashLog and hides; the page
 * and the app stay open. Cancellation still passes through.
 */
private fun CoroutineScope.safeLaunch(
    context: android.content.Context, where: String,
    block: suspend CoroutineScope.() -> Unit,
) {
    launch {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (t: Throwable) {
            CrashLog.recordSection(context, where, t)
        }
    }
}

@Composable
fun DetailScreen(
    store: Store, initial: MediaItem,
    onBack: () -> Unit, onOpen: (MediaItem) -> Unit,
    onOpenUniverse: (io.github.monkeyddavid09.trackit.data.FranchiseRail, MediaItem) -> Unit =
        { _, _ -> },
    onOpenComments: (MediaItem) -> Unit = {},
    seededRatings: ExternalRatings? = null, // QA screenshots only
    seededMoctale: MoctaleMeter? = null, // QA screenshots only
    seededAvailability: Availability? = null, // QA screenshots only
    seededBoxOffice: BoxOffice? = null, // QA screenshots only
    seededFranchise: Franchise? = null, // QA screenshots only
    seededFiller: FillerInfo? = null, // QA screenshots only
    seededSeasons: List<SeasonItem> = emptyList(), // QA screenshots only
) {
    val context = LocalContext.current
    var item by remember(initial.key) { mutableStateOf(initial) }
    val cast = remember { mutableStateListOf<PersonItem>() }
    val related = remember { mutableStateListOf<MediaItem>() }
    val seasons = remember { mutableStateListOf<SeasonItem>().apply { addAll(seededSeasons) } }
    var expandedSeason by remember { mutableStateOf<Int?>(seededSeasons.firstOrNull()?.number) }
    var synopsisExpanded by remember { mutableStateOf(false) }
    var castExpanded by remember { mutableStateOf(false) }
    var showRate by remember { mutableStateOf(false) }
    var showMore by remember { mutableStateOf(false) }
    var showTrailer by remember { mutableStateOf(false) }
    var confirmAction by remember { mutableStateOf<Pair<String, () -> Unit>?>(null) }
    var imageTab by remember { mutableStateOf(0) }
    var toast by remember { mutableStateOf<String?>(null) }
    // External ratings (IMDb/Metacritic/RT), keyless — see Ratings.kt.
    var external by remember(initial.key) { mutableStateOf(seededRatings) }
    var ratingsLoading by remember(initial.key) { mutableStateOf(false) }
    var castLoading by remember(initial.key) { mutableStateOf(true) }
    var seasonsLoading by remember(initial.key) { mutableStateOf(initial.isShow) }
    val episodesLoaded = remember(initial.key) { mutableStateListOf<Int>() }
    // Recompose header/buttons when progress changes (mark-next etc.).
    @Suppress("UNUSED_EXPRESSION") store.progressVersion

    var moctale by remember(initial.key) { mutableStateOf(seededMoctale) }
    var moctaleDone by remember(initial.key) { mutableStateOf(seededMoctale != null) }
    // Alpha11 enrichment: async + parallel + cached; page paints first.
    var availability by remember(initial.key) { mutableStateOf(seededAvailability) }
    var availabilityDone by remember(initial.key) {
        mutableStateOf(seededAvailability != null)
    }
    var boxOffice by remember(initial.key) { mutableStateOf(seededBoxOffice) }
    var boxOfficeDone by remember(initial.key) {
        mutableStateOf(seededBoxOffice != null)
    }
    var detailRefreshing by remember(initial.key) { mutableStateOf(false) }
    var franchise by remember(initial.key) { mutableStateOf(seededFranchise) }
    var tmdb by remember(initial.key) { mutableStateOf<TmdbDetail?>(null) }
    var filler by remember(initial.key) { mutableStateOf(seededFiller) }
    val detailScope = androidx.compose.runtime.rememberCoroutineScope()
    LaunchedEffect(item.key, item.imdb) {
        // Ratings + Moctale in parallel with the rest of the page.
        // Keyed on imdb too: if the library item lacked an IMDb id, the
        // fresh detail copy supplies it and ratings then load.
        safeLaunch(context, "detail") {
            if (external == null) {
                ratingsLoading = true
                external = RatingsFetcher.fetch(context, item)
                ratingsLoading = false
            }
        }
        // Alpha16: warm the persistent Moctale session immediately
        // on detail open so Cloudflare clearance starts early.
        safeLaunch(context, "detail") {
            // Alpha19: let first paint + TMDB land before WebView CPU.
            kotlinx.coroutines.delay(700)
            MoctaleFetcher.warmUp(context)
            if (moctale == null) {
                moctale = MoctaleFetcher.fetch(context, item)
            }
            moctaleDone = true
        }
        safeLaunch(context, "detail") {
            if (availability == null) {
                availability = AvailabilityFetcher.fetch(context, item, store.region)
            }
            availability = mergeAvailability(availability, tmdb?.providers)
            availabilityDone = true
        }
        // Alpha18 TMDB primary metadata; failure -> existing sources.
        safeLaunch(context, "detail") {
            val detail = TmdbFetcher.fetchDetail(context, item, store.region)
            if (detail != null) {
                tmdb = detail
                if (!store.useTraktMetadata) {
                    val updated = item.copy(
                        overview = detail.overview.ifBlank { item.overview },
                        genres = detail.genres.ifEmpty { item.genres },
                        runtime = if (detail.runtimeMin > 0) detail.runtimeMin else item.runtime,
                        status = detail.status.ifBlank { item.status ?: "" },
                        tmdb = detail.tmdbId,
                        imdb = item.imdb ?: detail.imdbId,
                    )
                    updated.poster = detail.poster ?: item.poster
                    updated.fanart = detail.backdrop ?: item.fanart
                    updated.logo = detail.logo ?: item.logo
                    updated.thumb = item.thumb
                    updated.userRating = item.userRating
                    updated.watched = item.watched; updated.plays = item.plays
                    updated.lastWatchedAt = item.lastWatchedAt
                    updated.watchedEps = item.watchedEps; updated.totalEps = item.totalEps
                    updated.seasonProgress = item.seasonProgress
                    updated.nextSeason = item.nextSeason; updated.nextEpisode = item.nextEpisode
                    updated.nextTitle = item.nextTitle; updated.nextAired = item.nextAired
                    updated.completedEps = item.completedEps
                    updated.progressLoaded = item.progressLoaded
                    updated.favorite = item.favorite
                    item = updated
                }
                if (detail.cast.isNotEmpty()) {
                    cast.clear(); cast.addAll(detail.cast); castLoading = false
                }
                if (detail.related.isNotEmpty() && related.isEmpty()) {
                    related.addAll(detail.related)
                }
                availability = mergeAvailability(availability, detail.providers)
                if (item.isShow && detail.seasons.isNotEmpty() && seasons.isEmpty()) {
                    seasons.addAll(detail.seasons
                        .filter { store.showSpecials || it.number > 0 }
                        .sortedByDescending { it.number })
                    seasonsLoading = false
                }
                // Collection membership as franchise fallback only.
                if (franchise == null && detail.collectionId != null) {
                    val members = TmdbFetcher.fetchCollection(context, detail.collectionId)
                    if (!members.isNullOrEmpty() && members.size >= 2) {
                        franchise = Franchise(listOf(
                            io.github.monkeyddavid09.trackit.data.FranchiseRail(
                                name = detail.collectionName ?: "Collection",
                                members = members, source = "TMDB",
                            )
                        ))
                    }
                }
            }
        }
        safeLaunch(context, "detail") {
            if (!item.isShow && !boxOfficeDone) {
                // Partial figures paint as soon as Wikipedia/Wikidata
                // land; Sacnilk India figures merge in after.
                boxOffice = BoxOfficeFetcher.fetch(context, item, onPartial = { partial ->
                    if (boxOffice == null) boxOffice = partial
                }) ?: boxOffice
                boxOfficeDone = true
            }
        }
        safeLaunch(context, "detail") {
            kotlinx.coroutines.delay(900) // below-the-fold, stagger fan-out
            if (franchise == null) {
                franchise = FranchiseFetcher.fetch(context, item)
            }
        }
        safeLaunch(context, "detail") {
            // Anime filler badges (badge only, never auto-skip).
            if (item.isShow && filler == null) {
                filler = FillerFetcher.fetch(context, item)
            }
        }
        // Primary metadata = TMDB-derived (Cinemeta/Streamx meta) unless
        // the user turned "Use Trakt for metadata" ON (Cinopsys parity).
        // Trakt remains library/tracking/sync either way.
        safeLaunch(context, "detail") {
            kotlinx.coroutines.delay(1200)
            // Alpha19: TMDB (alpha18) supersedes keyless metadata;
            // only fetch it if TMDB hasn't landed.
            if (!store.useTraktMetadata && tmdb == null) {
                val meta = MetadataFetcher.fetch(context, item)
                if (meta != null) {
                    val updated = item.copy(
                        title = meta.title ?: item.title,
                        overview = meta.overview ?: item.overview,
                        genres = meta.genres.ifEmpty { item.genres },
                        runtime = if (meta.runtimeMin > 0) meta.runtimeMin else item.runtime,
                    )
                    updated.poster = meta.poster ?: item.poster
                    updated.fanart = meta.backdrop ?: item.fanart
                    updated.logo = meta.logo ?: item.logo
                    updated.thumb = item.thumb
                    updated.userRating = item.userRating
                    updated.watched = item.watched; updated.plays = item.plays
                    updated.lastWatchedAt = item.lastWatchedAt
                    updated.watchedEps = item.watchedEps; updated.totalEps = item.totalEps
                    updated.seasonProgress = item.seasonProgress
                    updated.nextSeason = item.nextSeason; updated.nextEpisode = item.nextEpisode
                    updated.nextTitle = item.nextTitle; updated.nextAired = item.nextAired
                    updated.completedEps = item.completedEps
                    updated.progressLoaded = item.progressLoaded
                    updated.favorite = item.favorite
                    item = updated
                    // TMDB cast names when Trakt people haven't landed;
                    // Trakt headshots/characters replace them when they do.
                    if (cast.isEmpty() && meta.castNames.isNotEmpty()) {
                        cast.addAll(
                            meta.directors.map { PersonItem(it, "Director") } +
                                meta.castNames.map { PersonItem(it, "") }
                        )
                        castLoading = false
                    }
                }
            }
        }
    }

    val inWatchlist = (store.watchlistMovies + store.watchlistShows).any { it.key == item.key }
    val isWatched = item.watched ||
        (store.watchedMovies + store.watchedShows).any { it.key == item.key }
    val isFavorite = item.favorite ||
        (store.favoriteMovies + store.favoriteShows).any { it.key == item.key }

    // Detail renders instantly from the library item already in hand;
    // every section below fetches in PARALLEL (cached 12h) and paints as
    // it lands — alpha7 was a sequential waterfall (full -> people ->
    // lists -> related -> progress -> all-episodes seasons).
    LaunchedEffect(item.key) {
        val kind = if (item.isShow) "shows" else "movies"
        safeLaunch(context, "detail") {
            val full = store.cachedTrakt("/$kind/${item.traktId}?extended=full,images")
                as? JsonObject
            if (full != null) {
                val fresh = parseMedia(item.type, full)
                fresh.userRating = store.ratingOf(item)
                fresh.watched = isWatched; fresh.plays = item.plays
                fresh.lastWatchedAt = item.lastWatchedAt
                fresh.watchedEps = item.watchedEps; fresh.totalEps = item.totalEps
                fresh.seasonProgress = item.seasonProgress
                fresh.nextSeason = item.nextSeason; fresh.nextEpisode = item.nextEpisode
                fresh.nextTitle = item.nextTitle; fresh.nextAired = item.nextAired
                fresh.completedEps = item.completedEps; fresh.progressLoaded = item.progressLoaded
                fresh.favorite = isFavorite
                if (fresh.poster.isNullOrBlank()) fresh.poster = item.poster
                if (fresh.fanart.isNullOrBlank()) fresh.fanart = item.fanart
                if (!store.useTraktMetadata && item.poster != null &&
                    item.poster!!.contains("metahub.space")
                ) {
                    // TMDB artwork already applied: keep it, take only
                    // tracking/status fields from the Trakt copy.
                    fresh.poster = item.poster
                    fresh.fanart = item.fanart ?: fresh.fanart
                    fresh.logo = item.logo ?: fresh.logo
                }
                item = fresh
            }
        }
        safeLaunch(context, "detail") {
            val people = store.cachedTrakt("/$kind/${item.traktId}/people?extended=full,images")
                as? JsonObject
            val parsed = mutableListOf<PersonItem>()
            people?.arr("crew")?.forEach { el ->
                val o = el as? JsonObject ?: return@forEach
                o.arr("directing").forEach { dEl ->
                    val d = dEl as? JsonObject ?: return@forEach
                    val person = d.o("person") ?: return@forEach
                    parsed.add(PersonItem(
                        name = person.s("name") ?: "", role = d.s("job") ?: "Director",
                        headshot = parseImages(person, "headshot"),
                        traktId = person.o("ids").l("trakt"),
                    ))
                }
            }
            people?.arr("cast")?.forEach { el ->
                val o = el as? JsonObject ?: return@forEach
                val person = o.o("person") ?: return@forEach
                parsed.add(PersonItem(
                    name = person.s("name") ?: "",
                    role = o.s("character") ?: o.arr("characters").firstOrNull()?.asString ?: "",
                    headshot = parseImages(person, "headshot"),
                    traktId = person.o("ids").l("trakt"),
                ))
            }
            if (tmdb?.cast.isNullOrEmpty() && parsed.isNotEmpty()) {
                cast.clear(); cast.addAll(parsed)
            }
            castLoading = false
        }
        safeLaunch(context, "detail") {
            val rel = (store.cachedTrakt(
                "/$kind/${item.traktId}/related?extended=full,images&limit=20"
            ) as? com.google.gson.JsonArray)?.toList() ?: emptyList()
            if (related.isEmpty()) {
            related.addAll(rel.mapNotNull { el ->
                (el as? JsonObject)?.let { parseMedia(item.type, it) }
            })
            }
        }
        if (item.isShow) {
            safeLaunch(context, "detail") { store.fetchProgress(item) }
            safeLaunch(context, "detail") {
                // Season metadata only — episodes lazy-load per season on
                // expand (a 1,100-episode show must not block the page).
                val sArr = (store.cachedTrakt(
                    "/shows/${item.traktId}/seasons?extended=full,images"
                ) as? com.google.gson.JsonArray)?.toList() ?: emptyList()
                val traktSeasons = sArr.mapNotNull { el ->
                    val o = el as? JsonObject ?: return@mapNotNull null
                    val num = o.i("number")
                    SeasonItem(
                        number = num, title = o.s("title") ?: "Season $num",
                        rating = o.d("rating"), episodeCount = o.i("episode_count"),
                        airedEpisodes = o.i("aired_episodes"),
                        poster = parseImages(o, "poster"),
                        overview = o.s("overview") ?: "",
                    )
                }.filter { store.showSpecials || it.number > 0 }
                // TMDB seasons primary (posters/overviews); Trakt aired
                // counts merged in. Either source alone still paints.
                val tmdbSeasons = tmdb?.seasons.orEmpty()
                    .filter { store.showSpecials || it.number > 0 }
                val merged = if (tmdbSeasons.isNotEmpty()) {
                    tmdbSeasons.map { ts ->
                        val tr = traktSeasons.firstOrNull { it.number == ts.number }
                        ts.copy(
                            airedEpisodes = tr?.airedEpisodes?.takeIf { it > 0 }
                                ?: ts.episodeCount,
                            rating = if (ts.rating > 0) ts.rating else tr?.rating ?: 0.0,
                        )
                    }
                } else traktSeasons
                if (merged.isNotEmpty()) {
                    seasons.clear()
                    seasons.addAll(merged.sortedByDescending { it.number })
                }
                seasonsLoading = false
            }
        }
    }

    // Lazy episode load for the expanded season.
    LaunchedEffect(expandedSeason) {
        val sn = expandedSeason ?: return@LaunchedEffect
        if (sn in episodesLoaded) return@LaunchedEffect
        val season = seasons.firstOrNull { it.number == sn } ?: return@LaunchedEffect
        val eps = io.github.monkeyddavid09.trackit.data.guardedSection(context, "episodes") {
            store.seasonEpisodes(item.traktId, sn)
        } ?: return@LaunchedEffect
        val tmdbEps = TmdbFetcher.fetchSeasonEpisodes(context, item, sn)
            .orEmpty().associateBy { it.number }
        season.episodes = eps.mapNotNull { eEl ->
            val e = eEl as? JsonObject ?: return@mapNotNull null
            EpisodeItem(
                season = e.i("season").takeIf { it >= 0 } ?: sn,
                number = e.i("number"),
                title = e.s("title")?.takeIf { it.isNotBlank() } ?: tmdbEps[e.i("number")]?.title ?: "",
                overview = e.s("overview")?.takeIf { it.isNotBlank() } ?: tmdbEps[e.i("number")]?.overview ?: "",
                rating = e.d("rating"), firstAired = e.s("first_aired"),
                runtime = e.i("runtime").takeIf { it > 0 }
                    ?: tmdbEps[e.i("number")]?.runtime ?: 0,
                thumb = tmdbEps[e.i("number")]?.thumb
                    ?: parseImages(e, "screenshot"),
                watched = "${e.i("season")}:${e.i("number")}" in item.completedEps,
                traktId = e.o("ids").l("trakt"),
            )
        }
        if (season.episodes.isEmpty() && tmdbEps.isNotEmpty()) {
            season.episodes = tmdbEps.values.sortedBy { it.number }.map { ep ->
                ep.copy(watched = "${ep.season}:${ep.number}" in item.completedEps)
            }
        }
        episodesLoaded.add(sn)
    }

    @OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = detailRefreshing,
        onRefresh = {
            // Alpha17 pull-to-refresh: bypass box-office cache
            // (live Sacnilk) and re-pull ratings/Moctale.
            detailRefreshing = true
            detailScope.launch {
                if (!item.isShow) {
                    boxOffice = BoxOfficeFetcher.fetch(
                        context, item, forceRefresh = true,
                    ) ?: boxOffice
                    boxOfficeDone = true
                }
                detailRefreshing = false
            }
        },
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        // Backdrop header
        item {
            Box(Modifier.fillMaxWidth().height(300.dp)) {
                Poster(item.fanart ?: item.poster, Modifier.fillMaxSize(), radius = 0, wide = true)
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.25f), Color.Transparent, C.Bg)
                        )
                    )
                )
                Row(
                    Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    GlassCircle { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.size(52.dp).clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                            .clickable {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, "${item.title} (${item.year ?: ""}) — tracked with TrackIt")
                                }
                                context.startActivity(Intent.createChooser(share, "Share"))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Share, "Share", tint = Color.White, modifier = Modifier.size(22.dp))
                    }
                }
                // back click target overlay (left circle)
                Box(
                    Modifier.padding(top = 48.dp, start = 16.dp).size(52.dp)
                        .clip(CircleShape).clickable { onBack() }
                )
                if (!item.trailer.isNullOrBlank() || tmdb?.videos?.isNotEmpty() == true) {
                    Row(
                        Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 18.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .clickable {
                                if (store.inAppTrailer) showTrailer = true
                                else runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.trailer)))
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Watch trailer", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
        // Poster + info card
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp)
                    .clip(RoundedCornerShape(20.dp)).background(C.Card)
                    .padding(14.dp),
            ) {
                Poster(item.poster, Modifier.size(96.dp, 144.dp), radius = 10)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.genres.joinToString(" • ") { genreLabel(it) },
                            color = C.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f),
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Text("ⓘ", color = C.Text, fontSize = 17.sp)
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                                    when (store.animeTitleLang) {
                                        "Romaji" -> external?.animeRomaji ?: item.title
                                        "Native" -> external?.animeNative ?: item.title
                                        "English" -> external?.animeEnglish ?: item.title
                                        else -> item.title
                                    },
                                    color = C.Text, fontSize = 22.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp, maxLines = 3, overflow = TextOverflow.Ellipsis,
                                )
                    Spacer(Modifier.height(12.dp))
                    // FlowRow: long network names (Netflix) wrap as whole chips,
                    // never squeezed into vertical letters.
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item.certification?.let { Chip(it, Color(0xFF2C2C2E), Color.White) }
                        statusLabel(item.status)?.let {
                            Chip(it, Color(0xFF4A2410), Color(0xFFF59E0B))
                        }
                        item.network?.let { Chip(it, Color(0xFF2C2C2E), Color.White) }
                        // Alpha14: filler mentioned right in the header.
                        if (item.isShow && filler != null && !filler!!.isEmpty) {
                            Chip(
                                "${filler!!.fillerPercent}% filler",
                                Color(0xFF4A2410), Color(0xFFF59E0B),
                            )
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text(
                        buildString {
                            if (item.isShow) {
                                if (item.runtime > 0) append("${item.runtime} min/ep")
                                if (item.airedEpisodes > 0) append(" • ${item.airedEpisodes} eps")
                                item.year?.let { append(" • $it") }
                            } else {
                                if (item.runtime > 0) append("${item.runtime / 60} hr ${item.runtime % 60} min")
                                item.released?.let { append(" • ${fmtDate(it)}") }
                            }
                        },
                        color = C.Muted, fontSize = 13.sp,
                    )
                }
            }
            // Next-episode filler warning (alpha14).
            if (item.isShow && filler != null && !filler!!.isEmpty &&
                item.nextSeason != null && item.nextEpisode != null
            ) {
                val counts = seasons.associate {
                    it.number to maxOf(it.episodeCount, it.airedEpisodes)
                }
                val nextType = filler!!.typeFor(
                    io.github.monkeyddavid09.trackit.data.absoluteEpisode(
                        item.nextSeason!!, item.nextEpisode!!, counts,
                    )
                )
                if (nextType == FillerType.FILLER ||
                    nextType == FillerType.RECAP || nextType == FillerType.MIXED
                ) {
                    Spacer(Modifier.height(12.dp))
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF4A2410))
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "⚠ Next episode S${item.nextSeason}E${item.nextEpisode} " +
                                "is ${nextType.label.lowercase()} · " +
                                "${filler!!.fillerCount} filler of " +
                                "${filler!!.total} eps (${filler!!.fillerPercent}%)",
                            color = Color(0xFFF59E0B), fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            // Ratings pills like Cinopsys, in the user's Customization
            // order. NO Moctale pill (alpha9): the whole Moctale Meter
            // section sits directly below this row.
            val ext = external
            fun openUrl(url: String?) {
                if (!url.isNullOrBlank()) runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                store.ratingsOrder.forEach { source ->
                    when (source) {
                        "Trakt" -> {
                            item {
                                RatingPill(
                                    badge = {
                                        Box(
                                            Modifier.size(22.dp).clip(RoundedCornerShape(6.dp)).background(C.Pink),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                                        }
                                    },
                                    value = String.format("%.1f", item.rating),
                                ) {
                                    openUrl(
                                        if (item.isShow) "https://trakt.tv/shows/${item.slug}"
                                        else "https://trakt.tv/movies/${item.slug}"
                                    )
                                }
                            }
                            if (item.votes > 0) {
                                item {
                                    Text("${item.votes} votes", color = C.Muted, fontSize = 12.sp, maxLines = 1, softWrap = false)
                                }
                            }
                        }
                        "IMDb" -> if (ext?.imdb != null) {
                            item {
                                RatingPill(
                                    badge = {
                                        Box(
                                            Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFFF5C518))
                                                .padding(horizontal = 5.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("IMDb", color = Color.Black, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                        }
                                    },
                                    value = String.format("%.1f", ext.imdb),
                                ) { openUrl(ext.imdbUrl) }
                            }
                        }
                        "Metacritic" -> if (ext?.metacritic != null) {
                            item {
                                RatingPill(
                                    badge = {
                                        Box(
                                            Modifier.size(22.dp).clip(CircleShape).background(Color(0xFFFFCC34)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("M", color = Color.Black, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                                        }
                                    },
                                    value = "${ext.metacritic}",
                                ) { openUrl(ext.metacriticUrl) }
                            }
                        }
                        "Rotten Tomatoes" -> if (ext?.rtScore != null || ext?.rtAverage != null) {
                            item {
                                RatingPill(
                                    badge = { Text("🍅", fontSize = 17.sp) },
                                    value = if (ext.rtScore != null) "${ext.rtScore}%"
                                        else String.format("%.1f/10", ext.rtAverage),
                                ) { openUrl(ext.rtUrl) }
                            }
                        }
                        "Letterboxd" -> if (ext?.letterboxd != null) {
                            item {
                                RatingPill(
                                    badge = {
                                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                            listOf(
                                                Color(0xFF00E054), Color(0xFF40BCF4),
                                                Color(0xFFFF8000),
                                            ).forEach { dot ->
                                                Box(
                                                    Modifier.size(9.dp).clip(CircleShape)
                                                        .background(dot)
                                                )
                                            }
                                        }
                                    },
                                    value = String.format("%.2f/5", ext.letterboxd),
                                ) { openUrl(ext.letterboxdUrl) }
                            }
                        }
                        "RT Audience" -> if (ext?.rtAudience != null) {
                            item {
                                RatingPill(
                                    badge = { Text("🍿", fontSize = 17.sp) },
                                    value = "${ext.rtAudience}%",
                                ) { openUrl(ext.rtUrl) }
                            }
                        }
                        "AniList" -> if (ext?.anilist != null) {
                            item {
                                RatingPill(
                                    badge = {
                                        Box(
                                            Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF02A9FF))
                                                .padding(horizontal = 5.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("AniList", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                        }
                                    },
                                    value = "${ext.anilist}%",
                                ) { openUrl(ext.anilistUrl) }
                            }
                        }
                        "TVmaze" -> if (ext?.tvmaze != null) {
                            item {
                                RatingPill(
                                    badge = {
                                        Box(
                                            Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFF3C948B))
                                                .padding(horizontal = 5.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("TVmaze", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                                        }
                                    },
                                    value = String.format("%.1f", ext.tvmaze),
                                ) { openUrl(ext.tvmazeUrl) }
                            }
                        }
                        "You" -> if (store.ratingOf(item) > 0) {
                            item {
                                Row(
                                    Modifier.clip(RoundedCornerShape(999.dp)).background(C.BlueBadge)
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Filled.Star, null, tint = Color.White, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("You: ${store.ratingOf(item)}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
                if (ratingsLoading && ext == null) {
                    item { RatingsShimmerPill() }
                }
            }
            // Whole Moctale Meter section directly below the ratings row.
            Spacer(Modifier.height(14.dp))
            MoctaleMeterSection(
                meter = moctale, done = moctaleDone,
                link = moctale?.url
                    ?: MoctaleFetcher.cachedUrl(context, item)
                    ?: moctaleSearchUrl(item),
                onOpen = { openUrl(it) },
            )
            Spacer(Modifier.height(16.dp))
            // Action buttons
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (item.isShow) {
                    ActionButton(
                        label = if (isWatched) "Watching" else "Start watching",
                        icon = { Icon(Icons.Filled.PlayArrow, null, tint = C.Accent, modifier = Modifier.size(19.dp)) },
                        filled = true,
                        modifier = Modifier.weight(if (isWatched) 0.9f else 1.1f),
                        fontSize = if (isWatched) 16 else 15,
                    ) {
                        val s = item.nextSeason ?: 1; val e = item.nextEpisode ?: 1
                        store.markWatched(item, s, e) { ok -> toast = if (ok) "Marked S${s}E$e watched" else "Could not update Trakt" }
                    }
                    ActionButton(
                        label = "Mark as watched",
                        icon = { Icon(Icons.Filled.Check, null, tint = C.Text, modifier = Modifier.size(19.dp)) },
                        filled = false, modifier = Modifier.weight(1.25f),
                    ) {
                        store.markWatched(item) { ok -> toast = if (ok) "Marked as watched" else "Could not update Trakt" }
                    }
                } else {
                    ActionButton(
                        label = if (isWatched) "Watched" else "Mark as watched",
                        icon = { Icon(Icons.Filled.Check, null, tint = C.Text, modifier = Modifier.size(20.dp)) },
                        filled = isWatched, modifier = Modifier.weight(1.2f),
                    ) {
                        if (isWatched) {
                            val remove = {
                                store.removeWatched(item) { ok -> toast = if (ok) "Removed from watched" else "Could not update Trakt" }
                            }
                            if (store.confirmDeletions) {
                                confirmAction = "Remove ${item.title} from watched?" to remove
                            } else remove()
                        }
                        else store.markWatched(item) { ok -> toast = if (ok) "Marked as watched" else "Could not update Trakt" }
                    }
                    ActionButton(
                        label = "Watchlist",
                        icon = {
                            Icon(
                                if (inWatchlist) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                null, tint = C.Accent, modifier = Modifier.size(20.dp),
                            )
                        },
                        filled = inWatchlist, modifier = Modifier.weight(1f),
                    ) {
                        store.setWatchlist(item, !inWatchlist) { ok ->
                            toast = if (ok) (if (inWatchlist) "Removed from watchlist" else "Added to watchlist") else "Could not update Trakt"
                        }
                    }
                }
            }
            if (item.lastWatchedAt != null || item.plays > 0) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Outlined.AccessTime, null, tint = C.Muted,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "${fmtDateTime(item.lastWatchedAt)} · ${item.plays} plays",
                        color = C.Muted, fontSize = 13.sp,
                    )
                    Icon(
                        Icons.Filled.ChevronRight, null, tint = C.Muted,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            // Rate / Lists / Comments / More circles, in the user's
            // Customization order (alpha9).
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                store.actionOrder.forEach { action ->
                    when (action) {
                        "Rate" -> CircleAction("Rate", onClick = { showRate = true }) {
                            Icon(Icons.Filled.Star, null, tint = C.Text, modifier = Modifier.size(26.dp))
                        }
                        "Lists" -> CircleAction("Lists", onClick = { toast = "Lists: use the Lists tab to manage" }) {
                            Icon(Icons.Outlined.PlaylistAdd, null, tint = C.Text, modifier = Modifier.size(26.dp))
                        }
                        "Comments" -> Box {
                            // Live Trakt comments (alpha13): button always
                            // reachable (composer works at zero), badge
                            // only when comments exist, and NO empty
                            // comments section in the detail scroll.
                            CircleAction("Comments", onClick = { onOpenComments(item) }) {
                                Icon(Icons.Outlined.ChatBubbleOutline, null, tint = C.Text, modifier = Modifier.size(26.dp))
                            }
                            if (item.commentCount > 0) {
                                Box(
                                    Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-4).dp)
                                        .clip(RoundedCornerShape(999.dp)).background(C.Accent)
                                        .padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text("${item.commentCount}", color = Color.Black, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                        "More" -> CircleAction("More", onClick = { showMore = true }) {
                            Icon(Icons.Filled.KeyboardArrowDown, "More", tint = C.Text, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
            // Integrations buttons (Settings > Integrations): open the
            // title in Stremio / Nuvio / Plex when enabled.
            if (store.showStremio || store.showNuvio || store.showPlex) {
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    fun openExternal(url: String) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                    if (store.showStremio) {
                        IntegrationButton("Stremio", Modifier.weight(1f)) {
                            val type = if (item.isShow) "series" else "movie"
                            if (!item.imdb.isNullOrBlank()) {
                                openExternal("https://web.stremio.com/#/detail/$type/${item.imdb}")
                            } else {
                                openExternal("https://web.stremio.com/#/search?query=" +
                                    Uri.encode(item.title))
                            }
                        }
                    }
                    if (store.showNuvio) {
                        IntegrationButton("Nuvio", Modifier.weight(1f)) {
                            openExternal("https://www.google.com/search?q=" +
                                Uri.encode("${item.title} ${item.year ?: ""} Nuvio"))
                        }
                    }
                    if (store.showPlex) {
                        IntegrationButton("Plex", Modifier.weight(1f)) {
                            openExternal("https://app.plex.tv/desktop/#!/search?query=" +
                                Uri.encode(item.title))
                        }
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
            Column {
                if (toast != null) {
                    Text(
                        toast!!, color = C.Accent, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                }
                // Synopsis
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Text("Synopsis", color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(10.dp))
                    Text(
                        item.overview.ifBlank { "No synopsis available." },
                        color = C.Text.copy(alpha = 0.85f), fontSize = 14.sp, lineHeight = 19.sp,
                        maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis,
                    )
                    tmdb?.tagline?.takeIf { it.isNotBlank() }?.let { tag ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            "\u201C$tag\u201D", color = C.Muted, fontSize = 13.sp,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                        )
                    }
                    tmdb?.let { d ->
                        val facts = listOfNotNull(
                            d.status.takeIf { it.isNotBlank() }?.let { "Status: $it" },
                            d.companies.take(3).joinToString(", ")
                                .takeIf { it.isNotBlank() }?.let { "Studios: $it" },
                            d.countries.joinToString(", ")
                                .takeIf { it.isNotBlank() }?.let { "Countries: $it" },
                            d.languages.take(4).joinToString(", ")
                                .takeIf { it.isNotBlank() }?.let { "Languages: $it" },
                            d.keywords.take(8).joinToString(" · ")
                                .takeIf { it.isNotBlank() },
                        )
                        if (facts.isNotEmpty()) {
                            Spacer(Modifier.height(10.dp))
                            facts.forEach { line ->
                                Text(line, color = C.Muted, fontSize = 12.sp, lineHeight = 16.sp)
                            }
                            Text(
                                "Data from TMDB", color = C.Muted2, fontSize = 11.sp,
                                modifier = Modifier.padding(top = 6.dp),
                            )
                        }
                    }
                    Text(
                        if (synopsisExpanded) "Less" else "More",
                        color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable { synopsisExpanded = !synopsisExpanded }.padding(top = 6.dp),
                    )
                }
            }
        }
        // Detail sections in the user's Customization order (alpha9).
        // Moctale Meter is NOT here: Rohit wants it directly below the
        // ratings row, inside the header item above.
        store.detailSectionOrder.forEach { section ->
            when (section) {
                "Community ratings" -> {
        // Community ratings
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(16.dp)).background(C.Card)
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("↗", color = C.Accent, fontSize = 17.sp)
                Spacer(Modifier.width(12.dp))
                Text(
                    "Community ratings", color = C.Text, fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                )
                Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
            }
            Spacer(Modifier.height(24.dp))
        }
                }
                "Cast & Crew" -> {
        // Cast & Crew (skeleton while the parallel fetch lands)
        if (castLoading && cast.isEmpty()) {
            item {
                SectionTitle("Cast & Crew", modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(6, key = { it }) {
                        Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(Modifier.size(84.dp).clip(CircleShape).background(C.Card2))
                            Spacer(Modifier.height(8.dp))
                            Box(Modifier.width(64.dp).height(12.dp).clip(RoundedCornerShape(6.dp)).background(C.Card2))
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
        if (cast.isNotEmpty()) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle("Cast & Crew", modifier = Modifier.weight(1f))
                    Text(if (castExpanded) "See less" else "See all", color = C.Accent, fontSize = 14.sp,
                        modifier = Modifier.clickable { castExpanded = !castExpanded })
                }
                Spacer(Modifier.height(16.dp))
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    items(cast.distinctBy { it.name + it.role }, key = { it.name + it.role }) { person ->
                        Column(Modifier.width(88.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            if (person.headshot != null) {
                                CircleImage(person.headshot, Modifier.size(84.dp))
                            } else {
                                Box(
                                    Modifier.size(84.dp).clip(CircleShape).background(C.Card2),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        person.name.firstOrNull()?.toString() ?: "?",
                                        color = C.Muted, fontSize = 28.sp,
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(
                                person.name, color = C.Text, fontSize = 13.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                person.role, color = C.Muted, fontSize = 12.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                if (castExpanded) {
                    Spacer(Modifier.height(14.dp))
                    Column(Modifier.padding(horizontal = 16.dp)) {
                        cast.forEach { person ->
                            Row(
                                Modifier.fillMaxWidth().padding(vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (person.headshot != null) {
                                    CircleImage(person.headshot, Modifier.size(48.dp))
                                } else {
                                    Box(
                                        Modifier.size(48.dp).clip(CircleShape).background(C.Card2),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(person.name.firstOrNull()?.toString() ?: "?",
                                            color = C.Muted, fontSize = 18.sp)
                                    }
                                }
                                Spacer(Modifier.width(14.dp))
                                Column {
                                    Text(person.name, color = C.Text, fontSize = 14.sp,
                                        fontWeight = FontWeight.SemiBold)
                                    Text(person.role, color = C.Muted, fontSize = 12.sp)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
                }
                "Seasons" -> {
        // Seasons
        if (item.isShow && seasonsLoading && seasons.isEmpty()) {
            item {
                SectionTitle("Seasons", modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(14.dp))
                repeat(3) {
                    Box(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp)
                            .height(58.dp).clip(RoundedCornerShape(16.dp)).background(C.Card)
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
        if (item.isShow && filler != null && !filler!!.isEmpty) {
            item {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(16.dp)).background(C.Card)
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            "Anime filler · ${filler!!.fillerPercent}% filler",
                            color = C.Text, fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Text(
                            "${filler!!.fillerCount} filler of ${filler!!.total} episodes · via ${filler!!.source}",
                            color = C.Muted, fontSize = 12.sp,
                        )
                    }
                    Text(
                        if (store.hideFiller) "Filler hidden" else "Hide filler",
                        color = C.Accent, fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.clickable {
                            store.hideFiller = !store.hideFiller
                            store.savePref("hide_filler", store.hideFiller)
                        }.padding(6.dp),
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
        if (item.isShow && seasons.isNotEmpty()) {
            item {
                val remainingEps = (item.totalEps - item.watchedEps).coerceAtLeast(0)
                val remainingMin = remainingEps * item.runtime
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionTitle("Seasons", modifier = Modifier.weight(1f))
                    if (remainingMin > 0) {
                        Text(
                            "~${remainingMin / 60}h ${remainingMin % 60}m remaining",
                            color = C.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false,
                        )
                        Spacer(Modifier.width(12.dp))
                        Icon(Icons.Filled.ViewList, null, tint = C.Muted, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(14.dp))
                        Icon(Icons.Filled.ArrowDownward, null, tint = C.Muted, modifier = Modifier.size(20.dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            items(seasons, key = { it.number }) { season ->
                @Suppress("UNUSED_EXPRESSION") store.progressVersion
                val progress = item.seasonProgress[season.number]
                val watchedCount = progress?.first
                    ?: item.completedEps.count { it.substringBefore(":").toIntOrNull() == season.number }
                val total = progress?.second?.takeIf { it > 0 } ?: season.airedEpisodes
                Column(Modifier.padding(horizontal = 16.dp, vertical = 5.dp)) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(C.Card)
                            .clickable {
                                expandedSeason = if (expandedSeason == season.number) null else season.number
                            }
                            .padding(horizontal = 16.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (season.number == 0) "Specials" else "Season ${season.number}",
                            color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        if (total > 0 && watchedCount >= total) CheckBadge()
                        else if (watchedCount > 0) PlayBadge()
                        Spacer(Modifier.width(12.dp))
                        TraktRating(season.rating)
                        Spacer(Modifier.width(16.dp))
                        Text(
                            if (watchedCount > 0 && total > 0) "$watchedCount/$total"
                            else "${season.episodeCount} eps",
                            color = C.Muted, fontSize = 14.sp,
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
                    }
                    AnimatedVisibility(expandedSeason == season.number) {
                        Column(Modifier.padding(top = 6.dp)) {
                            if (season.number !in episodesLoaded) {
                                Text(
                                    "Loading episodes…", color = C.Muted, fontSize = 13.sp,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                            val seasonCounts = seasons.associate {
                                it.number to maxOf(it.episodeCount, it.airedEpisodes)
                            }
                            season.episodes.sortedBy { it.number }
                                .filter { ep ->
                                    if (!store.hideFiller || filler == null) true
                                    else {
                                        val type = filler!!.typeFor(
                                            absoluteEpisode(ep.season, ep.number, seasonCounts)
                                        )
                                        type != FillerType.FILLER &&
                                            type != FillerType.RECAP
                                    }
                                }
                                .forEach { ep ->
                                EpisodeRow(
                                    store, item, ep,
                                    fillerType = filler?.typeFor(
                                        absoluteEpisode(ep.season, ep.number, seasonCounts)
                                    ),
                                ) { ok ->
                                    toast = if (ok) {
                                        if (ep.watched) "Marked S${ep.season}E${ep.number} watched"
                                        else "Removed S${ep.season}E${ep.number} from watched"
                                    } else "Could not update Trakt"
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(18.dp)) }
        }
                }
                "Release Dates" -> {
        // Release dates (movie)
        if (!item.isShow && (item.released != null || tmdb?.releases?.isNotEmpty() == true)) {
            item {
                SectionTitle("Release Dates", modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp)).background(C.Card)
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                ) {
                    val tmdbReleases = tmdb?.releases.orEmpty()
                        .filter { it.type in 1..6 }
                        .distinctBy { it.country to it.date }
                        .sortedWith(compareBy(
                            { if (it.country == "IN") 0 else if (it.country == "US") 1 else 2 },
                            { it.date },
                        )).take(8)
                    if (tmdbReleases.isNotEmpty()) {
                        tmdbReleases.forEach { r ->
                            ReleaseRow(
                                when (r.type) {
                                    1 -> "Premiere"; 2 -> "Limited"; 3 -> "In theaters"
                                    4 -> "Digital"; 5 -> "Physical"; else -> "TV"
                                } + if (r.certification.isNotBlank()) " · ${r.certification}" else "",
                                r.country, fmtDate(r.date),
                            )
                        }
                    } else if (item.released != null) {
                        ReleaseRow("In theaters", item.country, fmtDate(item.released))
                    }
                }
                Spacer(Modifier.height(26.dp))
            }
        }
                }
                "Where to watch" -> {
        item {
            WhereToWatchSection(
                availability = availability, done = availabilityDone,
                region = store.region,
                onOpen = { url ->
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                    }
                },
            )
        }
                }
                "Box office" -> {
        // Movies always get the section: loading state first, then
        // figures or an honest note — never silently absent.
        if (!item.isShow) {
            item {
            BoxOfficeSection(boxOffice, boxOfficeDone, onRefresh = {
                detailScope.launch {
                    detailRefreshing = true
                    boxOffice = BoxOfficeFetcher.fetch(
                        context, item, forceRefresh = true,
                    ) ?: boxOffice
                    boxOfficeDone = true
                    detailRefreshing = false
                }
            })
        }
        }
                }
                "Franchise" -> {
        if (franchise != null && !franchise!!.isEmpty) {
            item {
                FranchiseSection(
                    franchise = franchise!!,
                    watchedOf = { member -> store.franchiseWatched(member) },
                    isCurrent = { member ->
                        (member.imdb != null && member.imdb == item.imdb) ||
                            member.title.equals(item.title, ignoreCase = true)
                    },
                    onOpenMember = { member ->
                        detailScope.launch {
                            onOpen(store.resolveFranchiseMember(member))
                        }
                    },
                    onExplore = { rail -> onOpenUniverse(rail, item) },
                )
            }
        }
                }
                "More like this" -> {
        // More like this
        if (related.isNotEmpty()) {
            item {
                PosterRail(store, "More like this", related, onOpen = { candidate ->
                    if (candidate.traktId > 0) onOpen(candidate)
                    else detailScope.launch { onOpen(store.resolveTmdbItem(candidate)) }
                })
            }
        }
                }
                "Videos" -> {
        // Videos
        if (!item.trailer.isNullOrBlank()) {
            item {
                Spacer(Modifier.height(24.dp))
                SectionTitle("Videos", modifier = Modifier.padding(horizontal = 16.dp))
                Spacer(Modifier.height(14.dp))
                val tmdbVideos = tmdb?.videos.orEmpty().take(10)
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (tmdbVideos.isNotEmpty()) {
                        items(tmdbVideos, key = { it.key }) { video ->
                            Column(Modifier.width(272.dp)) {
                                Box(
                                    Modifier.width(272.dp).height(153.dp)
                                        .clip(RoundedCornerShape(14.dp)).clickable {
                                            runCatching {
                                                context.startActivity(
                                                    Intent(Intent.ACTION_VIEW, Uri.parse(video.url))
                                                )
                                            }
                                        }
                                ) {
                                    Poster(
                                        video.thumb ?: item.fanart ?: item.poster,
                                        Modifier.fillMaxSize(), radius = 14,
                                    )
                                    Box(
                                        Modifier.align(Alignment.Center).size(56.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.55f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.PlayArrow, null, tint = Color.White,
                                            modifier = Modifier.size(32.dp),
                                        )
                                    }
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    video.name, color = C.Text, fontSize = 13.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                                )
                                if (video.type.isNotBlank()) {
                                    Text(video.type, color = C.Muted, fontSize = 11.sp)
                                }
                            }
                        }
                    } else item {
                        Box(
                            Modifier.width(272.dp).height(153.dp)
                                .clip(RoundedCornerShape(14.dp)).clickable {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(item.trailer)))
                                    }
                                }
                        ) {
                            Poster(item.fanart ?: item.poster, Modifier.fillMaxSize(), radius = 14, wide = true)
                            Box(
                                Modifier.align(Alignment.Center).size(56.dp).clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(32.dp))
                            }
                            Text(
                                "Trailer", color = C.Text, fontSize = 14.sp,
                                modifier = Modifier.align(Alignment.BottomStart).padding(14.dp),
                            )
                        }
                    }
                }
            }
        }
                }
                "Images" -> {
        // Images
        item {
            Spacer(Modifier.height(26.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionTitle("Images", modifier = Modifier.weight(1f))
                listOf("Backdrops", "Posters").forEachIndexed { i, label ->
                    val selected = imageTab == i
                    Row(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (selected) C.Pill else Color.Transparent)
                            .border(1.dp, C.Line, RoundedCornerShape(999.dp))
                            .clickable { imageTab = i }
                            .padding(horizontal = 13.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) Text("✓ ", color = C.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text(label, color = if (selected) C.Accent else C.Text, fontSize = 13.sp, maxLines = 1, softWrap = false)
                    }
                    if (i == 0) Spacer(Modifier.width(8.dp))
                }
            }
            Spacer(Modifier.height(14.dp))
            val tmdbImgs = if (imageTab == 0) tmdb?.backdrops.orEmpty()
                else tmdb?.posters.orEmpty()
            val img = if (imageTab == 0) item.fanart else item.poster
            val gallery = tmdbImgs.ifEmpty { listOfNotNull(img) }
            if (gallery.isNotEmpty()) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(gallery, key = { it }) { url ->
                        Poster(
                            url,
                            Modifier.width(if (imageTab == 0) 272.dp else 118.dp)
                                .height(if (imageTab == 0) 153.dp else 177.dp),
                            radius = 14,
                        )
                    }
                }
            }
        }
                }
            }
        }
    }

    confirmAction?.let { (message, action) ->
        AlertDialog(
            onDismissRequest = { confirmAction = null },
            containerColor = C.Card,
            title = { Text("Are you sure?", color = C.Text) },
            text = { Text(message, color = C.Muted) },
            confirmButton = {
                TextButton(onClick = { confirmAction = null; action() }) {
                    Text("Yes", color = C.Red)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmAction = null }) {
                    Text("Cancel", color = C.Accent)
                }
            },
        )
    }
    if (showTrailer && !item.trailer.isNullOrBlank()) {
        AlertDialog(
            onDismissRequest = { showTrailer = false },
            containerColor = C.Card,
            title = { Text("Trailer", color = C.Text) },
            text = {
                val videoId = Regex("[?&]v=([A-Za-z0-9_-]{6,})")
                    .find(item.trailer!!)?.groupValues?.get(1)
                    ?: Regex("youtu\\.be/([A-Za-z0-9_-]{6,})")
                        .find(item.trailer!!)?.groupValues?.get(1)
                if (videoId != null) {
                    androidx.compose.ui.viewinterop.AndroidView(
                        factory = { ctx ->
                            android.webkit.WebView(ctx).apply {
                                settings.javaScriptEnabled = true
                                webViewClient = object : android.webkit.WebViewClient() {
                                    override fun onRenderProcessGone(
                                        view: android.webkit.WebView?,
                                        detail: android.webkit.RenderProcessGoneDetail?,
                                    ): Boolean = true // never let a renderer death close the app
                                }
                                loadUrl("https://www.youtube.com/embed/$videoId?autoplay=1")
                            }
                        },
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        // Alpha16: destroy on dismiss so no WebView
                        // outlives the trailer dialog.
                        onRelease = { wv ->
                            runCatching {
                                wv.stopLoading()
                                (wv.parent as? android.view.ViewGroup)
                                    ?.removeView(wv)
                                wv.destroy()
                            }
                        },
                    )
                } else {
                    Text("Trailer link can't play in-app.", color = C.Muted)
                }
            },
            confirmButton = {
                TextButton(onClick = { showTrailer = false }) {
                    Text("Close", color = C.Accent)
                }
            },
        )
    }
    if (showRate) {
        AlertDialog(
            onDismissRequest = { showRate = false },
            containerColor = C.Card,
            title = { Text("Rate ${item.title}", color = C.Text) },
            text = {
                Column {
                    (1..10).chunked(5).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { r ->
                                Box(
                                    Modifier.size(48.dp).clip(CircleShape)
                                        .background(
                                            if (store.ratingOf(item) == r) C.BlueBadge else C.Card2
                                        )
                                        .clickable {
                                            store.rate(item, r) { ok ->
                                                toast = if (ok) "Rated $r/10" else "Could not save rating"
                                            }
                                            showRate = false
                                        },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text("$r", color = C.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showRate = false }) { Text("Close", color = C.Accent) }
            },
        )
    }
    if (showMore) {
        AlertDialog(
            onDismissRequest = { showMore = false },
            containerColor = C.Card,
            title = { Text(item.title, color = C.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MoreRow(if (isFavorite) "Remove from favourites" else "Add to favourites") {
                        store.setFavorite(item, !isFavorite) { ok ->
                            toast = if (ok) "Favourites updated" else "Could not update Trakt"
                        }
                        showMore = false
                    }
                    MoreRow(if (inWatchlist) "Remove from watchlist" else "Add to watchlist") {
                        store.setWatchlist(item, !inWatchlist) { ok ->
                            toast = if (ok) "Watchlist updated" else "Could not update Trakt"
                        }
                        showMore = false
                    }
                    if (item.isShow) {
                        MoreRow("Drop show") {
                            val drop = {
                                store.dropShow(item) { ok ->
                                    toast = if (ok) "Dropped" else "Could not update Trakt"
                                }
                            }
                            if (store.confirmDeletions) {
                                confirmAction = "Drop ${item.title}?" to drop
                            } else drop()
                            showMore = false
                        }
                    }
                    if (isWatched) {
                        MoreRow("Remove from watched") {
                            val remove = {
                                store.removeWatched(item) { ok ->
                                    toast = if (ok) "Removed from watched" else "Could not update Trakt"
                                }
                            }
                            if (store.confirmDeletions) {
                                confirmAction = "Remove ${item.title} from watched?" to remove
                            } else remove()
                            showMore = false
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMore = false }) { Text("Close", color = C.Accent) }
            },
        )
    }
    } // PullToRefreshBox
}

@Composable
private fun MoreRow(label: String, onClick: () -> Unit) {
    Text(
        label, color = C.Text, fontSize = 15.sp,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
    )
}

@Composable
private fun GlassCircle(content: @Composable () -> Unit) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.45f)),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Chip(label: String, bg: Color, fg: Color) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).background(bg)
            .padding(horizontal = 10.dp, vertical = 5.dp)
    ) {
        Text(label, color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun ActionButton(
    label: String, icon: @Composable () -> Unit, filled: Boolean,
    modifier: Modifier = Modifier, fontSize: Int = 16, onClick: () -> Unit,
) {
    Row(
        modifier.height(56.dp).clip(RoundedCornerShape(999.dp))
            .background(if (filled) Color(0xFF33415E) else Color.Transparent)
            .border(1.dp, C.Line, RoundedCornerShape(999.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        icon()
        Spacer(Modifier.width(8.dp))
        Text(label, color = if (filled) C.Accent else C.Text, fontSize = fontSize.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun CircleAction(label: String, onClick: () -> Unit = {}, icon: @Composable () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(72.dp).clip(CircleShape)
                .border(1.dp, C.Line, CircleShape)
                .clickable { onClick() },
            contentAlignment = Alignment.Center,
        ) { icon() }
        Spacer(Modifier.height(6.dp))
        Text(label, color = C.Text, fontSize = 13.sp)
    }
}

@Composable
fun EpisodeRow(
    store: Store, show: MediaItem, ep: EpisodeItem,
    fillerType: FillerType? = null,
    onDone: (Boolean) -> Unit,
) {
    var watched by androidx.compose.runtime.remember(ep.season, ep.number, ep.watched) {
        androidx.compose.runtime.mutableStateOf(ep.watched)
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.Card)
            .padding(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Poster(ep.thumb ?: show.fanart, Modifier.size(84.dp, 48.dp), radius = 8)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                "S%02dE%02d  %s".format(ep.season, ep.number, ep.title),
                color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                lineHeight = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (fillerType != null) {
                Spacer(Modifier.height(4.dp))
                FillerBadge(fillerType)
            }
            Spacer(Modifier.height(2.dp))
            Text(
                listOfNotNull(
                    ep.firstAired?.let { fmtDate(it) },
                    if (ep.runtime > 0) "${ep.runtime} min" else null,
                ).joinToString(" • "),
                color = C.Muted, fontSize = 11.sp, maxLines = 1, softWrap = false,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(6.dp))
        TraktRating(ep.rating, fontSize = 11)
        Spacer(Modifier.width(8.dp))
        // Watched = filled green check (Cinopsys); unwatched = outline circle.
        Box(
            Modifier.size(34.dp).clip(CircleShape)
                .background(if (watched) C.Green else Color.Transparent)
                .border(1.dp, if (watched) C.Green else C.Line, CircleShape)
                .clickable {
                    val target = !watched
                    watched = target; ep.watched = target
                    store.toggleEpisode(show, ep.season, ep.number, target) { ok ->
                        if (!ok) { watched = !target; ep.watched = !target }
                        onDone(ok)
                    }
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Filled.Check,
                if (watched) "Watched — tap to remove" else "Mark episode watched",
                tint = if (watched) Color.White else C.Muted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
    Spacer(Modifier.height(6.dp))
}

@Composable
private fun ReleaseRow(label: String, country: String?, date: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = C.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (!country.isNullOrBlank()) {
            Text(country.uppercase(), color = C.Muted, fontSize = 13.sp)
            Spacer(Modifier.width(10.dp))
        }
        Text(date, color = C.Muted, fontSize = 14.sp)
    }
}

@Composable
private fun RatingPill(badge: @Composable () -> Unit, value: String, onClick: () -> Unit) {
    Row(
        Modifier.clip(RoundedCornerShape(999.dp)).background(C.Card)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        badge()
        Spacer(Modifier.width(8.dp))
        Text(value, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun RatingsShimmerPill() {
    val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "ratings-shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f, targetValue = 0.85f,
        animationSpec = androidx.compose.animation.core.infiniteRepeatable(
            androidx.compose.animation.core.tween(650),
            androidx.compose.animation.core.RepeatMode.Reverse,
        ),
        label = "ratings-shimmer-alpha",
    )
    Box(
        Modifier.size(width = 118.dp, height = 42.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(C.Card2.copy(alpha = alpha))
    )
}

/**
 * Whole Moctale Meter section (alpha9 — NO pill in the ratings row):
 * headline verdict % + Perfection/Go For It/Timepass/Skip bars + votes.
 * Fetch is Cloudflare-conditional: when Moctale blocks the request the
 * section shows an honest link-out card, never invented percentages.
 */
@Composable
fun MoctaleMeterSection(
    meter: MoctaleMeter?, done: Boolean, link: String?,
    onOpen: (String?) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(16.dp)).background(C.cardGlass)
            .clickable(enabled = link != null) { onOpen(link) }
            .padding(horizontal = 18.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.clip(RoundedCornerShape(5.dp)).background(Color(0xFFE8B33D))
                    .padding(horizontal = 6.dp, vertical = 3.dp),
            ) {
                Text(
                    "Moctale", color = Color.Black, fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                "Moctale Meter", color = C.Text, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
            )
            when {
                meter != null && meter.votesTotal > 0 -> Text(
                    "${meter.votesFor}/${meter.votesTotal} votes",
                    color = C.Muted, fontSize = 12.sp,
                )
                done -> Text("Open on Moctale ↗", color = C.Accent, fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold)
                else -> Text("Loading meter…", color = C.Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (meter != null && meter.singleScore != null) {
            // JSON-LD aggregate fallback: single score, no fake bars.
            Text(
                "${meter.singleScore}% on Moctale",
                color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                "Category breakdown unavailable here — tap for the full meter.",
                color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp,
            )
        } else if (meter != null) {
            Text(
                "${meter.leadingPct}% ${meter.leadingLabel}",
                color = C.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            listOf(
                Triple("Perfection", meter.perfection, Color(0xFF22C55E)),
                Triple("Go For It", meter.goForIt, Color(0xFFA8C7FA)),
                Triple("Timepass", meter.timepass, Color(0xFFF59E0B)),
                Triple("Skip", meter.skip, Color(0xFFE5484D)),
            ).forEach { (label, pct, color) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, color = C.Muted, fontSize = 13.sp, modifier = Modifier.width(86.dp))
                    Box(
                        Modifier.weight(1f).height(8.dp)
                            .clip(RoundedCornerShape(999.dp)).background(C.Card2)
                    ) {
                        Box(
                            Modifier.fillMaxWidth((pct.coerceIn(0, 100)) / 100f).height(8.dp)
                                .clip(RoundedCornerShape(999.dp)).background(color)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (pct < 0) "<1%" else "$pct%",
                        color = C.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.width(38.dp),
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        } else if (done) {
            Text(
                "Meter couldn't load here. " +
                    "Tap to see the live meter on Moctale.",
                color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp,
            )
        } else {
            repeat(4) {
                Box(
                    Modifier.fillMaxWidth().height(8.dp)
                        .clip(RoundedCornerShape(999.dp)).background(C.Card2)
                )
                Spacer(Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun IntegrationButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        modifier.height(48.dp).clip(RoundedCornerShape(999.dp))
            .background(C.Card)
            .border(1.dp, C.Line, RoundedCornerShape(999.dp))
            .clickable { onClick() },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = C.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.width(6.dp))
        Text("↗", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
    }
}

/**
 * Where to watch (alpha11): every source grouped Free / Stream / Rent /
 * Buy / In cinemas, provider logo chips + price + quality, tap opens
 * the provider (deeplink) or JustWatch. Honest empty state — never a
 * guessed provider.
 */
@Composable
fun WhereToWatchSection(
    availability: Availability?, done: Boolean, region: String,
    onOpen: (String) -> Unit,
) {
    Spacer(Modifier.height(26.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SectionTitle("Where to watch", modifier = Modifier.weight(1f))
        Text(
            when {
                availability != null && !availability.isEmpty ->
                    "${availability.source} · ${availability.country}"
                else -> region
            },
            color = C.Muted, fontSize = 12.sp,
        )
    }
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp)).background(C.cardGlass)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        when {
            availability != null && !availability.isEmpty -> {
                availability.groups.forEachIndexed { index, group ->
                    if (index > 0) Spacer(Modifier.height(16.dp))
                    Text(
                        group.label.uppercase(), color = C.Muted, fontSize = 11.sp,
                        fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
                    )
                    Spacer(Modifier.height(10.dp))
                    androidx.compose.foundation.layout.FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        group.offers.forEach { offer ->
                            Row(
                                Modifier.clip(RoundedCornerShape(14.dp))
                                    .background(C.Card2)
                                    .clickable(enabled = offer.url != null) {
                                        offer.url?.let(onOpen)
                                    }
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (offer.logoUrl != null) {
                                    Poster(offer.logoUrl, Modifier.size(36.dp), radius = 8)
                                    Spacer(Modifier.width(9.dp))
                                }
                                Column {
                                    Text(
                                        offer.provider, color = C.Text, fontSize = 13.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1, softWrap = false,
                                    )
                                    val sub = listOfNotNull(offer.price, offer.quality)
                                        .joinToString(" · ")
                                    if (sub.isNotBlank()) {
                                        Text(sub, color = C.Muted, fontSize = 11.sp,
                                            maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }
                }
            }
            done -> Text(
                "No streaming, rent or buy options found in $region yet.",
                color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp,
            )
            else -> {
                repeat(2) {
                    Box(
                        Modifier.fillMaxWidth().height(44.dp)
                            .clip(RoundedCornerShape(12.dp)).background(C.Card2)
                    )
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}

/** Box office (alpha11, movies only): budget + worldwide + India net /
 *  opening where known, currency kept, source labelled per figure.
 *  Alpha17: live Sacnilk block (India nett/gross, worldwide,
 *  overseas, latest day, day-wise recent table, verdict, updated
 *  timestamp, est. marked) + refresh bypassing cache. */
@Composable
fun BoxOfficeSection(
    boxOffice: BoxOffice?, done: Boolean = true,
    onRefresh: (() -> Unit)? = null,
) {
    Spacer(Modifier.height(26.dp))
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.weight(1f)) { SectionTitle("Box office") }
        if (onRefresh != null) {
            Box(
                Modifier.size(36.dp).clip(CircleShape)
                    .background(C.cardGlass).clickable { onRefresh() },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Refresh, "Refresh box office",
                    tint = C.Text, modifier = Modifier.size(18.dp),
                )
            }
        }
    }
    Spacer(Modifier.height(14.dp))
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp)).background(C.cardGlass)
            .padding(horizontal = 18.dp, vertical = 6.dp),
    ) {
        if (boxOffice == null) {
            Text(
                if (done) "No budget or box office data yet"
                else "Loading box office…",
                color = C.Muted, fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 13.dp),
            )
        }
        boxOffice?.budget?.let {
            BoxOfficeRow("Budget", it.display, boxOffice?.budgetSource)
        }
        boxOffice?.gross?.let {
            BoxOfficeRow("Box office (worldwide)", it.display, boxOffice?.grossSource)
        }
        boxOffice?.indiaNet?.let {
            BoxOfficeRow("India nett", it.display, "Sacnilk")
        }
        boxOffice?.indiaGross?.let {
            BoxOfficeRow("India gross", it.display, "Sacnilk")
        }
        boxOffice?.overseas?.let {
            BoxOfficeRow("Overseas", it.display, "Sacnilk")
        }
        boxOffice?.opening?.let {
            BoxOfficeRow("Opening day (India)", it.display, "Sacnilk")
        }
        boxOffice?.note?.let { note ->
            Text(
                note, color = C.Muted, fontSize = 13.sp,
                modifier = Modifier.padding(vertical = 13.dp),
            )
        }
        // Alpha17 live Sacnilk: latest day + day-wise + updated.
        boxOffice?.sacnilk?.let { live ->
            Spacer(Modifier.height(6.dp))
            Text(
                "Sacnilk live" +
                    (live.dayCount?.let { " · $it days" } ?: "") +
                    (live.updatedLabel?.let { " · updated $it" } ?: ""),
                color = C.Accent, fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(vertical = 8.dp),
            )
            live.verdict?.let {
                BoxOfficeRow("Verdict", it, "Sacnilk")
            }
            if (live.latestDay != null && live.latestNet != null) {
                BoxOfficeRow(
                    "Latest · Day ${live.latestDay}" +
                        if (live.estimatedLatest) " (est.)" else "",
                    live.latestNet.display, "Sacnilk",
                )
            }
            if (live.days.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                    Text(
                        "Day", color = C.Muted, fontSize = 11.sp,
                        modifier = Modifier.weight(1.4f),
                    )
                    Text(
                        "India nett", color = C.Muted, fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "India gross", color = C.Muted, fontSize = 11.sp,
                        modifier = Modifier.weight(1f),
                    )
                }
                live.days.takeLast(7).forEach { d ->
                    Row(
                        Modifier.fillMaxWidth().padding(vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            "Day ${d.day} · ${d.dateLabel}" +
                                if (d.estimated) " est." else "",
                            color = C.Text, fontSize = 13.sp,
                            modifier = Modifier.weight(1.4f),
                        )
                        Text(
                            d.net?.display ?: "—", color = C.Text,
                            fontSize = 13.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            d.gross?.display ?: "—", color = C.Muted,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun BoxOfficeRow(label: String, value: String, source: String?) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = C.Text, fontSize = 15.sp)
            if (!source.isNullOrBlank()) {
                Text("via $source", color = C.Muted, fontSize = 11.sp)
            }
        }
        Text(
            value, color = C.Text, fontSize = 16.sp,
            fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false,
        )
    }
}

/**
 * Franchise / cinematic universe (alpha13): tappable universe header
 * opens the explorer with EVERY project; poster rail with watched
 * state; watch order shows the full list for small franchises and a
 * window around the current title for big universes (MCU), numbered
 * by true position — Doomsday sits after Brand New Day, not Endgame.
 * Only the universe this project belongs to is shown (DC split).
 */
@Composable
fun FranchiseSection(
    franchise: Franchise,
    watchedOf: (FranchiseMember) -> Boolean,
    isCurrent: (FranchiseMember) -> Boolean,
    onOpenMember: (FranchiseMember) -> Unit,
    onExplore: (io.github.monkeyddavid09.trackit.data.FranchiseRail) -> Unit = {},
) {
    franchise.rails.forEach { rail ->
        val ordered = io.github.monkeyddavid09.trackit.data
            .sortFranchiseMembers(rail.members)
        val released = ordered.filter { !it.upcoming }
        val watchedCount = released.count { watchedOf(it) }
        Spacer(Modifier.height(26.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(14.dp)).clickable { onExplore(rail) }
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    rail.name, color = C.Text, fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    listOf(
                        rail.subtitle.takeIf { it.isNotBlank() },
                        "${ordered.size} projects · $watchedCount watched",
                    ).filterNotNull().joinToString(" · "),
                    color = C.Muted, fontSize = 12.sp,
                )
            }
            Text("Explore", color = C.Accent, fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold)
            Icon(Icons.Filled.ChevronRight, "Explore universe", tint = C.Accent)
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(ordered.distinctBy { it.qid }, key = { it.qid }) { member ->
                Column(
                    Modifier.width(104.dp).clickable { onOpenMember(member) }
                ) {
                    Box {
                        Poster(member.poster, Modifier.size(104.dp, 156.dp), radius = 12)
                        if (watchedOf(member)) {
                            Box(
                                Modifier.align(Alignment.TopEnd)
                                    .offset(x = 4.dp, y = (-4).dp)
                            ) { CheckBadge() }
                        }
                        if (isCurrent(member)) {
                            Box(
                                Modifier.align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(C.Accent)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    "This title", color = Color.Black, fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1, softWrap = false,
                                )
                            }
                        }
                        if (member.upcoming) {
                            Box(
                                Modifier.align(Alignment.BottomStart)
                                    .padding(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(C.Orange)
                                    .padding(horizontal = 8.dp, vertical = 3.dp)
                            ) {
                                Text(
                                    "Upcoming", color = Color.Black, fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1, softWrap = false,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        member.title, color = C.Text, fontSize = 12.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp,
                    )
                    member.year?.let {
                        Text(
                            "$it" + if (member.isShow) " · Series" else "",
                            color = C.Muted, fontSize = 11.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Column(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                .clip(RoundedCornerShape(18.dp)).background(C.cardGlass)
                .padding(horizontal = 18.dp, vertical = 12.dp),
        ) {
            Text(
                "Watch order · Release order · via ${rail.source}",
                color = C.Muted, fontSize = 11.sp,
                fontWeight = FontWeight.Bold, letterSpacing = 1.sp,
            )
            Spacer(Modifier.height(8.dp))
            // Small franchise: full order. Big universe: window around
            // the current title with true numbering + Explore for all.
            // Side groups (Netflix Defenders / Legacy TV) sit after
            // Phase Six in the grouped list; they are not "next after
            // Secret Wars" in watch order, so keep them out of the
            // detail window unless the current title is one of them.
            val currentGroup = ordered.firstOrNull { isCurrent(it) }?.group ?: ""
            fun isSideGroup(g: String) =
                g.contains("Netflix") || g.contains("legacy", ignoreCase = true)
            val windowOrdered = if (isSideGroup(currentGroup)) ordered
                else ordered.filter { !isSideGroup(it.group) }
            val currentIndex = windowOrdered.indexOfFirst { isCurrent(it) }
            val window: List<Pair<Int, FranchiseMember>> =
                if (windowOrdered.size <= 12 || currentIndex < 0) {
                    windowOrdered.withIndex().map { it.index to it.value }
                } else {
                    val from = (currentIndex - 3).coerceAtLeast(0)
                    val to = (currentIndex + 4).coerceAtMost(windowOrdered.size)
                    windowOrdered.subList(from, to).withIndex()
                        .map { (from + it.index) to it.value }
                }
            if (window.firstOrNull()?.first?.let { it > 0 } == true) {
                Text(
                    "… ${window.first().first} earlier projects in Explore",
                    color = C.Muted2, fontSize = 12.sp,
                    modifier = Modifier.padding(vertical = 4.dp),
                )
            }
            window.forEach { (index, member) ->
                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            if (isCurrent(member)) C.Card2 else Color.Transparent
                        )
                        .clickable { onOpenMember(member) }
                        .padding(horizontal = 8.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}", color = C.Accent, fontSize = 13.sp,
                        fontWeight = FontWeight.Bold, modifier = Modifier.width(34.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(
                            member.title, color = C.Text, fontSize = 14.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        if (member.group.isNotBlank()) {
                            Text(member.group, color = C.Muted2, fontSize = 11.sp)
                        }
                    }
                    if (watchedOf(member)) {
                        Icon(
                            Icons.Filled.Check, "Watched", tint = C.Green,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    member.year?.let {
                        Text("$it", color = C.Muted, fontSize = 12.sp)
                    }
                }
            }
            if (ordered.size > 12) {
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp))
                        .background(C.Accent).clickable { onExplore(rail) }
                        .padding(vertical = 12.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        "Explore all ${ordered.size} projects",
                        color = Color.Black, fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(6.dp))
            }
        }
    }
}
