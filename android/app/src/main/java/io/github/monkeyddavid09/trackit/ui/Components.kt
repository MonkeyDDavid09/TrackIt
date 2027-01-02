package io.github.monkeyddavid09.trackit.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import io.github.monkeyddavid09.trackit.data.MediaItem
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

object C {
    val Bg = Color(0xFF000000)
    val NavyTop = Color(0xFF0B1B33)
    val NavyMid = Color(0xFF081426)
    val Card = Color(0xFF17181A)
    val Card2 = Color(0xFF1E1F22)
    val Pill = Color(0xFF24365A)
    val PillLight = Color(0xFF2C4066)
    val Segment = Color(0xFF2C2C2E)
    val Text = Color(0xFFFFFFFF)
    val Muted = Color(0xFF9AA3B2)
    val Muted2 = Color(0xFF6E7684)
    val Accent = Color(0xFFA8C7FA)
    val Pink = Color(0xFFE93D82)
    val Green = Color(0xFF22C55E)
    val BlueBadge = Color(0xFF3D5AFE)
    val Orange = Color(0xFFF97316)
    val Red = Color(0xFFE5484D)
    val Teal = Color(0xFF15919B)
    val Line = Color(0xFF2A2C30)
}

@Composable
fun Poster(url: String?, modifier: Modifier = Modifier, radius: Int = 10) {
    val context = LocalContext.current
    Box(modifier.clip(RoundedCornerShape(radius.dp)).background(C.Card2)) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                // Right-sized decode (posters/backdrops never need full res
                // on a phone) + memory cache for instant repaints.
                model = ImageRequest.Builder(context).data(url)
                    .size(720, 1080).crossfade(250)
                    .memoryCacheKey(url).diskCacheKey(url).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun CircleImage(url: String?, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    Box(modifier.clip(CircleShape).background(C.Card2)) {
        if (!url.isNullOrBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context).data(url)
                    .size(256, 256).crossfade(250)
                    .memoryCacheKey(url).diskCacheKey(url).build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun RatingBadge(rating: Int, modifier: Modifier = Modifier, size: Int = 24) {
    if (rating <= 0) return
    Box(
        modifier.size(size.dp).clip(CircleShape).background(C.BlueBadge),
        contentAlignment = Alignment.Center,
    ) {
        Text("$rating", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun CheckBadge(modifier: Modifier = Modifier, size: Int = 24) {
    Box(
        modifier.size(size.dp).clip(CircleShape).background(C.Green),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size((size * 0.62).toInt().dp))
    }
}

@Composable
fun HeartBadge(modifier: Modifier = Modifier, size: Int = 24) {
    Box(
        modifier.size(size.dp).clip(CircleShape).background(Color(0xFFE5484D)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Favorite, null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}

@Composable
fun PlayBadge(modifier: Modifier = Modifier) {
    Box(
        modifier.size(26.dp).clip(CircleShape).background(Color(0xFF1E88E5)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.PlayArrow, null, tint = Color.White, modifier = Modifier.size(16.dp))
    }
}

@Composable
fun BookmarkBadge(modifier: Modifier = Modifier, size: Int = 24) {
    Box(
        modifier.size(size.dp).clip(CircleShape).background(Color(0xFFFFA726)),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Filled.Bookmark, null, tint = Color.White, modifier = Modifier.size(13.dp))
    }
}

/** Pink Trakt-style rating: pink rounded square with white check + value. */
@Composable
fun TraktRating(value: Double, modifier: Modifier = Modifier, fontSize: Int = 13) {
    if (value <= 0) return
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.size(20.dp).clip(RoundedCornerShape(5.dp)).background(C.Pink),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp))
        }
        Spacer(Modifier.width(4.dp))
        Text(
            String.format("%.1f", value), color = C.Muted,
            fontSize = fontSize.sp, fontWeight = FontWeight.Medium,
            maxLines = 1, softWrap = false,
        )
    }
}

@Composable
fun PosterWithBadges(
    item: MediaItem, width: Int = 84, height: Int = 126,
    userRating: Int = 0, showCheck: Boolean = false, showPlay: Boolean = false,
    showBookmark: Boolean = false, showHeart: Boolean = false, badgeSize: Int = 24,
) {
    Box(Modifier.size(width.dp, height.dp)) {
        Poster(item.poster ?: item.thumb ?: item.fanart, Modifier.fillMaxSize(), radius = 10)
        Row(
            Modifier.align(Alignment.TopEnd).offset(x = 4.dp, y = (-4).dp),
            horizontalArrangement = Arrangement.spacedBy((-6).dp),
        ) {
            if (userRating > 0) RatingBadge(userRating, size = badgeSize)
            if (showCheck) CheckBadge(size = badgeSize)
            if (showHeart) HeartBadge(size = badgeSize)
            if (showPlay) PlayBadge()
            if (showBookmark) BookmarkBadge(size = badgeSize)
        }
    }
}

/** Starfield sparkle header background (library screens). */
@Composable
fun Starfield(modifier: Modifier = Modifier) {
    val stars = remember {
        val rnd = Random(42)
        List(150) { Triple(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()) }
    }
    Box(
        modifier.background(
            // Long navy-to-black fade over the full screen: no abrupt band edge.
            Brush.verticalGradient(
                0f to Color(0xFF0D2142),
                0.28f to Color(0xFF0A1830),
                0.45f to Color(0xFF040A17),
                0.65f to Color(0xFF010204),
                1f to Color.Black,
            )
        )
    ) {
        Canvas(Modifier.fillMaxSize()) {
            stars.forEach { (x, y, s) ->
                val cx = x * size.width
                val cy = y * size.height
                val fade = (1f - y * 1.5f).coerceAtLeast(0f)
                if (s > 0.93f) {
                    // soft bokeh orbs like the reference header
                    drawCircle(Color(0xFF9DB8DE).copy(alpha = 0.06f * fade), 9f + s * 9f, Offset(cx, cy))
                    drawCircle(Color.White.copy(alpha = 0.12f * fade), 3.5f + s * 3.5f, Offset(cx, cy))
                } else {
                    val r = 1f + s * 2.4f
                    val alpha = (0.22f + s * 0.6f) * fade
                    drawCircle(Color.White.copy(alpha = alpha * 0.45f), r * 2.4f, Offset(cx, cy))
                    drawCircle(Color.White.copy(alpha = alpha), r * 0.55f, Offset(cx, cy))
                }
            }
            // 4-point sparkles, varied sizes, denser near the top like reference
            val sparkles = listOf(
                Triple(0.36f, 0.045f, 26f), Triple(0.58f, 0.11f, 13f),
                Triple(0.90f, 0.14f, 30f), Triple(0.98f, 0.04f, 20f),
                Triple(0.70f, 0.20f, 12f), Triple(0.52f, 0.17f, 17f),
                Triple(0.12f, 0.22f, 10f), Triple(0.84f, 0.30f, 11f),
            )
            sparkles.forEach { (x, y, r) ->
                val cx = x * size.width; val cy = y * size.height
                val path = Path().apply {
                    moveTo(cx, cy - r)
                    quadraticBezierTo(cx, cy, cx + r, cy)
                    quadraticBezierTo(cx, cy, cx, cy + r)
                    quadraticBezierTo(cx, cy, cx - r, cy)
                    quadraticBezierTo(cx, cy, cx, cy - r)
                    close()
                }
                drawPath(path, Color(0xFF8FA8CC).copy(alpha = 0.30f))
            }
        }
    }
}

/** Proper expand/collapse chevron icon (never a text glyph): points down
 *  when expanded, rotates to point right when collapsed. One size/tint
 *  everywhere so section headers line up. */
@Composable
fun SectionChevron(expanded: Boolean = true, modifier: Modifier = Modifier) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 0f else -90f, tween(220), label = "chevron",
    )
    Icon(
        Icons.Filled.KeyboardArrowDown, if (expanded) "Collapse" else "Expand",
        tint = C.Muted,
        modifier = modifier.size(20.dp)
            .rotate(rotation),
    )
}

/** Section title + aligned chevron, Cinopsys style ("Cast & Crew ∨").
 *  No leading glyph icons — reference headers have none. */
@Composable
fun SectionTitle(
    title: String, expanded: Boolean = true,
    modifier: Modifier = Modifier, onToggle: (() -> Unit)? = null,
) {
    Row(
        modifier.then(if (onToggle != null) Modifier.clickable { onToggle() } else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
        Spacer(Modifier.width(2.dp))
        SectionChevron(expanded)
    }
}

@Composable
fun SectionHeader(
    title: String, count: Int? = null, modifier: Modifier = Modifier,
    expanded: Boolean = true, onToggle: (() -> Unit)? = null,
) {
    Row(
        modifier.fillMaxWidth()
            .then(if (onToggle != null) Modifier.clickable { onToggle() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            if (count != null) "$title ($count)" else title,
            color = C.Muted, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.weight(1f),
        )
        SectionChevron(expanded)
    }
}

@Composable
fun Segmented(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(RoundedCornerShape(999.dp)).background(Color(0xFF1C1C1E)).padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEachIndexed { i, label ->
            val bg by animateColorAsState(
                if (i == selected) C.Segment else Color.Transparent, tween(220), label = "seg"
            )
            Box(
                Modifier.clip(RoundedCornerShape(999.dp)).background(bg)
                    .clickable { onSelect(i) }
                    .padding(horizontal = 18.dp, vertical = 8.dp),
            ) {
                Text(
                    label, fontSize = 14.sp,
                    color = if (i == selected) Color.White else C.Muted,
                    fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Normal,
                )
            }
        }
    }
}

@Composable
fun SubTabs(tabs: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    // Proper scrollable row: full labels, never truncated; selected scrolls into view.
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    androidx.compose.runtime.LaunchedEffect(selected) {
        runCatching { listState.animateScrollToItem(selected) }
    }
    androidx.compose.foundation.lazy.LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        items(tabs.size) { i ->
            val label = tabs[i]
            Column(
                Modifier.width(androidx.compose.foundation.layout.IntrinsicSize.Max)
                    .clickable { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    label, fontSize = 15.sp, maxLines = 1, softWrap = false,
                    color = if (i == selected) Color.White else C.Muted,
                    fontWeight = if (i == selected) FontWeight.Bold else FontWeight.Normal,
                )
                Spacer(Modifier.height(7.dp))
                val w by animateFloatAsState(
                    if (i == selected) 1f else 0f,
                    spring(stiffness = Spring.StiffnessMediumLow), label = "tabline",
                )
                Box(
                    Modifier.fillMaxWidth().height(3.dp)
                        .alpha(w).clip(RoundedCornerShape(2.dp)).background(C.Accent)
                )
            }
        }
    }
}

@Composable
fun ProgressLine(fraction: Float, modifier: Modifier = Modifier) {
    val anim by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(600), label = "prog")
    Box(modifier.height(5.dp).clip(RoundedCornerShape(3.dp)).background(Color(0xFF2A2C30))) {
        Box(
            Modifier.fillMaxWidth(anim).height(5.dp)
                .clip(RoundedCornerShape(3.dp)).background(C.Accent)
        )
    }
}

@Composable
fun Histogram(values: List<Int>, labels: List<String>, modifier: Modifier = Modifier, highlightMax: Boolean = true, onBarClick: ((Int) -> Unit)? = null) {
    val max = (values.maxOrNull() ?: 1).coerceAtLeast(1)
    val maxIdx = values.indexOf(values.maxOrNull() ?: 0)
    // Reserved slots so count labels are never clipped by the tallest bar:
    // count 20dp / gap 4dp / bar area 92dp / gap 4dp / label 20dp, one
    // baseline, equal columns. Width capped so tablet columns don't spread.
    Box(modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
    Row(Modifier.widthIn(max = 560.dp).fillMaxWidth().height(144.dp)) {
        values.forEachIndexed { i, v ->
            Column(
                Modifier.weight(1f).then(
                    if (onBarClick != null) Modifier.clickable { onBarClick(i) } else Modifier
                ),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.fillMaxWidth().height(120.dp),
                    contentAlignment = Alignment.BottomCenter,
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.height(20.dp), contentAlignment = Alignment.BottomCenter) {
                            if (v > 0) Text(
                                "$v", color = C.Muted, fontSize = 11.sp, lineHeight = 13.sp,
                                maxLines = 1, softWrap = false,
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            Modifier.width(20.dp)
                                .height((4 + 88 * v / max).dp)
                            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
                            .background(
                                if (highlightMax && i == maxIdx) Color(0xFFD6E4F7)
                                else Color(0xFF3A3D42)
                            )
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                Box(Modifier.height(20.dp), contentAlignment = Alignment.TopCenter) {
                    Text(labels.getOrElse(i) { "" }, color = C.Muted, fontSize = 12.sp, lineHeight = 14.sp, maxLines = 1, softWrap = false)
                }
            }
        }
    }
    }
}

@Composable
fun DonutChart(showFraction: Float, modifier: Modifier = Modifier) {
    val anim by animateFloatAsState(showFraction, tween(900), label = "donut")
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.16f
            val inset = stroke / 2 + 4f
            val arcSize = androidx.compose.ui.geometry.Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            drawArc(
                color = C.Teal, startAngle = -90f, sweepAngle = 360f * (1f - anim),
                useCenter = false, topLeft = topLeft, size = arcSize,
                style = Stroke(width = stroke),
            )
            drawArc(
                color = Color(0xFFE5484D), startAngle = -90f + 360f * (1f - anim),
                sweepAngle = 360f * anim, useCenter = false,
                topLeft = topLeft, size = arcSize, style = Stroke(width = stroke),
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${(anim * 100).toInt()}%", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text("Shows", color = C.Muted, fontSize = 13.sp)
        }
    }
}

@Composable
fun LineGraph(points: List<Float>, modifier: Modifier = Modifier, color: Color = Color(0xFFD6D9DF)) {
    if (points.size < 2) { Box(modifier); return }
    val max = (points.maxOrNull() ?: 1f).coerceAtLeast(0.001f)
    Canvas(modifier) {
        val stepX = size.width / (points.size - 1)
        val path = Path()
        points.forEachIndexed { i, v ->
            val x = i * stepX
            val y = size.height - (v / max) * size.height * 0.92f - 4f
            if (i == 0) path.moveTo(x, y) else {
                val prevX = (i - 1) * stepX
                val prevY = size.height - (points[i - 1] / max) * size.height * 0.92f - 4f
                path.cubicTo(prevX + stepX / 2, prevY, x - stepX / 2, y, x, y)
            }
        }
        drawPath(path, color, style = Stroke(width = 3.5f))
        val lastX = size.width
        val lastY = size.height - (points.last() / max) * size.height * 0.92f - 4f
        drawCircle(Color.White, 7f, Offset(lastX - 7f, lastY))
    }
}

fun genreLabel(g: String): String = g.split("-").joinToString(" ") {
    it.replaceFirstChar { c -> c.uppercase() }
}.replace("Sci Fi", "Sci-Fi")

fun statusLabel(s: String?): String? = when (s) {
    "returning series" -> "Returning"
    "ended" -> "Ended"
    "canceled" -> "Canceled"
    "in production" -> "In Production"
    "planned" -> "Planned"
    "released" -> "Released"
    "post production" -> "Post Production"
    else -> s?.replaceFirstChar { it.uppercase() }
}
