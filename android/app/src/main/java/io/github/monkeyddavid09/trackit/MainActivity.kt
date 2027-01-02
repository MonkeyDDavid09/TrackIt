package io.github.monkeyddavid09.trackit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessTime
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.TraktList
import io.github.monkeyddavid09.trackit.ui.C
import io.github.monkeyddavid09.trackit.ui.CircleImage
import io.github.monkeyddavid09.trackit.ui.CommentsScreen
import io.github.monkeyddavid09.trackit.ui.DetailScreen
import io.github.monkeyddavid09.trackit.ui.UniverseScreen
import io.github.monkeyddavid09.trackit.ui.HomeScreen
import io.github.monkeyddavid09.trackit.ui.LibraryScreen
import io.github.monkeyddavid09.trackit.ui.ListDetailScreen
import io.github.monkeyddavid09.trackit.ui.ListsScreen
import io.github.monkeyddavid09.trackit.ui.LoginScreen
import io.github.monkeyddavid09.trackit.ui.ProfileScreen
import io.github.monkeyddavid09.trackit.ui.SearchScreen
import io.github.monkeyddavid09.trackit.ui.SeeAllScreen
import io.github.monkeyddavid09.trackit.ui.YearReviewScreen
import io.github.monkeyddavid09.trackit.ui.SettingsScreen
import io.github.monkeyddavid09.trackit.ui.StatsScreen

sealed interface Screen {
    data object Home : Screen
    data object Library : Screen
    data object Search : Screen
    data object Profile : Screen
    data object Lists : Screen
    data object Settings : Screen
    data object Stats : Screen
    data object YearReview : Screen
    data class SeeAll(val kind: String, val title: String) : Screen
    data class Detail(val item: MediaItem) : Screen
    data class Universe(
        val rail: io.github.monkeyddavid09.trackit.data.FranchiseRail,
        val currentImdb: String?, val currentTitle: String?,
    ) : Screen
    data class Comments(val item: MediaItem) : Screen
    data class ListDetail(val list: TraktList) : Screen
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Alpha12: record any crash for Settings > Support diagnosis.
        io.github.monkeyddavid09.trackit.data.CrashLog.install(this)
        // Alpha10: repair poisoned alpha9 prefs before anything reads them.
        io.github.monkeyddavid09.trackit.data.PrefsSanitizer.sanitize(this)
        super.onCreate(savedInstanceState)
        // Alpha20 Coil tuning: bigger memory cache for poster-heavy
        // scrolling, 256 MB disk so library posters survive restarts,
        // ignore cache headers (poster URLs are immutable).
        coil.Coil.setImageLoader(
            coil.ImageLoader.Builder(this)
                .memoryCache {
                    coil.memory.MemoryCache.Builder(this)
                        .maxSizePercent(0.25).build()
                }
                .diskCache {
                    coil.disk.DiskCache.Builder()
                        .directory(cacheDir.resolve("coil"))
                        .maxSizeBytes(256L * 1024 * 1024).build()
                }
                .respectCacheHeaders(false)
                .build()
        )
        setContent {
            MaterialTheme(
                // Alpha21 premium type: Inter body / Sora display.
                typography = io.github.monkeyddavid09.trackit.ui.TrackItTypography,
                colorScheme = darkColorScheme(
                    primary = C.Accent, background = C.Bg,
                    surface = C.Card, onBackground = C.Text, onSurface = C.Text,
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = C.Bg) {
                    // Every Text without an explicit family uses Inter.
                    androidx.compose.runtime.CompositionLocalProvider(
                        androidx.compose.material3.LocalTextStyle provides
                            androidx.compose.ui.text.TextStyle(
                                fontFamily = io.github.monkeyddavid09.trackit.ui.InterFamily,
                            ),
                    ) { TrackItApp() }
                }
            }
        }
    }
}

@Composable
fun TrackItApp() {
    val context = LocalContext.current
    val store = remember { Store(context) }
    // Appearance settings actually apply (alpha9): theme/accent/seasonal/
    // glass/gradients/badges/haptics recompose the whole app via C state.
    val systemDark = androidx.compose.foundation.isSystemInDarkTheme()
    C.apply(
        theme = store.themeName, systemDark = systemDark,
        accent = store.accentColor(), seasonal = store.seasonalTheme,
        glassOn = store.liquidGlass, gradientsOn = store.bgGradients,
    )
    C.haptics = store.haptics
    C.badgeRating = store.badgeRating
    C.badgeCheck = store.badgeCheck
    C.badgeBookmark = store.badgeBookmark
    C.badgeHeart = store.badgeHeart
    LaunchedEffect(
        store.notifEpisodes, store.notifMovies, store.notifOnHold,
        store.notifWatchlist, store.notifAvailability,
        store.autoBackup, store.backupFreq,
    ) {
        // Alpha20: workers are not first-frame work — defer past startup.
        kotlinx.coroutines.delay(3_000)
        io.github.monkeyddavid09.trackit.data.WorkScheduler.scheduleNotifications(
            context,
            store.notifEpisodes || store.notifMovies || store.notifOnHold ||
                store.notifWatchlist || store.notifAvailability,
        )
        io.github.monkeyddavid09.trackit.data.WorkScheduler.scheduleAutoBackup(
            context, store.autoBackup, store.backupFreq,
        )
    }
    var browsing by remember { mutableStateOf(false) }
    var screen by remember {
        mutableStateOf<Screen>(
            when (store.defaultTab) {
                "home" -> Screen.Home
                "search" -> Screen.Search
                "profile" -> Screen.Profile
                else -> Screen.Library
            }
        )
    }
    val backStack = remember { mutableListOf<Screen>() }
    // Slide direction: push slides left, pop (back) slides right.
    var popping by remember { mutableStateOf(false) }

    fun navigate(next: Screen) {
        popping = false
        backStack.add(screen)
        screen = next
    }
    fun back() {
        popping = true
        screen = if (backStack.isNotEmpty()) backStack.removeAt(backStack.lastIndex)
        else Screen.Library
    }
    fun tab(next: Screen) {
        // Login gate: library/profile are never shown empty/fake when logged out.
        if (!store.loggedIn && (next == Screen.Library || next == Screen.Profile)) {
            browsing = false
            return
        }
        popping = false
        backStack.clear()
        screen = next
    }

    LaunchedEffect(Unit) { store.loadAll() }
    // Refresh tracking on resume when stale (marks made in Cinopsys).
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                store.onResumeRefresh()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(store.loggedIn) {
        if (store.loggedIn) browsing = false
    }

    if (!store.loggedIn && !browsing) {
        LoginScreen(store, onBrowse = {
            // Explicit skip goes to trending/search only.
            screen = Screen.Search
            browsing = true
        })
        return
    }

    // Bottom bar only on top-level tabs; pushed screens hide it (reference).
    val showNav = screen is Screen.Home || screen is Screen.Library ||
        screen is Screen.Search || screen is Screen.Profile || screen is Screen.Lists

    BackHandler(enabled = backStack.isNotEmpty() || !showNav) { back() }

    BoxWithConstraints(
        Modifier.fillMaxSize().background(C.Bg),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Tablet: centred max-width column so cards/history/histogram keep
        // phone-like proportions instead of stretching full width.
        Box(Modifier.widthIn(max = 840.dp).fillMaxWidth().fillMaxHeight()) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    // Alpha19: tab-to-tab instant (both screens composing
                    // during slide made taps feel dead); pushed screens
                    // slide 220ms.
                    val topLevel = setOf(Screen.Home, Screen.Library,
                        Screen.Search, Screen.Profile, Screen.Lists)
                    if (initialState in topLevel && targetState in topLevel) {
                        fadeIn(tween(90)) togetherWith fadeOut(tween(60))
                    } else if (popping) {
                        slideInHorizontally(tween(220)) { -it } togetherWith
                            slideOutHorizontally(tween(220)) { it }
                    } else {
                        slideInHorizontally(tween(220)) { it } togetherWith
                            slideOutHorizontally(tween(220)) { -it }
                    }
                },
                label = "screen",
            ) { current ->
                when (current) {
                    Screen.Home -> HomeScreen(
                        store,
                        onOpen = { navigate(Screen.Detail(it)) },
                        onSearch = { tab(Screen.Search) },
                        onSeeAll = { kind, title -> navigate(Screen.SeeAll(kind, title)) },
                    )
                    Screen.Library -> LibraryScreen(
                        store,
                        onOpen = { navigate(Screen.Detail(it)) },
                        onSearch = { tab(Screen.Search) },
                        onOpenLists = { navigate(Screen.Lists) },
                    )
                    Screen.Search -> SearchScreen(store) { navigate(Screen.Detail(it)) }
                    Screen.Profile -> ProfileScreen(
                        store,
                        onOpen = { navigate(Screen.Detail(it)) },
                        onSettings = { navigate(Screen.Settings) },
                        onStats = { navigate(Screen.Stats) },
                        onSeeAll = { kind, title -> navigate(Screen.SeeAll(kind, title)) },
                        onYearReview = { navigate(Screen.YearReview) },
                    )
                    Screen.Lists -> ListsScreen(store) { navigate(Screen.ListDetail(it)) }
                    Screen.Settings -> SettingsScreen(
                        store,
                        onBack = { back() },
                        onLogin = { browsing = false },
                    )
                    Screen.Stats -> StatsScreen(
                        store,
                        onBack = { back() },
                        onOpen = { navigate(Screen.Detail(it)) },
                        onSeeAll = { kind, title -> navigate(Screen.SeeAll(kind, title)) },
                    )
                    Screen.YearReview -> YearReviewScreen(
                        store,
                        onBack = { back() },
                        onOpen = { navigate(Screen.Detail(it)) },
                    )
                    is Screen.SeeAll -> SeeAllScreen(
                        store, current.title, current.kind,
                        onOpen = { navigate(Screen.Detail(it)) },
                        onBack = { back() },
                    )
                    is Screen.Detail -> DetailScreen(
                        store, current.item,
                        onBack = { back() },
                        onOpen = { navigate(Screen.Detail(it)) },
                        onOpenUniverse = { rail, item ->
                            navigate(Screen.Universe(rail, item.imdb, item.title))
                        },
                        onOpenComments = { navigate(Screen.Comments(it)) },
                    )
                    is Screen.Universe -> UniverseScreen(
                        store, current.rail, current.currentImdb,
                        current.currentTitle,
                        onBack = { back() },
                        onOpen = { navigate(Screen.Detail(it)) },
                    )
                    is Screen.Comments -> CommentsScreen(
                        store, current.item,
                        onBack = { back() },
                    )
                    is Screen.ListDetail -> ListDetailScreen(
                        store, current.list,
                        onOpen = { navigate(Screen.Detail(it)) },
                        onBack = { back() },
                    )
                }
            }

            if (store.loading && !store.loaded) {
                Box(
                    Modifier.fillMaxSize().background(C.Bg.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center,
                ) {
                    ColumnLoading(store.syncStatus)
                }
            }

            if (showNav) {
                BottomPill(
                    store = store,
                    current = screen,
                    onTab = { tab(it) },
                    modifier = Modifier.align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 10.dp)
                        .widthIn(max = 430.dp),
                )
            }
        }
    }
}

@Composable
private fun ColumnLoading(status: String? = null) {
    androidx.compose.foundation.layout.Column(
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        androidx.compose.material3.CircularProgressIndicator(color = C.Accent)
        Spacer(Modifier.height(16.dp))
        Text(status ?: "Loading your library...", color = C.Text, fontSize = 14.sp)
        Spacer(Modifier.height(6.dp))
        Text("First sync fetches your full Trakt library", color = C.Muted, fontSize = 12.sp)
    }
}

@Composable
fun BottomPill(
    store: Store, current: Screen, onTab: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = listOf(Screen.Home, Screen.Library, Screen.Search, Screen.Profile)
    val selected = tabs.indexOf(current).coerceAtLeast(0)
    Box(
        modifier.fillMaxWidth().height(68.dp)
            .shadow(8.dp, RoundedCornerShape(999.dp))
            .clip(RoundedCornerShape(999.dp))
            .background(C.cardGlass.copy(alpha = if (C.glass) 0.62f else 0.94f))
            .padding(horizontal = 8.dp, vertical = 8.dp)
    ) {
        // sliding selected pill
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val slot = maxWidth / 4
            val offsetX by animateDpAsState(
                targetValue = slot * selected,
                // Alpha20: bouncy spring kept pill animating ~1s per tab
                // tap; short tween settles fast, same slide feel.
                animationSpec = tween(180),
                label = "pill",
            )
            Box(
                Modifier.offset(x = offsetX).width(slot).height(52.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(C.Segment)
            )
            Row(Modifier.fillMaxSize()) {
                tabs.forEachIndexed { i, tabScreen ->
                    val haptic = androidx.compose.ui.platform.LocalHapticFeedback.current
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(999.dp))
                            .clickable {
                                if (C.haptics) {
                                    haptic.performHapticFeedback(
                                        androidx.compose.ui.hapticfeedback.HapticFeedbackType.LongPress
                                    )
                                }
                                onTab(tabScreen)
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        when (i) {
                            0 -> Icon(Icons.Outlined.Home, "Home", tint = C.Text, modifier = Modifier.size(27.dp))
                            1 -> Icon(Icons.Outlined.AccessTime, "Library", tint = C.Text, modifier = Modifier.size(28.dp))
                            2 -> Icon(Icons.Outlined.Search, "Search", tint = C.Text, modifier = Modifier.size(27.dp))
                            else -> {
                                val avatar = store.profile?.avatar
                                if (store.loggedIn && avatar != null) {
                                    CircleImage(avatar, Modifier.size(34.dp).aspectRatio(1f))
                                } else if (store.loggedIn) {
                                    Box(
                                        Modifier.size(34.dp).clip(CircleShape)
                                            .background(C.Segment),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            store.profile?.name?.firstOrNull()?.uppercase()
                                                ?: store.profile?.username?.firstOrNull()?.uppercase()
                                                ?: "?",
                                            color = C.Text, fontSize = 13.sp,
                                        )
                                    }
                                } else {
                                    // Logged out: plain person avatar, never a play button.
                                    Box(
                                        Modifier.size(34.dp).clip(CircleShape)
                                            .background(C.Segment),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Outlined.Person, "Profile",
                                            tint = C.Text, modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
