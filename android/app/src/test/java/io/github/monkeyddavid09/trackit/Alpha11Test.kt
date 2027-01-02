package io.github.monkeyddavid09.trackit

import com.google.gson.JsonParser
import io.github.monkeyddavid09.trackit.data.FranchiseMember
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.PrefsSanitizer
import io.github.monkeyddavid09.trackit.data.ProviderOffer
import io.github.monkeyddavid09.trackit.data.formatMoney
import io.github.monkeyddavid09.trackit.data.franchiseMember
import io.github.monkeyddavid09.trackit.data.groupOffers
import io.github.monkeyddavid09.trackit.data.parseInfobox
import io.github.monkeyddavid09.trackit.data.parseInfoboxMoney
import io.github.monkeyddavid09.trackit.data.parseJustWatch
import io.github.monkeyddavid09.trackit.data.parseSacnilk
import io.github.monkeyddavid09.trackit.data.parseStreamxStreaming
import io.github.monkeyddavid09.trackit.data.parseWikidataMoney
import io.github.monkeyddavid09.trackit.data.regionCountryCode
import io.github.monkeyddavid09.trackit.data.sacnilkCandidates
import io.github.monkeyddavid09.trackit.data.seriesMemberOrdinals
import io.github.monkeyddavid09.trackit.data.sortFranchiseMembers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alpha11 parser/logic tests: availability, box office, franchise,
 *  section-order migration, circle-ready empty defaults. */
class Alpha11Test {

    private fun movie(title: String, year: Int) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year)

    // ---- JustWatch ----

    private fun jwJson(): com.google.gson.JsonObject = JsonParser.parseString(
        """
        {"data":{"popularTitles":{"edges":[
          {"node":{"id":"x1","objectType":"MOVIE","objectId":1,
            "content":{"title":"Drishyam","originalReleaseYear":2013,
              "fullPath":"/in/movie/drishyam-2013"},
            "offers":[]}},
          {"node":{"id":"x2","objectType":"MOVIE","objectId":2,
            "content":{"title":"Drishyam","originalReleaseYear":2015,
              "fullPath":"/in/movie/drishyam"},
            "offers":[
              {"monetizationType":"FLATRATE","presentationType":"HD",
               "standardWebURL":"https://prime.example/d",
               "deeplinkURL":"https://prime.example/app",
               "package":{"packageId":9,"clearName":"Amazon Prime Video",
                 "icon":"/icon/9/{format}"}},
              {"monetizationType":"FLATRATE","presentationType":"SD",
               "package":{"packageId":9,"clearName":"Amazon Prime Video",
                 "icon":"/icon/9/{format}"}},
              {"monetizationType":"ADS","presentationType":"HD",
               "package":{"packageId":10,"clearName":"JioHotstar",
                 "icon":"/icon/10/{format}"}},
              {"monetizationType":"RENT","presentationType":"HD",
               "retailPrice":"₹129",
               "package":{"packageId":11,"clearName":"Apple TV",
                 "icon":"/icon/11/{format}"}},
              {"monetizationType":"BUY","presentationType":"SD",
               "retailPrice":"₹149",
               "package":{"packageId":11,"clearName":"Apple TV",
                 "icon":"/icon/11/{format}"}},
              {"monetizationType":"BUY","presentationType":"HD",
               "retailPrice":"₹199",
               "package":{"packageId":11,"clearName":"Apple TV",
                 "icon":"/icon/11/{format}"}}
            ]}}
        ]}}}
        """.trimIndent()
    ).asJsonObject

    @Test
    fun justWatchExactYearMatchAndGrouping() {
        val a = parseJustWatch(jwJson(), movie("Drishyam", 2015), "IN")
        assertNotNull(a)
        assertEquals(listOf("Free", "Stream", "Rent", "Buy"), a!!.groups.map { it.label })
        val stream = a.groups[1].offers
        assertEquals(1, stream.size) // SD duplicate deduped, HD kept
        assertEquals("HD", stream[0].quality)
        assertEquals("https://prime.example/app", stream[0].url) // deeplink wins
        assertEquals("https://images.justwatch.com/icon/9/webp", stream[0].logoUrl)
        assertEquals("JioHotstar", a.groups[0].offers[0].provider)
        assertEquals("₹129", a.groups[2].offers[0].price)
        // Buy keeps cheapest (SD ₹149) + HD (₹199), both labelled.
        val buy = a.groups[3].offers
        assertEquals(2, buy.size)
        assertEquals(setOf("₹149", "₹199"), buy.map { it.price }.toSet())
        assertEquals(setOf("SD", "HD"), buy.map { it.quality }.toSet())
    }

    @Test
    fun justWatchWrongYearIsNoMatch() {
        assertNull(parseJustWatch(jwJson(), movie("Drishyam", 2021), "IN"))
        assertNull(parseJustWatch(jwJson(), movie("Drishyam 2", 2015), "IN"))
    }

    @Test
    fun groupOffersCinemaAndFree() {
        val groups = groupOffers(
            listOf(
                ProviderOffer("Netflix", monetization = "FLATRATE", quality = "HD"),
                ProviderOffer("TicketNew", monetization = "CINEMA"),
                ProviderOffer("Prime Video with Ads", monetization = "ADS"),
            )
        )
        assertEquals(listOf("Free", "Stream", "In cinemas"), groups.map { it.label })
    }

    @Test
    fun streamxFallbackParser() {
        val root = JsonParser.parseString(
            """{"flatrate":[{"provider":"Netflix","url":"https://n.example"}],
                "rent":["Apple TV"]}"""
        ).asJsonObject
        val a = parseStreamxStreaming(root, "IN")
        assertNotNull(a)
        assertEquals("Streamx", a!!.source)
        assertEquals(listOf("Stream", "Rent"), a.groups.map { it.label })
        assertNull(parseStreamxStreaming(JsonParser.parseString("{}").asJsonObject, "IN"))
    }

    @Test
    fun regionCodes() {
        assertEquals("IN", regionCountryCode("India"))
        assertEquals("US", regionCountryCode("United States"))
        assertEquals("GB", regionCountryCode("United Kingdom"))
        assertEquals("IN", regionCountryCode("Nowhere"))
    }

    // ---- Box office ----

    @Test
    fun infoboxIndianMoney() {
        val wiki = """
            {{Infobox film
            | name = Drishyam
            | budget = {{INR|35}} crore<ref>source</ref>
            | gross = {{INR|135.92}} crore
            }}
        """.trimIndent()
        val (budget, gross) = parseInfobox(wiki)
        assertEquals("₹35 cr", budget!!.display)
        assertEquals("₹135.92 cr", gross!!.display)
        assertEquals("INR", gross.currency)
    }

    @Test
    fun infoboxUsdRangeAndBillion() {
        val wiki = """
            {{Infobox film
            | budget = ${'$'}356–400 million
            | gross = ${'$'}2.943 billion
            }}
        """.trimIndent()
        val (budget, gross) = parseInfobox(wiki)
        assertEquals("$356–400M", budget!!.display)
        assertEquals("$2.94B", gross!!.display)
    }

    @Test
    fun infoboxMoneyVariants() {
        assertEquals("₹60 cr", parseInfoboxMoney("{{INR|60 crore}}")!!.display)
        assertEquals("₹85 cr", parseInfoboxMoney("₹85 crore")!!.display)
        assertEquals("$400M", parseInfoboxMoney("{{USD|400|million}}")!!.display)
        assertEquals("₹1.5 cr", parseInfoboxMoney("est. {{INR|1.5}} crore")!!.display)
        assertNull(parseInfoboxMoney("unknown"))
        assertNull(parseInfoboxMoney("35 crore")) // no currency: never assume
        assertNull(parseInfoboxMoney(null))
    }

    @Test
    fun formatMoneyKeepsCurrency() {
        assertEquals("₹80.45 cr", formatMoney("INR", 80.45e7))
        assertEquals("₹52.83 cr", formatMoney("INR", 52.83e7))
        assertEquals("$2.94B", formatMoney("USD", 2.943e9))
        assertEquals("$356M", formatMoney("USD", 356e6))
    }

    @Test
    fun wikidataMoneyPreferredWorldwide() {
        val entity = JsonParser.parseString(
            """
            {"claims":{"P2142":[
              {"rank":"normal",
               "mainsnak":{"datavalue":{"value":{"amount":"+100000000",
                 "unit":"http://www.wikidata.org/entity/Q4917"}}},
               "qualifiers":{"P3005":[{"datavalue":{"value":{"id":"Q30"}}}]}},
              {"rank":"normal",
               "mainsnak":{"datavalue":{"value":{"amount":"+2943000000",
                 "unit":"http://www.wikidata.org/entity/Q4917"}}},
               "qualifiers":{"P3005":[{"datavalue":{"value":{"id":"Q13780930"}}}]}}
            ]}}
            """.trimIndent()
        ).asJsonObject
        val gross = parseWikidataMoney(entity, "P2142")
        assertEquals("$2.94B", gross!!.display)
        assertNull(parseWikidataMoney(entity, "P2130"))
    }

    @Test
    fun sacnilkCandidatesAndParse() {
        val item = movie("Aakasamlo Oka Tara", 2026)
        val candidates = sacnilkCandidates(item)
        assertTrue(candidates[0].contains("Aakasamlo_Oka_Tara_2026"))
        assertTrue(candidates[1].contains("Aakasamlo_Oka_Tara_Box_Office"))
        val html = """
            <html><head><title>Aakasamlo Oka Tara 2026 Box Office</title></head>
            <body><div>Worldwide Collection ₹80.45 Cr</div>
            <div>India Net Collection ₹52.83 Cr</div>
            <div>Opening Day Collection ₹6.10 Cr</div></body></html>
        """.trimIndent()
        val figures = parseSacnilk(html, item)
        assertNotNull(figures)
        assertEquals("₹80.45 cr", figures!!.worldwide!!.display)
        assertEquals("₹52.83 cr", figures.indiaNet!!.display)
        assertEquals("₹6.1 cr", figures.opening!!.display)
        // Wrong title page must not validate.
        assertNull(parseSacnilk(html, movie("Dhurandhar", 2025)))
    }

    // ---- Franchise ----

    @Test
    fun franchiseOrdinalSort() {
        val members = listOf(
            FranchiseMember("Q3", "Third", 2007, ordinal = 3),
            FranchiseMember("Q1", "First", 2001, ordinal = 1),
            FranchiseMember("Q2", "Second", 2002, ordinal = 2),
            FranchiseMember("Q1", "First", 2001, ordinal = 1),
        )
        assertEquals(
            listOf("First", "Second", "Third"),
            sortFranchiseMembers(members).map { it.title },
        )
        // No ordinals: release year decides.
        val byYear = listOf(
            FranchiseMember("Q9", "Later", 2019),
            FranchiseMember("Q8", "Earlier", 2012),
        )
        assertEquals("Earlier", sortFranchiseMembers(byYear)[0].title)
    }

    @Test
    fun seriesOrdinalsAndFilmFilter() {
        val series = JsonParser.parseString(
            """
            {"claims":{"P527":[
              {"mainsnak":{"datavalue":{"value":{"id":"Q101"}}},
               "qualifiers":{"P1545":[{"datavalue":{"value":"1"}}]}},
              {"mainsnak":{"datavalue":{"value":{"id":"Q102"}}},
               "qualifiers":{"P1545":[{"datavalue":{"value":"2"}}]}}
            ]}}
            """.trimIndent()
        ).asJsonObject
        assertEquals(mapOf("Q101" to 1, "Q102" to 2), seriesMemberOrdinals(series))

        val film = JsonParser.parseString(
            """
            {"labels":{"en":{"value":"Harry Potter and the Philosopher's Stone"}},
             "claims":{
               "P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q11424"}}}}],
               "P345":[{"mainsnak":{"datavalue":{"value":"tt0241527"}}}],
               "P577":[{"mainsnak":{"datavalue":{"value":{"time":"+2001-11-04T00:00:00Z"}}}}]
             }}
            """.trimIndent()
        ).asJsonObject
        val member = franchiseMember("Q101", film, 1, requireFilm = true)
        assertNotNull(member)
        assertEquals("tt0241527", member!!.imdb)
        assertEquals(2001, member.year)
        assertTrue(member.poster!!.contains("tt0241527"))

        val notFilm = JsonParser.parseString(
            """{"labels":{"en":{"value":"Some Novel"}},
                "claims":{"P31":[{"mainsnak":{"datavalue":{"value":{"id":"Q571"}}}}]}}"""
        ).asJsonObject
        assertNull(franchiseMember("Q200", notFilm, null, requireFilm = true))
        assertNotNull(franchiseMember("Q200", notFilm, null, requireFilm = false))
    }

    // ---- Section order migration ----

    @Test
    fun detailOrderDropsInListsAndInsertsNewSections() {
        val saved = listOf(
            "Community ratings", "Cast & Crew", "Seasons", "Release Dates",
            "More like this", "Videos", "Images", "In lists",
        )
        val cleaned = PrefsSanitizer.cleanOrder(
            saved, PrefsSanitizer.ORDER_DEFAULTS.getValue("order_detail"),
        )
        assertFalse("In lists" in cleaned)
        assertEquals("Where to watch", cleaned.first())
        assertTrue(cleaned.indexOf("Box office") < cleaned.indexOf("More like this"))
        assertTrue(cleaned.indexOf("Franchise") < cleaned.indexOf("More like this"))
        assertEquals(
            PrefsSanitizer.ORDER_DEFAULTS.getValue("order_detail").toSet(),
            cleaned.toSet(),
        )
        // Sanitizer path: saved order string with In lists is rewritten.
        val out = PrefsSanitizer.sanitizeMap(
            mapOf("order_detail" to saved.joinToString(","))
        )
        assertFalse((out["order_detail"] as String).contains("In lists"))
        assertTrue((out["order_detail"] as String).contains("Where to watch"))
    }

    @Test
    fun userReorderSurvivesMigration() {
        val saved = listOf("Images", "Videos", "Cast & Crew")
        val cleaned = PrefsSanitizer.cleanOrder(
            saved, PrefsSanitizer.ORDER_DEFAULTS.getValue("order_detail"),
        )
        // New top section lands first; the user's own relative order
        // (Images < Videos < Cast & Crew) is preserved after it.
        assertEquals("Where to watch", cleaned.first())
        assertTrue(cleaned.indexOf("Images") < cleaned.indexOf("Videos"))
        assertTrue(cleaned.indexOf("Videos") < cleaned.indexOf("Cast & Crew"))
    }
}
