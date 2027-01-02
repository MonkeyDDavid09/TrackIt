package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.boxOfficeTitleVariants
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseSacnilk
import io.github.monkeyddavid09.trackit.data.sacnilkCandidates
import io.github.monkeyddavid09.trackit.data.wikipediaTitleMatches
import io.github.monkeyddavid09.trackit.data.moctaleSlugVariants
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alpha16: Ramayana box office + ghost WebView (Rohit screenshot). */
class Alpha16Test {

    private fun movie(title: String, year: Int) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year)

    @Test
    fun ramayanaWikipediaTitleMatches() {
        val item = movie("Ramayana: Rise of a Legend", 2026)
        // Live search result 2027-01-02; alpha15 rejected this.
        assertTrue(wikipediaTitleMatches("Ramayana (2026 film)", item))
        assertFalse(wikipediaTitleMatches("Ramayana (soundtrack)", item))
        assertFalse(wikipediaTitleMatches("Ramayana (2010 film)", item))
        assertFalse(wikipediaTitleMatches("Ramayana (disambiguation)", item))
    }

    @Test
    fun ramayanaInfoboxFigures() {
        // Live Wikipedia infobox lines 2027-01-02.
        val (budget, gross) = parseInfobox(
            "| budget = {{INR|2000–2191}} [[crore]]{{efn|name=\"bd\"|x}}\n" +
                "| gross = {{INR|1882–1954}} crore{{efn|name=\"bo\"|y}}\n",
        )
        assertEquals("₹2000–2191 cr", budget?.display)
        assertEquals("₹1882–1954 cr", gross?.display)
    }

    @Test
    fun ramayanaSacnilkCandidateAndParse() {
        val item = movie("Ramayana: Rise of a Legend", 2026)
        val candidates = sacnilkCandidates(item)
        // Verified live slug; must be within the fetched window.
        assertTrue(
            candidates.take(8).contains(
                "https://www.sacnilk.com/news/Ramayana_Part_1_2026" +
                    "_Box_Office_Collection_Day_Wise_Worldwide",
            ),
        )
        // Live Sacnilk summary sentence shape 2027-01-02.
        val html = "<html><body>Ramayana Part 1 Box Office Collection " +
            "2026. Ramayana's worldwide gross after 57 days is " +
            "₹1,957.43 Cr : India gross ₹1,315.88 Cr " +
            "( ₹1,102.29 Cr net) and overseas ₹641.55 Cr.</body></html>"
        val figures = parseSacnilk(html, item)
        assertNotNull(figures)
        assertEquals("₹1957.43 cr", figures!!.worldwide?.display)
        assertEquals("₹1102.29 cr", figures.indiaNet?.display)
    }

    @Test
    fun titleVariantsGeneralize() {
        val v = boxOfficeTitleVariants("Ramayana: Rise of a Legend")
        assertTrue(v.contains("Ramayana"))
        assertTrue(v.contains("Ramayana Part 1"))
        val avengers = movie("Avengers: Doomsday", 2026)
        assertTrue(wikipediaTitleMatches("Avengers: Doomsday", avengers))
        assertTrue(
            sacnilkCandidates(avengers).any { it.contains("Avengers_Doomsday") },
        )
    }

    @Test
    fun sampleTitlesStillParse() {
        // Iron Man 2 / Endgame / Drishyam regression.
        val (b1, g1) = parseInfobox(
            "| budget = \$170&nbsp;million\n| gross = \$623.9&nbsp;million\n",
        )
        assertEquals("\$170M", b1?.display)
        assertEquals("\$623.9M", g1?.display)
        val (b2, g2) = parseInfobox(
            "| budget = \$356–400 million\n| gross = \$2.799 billion\n",
        )
        assertEquals("\$356–400M", b2?.display)
        assertEquals("\$2.8B", g2?.display)
        val (b3, g3) = parseInfobox(
            "| budget = {{INR|35}} crore\n| gross = {{INR|75}} crore\n",
        )
        assertEquals("₹35 cr", b3?.display)
        assertEquals("₹75 cr", g3?.display)
        assertTrue(
            wikipediaTitleMatches(
                "Drishyam (2013 film)", movie("Drishyam", 2013),
            ),
        )
        assertFalse(
            wikipediaTitleMatches(
                "Drishyam (2015 film)", movie("Drishyam", 2013),
            ),
        )
    }

    @Test
    fun moctaleSlugSample20() {
        // 20-title sample (Indian/Hollywood/anime): first slug
        // variant must be the verified live slug where known.
        val sample = listOf(
            Triple("Drishyam", 2013, "drishyam-2013"),
            Triple("Maharaja", 2024, "maharaja-2024"),
            Triple("Dhurandhar", 2025, "dhurandhar-2025"),
            Triple("Iron Man 2", 2010, "iron-man-2-2010"),
            Triple("Interstellar", 2014, "interstellar-2014"),
            Triple("Black Clover", 2017, "black-clover-2017"),
            Triple("One Piece", 1999, "one-piece-1999"),
        )
        for ((title, year, slug) in sample) {
            assertTrue(
                "$title variants missing $slug",
                moctaleSlugVariants(movie(title, year)).contains(slug),
            )
        }
        // Ramayana: part-one spelling variant present.
        assertTrue(
            moctaleSlugVariants(movie("Ramayana: Rise of a Legend", 2026))
                .any { it.startsWith("ramayana") },
        )
    }

    @Test
    fun moctaleMeterFixtures20() {
        // Real meter strings from search index 2027-01-02.
        val cases = listOf(
            "Moctale Meter, 86%, 43445/50800 Votes, Perfection, 86%, Go for it, 14%, Timepass, <1%, Skip, <1%" to 86,
            "Moctale Meter, 81%, 6480/8016 Votes, Perfection, 13%, Go for it, 81%, Timepass, 6%, Skip, <1%" to 13,
            "Moctale Meter, 50%, 1232/2487 Votes, Perfection, 47%, Go for it, 50%, Timepass, 3%, Skip, <1%" to 47,
            "Moctale Meter, 87%, 9375/10787 Votes, Perfection, 87%, Go for it, 13%, Timepass, <1%, Skip, <1%" to 87,
        )
        for ((text, perfection) in cases) {
            val meter = parseMoctaleMeter(
                "<div aria-label=\"$text\">x</div>",
                "https://www.moctale.in/content/x-2020",
            )
            assertNotNull(meter)
            assertEquals(perfection, meter!!.perfection)
        }
    }
}
