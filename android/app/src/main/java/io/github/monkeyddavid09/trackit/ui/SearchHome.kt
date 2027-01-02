package io.github.monkeyddavid09.trackit.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.TraktList
import io.github.monkeyddavid09.trackit.data.arr
import io.github.monkeyddavid09.trackit.data.i
import io.github.monkeyddavid09.trackit.data.o
import io.github.monkeyddavid09.trackit.data.parseMedia
import io.github.monkeyddavid09.trackit.data.s
import com.google.gson.JsonObject
import kotlinx.coroutines.delay
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import java.net.URLEncoder

@Composable
fun SearchScreen(store: Store, onOpen: (MediaItem) -> Unit) {
    var query by remember { mutableStateOf("") }
    val results = remember { mutableStateListOf<MediaItem>() }
    var searching by remember { mutableStateOf(false) }

    LaunchedEffect(query) {
        if (query.trim().length < 2) { results.clear(); searching = false; return@LaunchedEffect }
        delay(350)
        searching = true
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        val arr = store.trakt.getArray("/search/movie,show?query=$q&limit=30&extended=full,images")
        results.clear()
        results.addAll(arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val type = o.s("type") ?: return@mapNotNull null
            val m = o.o(type) ?: return@mapNotNull null
            parseMedia(type, m)
        })
        searching = false
    }

    // Alpha21: instant offline suggestions from the bundled search
    // index while Trakt search runs (and when offline entirely).
    @Suppress("UNUSED_EXPRESSION") store.seedVersion
    val offlineResults = remember(query, store.seedVersion) {
        if (query.trim().length >= 2)
            io.github.monkeyddavid09.trackit.data.Seed.search(query)
        else emptyList()
    }
    val scope = rememberCoroutineScope()
    val openResolved: (MediaItem) -> Unit = { item ->
        if (item.traktId < 0) scope.launch { onOpen(store.resolveTmdbItem(item)) }
        else onOpen(item)
    }
    val trending = remember(
        store.trendingMovies.size, store.trendingShows.size, store.seedVersion,
    ) {
        val live = store.trendingShows.take(5) + store.trendingMovies.take(5)
        // Seed rails paint instantly/offline; live replaces them.
        val seed = store.seedRail("trendingShows").take(5) +
            store.seedRail("trendingMovies").take(5)
        (live.ifEmpty { seed }).sortedByDescending { it.votes }
    }

    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            Spacer(Modifier.height(52.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(14.dp)).background(C.Segment)
                    .padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(24.dp))
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f)) {
                    if (query.isEmpty()) {
                        Text("Search movies, shows...", color = C.Muted, fontSize = 15.sp)
                    }
                    BasicTextField(
                        value = query, onValueChange = { query = it },
                        singleLine = true,
                        textStyle = TextStyle(color = C.Text, fontSize = 15.sp),
                        cursorBrush = SolidColor(C.Accent),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            Spacer(Modifier.height(24.dp))
        }
        if (query.trim().length >= 2) {
            if (searching) {
                item { Text("Searching...", color = C.Muted, modifier = Modifier.padding(16.dp)) }
            }
            val shownTmdb = results.mapNotNull { it.tmdb }.toSet()
            val offlineShown = offlineResults.filter { it.tmdb !in shownTmdb }
            items(offlineShown, key = { "seed:" + it.key }) { item ->
                MediaListRow(
                    store, item,
                    subtitle = listOfNotNull(item.year?.toString(), if (item.isShow) "Show" else "Movie")
                        .joinToString(" • "),
                ) { openResolved(item) }
            }
            items(results, key = { it.key }) { item ->
                MediaListRow(
                    store, item,
                    subtitle = listOfNotNull(item.year?.toString(), if (item.isShow) "Show" else "Movie")
                        .joinToString(" • "),
                ) { onOpen(item) }
            }
            if (!searching && results.isEmpty() && offlineShown.isEmpty()) {
                item { EmptyState("No results", "Try a different title.") }
            }
        } else {
            item {
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.TrendingUp, null, tint = C.Accent, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Trending searches", color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(16.dp))
            }
            itemsIndexed(trending, key = { _, it -> it.key }) { index, item ->
                Row(
                    Modifier.fillMaxWidth().clickable { openResolved(item) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "${index + 1}", color = C.Text, fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.width(36.dp),
                    )
                    Poster(item.poster, Modifier.size(52.dp, 78.dp), radius = 8)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            item.title, color = C.Text, fontSize = 15.sp,
                            lineHeight = 18.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            listOfNotNull(item.year?.toString(), if (item.isShow) "Show" else "Movie")
                                .joinToString(" • "),
                            color = C.Muted, fontSize = 13.sp,
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when {
                                item.watchers >= 1000 -> String.format("%.1fK", item.watchers / 1000.0)
                                item.watchers > 0 -> "${item.watchers}"
                                item.votes >= 1000 -> String.format("%.1fK", item.votes / 1000.0)
                                else -> "${item.votes}"
                            },
                            color = C.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PosterRail(
    store: Store, title: String, items: List<MediaItem>,
    onOpen: (MediaItem) -> Unit, onSeeAll: (() -> Unit)? = null,
) {
    if (items.isEmpty()) return
    var expanded by remember(title) { mutableStateOf(true) }
    val railScope = rememberCoroutineScope()
    val openItem: (MediaItem) -> Unit = { item ->
        // Alpha21 seed items resolve to Trakt on tap (tracking intact).
        if (item.traktId < 0) railScope.launch { onOpen(store.resolveTmdbItem(item)) }
        else onOpen(item)
    }
    Column(Modifier.padding(top = 22.dp)) {
        if (title.isNotBlank()) Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle(
                title.removeSuffix("  ⌄"), expanded = expanded,
                modifier = Modifier.weight(1f),
            ) { expanded = !expanded }
            if (onSeeAll != null) {
                Text(
                    "See all  ›", color = C.Muted, fontSize = 14.sp,
                    modifier = Modifier.clickable { onSeeAll() },
                )
            }
        }
        if (expanded) {
        Spacer(Modifier.height(14.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(items, key = { it.key + ":" + (it.tmdb ?: it.title) }) { item ->
                Column(Modifier.width(118.dp).clickable { openItem(item) }) {
                    PosterWithBadges(
                        item, width = 118, height = 177,
                        userRating = store.ratingOf(item), showCheck = item.watched,
                        showHeart = item.favorite,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        item.title, color = C.Text, fontSize = 13.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp,
                    )
                }
            }
        }
        }
    }
}

@Composable
fun HomeScreen(store: Store, onOpen: (MediaItem) -> Unit, onSearch: () -> Unit, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    @Suppress("UNUSED_EXPRESSION") store.progressVersion
    // Same central logic as Library Watching: dropped + caught-up excluded.
    val upNext = store.inProgressShows().take(10)
    val recent = (store.watchedMovies + store.watchedShows)
        .filter { !store.isDropped(it) }
        .sortedByDescending { it.lastWatchedAt ?: "" }.take(15)
    PullRefresh(store) {
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                Starfield(Modifier.fillMaxWidth().height(300.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(56.dp))
                    Text("TrackIt", color = C.Text, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, fontFamily = SoraFamily)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        store.profile?.let {
                            val who = it.name.ifBlank { it.username }
                            if (who.isBlank()) "Your movies and shows, in one place"
                            else "Welcome back, $who"
                        } ?: "Your movies and shows, in one place",
                        color = C.Muted, fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(C.Segment).clickable { onSearch() }
                            .padding(horizontal = 16.dp, vertical = 15.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Search, null, tint = C.Muted, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(12.dp))
                        Text("Search movies, shows...", color = C.Muted, fontSize = 15.sp)
                    }
                }
            }
        }
        if (upNext.isNotEmpty()) {
            item { SectionHeader("Up Next", upNext.size) }
            items(upNext, key = { it.key }) { item ->
                WatchingCard(store, item, onClick = { onOpen(item) }, onMarkNext = {
                    val s = item.nextSeason; val e = item.nextEpisode
                    if (s != null && e != null) store.markWatched(item, s, e)
                })
            }
        }
        if (upNext.isEmpty() && recent.isEmpty() &&
            store.watchlistMovies.isEmpty() && store.watchlistShows.isEmpty() &&
            store.loaded && !store.loading
        ) {
            item {
                EmptyState(
                    "Start your library",
                    "Search for a movie or show, mark it watched or add it " +
                        "to your watchlist — it will appear here.",
                )
            }
        }
        item { PosterRail(store, "Trending Shows", store.trendingShows.ifEmpty { store.seedRail("trendingShows") }, onOpen, onSeeAll = { onSeeAll("trendingShows", "Trending Shows") }) }
        item { PosterRail(store, "Trending Movies", store.trendingMovies.ifEmpty { store.seedRail("trendingMovies") }, onOpen, onSeeAll = { onSeeAll("trendingMovies", "Trending Movies") }) }
        // Alpha21 bundled rails: instant + offline, refreshed per release.
        item { PosterRail(store, "Popular Movies", store.seedRail("popularMovies"), onOpen) }
        item { PosterRail(store, "Indian Cinema", store.seedRail("indianMovies"), onOpen) }
        item { PosterRail(store, "Anime", store.seedRail("anime"), onOpen) }
        item { PosterRail(store, "Popular Shows", store.seedRail("popularShows"), onOpen) }
        item { PosterRail(store, "Top Rated Movies", store.seedRail("topMovies"), onOpen) }
        item { PosterRail(store, "Now Playing", store.seedRail("nowPlaying"), onOpen) }
        item { PosterRail(store, "Coming Soon", store.seedRail("upcoming"), onOpen) }
        item { PosterRail(store, "Recently Watched", recent, onOpen, onSeeAll = { onSeeAll("recent", "Recently Watched") }) }
        item { PosterRail(store, "Your Watchlist", store.watchlistMovies + store.watchlistShows, onOpen, onSeeAll = { onSeeAll("watchlist", "Watchlist") }) }
    }
    }
}

@Composable
fun ListsScreen(store: Store, onOpenList: (TraktList) -> Unit) {
    // Alpha18: never sit on 0 lists after a tracking-only refresh.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        if (store.lists.isEmpty()) store.refreshLists()
    }
    var showCreate by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 144.dp),
    ) {
        item {
            Box(Modifier.fillMaxWidth()) {
                Starfield(Modifier.fillMaxWidth().height(300.dp))
                Column(Modifier.padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(52.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Movies", color = C.Muted, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Spacer(Modifier.width(20.dp))
                        Text("Shows", color = C.Muted, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        Spacer(Modifier.weight(1f))
                        Text("Lists", color = C.Text, fontSize = 26.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                    }
                    Spacer(Modifier.height(20.dp))
                    Row(
                        Modifier.clip(RoundedCornerShape(999.dp)).background(C.Pill)
                            .clickable { showCreate = !showCreate }
                            .padding(horizontal = 18.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Add, null, tint = C.Text, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("New list", color = C.Text, fontSize = 14.sp)
                    }
                    if (showCreate) {
                        Spacer(Modifier.height(14.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier.weight(1f).clip(RoundedCornerShape(12.dp))
                                    .background(C.Segment).padding(14.dp)
                            ) {
                                if (newName.isEmpty()) Text("List name", color = C.Muted, fontSize = 14.sp)
                                BasicTextField(
                                    value = newName, onValueChange = { newName = it },
                                    singleLine = true,
                                    textStyle = TextStyle(color = C.Text, fontSize = 14.sp),
                                    cursorBrush = SolidColor(C.Accent),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text(
                                "Create", color = C.Accent, fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable {
                                    if (newName.isNotBlank()) {
                                        store.scope.launch {
                                            val body = JsonObject().apply {
                                                addProperty("name", newName.trim())
                                                addProperty("privacy", "private")
                                            }
                                            store.trakt.post("/users/me/lists", body)
                                            newName = ""; showCreate = false
                                            store.loadAll(force = true)
                                        }
                                    }
                                }.padding(8.dp),
                            )
                        }
                    }
                }
            }
            SectionHeader("Your Lists", store.lists.size)
        }
        if (store.lists.isEmpty()) {
            item { EmptyState("No lists yet", "Create a list to organise what you want to watch.") }
        }
        items(store.lists, key = { it.traktId }) { list ->
            Row(
                Modifier.fillMaxWidth().clickable { onOpenList(list) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(92.dp, 92.dp).clip(RoundedCornerShape(12.dp))
                        .background(C.Card2),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("☰", color = C.Muted, fontSize = 24.sp)
                }
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(list.name, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                    if (list.description.isNotBlank()) {
                        Text(list.description, color = C.Muted, fontSize = 13.sp, maxLines = 2)
                    }
                    Text("${list.itemCount} items", color = C.Muted, fontSize = 13.sp)
                }
                Text("›", color = C.Muted, fontSize = 20.sp)
            }
        }
    }
}

@Composable
fun ListDetailScreen(store: Store, list: TraktList, onOpen: (MediaItem) -> Unit, onBack: () -> Unit) {
    val itemsState = remember { mutableStateListOf<MediaItem>() }
    var loading by remember { mutableStateOf(true) }
    LaunchedEffect(list.traktId) {
        val arr = store.trakt.getArray(
            "/users/me/lists/${list.traktId}/items?extended=full,images&limit=500"
        )
        itemsState.clear()
        itemsState.addAll(arr.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val type = o.s("type") ?: return@mapNotNull null
            val m = o.o(type) ?: return@mapNotNull null
            parseMedia(type, m)
        })
        loading = false
    }
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Spacer(Modifier.height(52.dp))
            Row(
                Modifier.padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    "‹", color = C.Text, fontSize = 28.sp,
                    modifier = Modifier.clickable { onBack() }.padding(end = 14.dp),
                )
                Column {
                    Text(list.name, color = C.Text, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                    Text("${itemsState.size} items", color = C.Muted, fontSize = 13.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            if (loading) Text("Loading...", color = C.Muted, modifier = Modifier.padding(16.dp))
        }
        items(itemsState, key = { it.key }) { item ->
            MediaListRow(
                store, item,
                subtitle = listOfNotNull(item.year?.toString(), if (item.isShow) "Show" else "Movie")
                    .joinToString(" • "),
            ) { onOpen(item) }
        }
    }
}
