package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.FillerType
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.bundledFiller
import io.github.monkeyddavid09.trackit.data.moctaleSlugVariants
import io.github.monkeyddavid09.trackit.data.parseAnimeFillerList
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
import io.github.monkeyddavid09.trackit.data.parseSacnilk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alpha14: Rohit device verdict — Moctale/box office/filler fixes. */
class Alpha14Test {

    private fun movie(title: String, year: Int) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year)

    @Test
    fun moctaleCommaAriaLabelFormat() {
        // Real format from search index (Maharaja 2024): comma after
        // each label, inside an aria-label attribute. Alpha13 regex
        // + tag stripping destroyed this — no item ever loaded.
        val html = """<div aria-label="Moctale Meter, 87%, 9375/10787 Votes, """ +
            """Perfection, 87%, Go for it, 13%, Timepass, &lt;1%, Skip, &lt;1%">x</div>"""
        val meter = parseMoctaleMeter(html, "https://www.moctale.in/content/maharaja-2024")
        assertNotNull(meter)
        assertEquals(87, meter!!.perfection)
        assertEquals(13, meter.goForIt)
        assertEquals(-1, meter.timepass)
        assertEquals(9375, meter.votesFor)
        assertEquals(10787, meter.votesTotal)
    }

    @Test
    fun moctaleRscScriptPayload() {
        val html = """<script>self.__next_f.push([1,"Moctale Meter, 62%, """ +
            """179/287 Votes, Perfection, 36%, Go for it, 62%, """ +
            """Timepass, 2%, Skip, 0%"])</script>"""
        val meter = parseMoctaleMeter(html, "https://www.moctale.in/content/tabbar-2021")
        assertNotNull(meter)
        assertEquals(62, meter!!.goForIt)
        assertEquals("Go For It", meter.leadingLabel)
    }

    @Test
    fun moctaleSlugYearPlusOne() {
        // Aakasamlo: Trakt year 2025, Moctale slug -2026.
        val variants = moctaleSlugVariants(movie("Aakasamlo Oka Tara", 2025))
        assertTrue(variants.contains("aakasamlo-oka-tara-2026"))
        assertTrue(variants.contains("aakasamlo-oka-tara-2025"))
    }

    @Test
    fun boxOfficeInfoboxNbsp() {
        // Real Doomsday infobox uses &nbsp; — alpha13 parsed $1.71.
        val (budget, gross) = parseInfobox(
            "| budget = \$400–500&nbsp;million<ref>x</ref>\n" +
                "| gross = \$1.71&nbsp;billion<ref>y</ref>\n",
        )
        assertEquals("$400–500M", budget?.display)
        assertEquals("$1.71B", gross?.display)
    }

    @Test
    fun sacnilkSummaryAnchoredNotNav() {
        val html = "<html><body>Opening Weekend Collections India net " +
            "collection. Top 10 Indian Movies 100 Cr Club " +
            "Avengers: Doomsday (2026) worldwide gross after 16 days is " +
            "₹600.01 Cr : India gross ₹600.01 Cr ( ₹502.95 Cr net). " +
            "Day 16 added ₹5.05 Cr net</body></html>"
        val figures = parseSacnilk(html, movie("Avengers: Doomsday", 2026))
        assertNotNull(figures)
        assertEquals("₹600.01 cr", figures!!.worldwide?.display)
        assertEquals("₹502.95 cr", figures.indiaNet?.display)
    }

    @Test
    fun sacnilkNavOnlyIsNull() {
        val html = "<html>India net collection. Top 10 Avengers: Doomsday</html>"
        assertNull(parseSacnilk(html, movie("Avengers: Doomsday", 2026)))
    }

    @Test
    fun fillerNarutoBundled() {
        val info = bundledFiller("naruto")
        assertNotNull(info)
        assertEquals(220, info!!.total)
        assertEquals(90, info.fillerCount)
        assertEquals(41, info.fillerPercent)
        assertEquals(FillerType.FILLER, info.typeFor(150)) // 143-219 pure filler
        assertEquals(FillerType.CANON, info.typeFor(1))
        assertEquals(FillerType.MIXED, info.typeFor(7))
    }

    @Test
    fun fillerBundledAllBigAnime() {
        assertEquals(500, bundledFiller("naruto-shippuden")!!.total)
        assertTrue(bundledFiller("one-piece")!!.total > 1100)
        assertEquals(176, bundledFiller("black-clover")!!.total)
        assertEquals(366, bundledFiller("bleach")!!.total)
        assertEquals(293, bundledFiller("boruto")!!.total)
    }

    @Test
    fun fillerAflParseAnchoredLabels() {
        // Alpha13: "Filler Episodes" matched inside Mixed label.
        val html = "Quick List Manga Canon Episodes: 1-6 Mixed " +
            "Canon/Filler Episodes: 7 Filler Episodes: 26, 136-140 Jump to:"
        val map = parseAnimeFillerList(html)
        assertEquals(FillerType.FILLER, map[26])
        assertEquals(FillerType.FILLER, map[140])
        assertEquals(FillerType.MIXED, map[7])
        assertEquals(FillerType.CANON, map[1])
    }
}
