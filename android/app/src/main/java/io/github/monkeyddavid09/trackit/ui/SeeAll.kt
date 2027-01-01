package io.github.monkeyddavid09.trackit.ui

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.ViewList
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/** Full-screen "See all" destination. kind: watched|watchlist|favourites|history|ratings|trendingShows|trendingMovies|recent */
@Composable
fun SeeAllScreen(
    store: Store, title: String, kind: String,
    onOpen: (MediaItem) -> Unit, onBack: () -> Unit,
) {
    var seg by remember { mutableStateOf(0) } // All Movies Shows
    var grid by remember { mutableStateOf(true) }
    var sort by remember { mutableStateOf(0) }
    val sorts = listOf("Recent", "Title", "Rating", "Year")

    val base: List<MediaItem> = when {
        kind.startsWith("genre:") -> {
            val parts = kind.split(":")
            val genre = parts.getOrNull(1) ?: ""
            val type = parts.getOrNull(2) ?: "all"
            (store.watchedMovies + store.watchedShows).filter {
                genre in it.genres && (type == "all" || it.type == type)
            }
        }
        kind.startsWith("decade:") -> {
            val decade = kind.removePrefix("decade:").toIntOrNull() ?: 0
            (store.watchedMovies + store.watchedShows).filter {
                it.year != null && it.year in decade..decade + 9
            }
        }
        kind.startsWith("rating:") -> {
            val r = kind.removePrefix("rating:").toIntOrNull() ?: 0
            (store.watchedMovies + store.watchedShows).filter { store.ratingOf(it) == r }
        }
        kind.startsWith("day:") -> {
            val day = kind.removePrefix("day:")
            store.history.filter {
                runCatching {
                    OffsetDateTime.parse(it.watchedAt)
                        .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().toString()
                }.getOrNull() == day
            }.mapNotNull { h ->
                store.findItem(if (h.type == "movie") "movie" else "show", h.traktId)
            }.distinctBy { it.key }
        }
        kind.startsWith("period:") -> {
            // period:<startIso>:<endIso>:<all|movie|show> — stats drill-down
            val parts = kind.split(":")
            val start = parts.getOrNull(1) ?: ""
            val end = parts.getOrNull(2) ?: ""
            val type = parts.getOrNull(3) ?: "all"
            store.history.filter { h ->
                val d = runCatching {
                    OffsetDateTime.parse(h.watchedAt)
                        .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate().toString()
                }.getOrNull() ?: return@filter false
                d >= start && d <= end &&
                    (type == "all" || (if (h.type == "movie") "movie" else "show") == type)
            }.mapNotNull { h ->
                store.findItem(if (h.type == "movie") "movie" else "show", h.traktId)
            }.distinctBy { it.key }
        }
        else -> when (kind) {
        "watched", "recent" -> store.watchedMovies + store.watchedShows
        "watchlist" -> store.watchlistMovies + store.watchlistShows
        "favourites" -> store.favoriteMovies + store.favoriteShows
        "ratings" -> (store.watchedMovies + store.watchedShows).filter { store.ratingOf(it) > 0 }
        "trendingShows" -> store.trendingShows
        "trendingMovies" -> store.trendingMovies
        else -> emptyList()
        }
    }
    val filtered = base.filter {
        when (seg) { 1 -> !it.isShow; 2 -> it.isShow; else -> true }
    }
    val sorted = when (sort) {
        1 -> filtered.sortedBy { it.title.lowercase() }
        2 -> filtered.sortedWith(
            compareByDescending<MediaItem> { store.ratingOf(it) }
                .thenByDescending { it.lastWatchedAt ?: "" }
        )
        3 -> filtered.sortedByDescending { it.year ?: 0 }
        else -> filtered.sortedByDescending {
            it.lastWatchedAt ?: it.listedAt ?: ""
        }
    }

    Column(Modifier.fillMaxSize().background(Color.Black)) {
        Spacer(Modifier.height(48.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(44.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp)) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val count = if (kind == "history") {
                    store.history.size.takeIf { it > 0 } ?: store.lastHistoryCount
                } else sorted.size
                Text(
                    if (kind == "history" && store.history.isEmpty() && store.loading)
                        "Syncing…" else "%,d items".format(count),
                    color = C.Muted, fontSize = 12.sp,
                )
            }
            if (kind != "history") {
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(C.Card)
                        .clickable { grid = !grid },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (grid) Icons.Filled.ViewList else Icons.Filled.GridView,
                        "Toggle layout", tint = Color.White, modifier = Modifier.size(19.dp),
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))

        when (kind) {
            "history" -> {
                if (store.history.isEmpty()) {
                    EmptyState(
                        if (store.loading) "Syncing history…" else "No history yet",
                        if (store.loading) "Your watch history is loading from Trakt."
                        else "Watched movies and episodes will appear here.",
                    )
                }
                LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                    items(store.history, key = { it.watchedAt + it.traktId + (it.episode ?: 0) + it.title }) { h ->
                        Row(
                            Modifier.fillMaxWidth().clickable {
                                store.findItem(if (h.type == "movie") "movie" else "show", h.traktId)
                                    ?.let(onOpen)
                            }.padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Poster(h.thumb ?: h.poster, Modifier.size(104.dp, 60.dp), radius = 10)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(h.title, color = Color.White, fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold, maxLines = 1,
                                    overflow = TextOverflow.Ellipsis)
                                if (h.season != null && h.episode != null) {
                                    Text(
                                        "S%02dE%02d".format(h.season, h.episode) +
                                            (h.episodeTitle?.let { " · $it" } ?: ""),
                                        color = C.Muted, fontSize = 12.sp, maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Text(
                                    runCatching {
                                        OffsetDateTime.parse(h.watchedAt)
                                            .atZoneSameInstant(ZoneId.systemDefault())
                                            .format(DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a", Locale.ENGLISH))
                                    }.getOrDefault(""),
                                    color = C.Muted2, fontSize = 12.sp,
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Segmented(listOf("All", "Movies", "Shows"), seg, { seg = it })
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp)).background(C.Pill)
                            .clickable { sort = (sort + 1) % sorts.size }
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Text("↕ ${sorts[sort]}", color = Color.White, fontSize = 12.sp,
                            maxLines = 1, softWrap = false)
                    }
                }
                Spacer(Modifier.height(14.dp))
                if (sorted.isEmpty()) {
                    EmptyState("Nothing here yet", "Items will appear here once synced from Trakt.")
                } else if (grid) {
                    // 3 columns on phone (Cinopsys rails), more on tablet.
                    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
                        val cols = if (maxWidth > 600.dp) 5 else 3
                        val cellW = ((maxWidth.value - 32 - (cols - 1) * 10) / cols).toInt()
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(cols),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                        gridItems(sorted, key = { it.key }) { item ->
                            Column(Modifier.clickable { onOpen(item) }) {
                                PosterWithBadges(
                                    item, width = cellW, height = cellW * 3 / 2,
                                    userRating = store.ratingOf(item),
                                    showCheck = item.watched, showHeart = item.favorite,
                                    showBookmark = kind == "watchlist",
                                    badgeSize = 20,
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(item.title, color = Color.White, fontSize = 11.sp,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp)
                                Text(
                                    listOfNotNull(item.year?.toString(), if (item.isShow) "Show" else "Movie")
                                        .joinToString(" • "),
                                    color = C.Muted2, fontSize = 11.sp,
                                )
                            }
                        }
                        }
                    }
                } else {
                    LazyColumn(contentPadding = PaddingValues(bottom = 120.dp)) {
                        items(sorted, key = { it.key }) { item ->
                            MediaListRow(
                                store, item,
                                subtitle = listOfNotNull(
                                    item.year?.toString(), if (item.isShow) "Show" else "Movie",
                                ).joinToString(" • "),
                            ) { onOpen(item) }
                        }
                    }
                }
            }
        }
    }
}

/** SEASON banner destination: previous-year review from real history. */
@Composable
fun YearReviewScreen(store: Store, onBack: () -> Unit, onOpen: (MediaItem) -> Unit) {
    val year = LocalDate.now().year - 1
    val entries = store.history.filter {
        runCatching {
            OffsetDateTime.parse(it.watchedAt).atZoneSameInstant(ZoneId.systemDefault()).year == year
        }.getOrDefault(false)
    }
    val totalMin = entries.sumOf { it.runtime.toLong() }
    val movies = entries.count { it.type == "movie" }
    val episodes = entries.count { it.type == "episode" }
    val shows = entries.filter { it.type == "episode" }.map { it.traktId }.distinct().size
    val perMonth = (1..12).map { m ->
        entries.filter {
            runCatching {
                OffsetDateTime.parse(it.watchedAt).atZoneSameInstant(ZoneId.systemDefault()).monthValue == m
            }.getOrDefault(false)
        }.sumOf { it.runtime }
    }
    val maxMonth = (perMonth.maxOrNull() ?: 1).coerceAtLeast(1)
    val topShow = entries.filter { it.type == "episode" }
        .groupBy { it.traktId }.maxByOrNull { it.value.size }?.value?.firstOrNull()
    val topGenres = entries.flatMap { it.genres }.groupingBy { it }.eachCount()
        .entries.sortedByDescending { it.value }.take(5)

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Spacer(Modifier.height(48.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(44.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White, modifier = Modifier.size(20.dp)) }
                Spacer(Modifier.width(14.dp))
                Text("SEASON $year", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(18.dp))
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color(0xFF8E2A1E), Color(0xFF8A6D1F), Color(0xFF1E4A7A))
                        )
                    ).padding(20.dp)
            ) {
                Column {
                    Text("Your $year in movies and TV", color = Color.White,
                        fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(8.dp))
                    Text(fmtDurationLong(totalMin), color = Color.White,
                        fontSize = 30.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "%,d movies · %,d episodes · %,d shows".format(movies, episodes, shows),
                        color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp,
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(18.dp)).background(C.Card).padding(18.dp)
            ) {
                Text("Watch time by month", color = Color.White, fontSize = 17.sp,
                    fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().height(130.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    perMonth.forEachIndexed { i, v ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.width(16.dp)
                                    .height((4 + 96 * v / maxMonth).dp)
                                    .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                                    .background(if (v == maxMonth && v > 0) Color(0xFFD6E4F7) else Color(0xFF3A3D42))
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                listOf("J", "F", "M", "A", "M", "J", "J", "A", "S", "O", "N", "D")[i],
                                color = C.Muted, fontSize = 11.sp,
                            )
                        }
                    }
                }
            }
            if (topShow != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp)).background(C.Card)
                        .clickable {
                            store.findItem("show", topShow.traktId)?.let(onOpen)
                        }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Poster(topShow.poster, Modifier.size(54.dp, 80.dp), radius = 8)
                    Spacer(Modifier.width(14.dp))
                    Column {
                        Text("Most watched show", color = C.Muted, fontSize = 12.sp)
                        Text(topShow.title, color = Color.White, fontSize = 16.sp,
                            fontWeight = FontWeight.Bold, maxLines = 2,
                            overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (topGenres.isNotEmpty()) {
                Spacer(Modifier.height(14.dp))
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                        .clip(RoundedCornerShape(18.dp)).background(C.Card).padding(18.dp)
                ) {
                    Text("Top genres", color = Color.White, fontSize = 17.sp,
                        fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(12.dp))
                    val maxG = topGenres.first().value.coerceAtLeast(1)
                    topGenres.forEach { (genre, count) ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(genreLabel(genre), color = Color.White, fontSize = 13.sp,
                                modifier = Modifier.width(130.dp), maxLines = 1,
                                overflow = TextOverflow.Ellipsis)
                            Box(
                                Modifier.weight(1f).height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)).background(C.Line)
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(count.toFloat() / maxG).height(6.dp)
                                        .clip(RoundedCornerShape(3.dp)).background(C.Accent)
                                )
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("$count", color = C.Muted, fontSize = 12.sp)
                        }
                        Spacer(Modifier.height(10.dp))
                    }
                }
            }
            if (entries.isEmpty()) {
                Spacer(Modifier.height(20.dp))
                EmptyState("No $year history", "Nothing was watched in $year on this Trakt account.")
            }
        }
    }
}
