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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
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

fun minutesOf(store: Store, type: String? = null): Long =
    store.history.filter { type == null || it.type == type }.sumOf { it.runtime.toLong() }

fun fmtDuration(minutes: Long): String {
    val d = minutes / (60 * 24); val h = (minutes % (60 * 24)) / 60; val m = minutes % 60
    return when {
        d > 0 -> "${d}d ${h}h"
        h > 0 -> "${h}h ${m}m"
        else -> "${m}m"
    }
}

fun fmtDurationLong(minutes: Long): String {
    val d = minutes / (60 * 24); val h = (minutes % (60 * 24)) / 60; val m = minutes % 60
    return when {
        d > 0 -> "$d days, $h hours"
        h > 0 -> "$h hours, $m minutes"
        else -> "$m minutes"
    }
}

fun currentStreak(store: Store): Int {
    val days = store.history.mapNotNull {
        runCatching {
            OffsetDateTime.parse(it.watchedAt).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
        }.getOrNull()
    }.toSet()
    var streak = 0
    var day = LocalDate.now()
    if (day !in days) day = day.minusDays(1)
    while (day in days) { streak++; day = day.minusDays(1) }
    return streak
}

fun bestStreak(store: Store): Int {
    val days = store.history.mapNotNull {
        runCatching {
            OffsetDateTime.parse(it.watchedAt).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
        }.getOrNull()
    }.toSet().sorted()
    var best = 0; var run = 0; var prev: LocalDate? = null
    for (d in days) {
        run = if (prev != null && d == prev!!.plusDays(1)) run + 1 else 1
        if (run > best) best = run
        prev = d
    }
    return best
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun ProfileScreen(
    store: Store, onOpen: (MediaItem) -> Unit,
    onSettings: () -> Unit, onStats: () -> Unit,
    onSeeAll: (String, String) -> Unit = { _, _ -> },
    onYearReview: () -> Unit = {},
) {
    val profile = store.profile
    val context = androidx.compose.ui.platform.LocalContext.current
    var tab by remember { mutableStateOf(0) }
    val tabs = store.profileSectionOrder
    // Never paint zeros during/after a failed sync: last-good totals win
    // until fresh history lands.
    val episodes = store.history.count { it.type == "episode" }
        .takeIf { it > 0 } ?: store.lastEpisodes
    val showMinutes = minutesOf(store, "episode")
        .takeIf { it > 0 } ?: store.lastShowMinutes
    val movieMinutes = minutesOf(store, "movie")
        .takeIf { it > 0 } ?: store.lastMovieMinutes
    val syncing = store.loading && store.history.isEmpty()
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 148.dp),
    ) {
        item {
            Spacer(Modifier.height(44.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Spacer(Modifier.weight(1f))
                Row(
                    Modifier.clip(RoundedCornerShape(999.dp)).background(C.Card)
                        .padding(horizontal = 18.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Icon(
                        Icons.Filled.Share, "Share TrackIt", tint = C.Text,
                        modifier = Modifier.size(24.dp)
                            .clickable { shareTrackItApp(context) },
                    )
                    Icon(
                        Icons.Filled.Settings, "Settings", tint = C.Text,
                        modifier = Modifier.size(24.dp).clickable { onSettings() },
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Column(Modifier.padding(horizontal = 16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircleImage(profile?.avatar, Modifier.size(88.dp))
                    Spacer(Modifier.weight(1f))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp)).background(C.Card2)
                            .clickable {
                                runCatching {
                                    context.startActivity(
                                        android.content.Intent(
                                            android.content.Intent.ACTION_VIEW,
                                            android.net.Uri.parse("https://trakt.tv/settings"),
                                        )
                                    )
                                }
                            }
                            .padding(horizontal = 20.dp, vertical = 11.dp)
                    ) {
                        Text("Edit profile", color = C.Text, fontSize = 13.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    profile?.name?.ifBlank { profile.username }
                        ?.ifBlank { "Welcome" } ?: "Welcome",
                    color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                if (!profile?.username.isNullOrBlank()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("@${profile!!.username}", color = C.Muted, fontSize = 15.sp)
                        if (profile.vip) {
                            Spacer(Modifier.width(10.dp))
                            Box(
                                Modifier.clip(RoundedCornerShape(6.dp)).background(C.Pink)
                                    .padding(horizontal = 7.dp, vertical = 3.dp)
                            ) {
                                Text("✓+", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    listOf(
                        (profile?.followers ?: 0) to "followers",
                        (profile?.following ?: 0) to "following",
                        (profile?.friends ?: 0) to "friends",
                    ).forEach { (count, label) ->
                        Text(
                            androidx.compose.ui.text.buildAnnotatedString {
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = C.Text, fontWeight = FontWeight.Bold))
                                append("$count")
                                pop()
                                append(" $label")
                            },
                            color = C.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false,
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                    profile?.joinedAt?.let {
                        val joined = runCatching {
                            OffsetDateTime.parse(it).format(
                                DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH)
                            )
                        }.getOrDefault("")
                        Text("▦ Joined $joined", color = C.Muted, fontSize = 13.sp)
                    }
                    profile?.location?.takeIf { it.isNotBlank() }?.let {
                        Text("◎ $it", color = C.Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                // Cinopsys order: Episodes, Show time, Movies visible row;
                // Movie time + Shows after.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Episodes", if (syncing && episodes == 0) "…" else "%,d".format(episodes), onStats, Modifier.weight(1f))
                    StatCard("Show time", if (syncing && showMinutes == 0L) "…" else fmtDuration(showMinutes), onStats, Modifier.weight(1f))
                    StatCard("Movies", "%,d".format(store.watchedMovies.size), onStats, Modifier.weight(1f))
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCard("Movie time", if (syncing && movieMinutes == 0L) "…" else fmtDuration(movieMinutes), onStats, Modifier.weight(1f))
                    StatCard("Shows", "%,d".format(store.watchedShows.size), onStats, Modifier.weight(1f))
                    Spacer(Modifier.weight(1f))
                }
                if (syncing) {
                    Spacer(Modifier.height(10.dp))
                    Text(store.syncStatus ?: "Syncing…", color = C.Muted, fontSize = 12.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        // Sticky tab bar: solid background so content never overlaps it.
        stickyHeader {
            LazyRow(
                modifier = Modifier.fillMaxWidth().background(C.Bg)
                    .statusBarsPadding()
                    .padding(top = 8.dp, bottom = 2.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                items(tabs.size, key = { tabs[it] }) { i ->
                    Column(
                        Modifier.clickable { if (tabs[i] == "Statistics") onStats() else tab = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            tabs[i], fontSize = 15.sp,
                            color = if (tab == i) C.Text else C.Muted,
                            fontWeight = if (tab == i) FontWeight.Bold else FontWeight.Normal,
                        )
                        Spacer(Modifier.height(7.dp))
                        Box(
                            Modifier.height(3.dp).width((tabs[i].length * 9).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (tab == i) C.Accent else Color.Transparent)
                        )
                    }
                }
            }
        }
        item { Spacer(Modifier.height(8.dp)) }

        // Profile sections in the user's Customization order. Statistics
        // tab shows the following sections in that same order.
        val selected = tabs.getOrElse(tab) { "Statistics" }
        if (selected == "Statistics") {
            tabs.filter { it != "Statistics" }.forEach { section ->
                when (section) {
                    "Ratings" -> item { RatingsSection(store, onSeeAll) }
                    "Watch History" -> item { WatchHistorySection(store, onOpen, onSeeAll) }
                    "Watched" -> item { WatchedRails(store, onOpen, onSeeAll) }
                    "Watchlist" -> item {
                        PosterRail(store, "Watchlist", store.watchlistMovies + store.watchlistShows, onOpen, onSeeAll = { onSeeAll("watchlist", "Watchlist") })
                    }
                    "Favourites" -> item {
                        PosterRail(store, "Favourites", store.favoriteMovies + store.favoriteShows, onOpen, onSeeAll = { onSeeAll("favourites", "Favourites") })
                    }
                }
            }
        } else {
            when (selected) {
                "Ratings" -> item { RatingsSection(store, onSeeAll) }
                "Watch History" -> {
                    item { WatchHistorySection(store, onOpen, onSeeAll) }
                    item { WatchedRails(store, onOpen, onSeeAll) }
                }
                "Watched" -> item { WatchedRails(store, onOpen, onSeeAll) }
                "Watchlist" -> item {
                    PosterRail(store, "Watchlist", store.watchlistMovies + store.watchlistShows, onOpen, onSeeAll = { onSeeAll("watchlist", "Watchlist") })
                }
                else -> item {
                    PosterRail(store, "Favourites", store.favoriteMovies + store.favoriteShows, onOpen, onSeeAll = { onSeeAll("favourites", "Favourites") })
                }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, onClick: () -> Unit = {}, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick() }
            .border(1.dp, C.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Text(label, color = C.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(4.dp))
        Text(value, color = C.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
    }
}

@Composable
private fun StatisticsPreview(store: Store, onStats: () -> Unit) {
    Column(Modifier.padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(10.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(C.Card)
                .clickable { onStats() }.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Detailed Statistics", color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(
                    "Total watch time ${fmtDurationLong(minutesOf(store))}",
                    color = C.Muted, fontSize = 13.sp,
                )
            }
            Text("›", color = C.Muted, fontSize = 21.sp)
        }
    }
    RatingsSection(store)
    WatchHistorySection(store, {})
}

@Composable
fun RatingsSection(store: Store, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    val rated = (store.watchedMovies + store.watchedShows)
        .map { store.ratingOf(it) }.filter { it > 0 }
    val counts = (1..10).map { r -> rated.count { it == r } }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Ratings", color = C.Muted, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("${store.ratingsCount} total  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("ratings", "Ratings") })
        }
        Spacer(Modifier.height(14.dp))
        Histogram(counts, (1..10).map { "$it" })
    }
}

@Composable
fun WatchHistorySection(store: Store, onOpen: (MediaItem) -> Unit, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    var historyExpanded by remember { mutableStateOf(true) }
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle("Watch History", expanded = historyExpanded, modifier = Modifier.weight(1f)) { historyExpanded = !historyExpanded }
            Text("See all  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("history", "Watch History") })
        }
        if (historyExpanded) {
        Spacer(Modifier.height(16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(store.history.take(20), key = { it.watchedAt + it.traktId + (it.episode ?: 0) }) { h ->
                Box(
                    Modifier.width(280.dp).height(158.dp).clip(RoundedCornerShape(16.dp))
                        .clickable {
                            store.findItem(if (h.type == "movie") "movie" else "show", h.traktId)
                                ?.let(onOpen)
                        }
                ) {
                    Poster(h.thumb ?: h.poster, Modifier.fillMaxSize(), radius = 16)
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.75f))
                            )
                        )
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(16.dp)) {
                        Text(h.title, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (h.season != null && h.episode != null) {
                            Text(
                                "S%02dE%02d".format(h.season, h.episode),
                                color = C.Text.copy(alpha = 0.85f), fontSize = 13.sp,
                            )
                        }
                    }
                }
            }
        }
        }
    }
}

@Composable
fun WatchedRails(store: Store, onOpen: (MediaItem) -> Unit, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    var seg by remember { mutableStateOf(1) }
    var watchedExpanded by remember { mutableStateOf(true) }
    Column(Modifier.padding(top = 22.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionTitle("Watched", expanded = watchedExpanded, modifier = Modifier.weight(1f)) { watchedExpanded = !watchedExpanded }
            Text("See all  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("watched", "Watched") })
        }
        if (watchedExpanded) {
        Spacer(Modifier.height(14.dp))
        Segmented(
            listOf("All", "Movies", "Shows"), seg, { seg = it },
            Modifier.padding(horizontal = 16.dp),
        )
        val items = when (seg) {
            1 -> store.watchedMovies.take(20)
            2 -> store.watchedShows.take(20)
            else -> (store.watchedMovies + store.watchedShows)
                .sortedByDescending { it.lastWatchedAt ?: "" }.take(20)
        }
        PosterRail(store, "", items, onOpen)
        PosterRail(store, "Watchlist", store.watchlistMovies + store.watchlistShows, onOpen,
            onSeeAll = { onSeeAll("watchlist", "Watchlist") })
        PosterRail(store, "Favourites", store.favoriteMovies + store.favoriteShows, onOpen,
            onSeeAll = { onSeeAll("favourites", "Favourites") })
        }
    }
}
