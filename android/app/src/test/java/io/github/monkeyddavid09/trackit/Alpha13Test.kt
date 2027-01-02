package io.github.monkeyddavid09.trackit

import com.google.gson.JsonParser
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.Universes
import io.github.monkeyddavid09.trackit.data.FillerType
import io.github.monkeyddavid09.trackit.data.absoluteEpisode
import io.github.monkeyddavid09.trackit.data.animeFillerSlug
import io.github.monkeyddavid09.trackit.data.parseAnimeFillerList
import io.github.monkeyddavid09.trackit.data.parseComment
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseSacnilk
import io.github.monkeyddavid09.trackit.data.sacnilkCandidates
import io.github.monkeyddavid09.trackit.data.moctaleSlug
import io.github.monkeyddavid09.trackit.data.moctaleSlugVariants
import io.github.monkeyddavid09.trackit.data.moctaleTextMatches
import io.github.monkeyddavid09.trackit.data.parseMoctaleSearchSlugs
import io.github.monkeyddavid09.trackit.data.simklUnionAdditions
import io.github.monkeyddavid09.trackit.data.sortChronoMembers
import io.github.monkeyddavid09.trackit.data.sortFranchiseMembers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Alpha13: explorable cinematic universes + live comments.
 * Rohit: universe inaccurate on Doomsday, watch order showed Doomsday
 * after Endgame; DC must show only the project's own universe;
 * comments section shown when nobody commented.
 */
class Alpha13Test {

    private fun movie(title: String, year: Int, imdb: String?) = MediaItem(
        type = "movie", traktId = 1, title = title, year = year, imdb = imdb,
    )

    @Test
    fun doomsdayIsMcuAfterBrandNewDayNotAfterEndgame() {
        val rail = Universes.curatedFor(
            movie("Avengers: Doomsday", 2026, "tt21357150"),
        )
        assertNotNull(rail)
        assertEquals("Marvel Cinematic Universe", rail!!.name)
        val ordered = sortFranchiseMembers(rail.members)
        val titles = ordered.map { it.title }
        val doomsday = titles.indexOf("Avengers: Doomsday")
        assertTrue(doomsday > titles.indexOf("Avengers: Endgame") + 20)
        assertEquals("Spider-Man: Brand New Day", titles[doomsday - 2])
        assertEquals("VisionQuest", titles[doomsday - 1])
        assertTrue(doomsday > titles.indexOf("Thunderbolts*"))
        assertTrue(doomsday > titles.indexOf("The Fantastic Four: First Steps"))
        // Every project: films + series + specials + legacy groups.
        assertTrue(ordered.size >= 80)
        assertTrue(titles.contains("WandaVision"))
        assertTrue(titles.contains("Daredevil"))
        assertTrue(titles.contains("Agents of S.H.I.E.L.D."))
        assertTrue(ordered.first { it.title == "Avengers: Secret Wars" }.upcoming)
    }

    @Test
    fun endgameIsMcuPhaseThree() {
        val rail = Universes.curatedFor(movie("Avengers: Endgame", 2019, "tt4154796"))!!
        val endgame = rail.members.first { it.title == "Avengers: Endgame" }
        assertTrue(endgame.group.contains("Phase Three"))
    }

    @Test
    fun mcuChronologicalOrderDiffersFromRelease() {
        val rail = Universes.curatedFor(movie("Iron Man", 2008, "tt0371746"))!!
        assertTrue(rail.chronoAvailable)
        val chrono = sortChronoMembers(rail.members).map { it.title }
        assertEquals("Eyes of Wakanda", chrono.first())
        assertTrue(chrono.indexOf("Captain America: The First Avenger") <
            chrono.indexOf("Iron Man"))
        assertTrue(chrono.indexOf("Captain Marvel") < chrono.indexOf("Iron Man"))
    }

    @Test
    fun dcUniversesAreExclusive() {
        val batman = Universes.curatedFor(movie("The Batman", 2022, "tt1877830"))!!
        assertEquals("The Batman Universe", batman.name)
        assertTrue(batman.members.none { it.title == "Man of Steel" })
        assertTrue(batman.members.none { it.title == "Batman Begins" })
        assertTrue(batman.members.any { it.title == "The Penguin" })

        val mos = Universes.curatedFor(movie("Man of Steel", 2013, "tt0770828"))!!
        assertEquals("DC Extended Universe", mos.name)
        assertTrue(mos.members.none { it.title == "The Batman" })

        val superman = Universes.curatedFor(movie("Superman", 2025, "tt5950044"))!!
        assertEquals("DC Universe", superman.name)
        assertTrue(superman.members.none { it.title == "Man of Steel" })
        assertTrue(superman.members.any { it.title == "Creature Commandos" })
    }

    @Test
    fun titleYearMatchWithoutImdb() {
        val rail = Universes.curatedFor(movie("Superman", 2025, null))
        assertEquals("DC Universe", rail?.name)
        val doomsday = Universes.curatedFor(movie("Avengers: Doomsday", 2026, null))
        assertEquals("Marvel Cinematic Universe", doomsday?.name)
    }

    @Test
    fun releaseSortUsesYearNotOrdinal() {
        // Alpha11 bug shape: Avengers ordinal 5 with year 2026 sorted
        // right after Endgame (ordinal 4). Year must win.
        val members = listOf(
            FranchiseMember("Q1", "Avengers: Endgame", 2019, ordinal = 4),
            FranchiseMember("Q2", "Avengers: Doomsday", 2026, ordinal = 5),
            FranchiseMember("Q3", "Thunderbolts*", 2025, ordinal = 1),
        )
        assertEquals(
            listOf("Avengers: Endgame", "Thunderbolts*", "Avengers: Doomsday"),
            sortFranchiseMembers(members).map { it.title },
        )
    }

    @Test
    fun commentParserReadsRealTraktShape() {
        val json = JsonParser.parseString(
            """
            {"id": 12345, "parent_id": 0, "created_at": "2026-12-20T10:00:00.000Z",
             "updated_at": "2026-12-20T10:00:00.000Z", "comment": "Great film!",
             "spoiler": true, "review": false, "replies": 3, "likes": 42,
             "user_rating": 9,
             "user": {"username": "someone", "name": "Some One", "vip": true,
                      "ids": {"slug": "someone"},
                      "images": {"avatar": {"full": "https://example.com/a.jpg"}}}}
            """.trimIndent(),
        ).asJsonObject
        val comment = parseComment(json)!!
        assertEquals(12345L, comment.id)
        assertEquals("Great film!", comment.comment)
        assertTrue(comment.spoiler)
        assertFalse(comment.review)
        assertEquals(3, comment.replies)
        assertEquals(42, comment.likes)
        assertEquals(9, comment.userRating)
        assertEquals("someone", comment.username)
        assertTrue(comment.vip)
    }
    @Test
    fun fillerParserReadsRanges() {
        val html = """
            <html><body><h1>Black Clover Filler List</h1>
            <p>Canon Episodes: 1-16, 18-25, 27-32</p>
            <p>Filler Episodes: 17, 26</p>
            <p>Mixed Canon/Filler Episodes: 33</p>
            <p>Recap Episodes: 34</p>
            </body></html>
        """.trimIndent()
        val map = parseAnimeFillerList(html)
        assertEquals(FillerType.CANON, map[1])
        assertEquals(FillerType.FILLER, map[17])
        assertEquals(FillerType.FILLER, map[26])
        assertEquals(FillerType.MIXED, map[33])
        assertEquals(FillerType.RECAP, map[34])
        assertEquals("black-clover", animeFillerSlug("Black Clover"))
        assertEquals("one-piece", animeFillerSlug("One Piece"))
        // Unknown shape hides badges honestly.
        assertTrue(parseAnimeFillerList("<html>no data</html>").isEmpty())
    }

    @Test
    fun absoluteEpisodeMapping() {
        assertEquals(5, absoluteEpisode(1, 5, mapOf(1 to 170, 2 to 13)))
        assertEquals(183, absoluteEpisode(2, 13, mapOf(1 to 170, 2 to 13)))
    }

    @Test
    fun simklEmptyIsNoOpUnion() {
        // Empty Simkl adds nothing locally; union never deletes.
        assertTrue(simklUnionAdditions(setOf("tt1", "tt2"), emptySet()).isEmpty())
        assertEquals(
            setOf("tt3"),
            simklUnionAdditions(setOf("tt1", "tt2"), setOf("tt2", "tt3")),
        )
    }
    @Test
    fun boxOfficeInfoboxDoomsdayAndRamayana() {
        val (b1, g1) = parseInfobox(
            "| budget = ${'$'}400–500 million<ref>x</ref>\n" +
                "| gross = ${'$'}1.71 billion<ref>y</ref>\n",
        )
        assertEquals("$400–500M", b1?.display)
        assertEquals("$1.71B", g1?.display)
        val (b2, g2) = parseInfobox(
            "| budget = ₹2,000–2,191 crore\n| gross = ₹1,882–1,954 crore\n",
        )
        assertEquals("₹2000–2191 cr", b2?.display)
        assertEquals("₹1882–1954 cr", g2?.display)
        // Endgame sanity.
        val (_, g3) = parseInfobox("| gross = ${'$'}2.799 billion\n")
        assertEquals("$2.8B", g3?.display)
    }

    @Test
    fun sacnilkCandidatesAndParse() {
        val doomsday = MediaItem(
            type = "movie", traktId = 1, title = "Avengers: Doomsday",
            year = 2026, imdb = "tt21357150",
        )
        assertTrue(
            sacnilkCandidates(doomsday).any {
                it.contains("Avengers_Doomsday_2026_Box_Office")
            },
        )
        val ramayana = MediaItem(
            type = "movie", traktId = 2, title = "Ramayana: Part 1",
            year = 2026, imdb = "tt27988879",
        )
        val candidates = sacnilkCandidates(ramayana)
        assertTrue(candidates.any { it.contains("Ramayana_Part_1_2026") })
        assertTrue(candidates.any { it.contains("/Ramayana_2026_") })
        val figures = parseSacnilk(
            "<html>Avengers: Doomsday worldwide gross ₹600.01 Cr " +
                "India net, ₹502.95 Cr India gross ₹600.01 Cr " +
                "Opening day collection ₹126.50 Cr</html>",
            doomsday,
        )
        assertEquals("₹502.95 cr", figures?.indiaNet?.display)
        assertEquals("₹126.5 cr", figures?.opening?.display)
    }
    @Test
    fun moctaleSlugVariantsHitRate() {
        // Real Moctale slugs verified via search 2027-01-02.
        val sample = listOf(
            Triple("Aakasamlo Oka Tara", 2026, "aakasamlo-oka-tara-2026"),
            Triple("Drishyam", 2013, "drishyam-2013"),
            Triple("Drishyam 3", 2026, "drishyam-3-2026"),
            Triple("Drishyam: The Conclusion", 2026, "drishyam-the-conclusion-2026"),
            Triple("Dhurandhar", 2025, "dhurandhar-2025"),
            Triple("Dhurandhar: The Revenge", 2026, "dhurandhar-the-revenge-2026"),
            Triple("Satluj", 2026, "satluj-2026"),
            Triple("Ramayana: Part 1", 2026, "ramayana-part-one-2026"),
            Triple("Avengers: Doomsday", 2026, "avengers-doomsday-2026"),
            Triple("Schindler's List", 1993, "schindlers-list-1993"),
            Triple("Mummy & Me", 2010, "mummy-me-2010"),
            Triple("The Death of Robin Hood", 2026, "the-death-of-robin-hood-2026"),
            Triple("Lokah: Chapter One - Chandra", 2025, "lokah-chapter-one-chandra-2025"),
            Triple("X2: X-Men United", 2003, "x2-x-men-united-2003"),
            Triple("Uri: The Surgical Strike", 2019, "uri-the-surgical-strike-2019"),
        )
        var before = 0
        var after = 0
        for ((title, year, real) in sample) {
            if (moctaleSlug(title, year) == real) before++
            val item = MediaItem(
                type = "movie", traktId = 1, title = title, year = year,
            )
            if (real in moctaleSlugVariants(item)) after++
        }
        // Before: 13/15 (Ramayana Part One spelled out, X-Men hyphen).
        // After variants: 15/15.
        assertEquals(13, before)
        assertEquals(sample.size, after)
        // Validation accepts Part One page for Part 1 title.
        val ramayana = MediaItem(
            type = "movie", traktId = 2, title = "Ramayana: Part 1",
            year = 2026,
        )
        assertTrue(
            moctaleTextMatches("Ramayana: Part One (2026) | Moctale", ramayana),
        )
        // Search fallback extraction.
        val found = parseMoctaleSearchSlugs(
            """<a href="/content/ramayana-part-one-2026">x</a>
               <a href="/content/ramayan-1987">y</a>""",
            ramayana,
        )
        assertEquals(listOf("ramayana-part-one-2026"), found)
    }
}
