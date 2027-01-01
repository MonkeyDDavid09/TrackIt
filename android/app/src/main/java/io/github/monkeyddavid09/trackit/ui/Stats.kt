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
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.FilterList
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.HistoryEntry
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateCache = java.util.concurrent.ConcurrentHashMap<String, LocalDate>()
private fun dateOf(h: HistoryEntry): LocalDate? = dateCache[h.watchedAt] ?: runCatching {
    OffsetDateTime.parse(h.watchedAt).atZoneSameInstant(ZoneId.systemDefault()).toLocalDate()
}.getOrNull()?.also { dateCache[h.watchedAt] = it }

private fun dateTimeOf(h: HistoryEntry) = runCatching {
    OffsetDateTime.parse(h.watchedAt).atZoneSameInstant(ZoneId.systemDefault())
}.getOrNull()

@Composable
fun StatsScreen(store: Store, onBack: () -> Unit, onOpen: (MediaItem) -> Unit, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    var period by remember { mutableStateOf(0) } // All Time Monthly Yearly Weekly
    val periods = listOf("All Time", "Monthly", "Yearly", "Weekly")
    val today = LocalDate.now()

    val filtered = remember(period, store.history.size) {
        when (period) {
            1 -> store.history.filter { dateOf(it)?.let { d -> d.year == today.year && d.month == today.month } == true }
            2 -> store.history.filter { dateOf(it)?.year == today.year }
            3 -> store.history.filter {
                dateOf(it)?.let { d -> !d.isBefore(today.minusDays(6)) && !d.isAfter(today) } == true
            }
            else -> store.history
        }
    }
    val totalMin = remember(filtered) { filtered.sumOf { it.runtime.toLong() } }
    val movieMin = remember(filtered) { filtered.filter { it.type == "movie" }.sumOf { it.runtime.toLong() } }
    val showMin = remember(filtered) { filtered.filter { it.type == "episode" }.sumOf { it.runtime.toLong() } }

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        item {
            Spacer(Modifier.height(48.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Spacer(Modifier.width(16.dp))
                Text(
                    "Detailed Statistics", color = Color.White, fontSize = 20.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (period > 0) {
                    Text(
                        when (period) {
                            1 -> today.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
                            2 -> "${today.year}"
                            else -> "${today.minusDays(6).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))} – ${today.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}"
                        },
                        color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.width(12.dp))
                }
                Icon(Icons.Filled.FilterList, null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                periods.forEachIndexed { i, label ->
                    Column(
                        Modifier.clickable { period = i },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            label, fontSize = 15.sp, maxLines = 1, softWrap = false,
                            color = if (period == i) Color.White else C.Muted,
                            fontWeight = if (period == i) FontWeight.Bold else FontWeight.Normal,
                        )
                        Spacer(Modifier.height(7.dp))
                        Box(
                            Modifier.height(3.dp).width((label.length * 8).dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (period == i) C.Accent else Color.Transparent)
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        if (period == 0) {
            item {
                StatsCard {
                    Text("Total watch time", color = C.Muted, fontSize = 15.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        fmtDurationLong(totalMin), color = Color.White,
                        fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 44.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "%,d movies • %,d episodes • %,d shows".format(
                            store.watchedMovies.size,
                            store.history.count { it.type == "episode" },
                            store.watchedShows.size,
                        ),
                        color = C.Muted, fontSize = 14.sp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    val monthMin = store.history.filter {
                        dateOf(it)?.let { d -> d.year == today.year && d.month == today.month } == true
                    }.sumOf { it.runtime.toLong() }
                    val monthPlays = store.history.count {
                        dateOf(it)?.let { d -> d.year == today.year && d.month == today.month } == true
                    }
                    val yearMin = store.history.filter { dateOf(it)?.year == today.year }
                        .sumOf { it.runtime.toLong() }
                    val yearPlays = store.history.count { dateOf(it)?.year == today.year }
                    MiniCard("This month", fmtDurationLong(monthMin), "$monthPlays plays", Modifier.weight(1f))
                    MiniCard("This year", fmtDurationLong(yearMin), "$yearPlays plays", Modifier.weight(1f))
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                // Split donut
                StatsCard {
                    Text("Watch time split", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    val frac = if (totalMin > 0) showMin.toFloat() / totalMin else 0f
                    DonutChart(frac, Modifier.size(240.dp).align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(18.dp))
                    Column(
                        Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        LegendDot(Color(0xFFE5484D), "Shows  ${(frac * 100).toInt()}%  ·  ${showMin / 1440}d ${showMin % 1440 / 60}h")
                        LegendDot(C.Teal, "Movies  ${((1 - frac) * 100).toInt()}%  ·  ${movieMin / 1440}d ${movieMin % 1440 / 60}h")
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                // Lately
                StatsCard {
                    Text("Lately", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    LatelyRow(store, 7)
                    Spacer(Modifier.height(12.dp))
                    LatelyRow(store, 30)
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                OverTimeCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                YourDaysCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                WhenYouWatchCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                HallOfFameCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                MarathonsCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item { MostPlayedCard(store, onOpen) }
            item { HighestRatedCard(store, onOpen) }
            item {
                Spacer(Modifier.height(14.dp))
                StatsCard {
                    Text("Your ratings", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    val rated = (store.watchedMovies + store.watchedShows)
                        .map { store.ratingOf(it) }.filter { it > 0 }
                    Spacer(Modifier.height(6.dp))
                    Text("${rated.size} titles", color = C.Muted, fontSize = 14.sp)
                    Spacer(Modifier.height(16.dp))
                    Histogram((1..10).map { r -> rated.count { it == r } }, (1..10).map { "$it" })
                }
                Spacer(Modifier.height(14.dp))
            }
            item {
                TasteCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                DecadesCard(store)
                Spacer(Modifier.height(14.dp))
            }
            item {
                RecentlyWatchedCard(store, onOpen, onSeeAll)
                Spacer(Modifier.height(14.dp))
            }
            item {
                AtAGlanceCard(store)
            }
        } else {
            item {
                StatsCard {
                    Text(
                        when (period) {
                            1 -> today.format(DateTimeFormatter.ofPattern("MMMM", Locale.ENGLISH))
                            2 -> "${today.year}"
                            else -> "${today.minusDays(6).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))} – ${today.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}"
                        },
                        color = C.Muted, fontSize = 15.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        fmtDurationLong(totalMin), color = Color.White,
                        fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 42.sp,
                    )
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier.padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    MiniCard(
                        "Movie time", fmtDurationLong(movieMin),
                        "${filtered.count { it.type == "movie" }} movies", Modifier.weight(1f),
                    )
                    MiniCard(
                        "TV time", fmtDurationLong(showMin),
                        "${filtered.count { it.type == "episode" }} episodes · ${filtered.filter { it.type == "episode" }.map { it.traktId }.distinct().size} shows",
                        Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(14.dp))
                StatsCard {
                    Text("Year over year", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("So far, against the same days last year", color = C.Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(16.dp))
                    val lastYearMin = store.history.filter { h ->
                        val d = dateOf(h) ?: return@filter false
                        val cmp = d.plusYears(1)
                        when (period) {
                            1 -> cmp.year == today.year && cmp.month == today.month && !cmp.isAfter(today)
                            2 -> cmp.year == today.year && !cmp.isAfter(today)
                            else -> !cmp.isBefore(today.minusDays(6)) && !cmp.isAfter(today)
                        }
                    }.sumOf { it.runtime.toLong() }
                    val pct = if (lastYearMin > 0)
                        ((totalMin - lastYearMin) * 100 / lastYearMin).toInt() else 0
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF222326)).padding(18.dp)
                    ) {
                        Text("Watch time", color = C.Muted, fontSize = 13.sp)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(fmtDuration(totalMin), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.width(14.dp))
                            Text(
                                "${if (pct >= 0) "↑" else "↓"} ${kotlin.math.abs(pct)}%",
                                color = if (pct >= 0) C.Green else Color(0xFFE5484D),
                                fontSize = 17.sp, fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                StatsCard {
                    Text("Watch time split", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(18.dp))
                    val frac = if (totalMin > 0) showMin.toFloat() / totalMin else 0f
                    DonutChart(frac, Modifier.size(220.dp).align(Alignment.CenterHorizontally))
                    Spacer(Modifier.height(18.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        LegendDot(Color(0xFFE5484D), "Shows ${(frac * 100).toInt()}% · ${showMin / 1440}d ${showMin % 1440 / 60}h")
                        LegendDot(C.Teal, "Movies ${((1 - frac) * 100).toInt()}% · ${movieMin / 1440}d ${movieMin % 1440 / 60}h")
                    }
                }
            }
        }
    }
}

@Composable
fun StatsCard(content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(24.dp)).background(C.Card)
            .padding(22.dp),
        content = content,
    )
}

@Composable
private fun MiniCard(label: String, value: String, sub: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(C.Card).padding(14.dp)
    ) {
        Text(label, color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(sub, color = C.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, color = C.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun LatelyRow(store: Store, days: Int) {
    val today = LocalDate.now()
    fun mins(from: LocalDate, to: LocalDate) = store.history.filter {
        dateOf(it)?.let { d -> !d.isBefore(from) && !d.isAfter(to) } == true
    }.sumOf { it.runtime.toLong() }
    val cur = mins(today.minusDays(days - 1L), today)
    val prev = mins(today.minusDays(2L * days - 1), today.minusDays(days.toLong()))
    val pct = if (prev > 0) ((cur - prev) * 100 / prev).toInt() else 0
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF222326)).padding(18.dp)
    ) {
        Text("Last $days days", color = C.Muted, fontSize = 13.sp)
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(fmtDuration(cur), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(14.dp))
            Text(
                "${if (pct >= 0) "↑" else "↓"} ${kotlin.math.abs(pct)}%",
                color = if (pct >= 0) C.Green else Color(0xFFE5484D),
                fontSize = 17.sp, fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun OverTimeCard(store: Store) {
    var mode by remember { mutableStateOf(1) } // 0 plays 1 watch time
    val byYear = remember(store.history.size) {
        store.history.groupBy { dateOf(it)?.year ?: 0 }
            .filterKeys { it > 2000 }.toSortedMap()
    }
    val years = byYear.keys.toList()
    val points = years.map { y ->
        if (mode == 0) byYear[y]!!.size.toFloat()
        else byYear[y]!!.sumOf { it.runtime }.toFloat() / 60f
    }
    StatsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Over time", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            listOf("Plays", "Watch time").forEachIndexed { i, label ->
                Column(
                    Modifier.clickable { mode = i }.padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label, fontSize = 14.sp,
                        color = if (mode == i) C.Accent else C.Muted,
                        fontWeight = if (mode == i) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(3.dp).width(64.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (mode == i) C.Accent else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(20.dp))
        LineGraph(points, Modifier.fillMaxWidth().height(170.dp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            years.forEach { y ->
                Text("'${y % 100}", color = C.Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun YourDaysCard(store: Store) {
    val byDay = remember(store.history.size) { store.history.groupBy { dateOf(it) } }
    StatsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your days", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("Calendar  ›", color = C.Accent, fontSize = 14.sp)
        }
        Spacer(Modifier.height(18.dp))
        val today = LocalDate.now()
        // last ~5 months heatmap, columns = weeks
        val start = today.minusDays(150)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            var day = start
            while (!day.isAfter(today)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) {
                        if (!day.isAfter(today)) {
                            val entries = byDay[day].orEmpty()
                            val hasMovie = entries.any { it.type == "movie" }
                            val hasShow = entries.any { it.type == "episode" }
                            Box(
                                Modifier.size(15.dp).clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            hasMovie && hasShow -> Color.White
                                            hasShow -> Color(0xFFE5484D)
                                            hasMovie -> C.Teal
                                            else -> Color(0xFF2A2C30)
                                        }
                                    )
                            )
                            day = day.plusDays(1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            LegendDot(C.Teal, "Movie")
            LegendDot(Color(0xFFE5484D), "Shows")
            LegendDot(Color.White, "Both")
            LegendDot(Color(0xFF2A2C30), "No watch")
        }
        val watchedDays = byDay.keys.filterNotNull().size
        Spacer(Modifier.height(14.dp))
        Text(
            "%,d days watched".format(watchedDays),
            color = C.Muted, fontSize = 13.sp,
        )
    }
}

@Composable
private fun WhenYouWatchCard(store: Store) {
    StatsCard {
        Text("When you watch", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Time of day", color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        val byHour = remember(store.history.size) {
            val counts = IntArray(24)
            store.history.forEach { h -> dateTimeOf(h)?.hour?.let { counts[it]++ } }
            counts.map { it.toFloat() }
        }
        LineGraph(byHour, Modifier.fillMaxWidth().height(150.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "03", "06", "09", "12", "15", "18", "21", "00").forEach {
                Text(it, color = C.Muted, fontSize = 12.sp)
            }
        }
        Spacer(Modifier.height(22.dp))
        Text("Day of week", color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val counts = remember(store.history.size) {
            val c = IntArray(8)
            store.history.forEach { h -> dateOf(h)?.dayOfWeek?.value?.let { c[it]++ } }
            (1..7).map { c[it] }
        }
        val max = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().height(170.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            counts.forEachIndexed { i, v ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier.width(38.dp)
                            .height((6 + 120 * v / max).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(if (v == max) Color(0xFFD6E4F7) else Color(0xFF5A6272))
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(labels[i], color = C.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun HallOfFameCard(store: Store) {
    val byDay = remember(store.history.size) {
        store.history.groupBy { dateOf(it) }.filterKeys { it != null }
    }
    val biggest = byDay.maxByOrNull { (_, v) -> v.sumOf { it.runtime } }
    val days = byDay.keys.filterNotNull().sorted()
    var bestStreak = 0; var run = 0; var prev: LocalDate? = null
    days.forEach { d ->
        run = if (prev != null && d == prev!!.plusDays(1)) run + 1 else 1
        if (run > bestStreak) bestStreak = run
        prev = d
    }
    val oldest = (store.watchedMovies + store.watchedShows)
        .filter { it.year != null }.minByOrNull { it.year!! }
    val newest = (store.watchedMovies + store.watchedShows)
        .maxByOrNull { it.lastWatchedAt ?: "" }
    StatsCard {
        Text("Hall of fame", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF2C2C2E)),
                contentAlignment = Alignment.Center,
            ) { Text("▦", color = C.Muted, fontSize = 18.sp) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Biggest day", color = C.Muted, fontSize = 13.sp)
                Text(
                    biggest?.key?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)) ?: "—",
                    color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                )
            }
            Text(
                fmtDuration(biggest?.value?.sumOf { it.runtime }?.toLong() ?: 0),
                color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            )
        }
        Spacer(Modifier.height(18.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(Color(0xFF2C2C2E)),
                contentAlignment = Alignment.Center,
            ) { Text("↗", color = C.Muted, fontSize = 18.sp) }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text("Best streak", color = C.Muted, fontSize = 13.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(minOf(bestStreak, 14)) {
                        Box(Modifier.size(11.dp).clip(CircleShape).background(Color(0xFF5A6272)))
                    }
                    if (bestStreak > 14) Text("+${bestStreak - 14}", color = C.Muted, fontSize = 12.sp)
                }
            }
            Text("$bestStreak days", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        if (oldest != null && newest != null) {
            Spacer(Modifier.height(22.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Poster(oldest.poster, Modifier.size(64.dp, 96.dp), radius = 8)
                Column(
                    Modifier.weight(1f).padding(horizontal = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "${(newest.year ?: oldest.year!!) - oldest.year!!} years",
                        color = C.Muted, fontSize = 14.sp,
                    )
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF3A3D42)))
                }
                Poster(newest.poster, Modifier.size(64.dp, 96.dp), radius = 8)
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(fmtDate(oldest.released) .ifBlank { "${oldest.year}" }, color = C.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(fmtDate(newest.lastWatchedAt), color = C.Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MarathonsCard(store: Store) {
    val marathons = remember(store.history.size) {
        store.history.filter { it.type == "episode" }
            .groupBy { dateOf(it) to it.traktId }
            .map { (k, v) -> Triple(k.first, v.first(), v.size) }
            .sortedByDescending { it.third }.take(5)
    }
    StatsCard {
        Text("Longest marathons", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        marathons.forEach { (date, entry, count) ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Poster(entry.poster, Modifier.size(62.dp, 93.dp), radius = 8)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(entry.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        date?.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)) ?: "",
                        color = C.Muted, fontSize = 13.sp,
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("$count", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("episodes", color = C.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun MostPlayedCard(store: Store, onOpen: (MediaItem) -> Unit) {
    var seg by remember { mutableStateOf(1) }
    val counts = remember(store.history.size) {
        store.history.groupBy { it.type to it.traktId }.mapValues { it.value.size }
    }
    val items = (if (seg == 0) store.watchedMovies else store.watchedShows)
        .sortedByDescending { counts[(if (it.isShow) "episode" else "movie") to it.traktId] ?: it.plays }
        .take(12)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Most played", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            listOf("Movies", "Shows").forEachIndexed { i, label ->
                Column(
                    Modifier.clickable { seg = i }.padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label, fontSize = 15.sp,
                        color = if (seg == i) C.Accent else C.Muted,
                        fontWeight = if (seg == i) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(3.dp).width(56.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (seg == i) C.Accent else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.key }) { item ->
                val plays = counts[(if (item.isShow) "episode" else "movie") to item.traktId] ?: item.plays
                Box(
                    Modifier.width(150.dp).height(225.dp).clip(RoundedCornerShape(14.dp))
                        .clickable { onOpen(item) }
                ) {
                    Poster(item.poster, Modifier.fillMaxSize(), radius = 14)
                    Box(
                        Modifier.fillMaxSize().background(
                            androidx.compose.ui.graphics.Brush.verticalGradient(
                                listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f))
                            )
                        )
                    )
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp)) {
                        Text("×%,d".format(plays), color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text(
                            fmtDuration(plays.toLong() * item.runtime),
                            color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(14.dp))
    }
}

@Composable
private fun HighestRatedCard(store: Store, onOpen: (MediaItem) -> Unit) {
    var seg by remember { mutableStateOf(1) }
    val items = (if (seg == 0) store.watchedMovies else store.watchedShows)
        .filter { store.ratingOf(it) > 0 }
        .sortedWith(compareByDescending<MediaItem> { store.ratingOf(it) }.thenByDescending { it.rating })
        .take(12)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Highest rated", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            listOf("Movies", "Shows").forEachIndexed { i, label ->
                Column(
                    Modifier.clickable { seg = i }.padding(horizontal = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label, fontSize = 15.sp,
                        color = if (seg == i) C.Accent else C.Muted,
                        fontWeight = if (seg == i) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(3.dp).width(56.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (seg == i) C.Accent else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(items, key = { it.key }) { item ->
                Box(Modifier.width(150.dp).clickable { onOpen(item) }) {
                    Poster(item.poster, Modifier.size(150.dp, 225.dp), radius = 14)
                    RatingBadge(store.ratingOf(item), Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
            }
        }
    }
}

@Composable
private fun TasteCard(store: Store) {
    var mode by remember { mutableStateOf(0) }
    fun genreCounts(items: List<MediaItem>): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        val scores = mutableMapOf<String, MutableList<Int>>()
        items.forEach { item ->
            item.genres.forEach { g ->
                counts[g] = (counts[g] ?: 0) + 1
                if (store.ratingOf(item) > 0) scores.getOrPut(g) { mutableListOf() }.add(store.ratingOf(item))
            }
        }
        return if (mode == 0) counts.entries.sortedByDescending { it.value }.take(5)
            .map { it.key to it.value }
        else scores.entries.filter { it.value.size >= 3 }
            .sortedByDescending { it.value.average() }.take(5)
            .map { it.key to (it.value.average() * 10).toInt() }
    }
    val movieGenres = genreCounts(store.watchedMovies)
    val showGenres = genreCounts(store.watchedShows)
    StatsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your taste", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.width(18.dp))
            listOf("Most watched", "Highest rated").forEachIndexed { i, label ->
                Column(
                    Modifier.clickable { mode = i }.padding(horizontal = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        label, fontSize = 14.sp,
                        color = if (mode == i) C.Accent else C.Muted,
                        fontWeight = if (mode == i) FontWeight.SemiBold else FontWeight.Normal,
                    )
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.height(3.dp).width(90.dp).clip(RoundedCornerShape(2.dp))
                            .background(if (mode == i) C.Accent else Color.Transparent)
                    )
                }
            }
        }
        Spacer(Modifier.height(18.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            Column(Modifier.weight(1f)) {
                LegendDot(C.Teal, "Movies")
                Spacer(Modifier.height(12.dp))
                GenreBars(movieGenres)
            }
            Column(Modifier.weight(1f)) {
                LegendDot(Color(0xFFE5484D), "Shows")
                Spacer(Modifier.height(12.dp))
                GenreBars(showGenres)
            }
        }
        Spacer(Modifier.height(14.dp))
        Text("+10 more", color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun GenreBars(genres: List<Pair<String, Int>>) {
    val max = (genres.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    genres.forEach { (genre, count) ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                genreLabel(genre), color = Color.White, fontSize = 14.sp,
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text("$count", color = C.Muted, fontSize = 13.sp)
        }
        Spacer(Modifier.height(5.dp))
        Box(
            Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                .background(Color(0xFF2A2C30))
        ) {
            Box(
                Modifier.fillMaxWidth(count.toFloat() / max).height(5.dp)
                    .clip(RoundedCornerShape(3.dp)).background(Color(0xFF8E97A8))
            )
        }
        Spacer(Modifier.height(13.dp))
    }
}

@Composable
private fun DecadesCard(store: Store) {
    val decades = remember(store.watchedMovies.size, store.watchedShows.size) {
        (store.watchedMovies + store.watchedShows)
            .mapNotNull { it.year }.groupBy { it / 10 * 10 }.toSortedMap()
    }
    StatsCard {
        Text("Through the decades", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        val max = (decades.values.maxOfOrNull { it.size } ?: 1).coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().height(170.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            decades.forEach { (decade, list) ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("${list.size}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(5.dp))
                    Box(
                        Modifier.width(44.dp)
                            .height((8 + 105 * list.size / max).dp)
                            .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                            .background(
                                if (list.size == max) Color(0xFFD6E4F7) else Color(0xFF3A3D42)
                            )
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("${decade}s", color = C.Muted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun RecentlyWatchedCard(store: Store, onOpen: (MediaItem) -> Unit, onSeeAll: (String, String) -> Unit = { _, _ -> }) {
    val recent = (store.watchedMovies + store.watchedShows)
        .sortedByDescending { it.lastWatchedAt ?: "" }.take(15)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recently watched", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("See all titles  ›", color = C.Accent, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll("recent", "Recently Watched") })
        }
        Spacer(Modifier.height(14.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            items(recent, key = { it.key }) { item ->
                Poster(
                    item.poster,
                    Modifier.size(150.dp, 225.dp).clickable { onOpen(item) },
                    radius = 14,
                )
            }
        }
    }
}

@Composable
private fun AtAGlanceCard(store: Store) {
    val movies = store.watchedMovies.filter { it.runtime > 0 }
    val avgRuntime = if (movies.isNotEmpty()) movies.sumOf { it.runtime } / movies.size else 0
    val longest = movies.maxByOrNull { it.runtime }
    fun avgRating(items: List<MediaItem>): String {
        val rated = items.map { store.ratingOf(it) }.filter { it > 0 }
        return if (rated.isEmpty()) "—" else String.format("%.1f", rated.average())
    }
    val first = store.history.minByOrNull { it.watchedAt }
    val latest = store.history.maxByOrNull { it.watchedAt }
    StatsCard {
        Text("At a glance", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        GlanceRow("Avg runtime", "$avgRuntime min")
        GlanceRow("Longest movie", longest?.let { "${it.runtime} min\n${it.title}" } ?: "—")
        GlanceRow("Movies avg", avgRating(store.watchedMovies))
        GlanceRow("Shows avg", avgRating(store.watchedShows))
        GlanceRow("Rewatches", "0")
        GlanceRow(
            "First watch",
            first?.let {
                runCatching {
                    OffsetDateTime.parse(it.watchedAt)
                        .format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
                }.getOrDefault("—")
            } ?: "—",
        )
        GlanceRow(
            "Latest watch",
            latest?.let {
                runCatching {
                    OffsetDateTime.parse(it.watchedAt)
                        .format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
                }.getOrDefault("—")
            } ?: "—",
            last = true,
        )
    }
}

@Composable
private fun GlanceRow(label: String, value: String, last: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = C.Muted, fontSize = 15.sp, modifier = Modifier.weight(1f))
        Text(
            value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold,
            lineHeight = 20.sp,
        )
    }
    if (!last) Box(Modifier.fillMaxWidth().height(1.dp).background(C.Line))
}
