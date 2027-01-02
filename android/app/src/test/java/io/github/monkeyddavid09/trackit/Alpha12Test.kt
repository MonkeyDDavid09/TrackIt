package io.github.monkeyddavid09.trackit

import com.google.gson.JsonParser
import io.github.monkeyddavid09.trackit.data.CrashLog
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.ProviderOffer
import io.github.monkeyddavid09.trackit.data.groupOffers
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseJustWatch
import io.github.monkeyddavid09.trackit.data.parseMoctaleMeter
import io.github.monkeyddavid09.trackit.data.parseWikidataMoney
import io.github.monkeyddavid09.trackit.data.sortFranchiseMembers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Alpha12 crash-hardening tests. Rohit: alpha11.1 closed on ANY movie
 * open (Satluj tt28089784, The Chaser tt1190539 named). Live payloads
 * for both were fetched 2027-01-02 and are reproduced in shape here:
 * parsers must return data or null, never throw; poisoned variants of
 * every enrichment input must also survive.
 */
class Alpha12Test {

    private fun movie(title: String, year: Int, imdb: String) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year, imdb = imdb)

    // Live JustWatch shape: Satluj node, offers empty.
    @Test
    fun satlujJustWatchEmptyOffersNoCrash() {
        val root = JsonParser.parseString(
            """{"data":{"popularTitles":{"edges":[{"node":{"id":"tm1365666",
            "objectType":"MOVIE","objectId":1365666,
            "content":{"title":"Satluj","originalReleaseYear":2026,
            "fullPath":"/in/movie/punjab-95"},"offers":[]}}]}}}"""
        ).asJsonObject
        val a = parseJustWatch(root, movie("Satluj", 2026, "tt28089784"), "IN")
        assertNotNull(a)
        assertTrue(a!!.isEmpty)
    }

    // Live JustWatch shape: The Chaser, Prime SD+HD duplicates.
    @Test
    fun chaserJustWatchDedupesNoCrash() {
        fun offer(name: String, q: String) =
            """{"monetizationType":"FLATRATE","presentationType":"$q",
            "retailPrice":null,"standardWebURL":"https://app.primevideo.com/detail?gti=x",
            "deeplinkURL":"https://app.primevideo.com/watch?gti=x",
            "package":{"packageId":119,"clearName":"$name",
            "icon":"/icon/322992749/s100/amazonprimevideo.{format}"}}"""
        val root = JsonParser.parseString(
            """{"data":{"popularTitles":{"edges":[{"node":{"id":"tm33200",
            "objectType":"MOVIE","objectId":33200,
            "content":{"title":"The Chaser","originalReleaseYear":2008,
            "fullPath":"/in/movie/the-chaser"},"offers":[
            ${offer("Amazon Prime Video", "SD")},
            ${offer("Amazon Prime Video", "HD")},
            ${offer("Amazon Prime Video with Ads", "SD")},
            ${offer("Amazon Prime Video with Ads", "HD")} ]}}]}}}"""
        ).asJsonObject
        val a = parseJustWatch(root, movie("The Chaser", 2008, "tt1190539"), "IN")
        assertNotNull(a)
        assertEquals(1, a!!.groups.size)
        assertEquals(2, a.groups[0].offers.size)
        assertTrue(a.groups[0].offers.all { it.quality == "HD" })
    }

    // Live infobox lines: Satluj {{USD}}4.5 million, Chaser gross.
    @Test
    fun liveInfoboxLinesParse() {
        val (satBudget, _) = parseInfobox(
            "| budget = {{USD}}4.5 million<ref>news</ref>\n| gross = \n}}"
        )
        assertEquals("$4.5M", satBudget?.display)
        val (chBudget, chGross) = parseInfobox(
            "| budget = \n| gross = {{USD|35.8 million}}<ref name=\"bom\"/>\n}}"
        )
        assertNull(chBudget)
        assertEquals("$35.8M", chGross?.display)
    }

    // Live Wikidata money shape: The Chaser P2142/P2130 USD.
    @Test
    fun chaserWikidataMoney() {
        val entity = JsonParser.parseString(
            """{"claims":{
            "P2142":[{"mainsnak":{"datavalue":{"value":
              {"amount":"+36495748","unit":"http://www.wikidata.org/entity/Q4917"}}},
              "qualifiers":{"P3005":[{"datavalue":{"value":{"id":"Q13780930"}}}]},
              "rank":"normal"}],
            "P2130":[{"mainsnak":{"datavalue":{"value":
              {"amount":"+2600000","unit":"http://www.wikidata.org/entity/Q4917"}}},
              "rank":"normal"}]}}"""
        ).asJsonObject
        assertEquals("$36.5M", parseWikidataMoney(entity, "P2142")?.display)
        assertEquals("$2.6M", parseWikidataMoney(entity, "P2130")?.display)
    }

    @Test
    fun poisonedOffersNeverThrow() {
        val groups = groupOffers(
            listOf(
                ProviderOffer("X", price = "₹", monetization = "RENT"),
                ProviderOffer("X", price = "abc", monetization = "RENT"),
                ProviderOffer("X", price = null, monetization = "BUY"),
                ProviderOffer("", monetization = ""),
                ProviderOffer("Y", price = "₹1,299.50", quality = "4K", monetization = "BUY"),
            )
        )
        assertTrue(groups.isNotEmpty())
        assertTrue(groupOffers(emptyList()).isEmpty())
    }

    @Test
    fun poisonedParsersNeverThrow() {
        val item = movie("Satluj", 2026, "tt28089784")
        assertNull(parseJustWatch(null, item, "IN"))
        assertNull(parseJustWatch(JsonParser.parseString("{}").asJsonObject, item, "IN"))
        assertNull(
            parseJustWatch(
                JsonParser.parseString(
                    """{"data":{"popularTitles":{"edges":[null,42,{"node":null}]}}}"""
                ).asJsonObject, item, "IN",
            )
        )
        assertEquals(null to null, parseInfobox(null))
        assertEquals(null to null, parseInfobox("| budget = {{INR}}"))
        assertNull(parseWikidataMoney(null, "P2142"))
        assertNull(
            parseWikidataMoney(
                JsonParser.parseString(
                    """{"claims":{"P2142":[{"mainsnak":{"datavalue":{"value":
                    {"amount":"NaN","unit":"x"}}}}]}}"""
                ).asJsonObject, "P2142",
            )
        )
    }

    @Test
    fun moctalePercentClamped() {
        val m = parseMoctaleMeter(
            "Moctale Meter, 150%, 10/20 Votes, Perfection 150%, " +
                "Go for it 0%, Timepass 0%, Skip 0%",
            "https://www.moctale.in/content/x-2026",
        )
        assertNotNull(m)
        assertEquals(100, m!!.perfection)
    }

    @Test
    fun franchiseDuplicatesDeduped() {
        val members = listOf(
            FranchiseMember("Q1", "A", 2001),
            FranchiseMember("Q1", "A", 2001),
            FranchiseMember("Q2", "B", 2002),
        )
        assertEquals(2, sortFranchiseMembers(members).size)
    }

    @Test
    fun crashLogFormat() {
        val text = CrashLog.format("detail", "main", IllegalStateException("boom"))
        assertTrue(text.contains("detail on main"))
        assertTrue(text.contains("IllegalStateException: boom"))
    }
}
