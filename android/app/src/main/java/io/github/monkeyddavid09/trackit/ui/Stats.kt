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
import java.time.YearMonth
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

private fun typeOf(h: HistoryEntry) = if (h.type == "movie") "movie" else "show"

/**
 * Detailed Statistics — fully interactive (alpha6): All Time / Monthly /
 * Yearly / Weekly tabs, a working period picker (‹ › steppers + tap label
 * for a list), and a working All/Movies/Shows filter. Period + filter
 * recompute EVERY card from cached history. Charts/cards drill down:
 * genre/decade/rating bars and heatmap days open filtered lists, posters
 * open detail, mini cards and legend switch period/filter.
 */
@Composable
fun StatsScreen(
    store: Store, onBack: () -> Unit, onOpen: (MediaItem) -> Unit,
    onSeeAll: (String, String) -> Unit = { _, _ -> },
    initialPeriod: Int = 0,
) {
    var period by remember { mutableStateOf(initialPeriod) } // 0 All 1 Monthly 2 Yearly 3 Weekly
    var offset by remember { mutableStateOf(0) } // periods back from current (<=0)
    var filter by remember { mutableStateOf(0) } // 0 All 1 Movies 2 Shows
    var showFilter by remember { mutableStateOf(false) }
    var showPicker by remember { mutableStateOf(false) }
    val periods = listOf("All Time", "Monthly", "Yearly", "Weekly")
    val today = LocalDate.now()

    // Selected range [start, end]; null start = all time.
    val range: Pair<LocalDate?, LocalDate> = remember(period, offset) {
        when (period) {
            1 -> {
                val ym = YearMonth.from(today).plusMonths(offset.toLong())
                ym.atDay(1) to ym.atEndOfMonth()
            }
            2 -> {
                val y = today.year + offset
                LocalDate.of(y, 1, 1) to LocalDate.of(y, 12, 31)
            }
            3 -> {
                val end = today.plusWeeks(offset.toLong())
                end.minusDays(6) to end
            }
            else -> null to today
        }
    }
    val periodLabel = when (period) {
        1 -> range.first!!.format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
        2 -> "${range.first!!.year}"
        3 -> "${range.first!!.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))} – ${range.second.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}"
        else -> ""
    }
    val filterType = when (filter) { 1 -> "movie"; 2 -> "show"; else -> "all" }

    // History in range (both types) and with type filter applied.
    val inRange = remember(period, offset, store.history.size) {
        store.history.filter { h ->
            val d = dateOf(h) ?: return@filter false
            (range.first == null || !d.isBefore(range.first)) && !d.isAfter(range.second)
        }
    }
    val filtered = remember(inRange, filter) {
        if (filter == 0) inRange else inRange.filter { typeOf(it) == filterType }
    }
    val totalMin = remember(filtered) { filtered.sumOf { it.runtime.toLong() } }
    val movieMin = remember(inRange) { inRange.filter { it.type == "movie" }.sumOf { it.runtime.toLong() } }
    val showMin = remember(inRange) { inRange.filter { it.type == "episode" }.sumOf { it.runtime.toLong() } }

    fun periodDrill(title: String) {
        val start = (range.first ?: LocalDate.of(1970, 1, 1)).toString()
        onSeeAll("period:$start:${range.second}:$filterType", title)
    }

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
                    Modifier.size(44.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White) }
                Spacer(Modifier.width(14.dp))
                Text(
                    "Detailed Statistics", color = Color.White, fontSize = 16.sp,
                    fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f),
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (period > 0) {
                    Text(
                        "‹", color = C.Accent, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { offset-- }.padding(horizontal = 6.dp),
                    )
                    Text(
                        periodLabel, color = C.Accent, fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold, maxLines = 1,
                        modifier = Modifier.clickable { showPicker = !showPicker },
                    )
                    Text(
                        "›", color = if (offset < 0) C.Accent else C.Muted,
                        fontSize = 22.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { if (offset < 0) offset++ }
                            .padding(horizontal = 6.dp),
                    )
                }
                Box(
                    Modifier.size(44.dp).clip(CircleShape)
                        .background(if (showFilter || filter > 0) C.Pill else Color.Transparent)
                        .clickable { showFilter = !showFilter },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.FilterList, "Filter", tint = Color.White, modifier = Modifier.size(24.dp))
                }
            }
            if (showFilter) {
                Spacer(Modifier.height(14.dp))
                Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Segmented(listOf("All", "Movies", "Shows"), filter, { filter = it })
                    Spacer(Modifier.width(14.dp))
                    Text(
                        when (filter) {
                            1 -> "Movies only"
                            2 -> "Shows only"
                            else -> "Movies + shows"
                        },
                        color = C.Muted, fontSize = 13.sp,
                    )
                }
            }
            if (showPicker && period > 0) {
                Spacer(Modifier.height(14.dp))
                PeriodPicker(period, offset, today) { chosen ->
                    offset = chosen; showPicker = false
                }
            }
            Spacer(Modifier.height(20.dp))
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
            ) {
                periods.forEachIndexed { i, label ->
                    Column(
                        Modifier.clickable { period = i; offset = 0 },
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

        item {
            StatsCard {
                Text(
                    when (period) {
                        1 -> range.first!!.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
                        2 -> "${range.first!!.year}"
                        3 -> periodLabel
                        else -> "Total watch time"
                    },
                    color = C.Muted, fontSize = 15.sp,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    fmtDurationLong(totalMin), color = Color.White,
                    fontSize = 32.sp, fontWeight = FontWeight.Bold, lineHeight = 44.sp,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (period == 0 && filter == 0) "%,d movies • %,d episodes • %,d shows".format(
                        store.watchedMovies.size,
                        store.history.count { it.type == "episode" },
                        store.watchedShows.size,
                    ) else "%,d movies • %,d episodes • %,d shows".format(
                        filtered.count { it.type == "movie" },
                        filtered.count { it.type == "episode" },
                        filtered.filter { it.type == "episode" }.map { it.traktId }.distinct().size,
                    ),
                    color = C.Muted, fontSize = 14.sp,
                    modifier = Modifier.clickable { periodDrill("Watched — $periodLabel".trim()) },
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (period == 0) {
                    val monthHist = store.history.filter {
                        dateOf(it)?.let { d -> d.year == today.year && d.month == today.month } == true &&
                            (filter == 0 || typeOf(it) == filterType)
                    }
                    val yearHist = store.history.filter {
                        dateOf(it)?.year == today.year && (filter == 0 || typeOf(it) == filterType)
                    }
                    MiniCard(
                        "This month", fmtDurationLong(monthHist.sumOf { it.runtime.toLong() }),
                        "${monthHist.size} plays", Modifier.weight(1f),
                    ) { period = 1; offset = 0 }
                    MiniCard(
                        "This year", fmtDurationLong(yearHist.sumOf { it.runtime.toLong() }),
                        "${yearHist.size} plays", Modifier.weight(1f),
                    ) { period = 2; offset = 0 }
                } else {
                    MiniCard(
                        "Movie time", fmtDurationLong(movieMin),
                        "${inRange.count { it.type == "movie" }} movies", Modifier.weight(1f),
                    ) { filter = if (filter == 1) 0 else 1; showFilter = true }
                    MiniCard(
                        "TV time", fmtDurationLong(showMin),
                        "${inRange.count { it.type == "episode" }} episodes · ${inRange.filter { it.type == "episode" }.map { it.traktId }.distinct().size} shows",
                        Modifier.weight(1f),
                    ) { filter = if (filter == 2) 0 else 2; showFilter = true }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        if (period > 0) {
            item {
                StatsCard {
                    Text("Year over year", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(6.dp))
                    Text("So far, against the same days last year", color = C.Muted, fontSize = 13.sp)
                    Spacer(Modifier.height(16.dp))
                    val lastYearMin = store.history.filter { h ->
                        val d = dateOf(h) ?: return@filter false
                        if (filter > 0 && typeOf(h) != filterType) return@filter false
                        val cmp = d.plusYears(1)
                        (range.first == null || !cmp.isBefore(range.first)) &&
                            !cmp.isAfter(minOf(range.second, today))
                    }.sumOf { it.runtime.toLong() }
                    val pct = if (lastYearMin > 0)
                        ((totalMin - lastYearMin) * 100 / lastYearMin).toInt() else 0
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF222326)).padding(18.dp)
                            .clickable { periodDrill("Watched — $periodLabel") }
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
            }
        }

        item {
            StatsCard {
                Text("Watch time split", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(18.dp))
                val splitTotal = movieMin + showMin
                val frac = when {
                    filter == 2 -> 1f
                    filter == 1 -> 0f
                    splitTotal > 0 -> showMin.toFloat() / splitTotal
                    else -> 0f
                }
                DonutChart(frac, Modifier.size(240.dp).align(Alignment.CenterHorizontally))
                Spacer(Modifier.height(18.dp))
                Column(
                    Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    LegendDot(
                        Color(0xFFE5484D),
                        "Shows  ${if (splitTotal > 0) (showMin * 100 / splitTotal) else 0}%  ·  ${showMin / 1440}d ${showMin % 1440 / 60}h",
                    ) { filter = if (filter == 2) 0 else 2; showFilter = true }
                    LegendDot(
                        C.Teal,
                        "Movies  ${if (splitTotal > 0) (movieMin * 100 / splitTotal) else 0}%  ·  ${movieMin / 1440}d ${movieMin % 1440 / 60}h",
                    ) { filter = if (filter == 1) 0 else 1; showFilter = true }
                }
            }
            Spacer(Modifier.height(14.dp))
        }
        item {
            StatsCard {
                Text("Lately", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(16.dp))
                LatelyRow(store, 7, filterType) { period = 3; offset = 0 }
                Spacer(Modifier.height(12.dp))
                LatelyRow(store, 30, filterType) { period = 1; offset = 0 }
            }
            Spacer(Modifier.height(14.dp))
        }
        item {
            OverTimeCard(filtered, period, range) { start, end, title ->
                onSeeAll("period:$start:$end:$filterType", title)
            }
            Spacer(Modifier.height(14.dp))
        }
        item {
            YourDaysCard(filtered, onSeeAll)
            Spacer(Modifier.height(14.dp))
        }
        item {
            WhenYouWatchCard(filtered)
            Spacer(Modifier.height(14.dp))
        }
        item {
            HallOfFameCard(store, filtered, onOpen, onSeeAll)
            Spacer(Modifier.height(14.dp))
        }
        item {
            MarathonsCard(store, filtered, onOpen)
            Spacer(Modifier.height(14.dp))
        }
        item { MostPlayedCard(store, filtered, filter, onOpen) }
        item { HighestRatedCard(store, filtered, filter, period, onOpen) }
        item {
            Spacer(Modifier.height(14.dp))
            StatsCard {
                Text("Your ratings", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                val ratedItems = ratedTitles(store, filtered, filter, period)
                val rated = ratedItems.map { store.ratingOf(it) }.filter { it > 0 }
                Spacer(Modifier.height(6.dp))
                Text("${rated.size} titles", color = C.Muted, fontSize = 14.sp)
                Spacer(Modifier.height(16.dp))
                Histogram(
                    (1..10).map { r -> rated.count { it == r } },
                    (1..10).map { "$it" },
                    onBarClick = { i -> onSeeAll("rating:${i + 1}", "Rated ${i + 1}") },
                )
            }
            Spacer(Modifier.height(14.dp))
        }
        item {
            TasteCard(store, filtered, filter, period, onSeeAll)
            Spacer(Modifier.height(14.dp))
        }
        item {
            DecadesCard(store, filtered, filter, period, onSeeAll)
            Spacer(Modifier.height(14.dp))
        }
        item {
            RecentlyWatchedCard(store, filtered, onOpen) { periodDrill("Recently Watched") }
            Spacer(Modifier.height(14.dp))
        }
        item {
            AtAGlanceCard(store, filtered, filter)
        }
    }
}

/** Titles behind the filtered history (all library titles for All Time+All). */
private fun ratedTitles(store: Store, hist: List<HistoryEntry>, filter: Int, period: Int): List<MediaItem> {
    if (period == 0 && filter == 0) return store.watchedMovies + store.watchedShows
    val keys = hist.map { typeOf(it) to it.traktId }.toSet()
    return (store.watchedMovies + store.watchedShows).filter { (it.type to it.traktId) in keys }
}

@Composable
private fun PeriodPicker(period: Int, offset: Int, today: LocalDate, onPick: (Int) -> Unit) {
    val options: List<Pair<Int, String>> = when (period) {
        1 -> (0 downTo -23).map { o ->
            o to YearMonth.from(today).plusMonths(o.toLong())
                .format(DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH))
        }
        2 -> (0 downTo -15).map { o -> o to "${today.year + o}" }
        else -> (0 downTo -25).map { o ->
            val end = today.plusWeeks(o.toLong())
            o to "${end.minusDays(6).format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))} – ${end.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))}"
        }
    }
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            .clip(RoundedCornerShape(18.dp)).background(C.Card).padding(14.dp)
    ) {
        Text(
            when (period) { 1 -> "Pick a month"; 2 -> "Pick a year"; else -> "Pick a week" },
            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(10.dp))
        // two-column chip grid, scrollable via the page itself
        options.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { (o, label) ->
                    Box(
                        Modifier.weight(1f).clip(RoundedCornerShape(999.dp))
                            .background(if (o == offset) C.Pill else Color(0xFF222326))
                            .clickable { onPick(o) }
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            label, fontSize = 13.sp, maxLines = 1,
                            color = if (o == offset) C.Accent else Color.White,
                            fontWeight = if (o == offset) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
            Spacer(Modifier.height(10.dp))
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
private fun MiniCard(
    label: String, value: String, sub: String, modifier: Modifier = Modifier,
    onClick: () -> Unit = {},
) {
    Column(
        modifier.clip(RoundedCornerShape(24.dp)).background(C.Card)
            .clickable { onClick() }.padding(14.dp)
    ) {
        Text(label, color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold, lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Spacer(Modifier.height(4.dp))
        Text(sub, color = C.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun LegendDot(color: Color, label: String, onClick: (() -> Unit)? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = if (onClick != null) Modifier.clickable { onClick() } else Modifier,
    ) {
        Box(Modifier.size(14.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, color = C.Muted, fontSize = 13.sp)
    }
}

@Composable
private fun LatelyRow(store: Store, days: Int, filterType: String, onClick: () -> Unit) {
    val today = LocalDate.now()
    fun mins(from: LocalDate, to: LocalDate) = store.history.filter {
        (filterType == "all" || typeOf(it) == filterType) &&
            dateOf(it)?.let { d -> !d.isBefore(from) && !d.isAfter(to) } == true
    }.sumOf { it.runtime.toLong() }
    val cur = mins(today.minusDays(days - 1L), today)
    val prev = mins(today.minusDays(2L * days - 1), today.minusDays(days.toLong()))
    val pct = if (prev > 0) ((cur - prev) * 100 / prev).toInt() else 0
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .background(Color(0xFF222326)).clickable { onClick() }.padding(18.dp)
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
private fun OverTimeCard(
    hist: List<HistoryEntry>, period: Int, range: Pair<LocalDate?, LocalDate>,
    onBucket: (String, String, String) -> Unit,
) {
    var mode by remember { mutableStateOf(1) } // 0 plays 1 watch time
    // Buckets follow the period: years (all), days (month/week), months (year).
    val buckets = remember(hist, period) {
        val map = sortedMapOf<LocalDate, MutableList<HistoryEntry>>()
        hist.forEach { h ->
            val d = dateOf(h) ?: return@forEach
            val key = when (period) {
                2 -> d.withDayOfMonth(1)
                1, 3 -> d
                else -> LocalDate.of(d.year, 1, 1)
            }
            map.getOrPut(key) { mutableListOf() }.add(h)
        }
        map.entries.map { it.key to it.value }
    }
    val points = buckets.map { (_, v) ->
        if (mode == 0) v.size.toFloat() else v.sumOf { it.runtime }.toFloat() / 60f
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
        if (points.isEmpty()) {
            Text("No watches in this period", color = C.Muted, fontSize = 14.sp)
        } else {
            LineGraph(points, Modifier.fillMaxWidth().height(170.dp))
            Spacer(Modifier.height(10.dp))
            // Tappable bucket labels drill to that bucket's titles.
            LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                items(buckets) { (key, v) ->
                    val label = when (period) {
                        2 -> key.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH))
                        1, 3 -> key.format(DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH))
                        else -> "'${key.year % 100}"
                    }
                    Column(
                        Modifier.clickable {
                            val end = when (period) {
                                2 -> YearMonth.from(key).atEndOfMonth()
                                1, 3 -> key
                                else -> LocalDate.of(key.year, 12, 31)
                            }
                            onBucket(
                                key.toString(), end.toString(),
                                "Watched — " + when (period) {
                                    2 -> key.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH))
                                    1, 3 -> key.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH))
                                    else -> "${key.year}"
                                },
                            )
                        },
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(label, color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (mode == 0) "${v.size}" else fmtDuration(v.sumOf { it.runtime }.toLong()),
                            color = C.Muted, fontSize = 11.sp,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun YourDaysCard(hist: List<HistoryEntry>, onSeeAll: (String, String) -> Unit) {
    val byDay = remember(hist) { hist.groupBy { dateOf(it) } }
    var selected by remember { mutableStateOf<LocalDate?>(null) }
    StatsCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Your days", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "Calendar  ›", color = C.Accent, fontSize = 14.sp,
                modifier = Modifier.clickable {
                    val d = selected ?: LocalDate.now()
                    onSeeAll(
                        "day:$d",
                        d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)),
                    )
                },
            )
        }
        Spacer(Modifier.height(18.dp))
        val today = LocalDate.now()
        val start = today.minusDays(150)
        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            var day = start
            while (!day.isAfter(today)) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(7) {
                        if (!day.isAfter(today)) {
                            val d = day
                            val entries = byDay[d].orEmpty()
                            val hasMovie = entries.any { it.type == "movie" }
                            val hasShow = entries.any { it.type == "episode" }
                            Box(
                                Modifier.size(15.dp).clip(RoundedCornerShape(4.dp))
                                    .background(
                                        when {
                                            d == selected -> C.Accent
                                            hasMovie && hasShow -> Color.White
                                            hasShow -> Color(0xFFE5484D)
                                            hasMovie -> C.Teal
                                            else -> Color(0xFF2A2C30)
                                        }
                                    )
                                    .clickable { selected = d }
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
        val sel = selected
        if (sel == null) {
            Text("%,d days watched · tap a day".format(watchedDays), color = C.Muted, fontSize = 13.sp)
        } else {
            val entries = byDay[sel].orEmpty()
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(Color(0xFF222326))
                    .clickable {
                        onSeeAll(
                            "day:$sel",
                            sel.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)),
                        )
                    }
                    .padding(14.dp)
            ) {
                Text(
                    sel.format(DateTimeFormatter.ofPattern("EEEE, d MMM yyyy", Locale.ENGLISH)),
                    color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    if (entries.isEmpty()) "Nothing watched"
                    else "${entries.size} plays · ${fmtDuration(entries.sumOf { it.runtime }.toLong())} · " +
                        entries.map { it.title }.distinct().take(3).joinToString(", ") +
                        if (entries.map { it.title }.distinct().size > 3) "…" else "",
                    color = C.Muted, fontSize = 13.sp,
                )
            }
        }
    }
}

@Composable
private fun WhenYouWatchCard(hist: List<HistoryEntry>) {
    var selectedDow by remember { mutableStateOf<Int?>(null) }
    StatsCard {
        Text("When you watch", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        Text("Time of day", color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        val byHour = remember(hist) {
            val counts = IntArray(24)
            hist.forEach { h -> dateTimeOf(h)?.hour?.let { counts[it]++ } }
            counts.map { it.toFloat() }
        }
        LineGraph(byHour, Modifier.fillMaxWidth().height(150.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("00", "03", "06", "09", "12", "15", "18", "21", "00").forEach {
                Text(it, color = C.Muted, fontSize = 12.sp)
            }
        }
        val peakHour = byHour.indices.maxByOrNull { byHour[it] } ?: 0
        Spacer(Modifier.height(8.dp))
        Text(
            "Peak around %02d:00 · %,d plays".format(peakHour, byHour[peakHour].toInt()),
            color = C.Muted, fontSize = 13.sp,
        )
        Spacer(Modifier.height(22.dp))
        Text("Day of week", color = C.Muted, fontSize = 14.sp)
        Spacer(Modifier.height(12.dp))
        val labels = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val counts = remember(hist) {
            val c = IntArray(8)
            hist.forEach { h -> dateOf(h)?.dayOfWeek?.value?.let { c[it]++ } }
            (1..7).map { c[it] }
        }
        val max = (counts.maxOrNull() ?: 1).coerceAtLeast(1)
        Row(
            Modifier.fillMaxWidth().height(170.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.Bottom,
        ) {
            counts.forEachIndexed { i, v ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable { selectedDow = i },
                ) {
                    if (selectedDow == i) {
                        Text("%,d".format(v), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                    }
                    Box(
                        Modifier.width(38.dp)
                            .height((6 + 110 * v / max).dp)
                            .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                            .background(
                                when {
                                    selectedDow == i -> C.Accent
                                    v == max -> Color(0xFFD6E4F7)
                                    else -> Color(0xFF5A6272)
                                }
                            )
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(labels[i], color = C.Muted, fontSize = 13.sp)
                }
            }
        }
        selectedDow?.let { i ->
            Spacer(Modifier.height(8.dp))
            Text(
                "${labels[i]}: %,d plays".format(counts[i]),
                color = C.Muted, fontSize = 13.sp,
            )
        }
    }
}

@Composable
private fun HallOfFameCard(
    store: Store, hist: List<HistoryEntry>,
    onOpen: (MediaItem) -> Unit, onSeeAll: (String, String) -> Unit,
) {
    val byDay = remember(hist) { hist.groupBy { dateOf(it) }.filterKeys { it != null } }
    val biggest = byDay.maxByOrNull { (_, v) -> v.sumOf { it.runtime } }
    val days = byDay.keys.filterNotNull().sorted()
    var bestStreak = 0; var run = 0; var prev: LocalDate? = null
    days.forEach { d ->
        run = if (prev != null && d == prev!!.plusDays(1)) run + 1 else 1
        if (run > bestStreak) bestStreak = run
        prev = d
    }
    val titles = ratedTitles(store, hist, 0, if (hist.size == store.history.size) 0 else 1)
    val oldest = titles.filter { it.year != null }.minByOrNull { it.year!! }
    val newest = titles.maxByOrNull { it.lastWatchedAt ?: "" }
    StatsCard {
        Text("Hall of fame", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(18.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.clickable {
                biggest?.key?.let { d ->
                    onSeeAll("day:$d", d.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)))
                }
            },
        ) {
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
                Poster(
                    oldest.poster,
                    Modifier.size(64.dp, 96.dp).clickable { onOpen(oldest) },
                    radius = 8,
                )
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
                Poster(
                    newest.poster,
                    Modifier.size(64.dp, 96.dp).clickable { onOpen(newest) },
                    radius = 8,
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth()) {
                Text(fmtDate(oldest.released).ifBlank { "${oldest.year}" }, color = C.Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                Text(fmtDate(newest.lastWatchedAt), color = C.Muted, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun MarathonsCard(store: Store, hist: List<HistoryEntry>, onOpen: (MediaItem) -> Unit) {
    val marathons = remember(hist) {
        hist.filter { it.type == "episode" }
            .groupBy { dateOf(it) to it.traktId }
            .map { (k, v) -> Triple(k.first, v.first(), v.size) }
            .sortedByDescending { it.third }.take(5)
    }
    StatsCard {
        Text("Longest marathons", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(16.dp))
        if (marathons.isEmpty()) Text("No episode marathons in this period", color = C.Muted, fontSize = 14.sp)
        marathons.forEach { (date, entry, count) ->
            Row(
                Modifier.fillMaxWidth().clickable {
                    store.findItem("show", entry.traktId)?.let { onOpen(it) }
                }.padding(vertical = 8.dp),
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
private fun SegTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    labels.forEachIndexed { i, label ->
        Column(
            Modifier.clickable { onSelect(i) }.padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                label, fontSize = 15.sp,
                color = if (selected == i) C.Accent else C.Muted,
                fontWeight = if (selected == i) FontWeight.SemiBold else FontWeight.Normal,
            )
            Spacer(Modifier.height(5.dp))
            Box(
                Modifier.height(3.dp).width(56.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (selected == i) C.Accent else Color.Transparent)
            )
        }
    }
}

@Composable
private fun MostPlayedCard(store: Store, hist: List<HistoryEntry>, filter: Int, onOpen: (MediaItem) -> Unit) {
    var seg by remember(filter) { mutableStateOf(if (filter == 1) 0 else 1) }
    val counts = remember(hist) {
        hist.groupBy { it.type to it.traktId }.mapValues { it.value.size }
    }
    val items = (if (seg == 0) store.watchedMovies else store.watchedShows)
        .filter { (counts[(if (it.isShow) "episode" else "movie") to it.traktId] ?: 0) > 0 }
        .sortedByDescending { counts[(if (it.isShow) "episode" else "movie") to it.traktId] ?: 0 }
        .take(12)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Most played", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            SegTabs(listOf("Movies", "Shows"), seg) { seg = it }
        }
        Spacer(Modifier.height(14.dp))
        if (items.isEmpty()) Text("Nothing played in this period", color = C.Muted, fontSize = 14.sp)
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
private fun HighestRatedCard(
    store: Store, hist: List<HistoryEntry>, filter: Int, period: Int,
    onOpen: (MediaItem) -> Unit,
) {
    var seg by remember(filter) { mutableStateOf(if (filter == 1) 0 else 1) }
    val titles = ratedTitles(store, hist, filter, period)
    val items = titles.filter { it.isShow == (seg == 1) && store.ratingOf(it) > 0 }
        .sortedWith(compareByDescending<MediaItem> { store.ratingOf(it) }.thenByDescending { it.rating })
        .take(12)
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Highest rated", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            SegTabs(listOf("Movies", "Shows"), seg) { seg = it }
        }
        Spacer(Modifier.height(14.dp))
        if (items.isEmpty()) Text("No rated titles in this period", color = C.Muted, fontSize = 14.sp)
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
private fun TasteCard(
    store: Store, hist: List<HistoryEntry>, filter: Int, period: Int,
    onSeeAll: (String, String) -> Unit,
) {
    var mode by remember { mutableStateOf(0) }
    var expanded by remember { mutableStateOf(false) }
    val titles = ratedTitles(store, hist, filter, period)
    fun genreCounts(items: List<MediaItem>): List<Pair<String, Int>> {
        val counts = mutableMapOf<String, Int>()
        val scores = mutableMapOf<String, MutableList<Int>>()
        items.forEach { item ->
            item.genres.forEach { g ->
                counts[g] = (counts[g] ?: 0) + 1
                if (store.ratingOf(item) > 0) scores.getOrPut(g) { mutableListOf() }.add(store.ratingOf(item))
            }
        }
        val all = if (mode == 0) counts.entries.sortedByDescending { it.value }
            .map { it.key to it.value }
        else scores.entries.filter { it.value.size >= 3 }
            .sortedByDescending { it.value.average() }
            .map { it.key to (it.value.average() * 10).toInt() }
        return if (expanded) all else all.take(5)
    }
    val movieGenres = genreCounts(titles.filter { !it.isShow })
    val showGenres = genreCounts(titles.filter { it.isShow })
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
                GenreBars(movieGenres) { g ->
                    onSeeAll("genre:$g:movie", "${genreLabel(g)} Movies")
                }
            }
            Column(Modifier.weight(1f)) {
                LegendDot(Color(0xFFE5484D), "Shows")
                Spacer(Modifier.height(12.dp))
                GenreBars(showGenres) { g ->
                    onSeeAll("genre:$g:show", "${genreLabel(g)} Shows")
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Text(
            if (expanded) "Show less" else "+10 more",
            color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clickable { expanded = !expanded },
        )
    }
}

@Composable
private fun GenreBars(genres: List<Pair<String, Int>>, onClick: (String) -> Unit) {
    val max = (genres.maxOfOrNull { it.second } ?: 1).coerceAtLeast(1)
    genres.forEach { (genre, count) ->
        Column(Modifier.clickable { onClick(genre) }) {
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
}

@Composable
private fun DecadesCard(
    store: Store, hist: List<HistoryEntry>, filter: Int, period: Int,
    onSeeAll: (String, String) -> Unit,
) {
    val titles = ratedTitles(store, hist, filter, period)
    val decades = remember(titles) {
        titles.mapNotNull { it.year }.groupBy { it / 10 * 10 }.toSortedMap()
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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.clickable {
                        onSeeAll("decade:$decade", "${decade}s")
                    },
                ) {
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
private fun RecentlyWatchedCard(
    store: Store, hist: List<HistoryEntry>,
    onOpen: (MediaItem) -> Unit, onSeeAll: () -> Unit,
) {
    val recent = remember(hist) {
        hist.mapNotNull { h ->
            store.findItem(if (h.type == "movie") "movie" else "show", h.traktId)
        }.distinctBy { it.key }.take(15)
    }
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recently watched", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                "See all titles  ›", color = C.Accent, fontSize = 14.sp,
                modifier = Modifier.clickable { onSeeAll() },
            )
        }
        Spacer(Modifier.height(14.dp))
        if (recent.isEmpty()) Text("Nothing watched in this period", color = C.Muted, fontSize = 14.sp)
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
private fun AtAGlanceCard(store: Store, hist: List<HistoryEntry>, filter: Int) {
    val titles = ratedTitles(store, hist, filter, if (hist.size == store.history.size && filter == 0) 0 else 1)
    val movies = titles.filter { !it.isShow && it.runtime > 0 }
    val avgRuntime = if (movies.isNotEmpty()) movies.sumOf { it.runtime } / movies.size else 0
    val longest = movies.maxByOrNull { it.runtime }
    fun avgRating(items: List<MediaItem>): String {
        val rated = items.map { store.ratingOf(it) }.filter { it > 0 }
        return if (rated.isEmpty()) "—" else String.format("%.1f", rated.average())
    }
    val first = hist.minByOrNull { it.watchedAt }
    val latest = hist.maxByOrNull { it.watchedAt }
    StatsCard {
        Text("At a glance", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        GlanceRow("Avg runtime", "$avgRuntime min")
        GlanceRow("Longest movie", longest?.let { "${it.runtime} min\n${it.title}" } ?: "—")
        GlanceRow("Movies avg", avgRating(titles.filter { !it.isShow }))
        GlanceRow("Shows avg", avgRating(titles.filter { it.isShow }))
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
