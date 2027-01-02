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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
 * Cinematic universe explorer (alpha13): tap a universe on detail ->
 * EVERY project in that universe, grouped by phase/saga/era, watched
 * state, correct full watch order with Release / Chronological toggle
 * where chronological data genuinely exists. Tap any project -> detail.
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
    var filter by remember { mutableStateOf("All") } // All | Movies | Shows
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
    // Numbering is the position in the FULL order, even when filtered.
    val position = ordered.withIndex().associate { it.value.qid to it.index + 1 }
    val released = rail.members.filter { !it.upcoming }
    val watchedCount = released.count { store.franchiseWatched(it) }
    // Groups in first-appearance order of the chosen ordering.
    val groups = remember(visible) {
        val map = linkedMapOf<String, MutableList<FranchiseMember>>()
        visible.forEach { m ->
            map.getOrPut(m.group.ifBlank { "All projects" }) { mutableListOf() } += m
        }
        map.entries.toList()
    }

    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
        contentPadding = PaddingValues(bottom = 48.dp),
    ) {
        item {
            Row(
                Modifier.fillMaxWidth().padding(top = 48.dp, start = 16.dp, end = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(52.dp).clip(CircleShape).background(C.Card)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = C.Text)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        rail.name, color = C.Text, fontSize = 22.sp,
                        fontWeight = FontWeight.Bold, lineHeight = 26.sp,
                    )
                    if (rail.subtitle.isNotBlank()) {
                        Text(rail.subtitle, color = C.Muted, fontSize = 13.sp)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(18.dp)).background(C.Card)
                    .padding(horizontal = 18.dp, vertical = 16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "$watchedCount of ${released.size} watched",
                        color = C.Text, fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${rail.members.size} projects",
                        color = C.Muted, fontSize = 13.sp,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier.fillMaxWidth().height(6.dp)
                        .clip(RoundedCornerShape(999.dp)).background(C.Card2),
                ) {
                    val frac = if (released.isEmpty()) 0f
                    else watchedCount.toFloat() / released.size
                    Box(
                        Modifier.fillMaxWidth(frac).height(6.dp)
                            .clip(RoundedCornerShape(999.dp)).background(C.Green),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Watch order · ${if (chrono) "Chronological" else "Release order"}" +
                        " · via ${rail.source}",
                    color = C.Muted, fontSize = 12.sp,
                )
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                UniversePill("Release order", !chrono) { chrono = false }
                if (rail.chronoAvailable) {
                    UniversePill("Chronological", chrono) { chrono = true }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                listOf("All", "Movies", "Shows").forEach { f ->
                    UniversePill(f, filter == f) { filter = f }
                }
            }
            Spacer(Modifier.height(8.dp))
        }
        groups.forEach { (group, members) ->
            item(key = "group-$group") {
                Spacer(Modifier.height(18.dp))
                Text(
                    group, color = C.Text, fontSize = 17.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
                Spacer(Modifier.height(10.dp))
            }
            items(members, key = { it.qid }) { member ->
                val isCurrent = (currentImdb != null && member.imdb == currentImdb) ||
                    (currentTitle != null &&
                        member.title.equals(currentTitle, ignoreCase = true))
                UniverseRow(
                    member = member,
                    number = position[member.qid] ?: 0,
                    watched = store.franchiseWatched(member),
                    isCurrent = isCurrent,
                ) {
                    scope.launch { onOpen(store.resolveFranchiseMember(member)) }
                }
            }
        }
        item {
            Spacer(Modifier.height(24.dp))
            Text(
                "Only this universe is shown — other continuities with " +
                    "the same characters live under their own universe.",
                color = C.Muted2, fontSize = 12.sp, lineHeight = 16.sp,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

@Composable
private fun UniversePill(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(999.dp))
            .background(if (selected) C.Accent else C.Card)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 9.dp),
    ) {
        Text(
            label,
            color = if (selected) Color.Black else C.Text,
            fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        )
    }
}

@Composable
private fun UniverseRow(
    member: FranchiseMember,
    number: Int,
    watched: Boolean,
    isCurrent: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(if (isCurrent) C.Card2 else C.Card)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$number", color = C.Accent, fontSize = 14.sp,
            fontWeight = FontWeight.Bold, modifier = Modifier.width(32.dp),
        )
        Box {
            Poster(member.poster, Modifier.size(46.dp, 69.dp), radius = 8)
            if (watched) {
                Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
                ) { CheckBadge(size = 20) }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                member.title, color = C.Text, fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold, maxLines = 2,
                overflow = TextOverflow.Ellipsis, lineHeight = 19.sp,
            )
            Spacer(Modifier.height(3.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    listOfNotNull(
                        member.year?.toString(),
                        when (member.type) {
                            "show" -> "Series"
                            "special" -> "Special"
                            else -> "Movie"
                        },
                    ).joinToString(" · "),
                    color = C.Muted, fontSize = 12.sp,
                )
                if (isCurrent) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(C.Accent)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "This title", color = Color.Black, fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (member.upcoming) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        Modifier.clip(RoundedCornerShape(999.dp))
                            .background(C.Orange)
                            .padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            member.note ?: "Upcoming", color = Color.Black,
                            fontSize = 10.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, softWrap = false,
                        )
                    }
                }
            }
        }
        if (watched) {
            Icon(
                Icons.Filled.Check, "Watched", tint = C.Green,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}
