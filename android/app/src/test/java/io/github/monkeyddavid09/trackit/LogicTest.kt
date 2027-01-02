package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.deriveNextEpisode
import io.github.monkeyddavid09.trackit.data.moctalePageMatches
import io.github.monkeyddavid09.trackit.data.moctaleSlug
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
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
}
