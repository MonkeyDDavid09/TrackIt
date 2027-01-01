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
    var tab by remember { mutableStateOf(0) }
    val tabs = listOf("Statistics", "Achievements", "Ratings", "Watch History", "Watched", "Watchlist", "Favourites")
    val episodes = store.history.count { it.type == "episode" }
    val showMinutes = minutesOf(store, "episode")
    val weekMinutes = store.history.filter {
        runCatching {
            OffsetDateTime.parse(it.watchedAt).atZoneSameInstant(ZoneId.systemDefault())
                .toLocalDate().isAfter(LocalDate.now().minusDays(7))
        }.getOrDefault(false)
    }.sumOf { it.runtime.toLong() }

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 128.dp),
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
                    Icon(Icons.Filled.Share, "Share", tint = Color.White, modifier = Modifier.size(24.dp))
                    Icon(
                        Icons.Filled.Settings, "Settings", tint = Color.White,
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
                            .padding(horizontal = 20.dp, vertical = 11.dp)
                    ) {
                        Text("Edit profile", color = Color.White, fontSize = 13.sp, maxLines = 1, softWrap = false, fontWeight = FontWeight.SemiBold)
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    profile?.name?.ifBlank { profile.username } ?: "TrackIt",
                    color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("@${profile?.username ?: ""}", color = C.Muted, fontSize = 15.sp)
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(6.dp)).background(C.Pink)
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    ) {
                        Text("✓+", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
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
                                pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.White, fontWeight = FontWeight.Bold))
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
                    profile?.location?.let {
                        Text("◎ $it", color = C.Muted, fontSize = 13.sp)
                    }
                }
                Spacer(Modifier.height(18.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item { StatCard("Episodes", "%,d".format(episodes)) }
                    item { StatCard("Show time", fmtDuration(showMinutes)) }
                    item { StatCard("Movies", "%,d".format(store.watchedMovies.size)) }
                    item { StatCard("Movie time", fmtDuration(minutesOf(store, "movie"))) }
                    item { StatCard("Shows", "%,d".format(store.watchedShows.size)) }
                }
                Spacer(Modifier.height(18.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🔥", fontSize = 24.sp)
                    Spacer(Modifier.width(12.dp))
                    Text("${currentStreak(store)}", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text("day", color = C.Muted, fontSize = 13.sp)
                        Text("streak", color = C.Muted, fontSize = 13.sp)
                    }
                    Spacer(Modifier.weight(1f))
                    // week dots
                    val days = store.history.mapNotNull {
                        runCatching {
                            OffsetDateTime.parse(it.watchedAt)
                                .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
                        }.getOrNull()
                    }.toSet()
                    Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        (6 downTo 0).forEach { back ->
                            val day = LocalDate.now().minusDays(back.toLong())
                            Box(
                                Modifier.size(width = 13.dp, height = 30.dp)
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(
                                        when {
                                            day == LocalDate.now() -> C.Accent
                                            day in days -> Color(0xFF8E97A8)
                                            else -> Color(0xFF2A2C30)
                                        }
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    Text("›", color = C.Muted, fontSize = 18.sp)
                }
                Spacer(Modifier.height(18.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
                Spacer(Modifier.height(18.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { onStats() },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("◷", color = C.Muted, fontSize = 29.sp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(fmtDuration(weekMinutes), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("This week", color = C.Muted, fontSize = 13.sp)
                    }
                    // mini bars last 7 days
                    val perDay = (6 downTo 0).map { back ->
                        val day = LocalDate.now().minusDays(back.toLong())
                        store.history.filter {
                            runCatching {
                                OffsetDateTime.parse(it.watchedAt)
                                    .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate() == day
                            }.getOrDefault(false)
                        }.sumOf { it.runtime }
                    }
                    val maxDay = (perDay.maxOrNull() ?: 1).coerceAtLeast(1)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.Bottom,
                    ) {
                        perDay.forEach { v ->
                            Box(
                                Modifier.width(7.dp)
                                    .height((8 + 40 * v / maxDay).dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(if (v == maxDay) C.Accent else Color(0xFF5A6272))
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("›", color = C.Muted, fontSize = 18.sp)
                }
                Spacer(Modifier.height(22.dp))
                // SEASON banner
                Box(
                    Modifier.fillMaxWidth().height(96.dp).clip(RoundedCornerShape(18.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF8E2A1E), Color(0xFF8A6D1F), Color(0xFF1E4A7A))
                            )
                        )
                        .clickable { onYearReview() }
                        .padding(20.dp)
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("SEASON", color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Black)
                            Spacer(Modifier.width(12.dp))
                            Box(
                                Modifier.clip(RoundedCornerShape(999.dp)).background(Color.White)
                                    .padding(horizontal = 12.dp, vertical = 5.dp)
                            ) {
                                Text("✦ NEW", color = Color.Black, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Your ${LocalDate.now().year - 1} in movies and TV",
                            color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp,
                        )
                    }
                    Column(modifier = Modifier.align(Alignment.CenterEnd)) {
                        Text(
                            "${(LocalDate.now().year - 1) / 100}",
                            color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp,
                            fontWeight = FontWeight.Black, lineHeight = 18.sp,
                        )
                        Text(
                            "%02d".format((LocalDate.now().year - 1) % 100),
                            color = Color.White.copy(alpha = 0.85f), fontSize = 18.sp,
                            fontWeight = FontWeight.Black, lineHeight = 18.sp,
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Box(Modifier.width(22.dp).height(6.dp).clip(RoundedCornerShape(3.dp)).background(C.Accent))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF3A3D42)))
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF3A3D42)))
                }
                Spacer(Modifier.height(16.dp))
                Row(
                    Modifier.fillMaxWidth().clickable { tab = 1 },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("🏅 Achievements  ⌄", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text("${achievementsUnlocked(store)} of 18  ›", color = C.Muted, fontSize = 14.sp)
                }
            }
            Spacer(Modifier.height(18.dp))
        }
        // Sticky tab bar: solid background so content never overlaps it.
        stickyHeader {
            LazyRow(
                modifier = Modifier.fillMaxWidth().background(Color.Black)
                    .padding(top = 8.dp, bottom = 2.dp),
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(26.dp),
            ) {
                items(tabs.size) { i ->
                    Column(
                        Modifier.clickable { if (i == 0) onStats() else tab = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            tabs[i], fontSize = 15.sp,
                            color = if (tab == i) Color.White else C.Muted,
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

        when (tab) {
            0 -> {
                // Reference profile scroll: achievements, ratings, history, rails.
                // Tapping the Statistics tab itself opens Detailed Statistics.
                item { AchievementsSection(store, onSeeAll) }
                item { RatingsSection(store, onSeeAll) }
                item { WatchHistorySection(store, onOpen, onSeeAll) }
                item { WatchedRails(store, onOpen, onSeeAll) }
            }
            1 -> item { AchievementsSection(store, onSeeAll) }
            2 -> item { RatingsSection(store, onSeeAll) }
            3 -> {
                item { WatchHistorySection(store, onOpen, onSeeAll) }
                item { WatchedRails(store, onOpen, onSeeAll) }
            }
            4 -> item { WatchedRails(store, onOpen, onSeeAll) }
            5 -> item {
                PosterRail(store, "Watchlist", store.watchlistMovies + store.watchlistShows, onOpen, onSeeAll = { onSeeAll("watchlist", "Watchlist") })
            }
            else -> item {
                PosterRail(store, "Favourites", store.favoriteMovies + store.favoriteShows, onOpen, onSeeAll = { onSeeAll("favourites", "Favourites") })
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String) {
    Column(
        Modifier.width(104.dp).clip(RoundedCornerShape(16.dp))
            .border(1.dp, C.Line, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 14.dp)
    ) {
        Text(label, color = C.Muted, fontSize = 13.sp, maxLines = 1, softWrap = false)
        Spacer(Modifier.height(4.dp))
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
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
                Text("Detailed Statistics", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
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
fun AchievementsSection(store: Store, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    val all = achievementItems(store)
    val unlocked = all.count { it.third }
    val achievements = all
    Column(Modifier.padding(top = 14.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("🏅 Achievements  ⌄", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("$unlocked of 18  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("achievements", "Achievements") })
        }
        Spacer(Modifier.height(18.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            items(achievements) { (label, icon, done) ->
                Column(Modifier.width(96.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.size(88.dp, 100.dp).clip(RoundedCornerShape(18.dp))
                            .background(
                                Brush.verticalGradient(
                                    if (done) listOf(Color(0xFFD8DEE8), Color(0xFF8E97A8))
                                    else listOf(Color(0xFF3A3D42), Color(0xFF26282C))
                                )
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(icon, fontSize = 28.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(label, color = if (done) Color.White else C.Muted, fontSize = 13.sp, lineHeight = 16.sp)
                }
            }
        }
    }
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
    Column(Modifier.padding(top = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("◷ Watch History  ⌄", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("See all  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("history", "Watch History") })
        }
        Spacer(Modifier.height(16.dp))
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(store.history.take(20), key = { it.watchedAt + it.traktId + (it.episode ?: 0) }) { h ->
                Box(
                    Modifier.width(300.dp).height(170.dp).clip(RoundedCornerShape(16.dp))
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
                        Text(h.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        if (h.season != null && h.episode != null) {
                            Text(
                                "S%02dE%02d".format(h.season, h.episode),
                                color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                            )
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
    Column(Modifier.padding(top = 22.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("▭ Watched  ⌄", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("See all  ›", color = C.Muted, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("watched", "Watched") })
        }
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
        PosterRail(store, "♥ Favourites", store.favoriteMovies + store.favoriteShows, onOpen,
            onSeeAll = { onSeeAll("favourites", "Favourites") })
    }
}


/** Our own achievement thresholds (not Cinopsys'); tuned to library size. */
fun achievementItems(store: Store): List<Triple<String, String, Boolean>> {
    val episodes = store.history.count { it.type == "episode" }
    val movies = store.watchedMovies.size
    val shows = store.watchedShows.size
    val rated = store.ratingsCount
    val favs = store.favoriteMovies.size + store.favoriteShows.size
    val lists = store.lists.size
    val best = bestStreak(store)
    return listOf(
        Triple("First\nPlay", "▶", store.history.isNotEmpty()),
        Triple("Month by\nMonth", "▦", episodes >= 30),
        Triple("Century\nClub", "💯", episodes >= 100),
        Triple("Thousand\nEpisodes", "🏆", episodes >= 1000),
        Triple("Movie\nNight", "🎬", movies >= 10),
        Triple("Cinephile", "🎞", movies >= 100),
        Triple("Film\nLibrary", "🎥", movies >= 500),
        Triple("Show\nStarter", "📺", shows >= 10),
        Triple("Binge\nWatcher", "🍿", shows >= 50),
        Triple("Series\nCollector", "🗂", shows >= 100),
        Triple("Critic", "⭐", rated >= 10),
        Triple("Reviewer", "✍", rated >= 100),
        Triple("Favourites", "❤", favs >= 1),
        Triple("List\nMaker", "☰", lists >= 1),
        Triple("Marathon", "🏃", best >= 7),
        Triple("Streak\nMaster", "🔥", best >= 15),
        Triple("Time\nSpent", "◷", episodes + movies >= 500),
        Triple("Legend", "👑", episodes >= 5000),
    )
}

fun achievementsUnlocked(store: Store): Int = achievementItems(store).count { it.third }
