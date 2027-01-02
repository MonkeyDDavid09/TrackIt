package io.github.monkeyddavid09.trackit

import com.google.gson.JsonObject
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.parseSacnilkLive
import io.github.monkeyddavid09.trackit.data.parseTmdbMoney
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alpha17: TMDB-primary box office + live Sacnilk section. */
class Alpha17Test {

    private fun movie(title: String, year: Int) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year)

    @Test
    fun tmdbMoneyParsesBudgetRevenue() {
        val meta = JsonObject().apply {
            addProperty("budget", 170_000_000)
            addProperty("revenue", 623_900_000)
        }
        val (budget, gross) = parseTmdbMoney(meta)
        assertEquals("$170M", budget?.display)
        assertEquals("$623.9M", gross?.display)
        // Live mirrors today carry no budget/revenue -> null, no invention.
        assertNull(parseTmdbMoney(JsonObject()).first)
        assertNull(parseTmdbMoney(null).second)
    }

    @Test
    fun sacnilkLiveDoomsday() {
        // Live Sacnilk summary + table shape 2027-01-02.
        val html = "<html><body>Avengers: Doomsday Box Office Collection " +
            "Updated: January 2, 2027 at 3:03 PM IST Avengers: Doomsday's " +
            "worldwide gross after 16 days is ₹600.01 Cr : India gross " +
            "₹600.01 Cr ( ₹502.95 Cr net). Day 16 added ₹5.05 Cr net, " +
            "a 26.2% rise. Day-wise collection India net & gross " +
            "Day India net India gross Day 1 Thu 17 Dec · 24,391 shows · " +
            "57.1% ₹126.50 Cr ₹149.80 Cr — 24,391 57.1% " +
            "Day 16 Fri 1 Jan · 3,388 shows · 27.9% ₹5.05 Cr ₹6.05 Cr " +
            "up 26.2% 3,388 27.9% Total · 16 days ₹502.95 Cr ₹600.01 Cr " +
            "Day English net Day 1 Thu 17 Dec ₹71.00 Cr ₹83.75 Cr" +
            "</body></html>"
        val live = parseSacnilkLive(
            html, movie("Avengers: Doomsday", 2026),
            "https://www.sacnilk.com/news/Avengers_Doomsday_2026_Box_Office_Collection_Day_Wise_Worldwide",
        )
        assertNotNull(live)
        assertEquals("₹502.95 cr", live?.indiaNet?.display)
        assertEquals("₹600.01 cr", live?.indiaGross?.display)
        assertEquals("₹600.01 cr", live?.worldwide?.display)
        assertNull(live?.overseas)
        assertEquals(16, live?.dayCount)
        assertEquals(16, live?.latestDay)
        assertEquals("₹5.05 cr", live?.latestNet?.display)
        assertEquals("₹126.5 cr", live?.opening?.display)
        assertEquals(2, live?.days?.size) // language table excluded
        assertEquals("January 2, 2027 at 3:03 PM IST", live?.updatedLabel)
    }

    @Test
    fun sacnilkLiveRamayanaKingOverseas() {
        val ramayana = "<html><body>Ramayana Part 1 2026 Updated: " +
            "December 31, 2026 at 10:00 PM IST Ramayana's worldwide " +
            "gross after 57 days is ₹1,957.43 Cr : India gross " +
            "₹1,315.88 Cr ( ₹1,102.29 Cr net) and overseas ₹641.55 Cr. " +
            "Day 57 added ₹13 L net.</body></html>"
        val live = parseSacnilkLive(
            ramayana, movie("Ramayana: Rise of a Legend", 2026),
            "https://www.sacnilk.com/news/Ramayana_Part_1_2026_Box_Office_Collection_Day_Wise_Worldwide",
        )
        assertEquals("₹641.55 cr", live?.overseas?.display)
        assertEquals("₹13 lakh", live?.latestNet?.display)
        assertEquals(57, live?.latestDay)

        val king = "<html><body>King 2026 King's worldwide gross after " +
            "9 days is ₹463.19 Cr : India gross ₹283.19 Cr " +
            "( ₹236.20 Cr net) and overseas ₹180.00 Cr. " +
            "Day 9 added ₹15.25 Cr net.</body></html>"
        val kingLive = parseSacnilkLive(
            king, movie("King", 2026),
            "https://www.sacnilk.com/news/King_2026_Box_Office_Collection_Day_Wise_Worldwide",
        )
        assertEquals("₹236.2 cr", kingLive?.indiaNet?.display)
        assertEquals(9, kingLive?.dayCount)
    }

    @Test
    fun sacnilkLiveRejectsWrongYearSlug() {
        val html = "<html><body>Drishyam worldwide gross after 49 days " +
            "is ₹110.40 Cr : India gross ₹90.63 Cr ( ₹67.14 Cr net) " +
            "and overseas ₹19.77 Cr.</body></html>"
        assertNull(
            parseSacnilkLive(
                html, movie("Drishyam", 2013),
                "https://www.sacnilk.com/news/Drishyam_2015_Box_Office_Collection_Day_Wise_Worldwide",
            ),
        )
        assertTrue(
            parseSacnilkLive(
                html, movie("Drishyam", 2015),
                "https://www.sacnilk.com/news/Drishyam_Box_Office_Collection_Day_Wise_Worldwide",
            ) != null,
        )
    }
}
