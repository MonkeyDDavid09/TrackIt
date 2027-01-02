package io.github.monkeyddavid09.trackit.ui

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.FranchiseRail
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.sortChronoMembers
import io.github.monkeyddavid09.trackit.data.sortFranchiseMembers
import kotlinx.coroutines.launch

/**
 * Cinematic universe explorer — alpha14 redesign (Rohit disliked the
 * alpha13 list layout): visual poster timeline. Each phase/era is a
 * horizontal poster rail on a timeline spine with watch-order numbers
 * on the posters, watched dimmed + check, current title ringed in
 * accent, upcoming muted. Progress ring in the header. Toggle to a
 * full poster grid. Release / Chronological + All/Movies/Shows kept.
 */
@Composable
fun UniverseScreen(
    store: Store,
    rail: FranchiseRail,
    currentImdb: String? = null,
    currentTitle: String? = null,
    onBack: () -> Unit,
    onOpen: (MediaItem) -> Unit,
) {
    val scope = rememberCoroutineScope()
    var chrono by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf("All") }
    var grid by remember { mutableStateOf(false) }
    val ordered = remember(rail, chrono) {
        if (chrono && rail.chronoAvailable) sortChronoMembers(rail.members)
        else sortFranchiseMembers(rail.members)
    }
    val visible = ordered.filter {
        when (filter) {
            "Movies" -> !it.isShow
            "Shows" -> it.isShow
            else -> true
        }
    }
    val position = ordered.withIndex().associate { it.value.qid to it.index + 1 }
    val released = rail.members.filter { !it.upcoming }
    val watchedCount = released.count { store.franchiseWatched(it) }
    val groups = remember(visible) {
        val map = linkedMapOf<String, MutableList<FranchiseMember>>()
        visible.forEach { m ->
            map.getOrPut(m.group.ifBlank { "All projects" }) { mutableListOf() } += m
        }
        map.entries.toList()
    }
    fun isCurrent(m: FranchiseMember) =
        (currentImdb != null && m.imdb == currentImdb) ||
            (currentTitle != null && m.title.equals(currentTitle, ignoreCase = true))
    fun open(m: FranchiseMember) {
        scope.launch { onOpen(store.resolveFranchiseMember(m)) }
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        // Header with progress ring
        Row(
            Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                Modifier.size(52.dp).clip(CircleShape).background(C.Card)
                    .clickable { onBack() },
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.ArrowBack, "Back", tint = C.Text) }
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    rail.name, color = C.Text, fontSize = 22.sp,
                    fontWeight = FontWeight.Bold, lineHeight = 26.sp,
                )
                Text(
                    "${rail.members.size} projects · watch order " +
                        if (chrono) "chronological" else "by release",
                    color = C.Muted, fontSize = 13.sp,
                )
            }
            ProgressRing(
                fraction = if (released.isEmpty()) 0f
                else watchedCount.toFloat() / released.size,
                label = "$watchedCount/${released.size}",
            )
        }
        Spacer(Modifier.height(14.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            UniversePill("Release", !chrono) { chrono = false }
            if (rail.chronoAvailable) {
                UniversePill("Chronological", chrono) { chrono = true }
            }
            Spacer(Modifier.weight(1f))
            UniversePill("Timeline", !grid) { grid = false }
            UniversePill("Grid", grid) { grid = true }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf("All", "Movies", "Shows").forEach { f ->
                UniversePill(f, filter == f) { filter = f }
            }
        }
        Spacer(Modifier.height(6.dp))

        if (grid) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 104.dp),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                gridItems(visible, key = { it.qid }) { member ->
                    PosterCard(
                        member, position[member.qid] ?: 0,
                        store.franchiseWatched(member), isCurrent(member),
                        width = 104,
                    ) { open(member) }
                }
            }
        } else {
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 48.dp),
            ) {
                groups.forEach { (group, members) ->
                    item(key = "group-$group") {
                        val gWatched = members.count {
                            !it.upcoming && store.franchiseWatched(it)
                        }
                        val gReleased = members.count { !it.upcoming }
                        Spacer(Modifier.height(20.dp))
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(10.dp).clip(CircleShape)
                                    .background(C.Accent),
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                group, color = C.Text, fontSize = 17.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "$gWatched/$gReleased", color = C.Muted,
                                fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                            )
                        }
                        // Timeline spine under the phase header.
                        Box(
                            Modifier.padding(start = 20.dp, top = 6.dp)
                                .width(2.dp).height(14.dp)
                                .background(C.Card2),
                        )
                    }
                    item(key = "rail-$group") {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(members, key = { it.qid }) { member ->
                                PosterCard(
                                    member, position[member.qid] ?: 0,
                                    store.franchiseWatched(member),
                                    isCurrent(member), width = 116,
                                ) { open(member) }
                            }
                        }
                    }
                }
                item {
                    Spacer(Modifier.height(24.dp))
                    Text(
                        "Only this universe is shown — other continuities " +
                            "with the same characters live under their own universe.",
                        color = C.Muted2, fontSize = 12.sp, lineHeight = 16.sp,
                        modifier = Modifier.padding(horizontal = 16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun ProgressRing(fraction: Float, label: String) {
    Box(Modifier.size(64.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(64.dp)) {
            val stroke = 7.dp.toPx()
            drawArc(
                color = Color(0xFF2C2C2E), startAngle = -90f, sweepAngle = 360f,
                useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round),
            )
            drawArc(
                color = Color(0xFF22C55E), startAngle = -90f,
                sweepAngle = 360f * fraction.coerceIn(0f, 1f),
                useCenter = false, style = Stroke(stroke, cap = StrokeCap.Round),
            )
        }
        Text(
            label, color = C.Text, fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun PosterCard(
    member: FranchiseMember,
    number: Int,
    watched: Boolean,
    isCurrent: Boolean,
    width: Int,
    onClick: () -> Unit,
) {
    Column(Modifier.width(width.dp).clickable { onClick() }) {
        Box(
            Modifier.width(width.dp).height((width * 1.5).dp)
                .clip(RoundedCornerShape(14.dp))
                .then(
                    if (isCurrent) Modifier.border(
                        3.dp, C.Accent, RoundedCornerShape(14.dp),
                    ) else Modifier
                ),
        ) {
            Poster(
                member.poster,
                Modifier.fillMaxSize()
                    .alpha(if (member.upcoming) 0.45f else if (watched) 0.75f else 1f),
                radius = 14,
            )
            // Watch-order number on the poster.
            Box(
                Modifier.align(Alignment.TopStart).padding(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(if (isCurrent) C.Accent else Color(0xCC000000))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                Text(
                    "#$number",
                    color = if (isCurrent) Color.Black else Color.White,
                    fontSize = 11.sp, fontWeight = FontWeight.ExtraBold,
                )
            }
            if (watched) {
                Box(
                    Modifier.align(Alignment.TopEnd).padding(6.dp)
                        .size(24.dp).clip(CircleShape).background(C.Green),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        Icons.Filled.Check, "Watched", tint = Color.White,
                        modifier = Modifier.size(15.dp),
                    )
                }
            }
            if (member.upcoming) {
                Box(
                    Modifier.align(Alignment.BottomStart).padding(6.dp)
                        .clip(RoundedCornerShape(999.dp)).background(C.Orange)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        "Upcoming", color = Color.Black, fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            if (isCurrent) {
                Box(
                    Modifier.align(Alignment.BottomEnd).padding(6.dp)
                        .clip(RoundedCornerShape(999.dp)).background(C.Accent)
                        .padding(horizontal = 8.dp, vertical = 2.dp),
                ) {
                    Text(
                        "This title", color = Color.Black, fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            member.title, color = if (member.upcoming) C.Muted else C.Text,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 16.sp,
        )
        Text(
            listOfNotNull(
                member.year?.toString(),
                when (member.type) {
                    "show" -> "Series"
                    "special" -> "Special"
                    else -> null
                },
            ).joinToString(" · "),
            color = C.Muted, fontSize = 11.sp,
        )
    }
}

@Composable
private fun UniversePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(if (selected) C.Accent else C.Card)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(
            label, color = if (selected) Color.Black else C.Text,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}
