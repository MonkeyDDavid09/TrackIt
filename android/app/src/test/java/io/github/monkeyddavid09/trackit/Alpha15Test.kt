package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.bundledFiller
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
import io.github.monkeyddavid09.trackit.data.parseMoctaleSingleScore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Alpha15: Moctale breakdown + box office (Iron Man 2 device check). */
class Alpha15Test {

    @Test
    fun moctaleBreakdownWithoutVotesString() {
        // Categories render without "x/y Votes" in the snippet:
        // alpha14 rejected this and showed headline-only.
        val html = """<div aria-label="Moctale Meter, 97%, """ +
            """Perfection, 72%, Go for it, 25%, Timepass, 2%, Skip, 1%">x</div>"""
        val meter = parseMoctaleMeter(html, "https://www.moctale.in/content/iron-man-2-2010")
        assertNotNull(meter)
        assertEquals(72, meter!!.perfection)
        assertEquals(25, meter.goForIt)
        assertNull(meter.singleScore)
    }

    @Test
    fun moctaleBreakdownRscEscaped() {
        val html = """<script>self.__next_f.push([1,"Moctale Meter, 87%, """ +
            """9375/10787 Votes, Perfection, 87%, Go for it, 13%, """ +
            """Timepass, \u003c1%, Skip, \u003c1%"])</script>"""
        val meter = parseMoctaleMeter(html, "https://www.moctale.in/content/maharaja-2024")
        assertNotNull(meter)
        assertEquals(87, meter!!.perfection)
        assertEquals(-1, meter.timepass)
        assertEquals(10787, meter.votesTotal)
    }

    @Test
    fun moctaleGarbageCategoriesRejected() {
        // Categories that do not sum to ~100 and no votes: not a meter.
        val html = """<div>Moctale Meter Perfection, 10%, Go for it, 5%, """ +
            """Timepass, 2%, Skip, 1%</div>"""
        assertNull(parseMoctaleMeter(html, "https://www.moctale.in/content/x-2020"))
    }

    @Test
    fun moctaleSingleScoreIsHeadlineOnly() {
        val ld = """{"@type":"Movie","aggregateRating":{"ratingValue":97,"bestRating":100}}"""
        val meter = parseMoctaleSingleScore(ld, "https://www.moctale.in/content/iron-man-2-2010")
        assertNotNull(meter)
        assertEquals(97, meter!!.singleScore)
    }

    @Test
    fun boxOfficeIronMan2Infobox() {
        // Live Wikipedia infobox lines 2027-01-02.
        val (budget, gross) = parseInfobox(
            "| budget         = \$170&nbsp;million<ref name=\"LATBudget\" />\n" +
                "| gross          = \$623.9&nbsp;million<ref name=\"BOM\">{{Cite Box Office Mojo}}</ref>\n",
        )
        assertEquals("$170M", budget?.display)
        assertEquals("$623.9M", gross?.display)
    }

    @Test
    fun boxOfficeSampleTitles() {
        // Endgame / Drishyam-shaped infobox values.
        val (b1, g1) = parseInfobox(
            "| budget = \$356–400 million\n| gross = \$2.799 billion\n",
        )
        assertEquals("$356–400M", b1?.display)
        assertEquals("$2.8B", g1?.display)
        val (b2, g2) = parseInfobox(
            "| budget = {{INR|35}} crore\n| gross = {{INR|75}} crore\n",
        )
        assertEquals("₹35 cr", b2?.display)
        assertEquals("₹75 cr", g2?.display)
    }

    @Test
    fun fillerRegressionNaruto() {
        // Rohit alpha14: fillers GOOD — keep exactly.
        val info = bundledFiller("naruto")
        assertNotNull(info)
        assertEquals(41, info!!.fillerPercent)
    }
}
