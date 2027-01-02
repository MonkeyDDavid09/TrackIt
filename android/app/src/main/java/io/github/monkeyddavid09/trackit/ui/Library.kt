package io.github.monkeyddavid09.trackit.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.CalendarEntry
import io.github.monkeyddavid09.trackit.data.FillerFetcher
import io.github.monkeyddavid09.trackit.data.FillerType
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.WatchingSort
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Title sort key; optionally ignores leading articles (Settings). */
fun sortKey(title: String, ignoreArticles: Boolean): String {
    val lower = title.lowercase()
    if (!ignoreArticles) return lower
    return lower.removePrefix("the ").removePrefix("a ").removePrefix("an ")
}

fun fmtDate(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        val d = if (iso.length <= 10) LocalDate.parse(iso.take(10))
        else OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
        d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
    }.getOrDefault(iso.take(10))
}

fun fmtDateTime(iso: String?, use24h: Boolean = false): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        val dt = OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
        val pattern = if (use24h) "EEEE, d MMM yyyy 'at' HH:mm" else "EEEE, d MMM yyyy 'at' h:mm a"
        dt.format(DateTimeFormatter.ofPattern(pattern, Locale.ENGLISH))
    }.getOrDefault(fmtDate(iso))
}

fun fmtTime(iso: String?): String {
    if (iso.isNullOrBlank()) return ""
    return runCatching {
        OffsetDateTime.parse(iso).atZoneSameInstant(ZoneId.systemDefault())
            .format(DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH))
    }.getOrDefault("")
}

@Composable
fun MediaListRow(
    store: Store, item: MediaItem, subtitle: String,
    showCheck: Boolean = false, showBookmark: Boolean = false,
    trailingDate: String? = null, onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        PosterWithBadges(
            item, userRating = store.ratingOf(item),
            showCheck = showCheck, showBookmark = showBookmark,
        )
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    subtitle, color = C.Muted, fontSize = 13.sp,
                    modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                TraktRating(item.rating)
            }
            Spacer(Modifier.height(3.dp))
            Text(
                item.title, color = C.Text, fontSize = 17.sp,
                fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
            if (item.overview.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    item.overview, color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            if (trailingDate != null) {
                Spacer(Modifier.height(6.dp))
                Text(trailingDate, color = C.Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
fun WatchingCard(store: Store, item: MediaItem, onClick: () -> Unit, onMarkNext: () -> Unit) {
    // Anime filler badge for the next episode (badge only, never
    // auto-skip). Fetched only for animation-genre shows, cached.
    val context = androidx.compose.ui.platform.LocalContext.current
    var nextFiller by remember(item.key) { mutableStateOf<FillerType?>(null) }
    androidx.compose.runtime.LaunchedEffect(item.key, item.nextSeason, item.nextEpisode) {
        val s = item.nextSeason; val e = item.nextEpisode
        if (s != null && e != null &&
            item.genres.any { it.contains("anim", ignoreCase = true) }
        ) {
            val info = FillerFetcher.fetch(context, item)
            // Absolute numbering: season 1 maps directly; later seasons
            // need season counts we may not have here, so only badge
            // when the absolute number is unambiguous (season 1) or
            // the show is single-season in Trakt terms.
            nextFiller = if (s <= 1) info?.typeFor(e) else null
        }
    }
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        PosterWithBadges(item, showPlay = true)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title, color = C.Text, fontSize = 15.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(8.dp))
                if (!item.nextAired.isNullOrBlank()) {
                    val future = runCatching {
                        java.time.OffsetDateTime.parse(item.nextAired)
                            .isAfter(java.time.OffsetDateTime.now())
                    }.getOrDefault(false)
                    Text(
                        if (future) "Airs ${fmtDate(item.nextAired)}" else "Aired ${fmtDate(item.nextAired)}",
                        color = C.Muted, fontSize = 11.sp, maxLines = 1, softWrap = false,
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            // Caught up: no aired episode left to mark. Show next air date
            // instead of a mark-watched check for an unaired episode.
            val nextFuture = runCatching {
                item.nextAired?.let { OffsetDateTime.parse(it).isAfter(OffsetDateTime.now()) }
            }.getOrNull() ?: false
            val caughtUp = (item.totalEps > 0 && item.watchedEps >= item.totalEps) || nextFuture
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                        .background(C.Card)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val s = item.nextSeason; val e = item.nextEpisode
                    Text(
                        when {
                            s != null && e != null -> "S%02dE%02d".format(s, e)
                            caughtUp -> "Caught up"
                            else -> "Next episode"
                        },
                        color = C.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                        maxLines = 1, softWrap = false,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        when {
                            caughtUp && !item.nextAired.isNullOrBlank() ->
                                "Airs ${fmtDate(item.nextAired)}"
                            caughtUp -> "Waiting for new episodes"
                            else -> item.nextTitle ?: ""
                        },
                        color = C.Muted, fontSize = 14.sp,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (nextFiller != null) {
                        FillerBadge(nextFiller!!)
                        Spacer(Modifier.width(6.dp))
                    }
                    Icon(Icons.Filled.ChevronRight, null, tint = C.Muted, modifier = Modifier.size(20.dp))
                }
                if (!caughtUp) {
                    Spacer(Modifier.width(14.dp))
                    Icon(
                        Icons.Outlined.CheckCircle, "Mark watched", tint = C.Muted,
                        modifier = Modifier.size(34.dp).clickable { onMarkNext() },
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            val frac = if (item.totalEps > 0) item.watchedEps.toFloat() / item.totalEps else 0f
            ProgressLine(frac, Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            val left = (item.totalEps - item.watchedEps).coerceAtLeast(0)
            Text(
                when {
                    store.trackProgressAs == "Percentage" && item.totalEps > 0 ->
                        "${(frac * 100).toInt()}% watched • $left to watch"
                    left == 0 && item.totalEps > 0 ->
                        "${item.watchedEps}/${item.totalEps} • Caught up"
                    else -> "${item.watchedEps}/${item.totalEps} • $left to watch"
                },
                color = C.Muted, fontSize = 13.sp,
            )
        }
    }
}

@Composable
fun SortBar(
    sortLabel: String, onSearch: () -> Unit,
    options: List<String> = emptyList(), onSort: (String) -> Unit = {},
) {
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box {
            Row(
                Modifier.clip(RoundedCornerShape(999.dp)).background(C.Pill)
                    .clickable(enabled = options.isNotEmpty()) { menuOpen = true }
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.SwapVert, null, tint = C.Text, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text(sortLabel, color = C.Text, fontSize = 13.sp, maxLines = 1, softWrap = false)
                Spacer(Modifier.width(8.dp))
                SectionChevron()
            }
            androidx.compose.material3.DropdownMenu(
                expanded = menuOpen, onDismissRequest = { menuOpen = false },
                containerColor = C.Card2,
            ) {
                options.forEach { opt ->
                    androidx.compose.material3.DropdownMenuItem(
                        text = {
                            Text(
                                opt,
                                color = if (opt == sortLabel) C.Accent else C.Text,
                                fontSize = 14.sp,
                                fontWeight = if (opt == sortLabel) FontWeight.Bold else FontWeight.Normal,
                            )
                        },
                        onClick = { menuOpen = false; onSort(opt) },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        Row(
            Modifier.clip(RoundedCornerShape(999.dp)).background(C.Pill)
                .padding(horizontal = 15.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Filled.FilterList, null, tint = C.Text, modifier = Modifier.size(22.dp))
            Icon(Icons.Filled.ViewList, null, tint = C.Text, modifier = Modifier.size(22.dp))
            Icon(
                Icons.Filled.Search, null, tint = C.Text,
                modifier = Modifier.size(22.dp).clickable { onSearch() },
            )
        }
    }
}

@Composable
fun EmptyState(title: String, subtitle: String) {
    Column(
        Modifier.fillMaxWidth().padding(40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(24.dp))
        // Alpha21 Lottie empty states (bundled animations, authored
        // for TrackIt): search radar / stacked cards / orbit loader.
        val asset = when {
            title.contains("Syncing", true) || title.contains("Loading", true) ->
                "lottie/loading_orbit.json"
            title.contains("Nothing in progress", true) ->
                "lottie/success_confetti.json"
            title.contains("result", true) || title.contains("search", true) ->
                "lottie/empty_search.json"
            else -> "lottie/empty_list.json"
        }
        val composition by com.airbnb.lottie.compose.rememberLottieComposition(
            com.airbnb.lottie.compose.LottieCompositionSpec.Asset(asset),
        )
        val progress by com.airbnb.lottie.compose.animateLottieCompositionAsState(
            composition,
            iterations = com.airbnb.lottie.compose.LottieConstants.IterateForever,
        )
        com.airbnb.lottie.compose.LottieAnimation(
            composition = composition, progress = { progress },
            modifier = Modifier.size(150.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(title, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(8.dp))
        Text(subtitle, color = C.Muted, fontSize = 13.sp)
    }
}

@Composable
fun LibraryScreen(
    store: Store, onOpen: (MediaItem) -> Unit, onSearch: () -> Unit,
    onOpenLists: () -> Unit, initialTop: Int = -1, initialShowTab: Int = 0,
) {
    // Content types order/visibility + default category (Customization).
    val contentTypes = store.contentOrder.filter { it !in store.contentHidden }
    var topLabel by remember {
        mutableStateOf(
            when (initialTop) {
                0 -> "Movies"; 2 -> "Lists"
                1 -> "Shows"
                else -> store.defaultCategory
            }.takeIf { it in contentTypes && it != "Lists" }
                ?: contentTypes.firstOrNull { it != "Lists" } ?: "Shows"
        )
    }
    val top = if (topLabel == "Movies") 0 else 1
    var showTab by remember { mutableStateOf(initialShowTab) }
    val swipeAccum = remember { floatArrayOf(0f) } // non-state: no recompose per drag event
    var movieTab by remember { mutableStateOf(0) }
    val showTabs = store.progressTabOrder
    val movieTabs = store.progressTabOrder.filter { it != "Watching" }

    Box(Modifier.fillMaxSize().background(C.Bg)) {
        Starfield(Modifier.fillMaxSize())
        Column(Modifier.fillMaxSize()) {
            // Solid sticky header: list content scrolls below Movies/Shows/
            // Lists + sub-tabs, never under/through them (alpha6).
            Column(Modifier.fillMaxWidth().background(C.HeaderBg)) {
            Spacer(Modifier.height(52.dp))
            // Big top tabs
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                contentTypes.forEachIndexed { i, label ->
                    if (label == "Lists" && i > 0) Spacer(Modifier.weight(1f))
                    Text(
                        label, fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1, softWrap = false,
                        color = if (topLabel == label) C.Text else C.Muted,
                        modifier = Modifier.clickable {
                            if (label == "Lists") onOpenLists() else topLabel = label
                        }.padding(end = 20.dp),
                    )
                }
            }
            Spacer(Modifier.height(18.dp))
            if (top == 1) SubTabs(showTabs, showTab) { showTab = it }
            else SubTabs(movieTabs, movieTab) { movieTab = it }
            Spacer(Modifier.height(6.dp))
            }

            // Alpha19 perf: AnimatedContent composed BOTH tab pages
            // during every switch (606-row Watched + Watching), so taps
            // felt dead. Direct switch = instant; horizontal swipe
            // moves between sub-tabs.
            val tab = if (top == 1) showTabs.getOrElse(showTab) { "Watching" }
                else movieTabs.getOrElse(movieTab) { "Watchlist" }
            val t = topLabel
            Box(
                Modifier.fillMaxSize().background(C.Bg).clipToBounds()
                    .pointerInput(top) {
                        detectHorizontalDragGestures(
                            onDragEnd = { swipeAccum[0] = 0f },
                            onDragCancel = { swipeAccum[0] = 0f },
                            onHorizontalDrag = { _, drag ->
                        swipeAccum[0] += drag
                        if (swipeAccum[0] < -90f) {
                            swipeAccum[0] = 0f
                            if (top == 1) showTab = (showTab + 1).coerceAtMost(showTabs.lastIndex)
                            else movieTab = (movieTab + 1).coerceAtMost(movieTabs.lastIndex)
                        } else if (swipeAccum[0] > 90f) {
                            swipeAccum[0] = 0f
                            if (top == 1) showTab = (showTab - 1).coerceAtLeast(0)
                            else movieTab = (movieTab - 1).coerceAtLeast(0)
                        }
                            },
                        )
                    }
            ) {
                when {
                    t == "Shows" && tab == "Watching" -> WatchingList(store, onOpen, onSearch)
                    t == "Shows" && tab == "Watchlist" -> SimpleList(
                        store, store.watchlistShows, "Recently added", onOpen, onSearch,
                        subtitle = { listOfNotNull(it.network, it.year?.toString()).joinToString(" • ") },
                        showBookmark = true,
                    )
                    t == "Shows" && tab == "Watched" -> SimpleList(
                        store, store.watchedShows, "Last watched", onOpen, onSearch,
                        subtitle = { listOfNotNull(it.network, it.year?.toString()).joinToString(" • ") },
                        showCheck = true,
                    )
                    t == "Shows" && tab == "Calendar" -> CalendarList(store, shows = true, onOpen = onOpen, onSearch = onSearch)
                    t == "Shows" && tab == "Dropped" -> SimpleList(
                        store, store.droppedShows, "Date dropped", onOpen, onSearch,
                        subtitle = { listOfNotNull(it.network, it.year?.toString()).joinToString(" • ") },
                        trailing = { it.droppedAt?.let { d -> "Dropped ${fmtDate(d)}" } },
                    )
                    t == "Movies" && tab == "Watchlist" -> SimpleList(
                        store, store.watchlistMovies, "Recently added", onOpen, onSearch,
                        subtitle = { fmtDate(it.released) }, showBookmark = true,
                    )
                    t == "Movies" && tab == "Watched" -> SimpleList(
                        store, store.watchedMovies, "Last watched", onOpen, onSearch,
                        subtitle = { fmtDate(it.lastWatchedAt) }, showCheck = true,
                    )
                    t == "Movies" && tab == "Calendar" -> CalendarList(store, shows = false, onOpen = onOpen, onSearch = onSearch)
                    else -> SimpleList(
                        store, store.droppedMovies, "Date dropped", onOpen, onSearch,
                        subtitle = { fmtDate(it.released) },
                        trailing = { it.droppedAt?.let { d -> "Dropped ${fmtDate(d)}" } },
                    )
                }
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun PullRefresh(store: Store, content: @Composable () -> Unit) {
    androidx.compose.material3.pulltorefresh.PullToRefreshBox(
        isRefreshing = store.pullRefreshing,
        onRefresh = { store.refresh() },
        modifier = Modifier.fillMaxSize(),
    ) { content() }
}

@Composable
private fun WatchingList(store: Store, onOpen: (MediaItem) -> Unit, onSearch: () -> Unit) {
    // Recompose when progress lands.
    @Suppress("UNUSED_EXPRESSION") store.progressVersion
    // Watching = aired unwatched remaining only; caught-up excluded (alpha6).
    val inProgress = remember(store.watchedShows.size, store.progressVersion,
        store.watchingSort, store.droppedKeys) { store.inProgressShows() }
    PullRefresh(store) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            SortBar(
                store.watchingSort.label, onSearch,
                options = WatchingSort.entries.map { it.label },
                onSort = { label ->
                    WatchingSort.entries.firstOrNull { it.label == label }
                        ?.let { store.updateWatchingSort(it) }
                },
            )
        }
        item { SectionHeader("In Progress", inProgress.size) }
        if (inProgress.isEmpty()) {
            item {
                if (store.loading) EmptyState("Syncing…", store.syncStatus ?: "Loading your library from Trakt.")
                else EmptyState("Nothing in progress", "Shows you start watching will appear here.")
            }
        }
        items(inProgress, key = { it.key }, contentType = { "watching" }) { item ->
            WatchingCard(store, item, onClick = { onOpen(item) }, onMarkNext = {
                val s = item.nextSeason; val e = item.nextEpisode
                if (s != null && e != null) store.markWatched(item, s, e)
            })
        }
        // Hide Caught Up OFF: caught-up returning shows get their own
        // section below In Progress (never mixed into it).
        if (!store.hideCaughtUp) {
            val caughtUp = store.watchedShows.filter { show ->
                show.key !in store.droppedKeySet && show.plays > 0 &&
                    show.totalEps > 0 && show.watchedEps >= show.totalEps &&
                    show.status == "returning series"
            }.sortedByDescending { it.lastWatchedAt ?: "" }
            if (caughtUp.isNotEmpty()) {
                item { SectionHeader("Caught Up", caughtUp.size) }
                items(caughtUp, key = { "cu:" + it.key }, contentType = { "watching" }) { item ->
                    WatchingCard(store, item, onClick = { onOpen(item) }, onMarkNext = {})
                }
            }
        }
    }
    }
}

@Composable
private fun SimpleList(
    store: Store, items: List<MediaItem>, sortLabel: String,
    onOpen: (MediaItem) -> Unit, onSearch: () -> Unit,
    subtitle: (MediaItem) -> String,
    showCheck: Boolean = false, showBookmark: Boolean = false,
    trailing: (MediaItem) -> String? = { null },
) {
    var sort by remember(sortLabel) { mutableStateOf(sortLabel) }
    val sorted = remember(items, items.size, sort, store.ignoreArticles) { when (sort) {
        "Last watched" -> items.sortedByDescending { it.lastWatchedAt ?: "" }
        "Recently added" -> items.sortedByDescending { it.listedAt ?: it.lastUpdatedAt ?: "" }
        "Date dropped" -> items.sortedByDescending { it.droppedAt ?: "" }
        "Title A–Z" -> items.sortedBy { sortKey(it.title, store.ignoreArticles) }
        "Rating" -> items.sortedByDescending { it.rating }
        "Year" -> items.sortedByDescending { it.year ?: 0 }
        else -> items
    } }
    PullRefresh(store) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            SortBar(
                sort, onSearch,
                options = listOf(sortLabel, "Title A–Z", "Rating", "Year").distinct(),
                onSort = { sort = it },
            )
        }
        item {
            SectionHeader(
                if (sortLabel == "Date dropped") "Dropped ${if (items.firstOrNull()?.isShow == true) "Shows" else "Movies"}" else "All",
                items.size,
            )
        }
        if (items.isEmpty()) {
            item { EmptyState("Nothing here yet", "Titles you add will appear here.") }
        }
        items(sorted, key = { it.key }, contentType = { "media" }) { item ->
            MediaListRow(
                store, item, subtitle(item),
                showCheck = showCheck, showBookmark = showBookmark,
                trailingDate = trailing(item),
            ) { onOpen(item) }
        }
    }
    }
}

@Composable
private fun CalendarList(store: Store, shows: Boolean, onOpen: (MediaItem) -> Unit, onSearch: () -> Unit) {
    var upcoming by remember { mutableStateOf(true) }
    val today = LocalDate.now()
    val entries = if (shows) store.calendarShows else store.calendarMovies
    val filtered = remember(entries, entries.size, upcoming) { entries.filter { e ->
        val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return@filter false
        if (upcoming) !d.isBefore(today) else d.isBefore(today)
    }.let { if (upcoming) it.sortedBy { e -> e.date } else it.sortedByDescending { e -> e.date } } }

    fun groupOf(e: CalendarEntry): String {
        val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull() ?: return ""
        return when {
            d == today -> "Today"
            d == today.plusDays(1) -> "Tomorrow"
            upcoming && d.isBefore(today.plusDays(8)) -> "Next week"
            upcoming && d.isBefore(today.plusDays(31)) -> "Next 30 days"
            upcoming -> "Later"
            d.isAfter(today.minusDays(8)) -> "Last 7 days"
            d.isAfter(today.minusDays(31)) -> "Last 30 days"
            d.isAfter(today.minusDays(91)) -> "Last 90 days"
            else -> "Earlier"
        }
    }
    val groups = remember(filtered) { filtered.groupBy { groupOf(it) } }

    PullRefresh(store) {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                listOf("Upcoming", "Released").forEachIndexed { i, label ->
                    val selected = (i == 0) == upcoming
                    Row(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(if (selected) C.Pill else Color(0xFF1A2438))
                            .clickable { upcoming = i == 0 }
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (selected) {
                            Text("✓ ", color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        }
                        Text(label, color = if (selected) C.Accent else C.Muted, fontSize = 14.sp, maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.width(10.dp))
                }
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(C.Pill)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                ) {
                    Icon(Icons.Filled.FilterList, null, tint = C.Text, modifier = Modifier.size(22.dp))
                    Icon(Icons.Filled.ViewList, null, tint = C.Text, modifier = Modifier.size(22.dp))
                    Icon(
                        Icons.Filled.Search, null, tint = C.Text,
                        modifier = Modifier.size(22.dp).clickable { onSearch() },
                    )
                }
            }
        }
        if (filtered.isEmpty()) {
            item { EmptyState("Nothing scheduled", "Upcoming releases from your library will appear here.") }
        }
        groups.forEach { (group, list) ->
            item(key = "h-$group") { SectionHeader(group, list.size) }
            items(list, key = { it.item.key + it.date + (it.episode ?: 0) }) { e ->
                CalendarRow(store, e, upcoming) { onOpen(e.item) }
            }
        }
    }
    }
}

@Composable
private fun CalendarRow(store: Store, e: CalendarEntry, upcoming: Boolean, onClick: () -> Unit) {
    val item = e.item
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        PosterWithBadges(item, userRating = store.ratingOf(item), showCheck = item.watched)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    item.title, color = C.Text, fontSize = 17.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                TraktRating(item.rating)
            }
            if (e.season != null && e.episode != null) {
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                        .background(C.Card)
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val badge = when {
                        e.episode == 1 && e.season == 1 -> "Series Premiere" to Color(0xFFF59E0B)
                        e.episode == 1 -> "Premiere" to Color(0xFF22C55E)
                        else -> null
                    }
                    if (badge != null) {
                        Box(
                            Modifier.clip(RoundedCornerShape(6.dp)).background(badge.second)
                                .padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Text(
                                badge.first, color = C.Bg, fontSize = 12.sp,
                                fontWeight = FontWeight.Bold, maxLines = 1,
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        "S%02dE%02d".format(e.season, e.episode),
                        color = C.Accent, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        e.episodeTitle ?: "", color = C.Muted, fontSize = 14.sp,
                        modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.Filled.ChevronRight, null, tint = C.Muted, modifier = Modifier.size(20.dp))
                }
            } else if (item.overview.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    item.overview, color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(8.dp))
            val d = runCatching { LocalDate.parse(e.date.take(10)) }.getOrNull()
            val today = LocalDate.now()
            val label = when {
                d == null -> fmtDate(e.date)
                d == today.plusDays(1) -> "Tomorrow at ${fmtTime(e.firstAired)}"
                upcoming && d.isAfter(today) -> {
                    val days = java.time.temporal.ChronoUnit.DAYS.between(today, d)
                    "In $days days · ${d.format(DateTimeFormatter.ofPattern("EEE, d MMM", Locale.ENGLISH))}" +
                        if (e.firstAired != null && e.firstAired.length > 10) " at ${fmtTime(e.firstAired)}" else ""
                }
                e.firstAired != null && e.firstAired.length > 10 -> fmtDateTime(e.firstAired, store.use24h)
                else -> fmtDate(e.date)
            }
            Text(label, color = C.Muted, fontSize = 13.sp)
        }
    }
}
