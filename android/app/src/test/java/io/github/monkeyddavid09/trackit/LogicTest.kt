package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.deriveNextEpisode
import io.github.monkeyddavid09.trackit.data.moctalePageMatches
import io.github.monkeyddavid09.trackit.data.moctaleSlug
import io.github.monkeyddavid09.trackit.data.ImportExport
import io.github.monkeyddavid09.trackit.data.RatingsFetcher
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
import io.github.monkeyddavid09.trackit.ui.sortKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LogicTest {

    @Test
    fun nextEpisodeSkipsSpecialsAndCompleted() {
        val prog = mapOf(0 to (2 to 5), 1 to (13 to 13), 2 to (8 to 13))
        val done = (1..13).map { "1:$it" }.toSet() + (1..8).map { "2:$it" }
        assertEquals(2 to 9, deriveNextEpisode(prog, done))
    }

    @Test
    fun nextEpisodeSeasonBoundaryAndCaughtUp() {
        val prog = mapOf(2 to (13 to 13), 3 to (0 to 10))
        val done = (1..13).map { "2:$it" }.toSet()
        assertEquals(3 to 1, deriveNextEpisode(prog, done))
        val all = done + (1..10).map { "3:$it" }
        assertNull(deriveNextEpisode(prog, all))
    }

    @Test
    fun nextEpisodeSkippedAiredEpisode() {
        // Watched E1,E3 but not E2: next is E2, not E4.
        val prog = mapOf(1 to (2 to 10))
        assertEquals(1 to 2, deriveNextEpisode(prog, setOf("1:1", "1:3")))
    }

    @Test
    fun moctaleSlugRules() {
        assertEquals("drishyam-2015", moctaleSlug("Drishyam", 2015))
        assertEquals("the-chaser-2008", moctaleSlug("The Chaser", 2008))
        assertEquals("12-monkeys-2015", moctaleSlug("12 Monkeys", 2015))
        assertEquals("mummy-me-2010", moctaleSlug("Mummy & Me", 2010))
        assertEquals("gods-gift-14-days-2014", moctaleSlug("God's Gift - 14 Days", 2014))
        assertEquals("vhs85-2023", moctaleSlug("V/H/S/85", 2023))
        assertNull(moctaleSlug("No Year", null))
    }

    @Test
    fun moctaleParseRealPattern() {
        val html = """
            <html><head><title>Drishyam (2015) - Moctale</title></head><body>
            <div>Moctale Meter, 80%, 6510/8136 Votes, Perfection 80%,
            Go for it 20%, Timepass &lt;1%, Skip 0%</div></body></html>
        """.trimIndent()
        val m = parseMoctaleMeter(html, "https://www.moctale.in/content/drishyam-2015")
        assertEquals(80, m!!.perfection)
        assertEquals(20, m.goForIt)
        assertEquals(-1, m.timepass) // <1% sentinel, not fake 0
        assertEquals(0, m.skip)
        assertEquals(6510, m.votesFor)
        assertEquals(8136, m.votesTotal)
        assertEquals("Perfection", m.leadingLabel)
        assertEquals(80, m.leadingPct)
    }

    @Test
    fun moctaleParseRejectsChallengeAndNoReviews() {
        assertNull(
            parseMoctaleMeter(
                "<title>Just a moment...</title> Cloudflare",
                "https://www.moctale.in/content/drishyam-2015",
            )
        )
        assertNull(
            parseMoctaleMeter(
                "Moctale Meter, No Reviews Yet, Perfection 0%, Go for it 0%, Timepass 0%, Skip 0%",
                "https://www.moctale.in/content/x-2020",
            )
        )
    }

    @Test
    fun moctalePageMatchGuard() {
        val item = MediaItem(type = "movie", traktId = 1, title = "Drishyam", year = 2015)
        assertTrue(
            moctalePageMatches(
                "<title>Drishyam (2015) | Moctale Meter</title>", item,
            )
        )
        assertFalse(
            moctalePageMatches(
                "<title>Drishyam (2013) | Moctale Meter</title>", item,
            )
        )
        assertFalse(
            moctalePageMatches(
                "<title>Some Other Film (2015)</title>", item,
            )
        )
    }

    @Test
    fun ratingsSlugGuardRejectsPendulum() {
        // Alpha9: Streamx returned metacritic //movie/pendulum/ 33 for
        // five unrelated Indian titles. Per-source slug guard kills it.
        val aakasamlo = MediaItem(
            type = "movie", traktId = 1081315,
            title = "Aakasamlo Oka Tara", year = 2026,
        )
        assertFalse(
            RatingsFetcher.slugMatches(
                aakasamlo, "https://www.metacritic.com//movie/pendulum/",
            )
        )
        assertTrue(
            RatingsFetcher.slugMatches(
                aakasamlo, "https://www.rottentomatoes.com/m/aakasamlo_oka_tara",
            )
        )
        val drishyam = MediaItem(type = "movie", traktId = 1, title = "Drishyam", year = 2015)
        assertFalse(
            RatingsFetcher.slugMatches(
                drishyam, "https://www.metacritic.com//movie/pendulum/",
            )
        )
        assertTrue(
            RatingsFetcher.slugMatches(
                drishyam, "https://www.rottentomatoes.com/m/drishyam_2015",
            )
        )
        val chaser = MediaItem(type = "movie", traktId = 2, title = "The Chaser", year = 2008)
        assertTrue(
            RatingsFetcher.slugMatches(
                chaser, "https://www.metacritic.com/movie/the-chaser/",
            )
        )
    }

    @Test
    fun importLetterboxdCsv() {
        val csv = "Date,Name,Year,Letterboxd URI,Rating,Watched Date\n" +
            "2026-12-27,Aakasamlo Oka Tara,2026,https://boxd.it/x,4.0,2026-12-27\n" +
            "2026-01-01,\"Film, With Comma\",2020,https://boxd.it/y,3.5,2026-01-01\n"
        val (label, entries) = ImportExport.parseImport(csv, "ratings.csv")
        assertEquals("Letterboxd CSV", label)
        assertEquals(2, entries.size)
        assertEquals("Aakasamlo Oka Tara", entries[0].title)
        assertEquals(8, entries[0].rating) // 4 stars -> 8/10
        assertEquals("Film, With Comma", entries[1].title)
        assertEquals(7, entries[1].rating)
    }

    @Test
    fun importImdbCsv() {
        val csv = "Const,Your Rating,Date Rated,Title,Year,Title Type\n" +
            "tt4430212,9,2026-01-01,Drishyam,2015,movie\n" +
            "tt3148266,8,2026-01-02,12 Monkeys,2015,tvSeries\n"
        val (label, entries) = ImportExport.parseImport(csv, "ratings.csv")
        assertEquals("IMDb CSV", label)
        assertEquals("tt4430212", entries[0].imdb)
        assertEquals("show", entries[1].type)
    }

    @Test
    fun importTrackItJson() {
        val json = """{"app":"TrackIt","version":2,
            "watched_movies":[{"type":"movie","trakt":10,"title":"The Chaser","year":2008,"rating":9}],
            "watchlist_shows":[{"type":"show","trakt":11,"title":"Severance","year":2022,"rating":0}]}"""
        val (label, entries) = ImportExport.parseImport(json, "trackit-backup.json")
        assertEquals("TrackIt backup JSON", label)
        assertEquals(2, entries.size)
        assertTrue(entries[0].watched)
        assertTrue(entries[1].watchlist)
    }

    @Test
    fun sortKeyIgnoresArticles() {
        assertEquals("chaser", sortKey("The Chaser", true))
        assertEquals("the chaser", sortKey("The Chaser", false))
        assertEquals("drishyam", sortKey("Drishyam", true))
    }
}
