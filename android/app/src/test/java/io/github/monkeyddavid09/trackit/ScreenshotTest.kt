package io.github.monkeyddavid09.trackit

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import io.github.monkeyddavid09.trackit.data.Availability
import io.github.monkeyddavid09.trackit.data.BoxOffice
import io.github.monkeyddavid09.trackit.data.CalendarEntry
import io.github.monkeyddavid09.trackit.data.Franchise
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.FranchiseRail
import io.github.monkeyddavid09.trackit.data.MoneyFigure
import io.github.monkeyddavid09.trackit.data.OfferGroup
import io.github.monkeyddavid09.trackit.data.ProviderOffer
import io.github.monkeyddavid09.trackit.data.ExternalRatings
import io.github.monkeyddavid09.trackit.data.HistoryEntry
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.MoctaleMeter
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.UserProfile
import io.github.monkeyddavid09.trackit.ui.C
import io.github.monkeyddavid09.trackit.data.TraktComment
import io.github.monkeyddavid09.trackit.data.Universes
import io.github.monkeyddavid09.trackit.ui.CommentsScreen
import io.github.monkeyddavid09.trackit.ui.DetailScreen
import io.github.monkeyddavid09.trackit.ui.UniverseScreen
import io.github.monkeyddavid09.trackit.ui.EpisodeRow
import io.github.monkeyddavid09.trackit.ui.Histogram
import io.github.monkeyddavid09.trackit.data.EpisodeItem
import io.github.monkeyddavid09.trackit.ui.HomeScreen
import io.github.monkeyddavid09.trackit.ui.LibraryScreen
import io.github.monkeyddavid09.trackit.ui.LoginScreen
import io.github.monkeyddavid09.trackit.ui.ProfileScreen
import io.github.monkeyddavid09.trackit.ui.SearchScreen
import io.github.monkeyddavid09.trackit.ui.SeeAllScreen
import io.github.monkeyddavid09.trackit.ui.YearReviewScreen
import io.github.monkeyddavid09.trackit.ui.SettingsScreen
import io.github.monkeyddavid09.trackit.ui.StatsScreen
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi") // GT 7T logical width
class ScreenshotTest {
    @get:Rule val rule = createComposeRule()
    private val outDir = File(System.getenv("TRACKIT_SHOTS") ?: "/tmp/trackit-shots").apply { mkdirs() }

    private fun shot(name: String) {
        rule.waitForIdle(); Thread.sleep(400); rule.waitForIdle()
        val bmp: Bitmap = rule.onRoot().captureToImage().asAndroidBitmap()
        FileOutputStream(File(outDir, "$name.png")).use {
            bmp.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
        println("SHOT $name ${bmp.width}x${bmp.height}")
    }

    private fun show(title: String, id: Long, rating: Double = 8.5) = MediaItem(
        type = "show", traktId = id, title = title, year = 2023,
        overview = "A gripping story that unfolds episode by episode, full of twists and turns.",
        rating = rating, runtime = 45, genres = listOf("drama", "science-fiction"),
        network = "Netflix", status = "returning series", certification = "TV-MA",
        trailer = "https://youtube.com/watch?v=example", commentCount = 62, votes = 4591,
        airedEpisodes = 47, watched = true, plays = 21,
        lastWatchedAt = "2027-01-01T10:00:00.000Z",
        watchedEps = 21, totalEps = 47,
        nextSeason = 2, nextEpisode = 9, nextTitle = "Hyena",
        nextAired = "2016-06-14T01:00:00.000Z",
        seasonProgress = mapOf(1 to (13 to 13), 2 to (8 to 13), 3 to (0 to 10), 4 to (0 to 11)),
    )

    private fun movie(title: String, id: Long) = MediaItem(
        type = "movie", traktId = id, title = title, year = 2008,
        overview = "A detective races against time to catch a killer before it is too late.",
        rating = 7.8, runtime = 125, genres = listOf("crime", "thriller", "action"),
        certification = "NR", released = "2008-02-14", watched = true, plays = 1,
        lastWatchedAt = "2026-12-27T10:00:00.000Z",
    )

    @Composable
    private fun seededStore(): Store {
        val context = LocalContext.current
        return androidx.compose.runtime.remember {
            Store(context).apply {
                loggedIn = true; loaded = true; historyLoaded = true
                profile = UserProfile("dr_example", "Example", null, "2026-10-01T00:00:00.000Z", "India")
                // Full-size seed matching Rohit's real totals: 606 movies,
                // 141 shows, 6,098 episodes.
                watchedShows.addAll(listOf(show("12 Monkeys", 1), show("Black Clover", 2, 8.5), show("The Further Mis-Adventures of the Time Travellers", 3, 8.8)))
                for (i in 4..141) {
                    watchedShows.add(show("A Very Long Show Title Number $i", i.toLong(), 7.5).apply {
                        userRating = if (i % 3 == 0) 8 else 0
                        watchedEps = 40; totalEps = 40
                    })
                }
                watchedMovies.addAll(listOf(movie("The Chaser", 10), movie("Avengers: Doomsday", 11)))
                for (i in 12..615) {
                    watchedMovies.add(movie("An Extremely Long Movie Title That Wraps $i", i.toLong()).apply {
                        userRating = if (i % 2 == 0) 7 else 0
                    })
                }
                // Caught-up returning show (next ep unaired) + dropped show
                // that must NOT appear in Watching.
                watchedShows.add(show("The Apothecary Diaries", 700).apply {
                    watchedEps = 60; totalEps = 60; plays = 60
                    nextSeason = 3; nextEpisode = 1; nextTitle = "Episode 61"
                    nextAired = "2027-04-02T14:40:00.000Z"
                    lastWatchedAt = "2026-12-31T10:00:00.000Z"
                })
                val dropped = show("Bhay: The Gaurav Tiwari Story", 701).apply {
                    watchedEps = 1; totalEps = 8; plays = 1
                    nextSeason = 1; nextEpisode = 2; nextTitle = "Episode 2"
                }
                watchedShows.add(dropped); droppedShows.add(dropped)
                // Alpha6: dropped Ozark must not appear in Home Up Next;
                // caught-up Harry Potter must not appear in Watching.
                val ozark = show("Ozark", 702).apply {
                    watchedEps = 1; totalEps = 44; plays = 1
                    nextSeason = 1; nextEpisode = 2; nextTitle = "Blue Cat"
                    lastWatchedAt = "2026-12-30T10:00:00.000Z"
                }
                watchedShows.add(ozark); droppedShows.add(ozark)
                watchedShows.add(show("Harry Potter", 703).apply {
                    watchedEps = 2; totalEps = 2; plays = 2
                    nextSeason = 1; nextEpisode = 3; nextTitle = "Episode 3"
                    nextAired = "2027-01-03T05:00:00.000Z"
                    lastWatchedAt = "2026-12-31T12:00:00.000Z"
                })
                droppedKeys = setOf(dropped.key, ozark.key)
                watchlistMovies.add(movie("The Chaser", 10).apply { watched = false })
                favoriteShows.add(show("Black Clover", 2))
                trendingShows.addAll(watchedShows.take(10))
                trendingMovies.addAll(watchedMovies.take(10))
                trendingShows.forEach { it.watchers = 8800 }
                trendingMovies.forEach { it.watchers = 3900 }
                val today = LocalDate.now()
                calendarShows.add(
                    CalendarEntry(
                        today.plusDays(1).toString(), "show", show("Black Clover", 2),
                        season = 2, episode = 14, episodeTitle = "Episode 14",
                        firstAired = today.plusDays(1).toString() + "T10:00:00.000Z",
                    )
                )
                calendarShows.add(CalendarEntry(
                    today.plusDays(2).toString(), "show", show("Harry Potter", 5),
                    season = 1, episode = 3, episodeTitle = "TBA",
                    firstAired = today.plusDays(2).toString() + "T05:00:00.000Z"))
                calendarShows.add(CalendarEntry(
                    today.plusDays(7).toString(), "show", show("The Pitt", 6),
                    season = 3, episode = 1, episodeTitle = "6:00 A.M.",
                    firstAired = today.plusDays(7).toString() + "T02:00:00.000Z"))
                calendarShows.add(CalendarEntry(
                    today.minusDays(3).toString(), "show", show("12 Monkeys", 1),
                    season = 2, episode = 8, episodeTitle = "Lullaby",
                    firstAired = today.minusDays(3).toString() + "T10:00:00.000Z"))
                for (i in 0 until 6098) {
                    history.add(
                        HistoryEntry(
                            watchedAt = today.minusDays((i % 700).toLong()).toString() + "T12:00:00.000Z",
                            type = "episode",
                            traktId = (i % 141 + 1).toLong(), title = "12 Monkeys",
                            year = 2015, season = 2, episode = i % 13 + 1,
                            runtime = 43, genres = listOf("drama"),
                        )
                    )
                }
                for (i in 0 until 606) {
                    history.add(
                        HistoryEntry(
                            watchedAt = today.minusDays((i % 700).toLong()).toString() + "T18:00:00.000Z",
                            type = "movie",
                            traktId = (i + 10).toLong(), title = "The Chaser",
                            year = 2008, runtime = 125, genres = listOf("crime", "thriller"),
                        )
                    )
                }
                history.sortByDescending { it.watchedAt }
            }
        }
    }

    @Test
    fun capture_library() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    LibraryScreen(store, onOpen = {}, onSearch = {}, onOpenLists = {})
                }
            }
        }
        shot("01-library-watching")
    }

    @Test
    fun capture_search() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    SearchScreen(store) {}
                }
            }
        }
        shot("02-search")
    }

    @Test
    fun capture_profile() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    ProfileScreen(store, onOpen = {}, onSettings = {}, onStats = {})
                }
            }
        }
        shot("03-profile")
    }

    @Test
    fun capture_stats() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    StatsScreen(store, onBack = {}, onOpen = {})
                }
            }
        }
        shot("04-stats")
    }

    @Test
    fun capture_showDetail() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DetailScreen(store, show("12 Monkeys", 1), onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 7.7, metacritic = 57, rtAverage = 7.3, tvmaze = 7.7))
                }
            }
        }
        shot("05-show-detail")
    }

    @Test
    fun capture_movieDetail() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DetailScreen(store, movie("The Chaser", 10), onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 7.8, metacritic = 64, rtAverage = 6.6),
                        seededMoctale = MoctaleMeter(72, 24, 3, 1, 288, 400,
                            "https://www.moctale.in/content/the-chaser-2008"))
                }
            }
        }
        shot("06-movie-detail")
    }

    @Test
    fun capture_settings() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    SettingsScreen(store, onBack = {}, onLogin = {})
                }
            }
        }
        shot("07-settings")
    }

    @Test
    fun capture_login() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                LoginScreen(store, onBrowse = {})
            }
        }
        shot("08-login")
    }

    @Test
    fun capture_libraryMovies() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    LibraryScreen(store, onOpen = {}, onSearch = {}, onOpenLists = {}, initialTop = 0)
                }
            }
        }
        shot("09-library-movies")
    }

    @Test
    fun capture_detailLower() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DetailScreen(store, show("12 Monkeys", 1), onBack = {}, onOpen = {})
                }
            }
        }
        rule.waitForIdle()
        repeat(4) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.25f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("10-detail-videos-images")
    }

    @Test
    fun capture_loggedOut() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val context = LocalContext.current
                val store = androidx.compose.runtime.remember {
                    Store(context).apply { loggedIn = false; profile = null }
                }
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    LoginScreen(store, onBrowse = {})
                    BottomPill(
                        store = store, current = Screen.Search, onTab = {},
                        modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
        shot("11-logged-out-login")
    }

    @Test
    fun capture_seeAll() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    SeeAllScreen(store, "Watched", "watched", onOpen = {}, onBack = {})
                }
            }
        }
        shot("12-see-all-watched")
    }

    @Test
    fun capture_calendar() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    LibraryScreen(store, onOpen = {}, onSearch = {}, onOpenLists = {}, initialShowTab = 3)
                }
            }
        }
        shot("14-calendar-upcoming")
    }

    @Test
    fun capture_episodes() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                val showItem = show("The Apothecary Diaries", 7)
                androidx.compose.foundation.layout.Column(
                    Modifier.fillMaxSize().background(Color.Black).padding(16.dp)
                ) {
                    EpisodeRow(store, showItem, EpisodeItem(1, 1, "Maomao", rating = 8.1,
                        firstAired = "2023-10-22T14:40:00.000Z", runtime = 23, watched = true)) {}
                    EpisodeRow(store, showItem, EpisodeItem(1, 2, "Chilly Apothecary",
                        rating = 8.1, firstAired = "2023-10-22T14:40:00.000Z", runtime = 23,
                        watched = true)) {}
                    EpisodeRow(store, showItem, EpisodeItem(1, 61, "Episode 61",
                        rating = 0.0, firstAired = "2027-04-02T14:40:00.000Z", runtime = 23,
                        watched = false)) {}
                }
            }
        }
        shot("15-episode-marking")
    }

    @Test
    fun capture_statsHistogram() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    StatsScreen(store, onBack = {}, onOpen = {})
                }
            }
        }
        rule.waitForIdle()
        repeat(6) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.2f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(200)
        }
        shot("16-stats-lower")
    }

    @Test
    fun capture_histogram() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                Box(Modifier.fillMaxSize().background(Color.Black).padding(16.dp)) {
                    Histogram(
                        listOf(2, 2, 4, 2, 10, 39, 95, 95, 41, 13),
                        (1..10).map { "$it" },
                    )
                }
            }
        }
        shot("17-histogram")
    }

    @Test
    fun capture_history() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    SeeAllScreen(store, "Watch History", "history", onOpen = {}, onBack = {})
                }
            }
        }
        shot("18-watch-history")
    }

    @Test
    fun capture_homeUpNext() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    HomeScreen(store, onOpen = {}, onSearch = {})
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.55f, durationMillis = 300)
        }
        shot("19-home-upnext")
    }

    @Test
    fun capture_statsMonthly() { statsPeriodShot(1, "20-stats-monthly") }

    @Test
    fun capture_statsYearly() { statsPeriodShot(2, "21-stats-yearly") }

    @Test
    fun capture_statsWeekly() { statsPeriodShot(3, "22-stats-weekly") }

    private fun statsPeriodShot(period: Int, name: String) {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    StatsScreen(store, onBack = {}, onOpen = {}, initialPeriod = period)
                }
            }
        }
        shot(name)
    }

    @Test
    fun capture_yearReview() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    YearReviewScreen(store, onBack = {}, onOpen = {})
                }
            }
        }
        shot("13-year-review")
    }

    @Test
    fun capture_moctaleBreakdown() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DetailScreen(store, movie("Drishyam", 20).apply { }, onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 8.2),
                        seededMoctale = MoctaleMeter(80, 20, -1, 0, 6510, 8136,
                            "https://www.moctale.in/content/drishyam-2015"))
                }
            }
        }
        rule.waitForIdle()
        repeat(2) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.3f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("25-moctale-breakdown")
    }

    @Test
    fun capture_animeDetail() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black)) {
                    DetailScreen(store, show("One Piece", 30), onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 9.0, anilist = 88, tvmaze = 8.9))
                }
            }
        }
        shot("26-anime-detail-ratings")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi") // Pad 5 portrait
    fun capture_tabletProfile() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(
                        Modifier.widthIn(max = 840.dp).fillMaxSize()
                    ) {
                        ProfileScreen(store, onOpen = {}, onSettings = {}, onStats = {})
                        BottomPill(
                            store = store, current = Screen.Profile, onTab = {},
                            modifier = Modifier.align(androidx.compose.ui.Alignment.BottomCenter)
                                .padding(horizontal = 18.dp, vertical = 10.dp)
                                .widthIn(max = 430.dp),
                        )
                    }
                }
            }
        }
        shot("23-tablet-profile")
    }

    @Test
    @Config(qualifiers = "w1280dp-h800dp-xhdpi") // Pad 5 landscape
    fun capture_tabletStats() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(Color.Black),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        StatsScreen(store, onBack = {}, onOpen = {})
                    }
                }
            }
        }
        shot("24-tablet-stats")
    }

    @Test
    fun capture_settingsRoot() { settingsShot(null, "27-settings") }

    @Test
    fun capture_settingsSync() { settingsShot("sync", "28-settings-sync") }

    @Test
    fun capture_settingsAppearance() { settingsShot("appearance", "29-settings-appearance") }

    @Test
    fun capture_settingsCustom() { settingsShot("custom", "30-settings-custom") }

    @Test
    fun capture_settingsImport() { settingsShot("import", "31-settings-import") }

    @Test
    fun capture_settingsNotifications() { settingsShot("notifications", "32-settings-notifications") }

    private fun settingsShot(page: String?, name: String) {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    SettingsScreen(store, onBack = {}, onLogin = {}, initialPage = page)
                }
            }
        }
        shot(name)
    }

    @Test
    fun capture_indianDetailMeter() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    // Aakasamlo: IMDb not yet in Cinemeta, bogus M33 gone,
                    // Moctale meter section (not pill) below ratings.
                    DetailScreen(
                        store,
                        movie("Aakasamlo Oka Tara", 40).apply {
                            userRating = 8
                        },
                        onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(),
                        seededMoctale = MoctaleMeter(
                            62, 30, 6, 2, 1240, 2000,
                            "https://www.moctale.in/content/aakasamlo-oka-tara-2026",
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.58f, durationMillis = 300)
        }
        shot("33-indian-detail-meter")
    }

    @Test
    fun capture_lightThemeProfile() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            C.apply("Light", systemDark = false,
                accent = androidx.compose.ui.graphics.Color(0xFF3D5AFE),
                seasonal = "Off", glassOn = false, gradientsOn = true)
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    ProfileScreen(store, onOpen = {}, onSettings = {}, onStats = {})
                }
            }
        }
        shot("34-light-profile")
        C.apply("Dark", systemDark = true,
            accent = androidx.compose.ui.graphics.Color(0xFFA8C7FA),
            seasonal = "Off", glassOn = false, gradientsOn = true)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi") // Pad 5 portrait
    fun capture_tabletSettings() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        SettingsScreen(store, onBack = {}, onLogin = {}, initialPage = "appearance")
                    }
                }
            }
        }
        shot("35-tablet-settings")
    }

    // ---- alpha10 screenshots ----

    @Test
    fun capture_aakasamloDetailAlpha10() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    // Aakasamlo: Trakt + Letterboxd 3.47/5 + RT audience
                    // 96% + You; IMDb/Metacritic/RT-critics genuinely
                    // absent upstream, pills hidden. Moctale section below.
                    DetailScreen(
                        store,
                        movie("Aakasamlo Oka Tara", 40).apply {
                            userRating = 8
                        }.copy(year = 2026, rating = 8.4, released = "2026-12-27"),
                        onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(
                            letterboxd = 3.47,
                            letterboxdUrl = "https://letterboxd.com/film/aakasamlo-oka-tara/",
                            rtAudience = 96,
                            rtUrl = "https://www.rottentomatoes.com/m/aakasamlo_oka_tara",
                        ),
                        seededMoctale = MoctaleMeter(
                            62, 30, 6, 2, 1240, 2000,
                            "https://www.moctale.in/content/aakasamlo-oka-tara-2026",
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.58f, durationMillis = 300)
        }
        shot("36-aakasamlo-detail-alpha10")
    }

    @Test
    fun capture_settingsAppearanceNoIcon() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    SettingsScreen(store, onBack = {}, onLogin = {}, initialPage = "appearance")
                }
            }
        }
        shot("37-settings-appearance-no-icon")
    }

    @Test
    fun capture_amoledSeededLaunch() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        // Rohit's broken alpha9 prefs, seeded BEFORE Store creation:
        // AMOLED + Liquid Glass + snapshot string on the toggle key +
        // Pink icon. Alpha10 must open with AMOLED applied.
        val app = org.robolectric.RuntimeEnvironment.getApplication()
        app.getSharedPreferences("trackit_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear()
            .putString("theme", "AMOLED")
            .putBoolean("liquid_glass", true)
            .putString("notif_watchlist", "A|B")
            .putString("app_icon", "Pink")
            .commit()
        rule.setContent {
            val store = seededStore()
            org.junit.Assert.assertEquals("AMOLED", store.themeName)
            org.junit.Assert.assertTrue(store.liquidGlass)
            C.apply(
                theme = store.themeName, systemDark = true,
                accent = store.accentColor(), seasonal = store.seasonalTheme,
                glassOn = store.liquidGlass, gradientsOn = store.bgGradients,
            )
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    LibraryScreen(store, onOpen = {}, onSearch = {}, onOpenLists = {})
                }
            }
        }
        shot("38-amoled-seeded-launch")
        // Restore neutral prefs/palette for other screenshot tests.
        app.getSharedPreferences("trackit_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        C.apply("Dark", systemDark = true,
            accent = androidx.compose.ui.graphics.Color(0xFFA8C7FA),
            seasonal = "Off", glassOn = false, gradientsOn = true)
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi") // Pad 5 portrait
    fun capture_tabletAakasamloDetail() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        DetailScreen(
                            store,
                            movie("Aakasamlo Oka Tara", 40).apply {
                                userRating = 8
                            }.copy(year = 2026, rating = 8.4, released = "2026-12-27"),
                            onBack = {}, onOpen = {},
                            seededRatings = ExternalRatings(
                                letterboxd = 3.47, rtAudience = 96,
                            ),
                            seededMoctale = MoctaleMeter(
                                62, 30, 6, 2, 1240, 2000,
                                "https://www.moctale.in/content/aakasamlo-oka-tara-2026",
                            ),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        rule.onRoot().performTouchInput {
            swipeUp(startY = height * 0.85f, endY = height * 0.62f, durationMillis = 300)
        }
        shot("39-tablet-aakasamlo-detail")
    }

    // ---- alpha11 screenshots ----

    @Composable
    private fun emptyStore(): Store {
        val context = LocalContext.current
        return androidx.compose.runtime.remember {
            context.getSharedPreferences("trackit_prefs", android.content.Context.MODE_PRIVATE)
                .edit().clear().commit()
            Store(context).apply {
                loggedIn = true; loaded = true; historyLoaded = true
                profile = UserProfile("", "", null, null, null)
                lastEpisodes = 0; lastShowMinutes = 0; lastMovieMinutes = 0
                lastHistoryCount = 0
            }
        }
    }

    private fun seededIndianAvailability() = Availability(
        groups = listOf(
            OfferGroup("Free", listOf(
                ProviderOffer("JioHotstar", monetization = "ADS", quality = "HD"),
            )),
            OfferGroup("Stream", listOf(
                ProviderOffer("Amazon Prime Video", monetization = "FLATRATE", quality = "HD"),
                ProviderOffer("Netflix", monetization = "FLATRATE", quality = "4K"),
            )),
            OfferGroup("Rent", listOf(
                ProviderOffer("Apple TV", price = "₹129", quality = "HD", monetization = "RENT"),
            )),
            OfferGroup("Buy", listOf(
                ProviderOffer("Apple TV", price = "₹149", quality = "SD", monetization = "BUY"),
                ProviderOffer("Apple TV", price = "₹199", quality = "HD", monetization = "BUY"),
            )),
            OfferGroup("In cinemas", listOf(
                ProviderOffer("TicketNew", monetization = "CINEMA"),
                ProviderOffer("District", monetization = "CINEMA"),
            )),
        ),
        source = "JustWatch", country = "IN",
    )

    private fun seededIndianBoxOffice() = BoxOffice(
        budget = MoneyFigure("₹60 cr", "INR", 60e7),
        gross = MoneyFigure("₹80.45 cr", "INR", 80.45e7),
        indiaNet = MoneyFigure("₹52.83 cr", "INR", 52.83e7),
        grossSource = "Sacnilk", budgetSource = "Wikipedia",
    )

    private fun seededFranchise() = Franchise(
        rails = listOf(
            FranchiseRail("Avengers", listOf(
                FranchiseMember("Q1", "The Avengers", 2012, "tt0848228", 1),
                FranchiseMember("Q2", "Avengers: Age of Ultron", 2015, "tt2395427", 2),
                FranchiseMember("Q3", "Avengers: Infinity War", 2018, "tt4154756", 3),
                FranchiseMember("Q4", "Avengers: Endgame", 2019, "tt4154796", 4),
            )),
            FranchiseRail("Marvel Cinematic Universe", listOf(
                FranchiseMember("Q5", "Iron Man", 2008, "tt0371746", 1),
                FranchiseMember("Q1", "The Avengers", 2012, "tt0848228", 6),
                FranchiseMember("Q4", "Avengers: Endgame", 2019, "tt4154796", 22),
            )),
        )
    )

    @Test
    fun capture_indianDetailAlpha11() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store,
                        movie("Aakasamlo Oka Tara", 40).apply { userRating = 8 }
                            .copy(year = 2026, rating = 8.4, released = "2026-12-27"),
                        onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(letterboxd = 3.47, rtAudience = 96),
                        seededMoctale = MoctaleMeter(
                            62, 30, 6, 2, 1240, 2000,
                            "https://www.moctale.in/content/aakasamlo-oka-tara-2026",
                        ),
                        seededAvailability = seededIndianAvailability(),
                        seededBoxOffice = seededIndianBoxOffice(),
                    )
                }
            }
        }
        rule.waitForIdle()
        repeat(3) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.3f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("40-indian-availability-boxoffice")
    }

    @Test
    fun capture_franchiseDetailAlpha11() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store,
                        movie("Avengers: Endgame", 50)
                            .copy(year = 2019, rating = 8.2, released = "2019-04-26",
                                imdb = "tt4154796"),
                        onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 8.4, metacritic = 78, rtScore = 94),
                        seededMoctale = MoctaleMeter(
                            70, 25, 4, 1, 7000, 10000,
                            "https://www.moctale.in/content/avengers-endgame-2019",
                        ),
                        seededAvailability = Availability(
                            groups = listOf(OfferGroup("Stream", listOf(
                                ProviderOffer("JioHotstar", monetization = "FLATRATE", quality = "4K"),
                                ProviderOffer("Vi Movies & TV", monetization = "FLATRATE", quality = "HD"),
                            ))),
                            source = "JustWatch", country = "IN",
                        ),
                        seededBoxOffice = BoxOffice(
                            budget = MoneyFigure("$356–400M", "USD", 400e6),
                            gross = MoneyFigure("$2.94B", "USD", 2.943e9),
                            grossSource = "Wikipedia", budgetSource = "Wikipedia",
                        ),
                        seededFranchise = seededFranchise(),
                    )
                }
            }
        }
        rule.waitForIdle()
        repeat(6) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.25f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("41-franchise-endgame")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture_tabletIndianDetailAlpha11() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        DetailScreen(
                            store,
                            movie("Drishyam", 60).copy(
                                year = 2015, rating = 8.2, released = "2015-07-31",
                            ),
                            onBack = {}, onOpen = {},
                            seededRatings = ExternalRatings(imdb = 8.2),
                            seededMoctale = MoctaleMeter(
                                80, 20, -1, 0, 6510, 8136,
                                "https://www.moctale.in/content/drishyam-2015",
                            ),
                            seededAvailability = seededIndianAvailability(),
                            seededBoxOffice = BoxOffice(
                                budget = MoneyFigure("₹35 cr", "INR", 35e7),
                                gross = MoneyFigure("₹135.92 cr", "INR", 135.92e7),
                                grossSource = "Wikipedia", budgetSource = "Wikipedia",
                            ),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        repeat(2) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.35f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("42-tablet-indian-availability-boxoffice")
    }

    // ---- circle-ready fresh install / empty states ----

    @Test
    fun capture_freshLogin() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val context = LocalContext.current
                val store = androidx.compose.runtime.remember {
                    context.getSharedPreferences(
                        "trackit_prefs", android.content.Context.MODE_PRIVATE,
                    ).edit().clear().commit()
                    Store(context).apply { loggedIn = false; profile = null }
                }
                LoginScreen(store, onBrowse = {})
            }
        }
        shot("43-fresh-login")
    }

    @Test
    fun capture_emptyLibrary() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    LibraryScreen(store, onOpen = {}, onSearch = {}, onOpenLists = {})
                }
            }
        }
        shot("44-empty-library-watching")
    }

    @Test
    fun capture_emptyHome() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    HomeScreen(store, onOpen = {}, onSearch = {})
                }
            }
        }
        shot("45-empty-home")
    }

    @Test
    fun capture_emptyProfile() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    ProfileScreen(store, onOpen = {}, onSettings = {}, onStats = {})
                }
            }
        }
        shot("46-empty-profile")
    }

    @Test
    fun capture_emptyStats() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    StatsScreen(store, onBack = {}, onOpen = {})
                }
            }
        }
        shot("47-empty-stats")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture_tabletEmptyProfile() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        ProfileScreen(store, onOpen = {}, onSettings = {}, onStats = {})
                    }
                }
            }
        }
        shot("48-tablet-empty-profile")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture_tabletEmptyStats() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = emptyStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        StatsScreen(store, onBack = {}, onOpen = {})
                    }
                }
            }
        }
        shot("49-tablet-empty-stats")
    }

    // ---- alpha12 crash regression: the two named crashing movies ----

    @Test
    fun capture_satlujDetailAlpha12() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store,
                        movie("Satluj", 70).copy(
                            year = 2026, rating = 8.8, imdb = "tt28089784",
                            released = "2026-07-03",
                        ),
                        onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 8.8),
                        // Live alpha12 check: JustWatch IN has no offers yet.
                        seededAvailability = Availability(country = "IN"),
                        seededBoxOffice = BoxOffice(
                            budget = MoneyFigure("$4.5M", "USD", 4.5e6),
                            budgetSource = "Wikipedia",
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        repeat(3) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.3f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("50-satluj-detail-alpha12")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture_tabletChaserDetailAlpha12() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        DetailScreen(
                            store,
                            movie("The Chaser", 71).copy(imdb = "tt1190539"),
                            onBack = {}, onOpen = {},
                            seededRatings = ExternalRatings(
                                imdb = 7.8, metacritic = 64, rtScore = 82,
                            ),
                            seededAvailability = Availability(
                                groups = listOf(OfferGroup("Stream", listOf(
                                    ProviderOffer("Amazon Prime Video",
                                        monetization = "FLATRATE", quality = "HD"),
                                    ProviderOffer("Amazon Prime Video with Ads",
                                        monetization = "FLATRATE", quality = "HD"),
                                ))),
                                source = "JustWatch", country = "IN",
                            ),
                            seededBoxOffice = BoxOffice(
                                budget = MoneyFigure("$2.6M", "USD", 2.6e6),
                                gross = MoneyFigure("$35.8M", "USD", 35.8e6),
                                grossSource = "Wikipedia", budgetSource = "Wikidata",
                            ),
                        )
                    }
                }
            }
        }
        rule.waitForIdle()
        repeat(3) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.3f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("51-tablet-chaser-detail-alpha12")
    }
    // ---- alpha13: universe explorer + live comments ----

    @Test
    fun capture_mcuUniverseExplorer() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val rail = Universes.curatedFor(
                    movie("Avengers: Doomsday", 90).copy(year = 2026, imdb = "tt21357150"),
                )!!
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    UniverseScreen(
                        store, rail, "tt21357150", "Avengers: Doomsday",
                        onBack = {}, onOpen = {},
                    )
                }
            }
        }
        shot("52-mcu-universe-explorer")
    }

    @Test
    fun capture_doomsdayDetailUniverse() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val item = movie("Avengers: Doomsday", 90)
                    .copy(year = 2026, rating = 8.0, imdb = "tt21357150",
                        released = "2026-12-18", commentCount = 0)
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store, item, onBack = {}, onOpen = {},
                        seededRatings = ExternalRatings(imdb = 8.1),
                        seededFranchise = Franchise(
                            listOf(Universes.curatedFor(item)!!),
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        repeat(7) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.25f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("53-doomsday-detail-universe")
    }

    @Test
    fun capture_theBatmanUniverseOnly() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val rail = Universes.curatedFor(
                    movie("The Batman", 91).copy(year = 2022, imdb = "tt1877830"),
                )!!
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    UniverseScreen(
                        store, rail, "tt1877830", "The Batman",
                        onBack = {}, onOpen = {},
                    )
                }
            }
        }
        shot("54-the-batman-universe-only")
    }

    @Test
    fun capture_liveComments() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    CommentsScreen(
                        store,
                        movie("Avengers: Doomsday", 90)
                            .copy(year = 2026, commentCount = 128),
                        onBack = {},
                        seeded = listOf(
                            TraktComment(
                                id = 1, comment = "That ending changed everything. " +
                                    "Best Avengers film since Endgame, easily.",
                                spoiler = true, likes = 342, replies = 18,
                                userRating = 9, username = "cinephile99",
                                name = "Cinephile", vip = true,
                                createdAt = "2026-12-19T10:00:00.000Z",
                            ),
                            TraktComment(
                                id = 2, comment = "Doom is terrifying. The whole " +
                                    "theatre went silent in the last act.",
                                likes = 128, replies = 4, userRating = 10,
                                username = "marvelfan", name = "Marvel Fan",
                                createdAt = "2026-12-20T10:00:00.000Z",
                            ),
                            TraktComment(
                                id = 3, comment = "Worth every rupee. Watch it " +
                                    "on the biggest screen you can find.",
                                likes = 56, replies = 0, userRating = 8,
                                username = "dr_example", name = "Example",
                                createdAt = "2026-12-21T10:00:00.000Z",
                            ),
                        ),
                        seededTotal = 128,
                    )
                }
            }
        }
        shot("55-live-comments")
    }

    @Test
    fun capture_zeroCommentsComposer() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    CommentsScreen(
                        store,
                        movie("An Obscure Film", 92).copy(year = 2026, commentCount = 0),
                        onBack = {}, seeded = emptyList(), seededTotal = 0,
                    )
                }
            }
        }
        shot("56-zero-comments-composer")
    }

    @Test
    @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun capture_tabletMcuUniverse() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val rail = Universes.curatedFor(
                    movie("Avengers: Endgame", 93).copy(year = 2019, imdb = "tt4154796"),
                )!!
                Box(Modifier.fillMaxSize().background(C.Bg),
                    contentAlignment = androidx.compose.ui.Alignment.TopCenter) {
                    Box(Modifier.widthIn(max = 840.dp).fillMaxSize()) {
                        UniverseScreen(
                            store, rail, "tt4154796", "Avengers: Endgame",
                            onBack = {}, onOpen = {},
                        )
                    }
                }
            }
        }
        shot("57-tablet-mcu-universe")
    }
    @Test
    fun capture_fillerBadgesDetail() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val item = show("Black Clover", 94).copy(
                    year = 2017, genres = listOf("Animation", "Action"),
                )
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store, item, onBack = {}, onOpen = {},
                        seededSeasons = listOf(
                            io.github.monkeyddavid09.trackit.data.SeasonItem(
                                number = 1, title = "Season 1", episodeCount = 40,
                                airedEpisodes = 40,
                                episodes = (1..40).map { ep ->
                                    io.github.monkeyddavid09.trackit.data.EpisodeItem(
                                        season = 1, number = ep,
                                        title = "Episode $ep", watched = ep <= 16,
                                    )
                                },
                            ),
                        ),
                        seededFiller = io.github.monkeyddavid09.trackit.data.FillerInfo(
                            (1..40).associateWith { ep ->
                                when (ep) {
                                    17, 26, 29 -> io.github.monkeyddavid09.trackit.data.FillerType.FILLER
                                    2, 8, 9 -> io.github.monkeyddavid09.trackit.data.FillerType.MIXED
                                    34 -> io.github.monkeyddavid09.trackit.data.FillerType.RECAP
                                    else -> io.github.monkeyddavid09.trackit.data.FillerType.CANON
                                }
                            },
                        ),
                    )
                }
            }
        }
        rule.waitForIdle()
        repeat(6) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.25f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("58-filler-badges-detail")
    }

    @Test
    fun capture_syncSettingsTraktOnly() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    SettingsScreen(store, onBack = {}, onLogin = {}, initialPage = "sync")
                }
            }
        }
        rule.waitForIdle()
        repeat(1) {
            rule.onRoot().performTouchInput {
                swipeUp(startY = height * 0.85f, endY = height * 0.3f, durationMillis = 300)
            }
            rule.waitForIdle(); Thread.sleep(250)
        }
        shot("59-settings-sync-trakt-only")
    }

    @Test
    fun capture_narutoFillerDetailAlpha14() {
        org.junit.Assume.assumeTrue(System.getenv("TRACKIT_SHOTS") != null)
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = C.Bg, surface = C.Card)) {
                val store = seededStore()
                val item = show("Naruto", 95).copy(
                    year = 2002, genres = listOf("Animation", "Action"),
                    airedEpisodes = 220, totalEps = 220, watchedEps = 135,
                ).apply { nextSeason = 1; nextEpisode = 136 }
                Box(Modifier.fillMaxSize().background(C.Bg)) {
                    DetailScreen(
                        store, item, onBack = {}, onOpen = {},
                        seededFiller = io.github.monkeyddavid09.trackit.data
                            .bundledFiller("naruto"),
                        seededBoxOffice = null,
                    )
                }
            }
        }
        rule.waitForIdle()
        shot("60-naruto-filler-detail")
    }
}
