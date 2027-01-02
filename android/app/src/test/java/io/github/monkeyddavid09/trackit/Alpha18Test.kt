package io.github.monkeyddavid09.trackit

import com.google.gson.JsonParser
import io.github.monkeyddavid09.trackit.data.MediaItem
import io.github.monkeyddavid09.trackit.data.mergeAvailability
import io.github.monkeyddavid09.trackit.data.parseTmdbDetail
import io.github.monkeyddavid09.trackit.data.tmdbImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Alpha18: TMDB primary metadata + box office figures. Fixtures use
 *  live values verified 2027-01-02 (Doomsday, Iron Man 2, 12 Monkeys). */
class Alpha18Test {

    private fun movie(title: String, year: Int) =
        MediaItem(type = "movie", traktId = 1, title = title, year = year)

    @Test
    fun tmdbMovieDetailParses() {
        val root = JsonParser.parseString(
            """
            {"id":1003596,"title":"Avengers: Doomsday","overview":"Heroes assemble.",
             "tagline":"Destiny arrives.","runtime":165,"status":"Released",
             "budget":400000000,"revenue":1681636133,"imdb_id":"tt21357150",
             "poster_path":"/p.jpg","backdrop_path":"/b.jpg",
             "genres":[{"name":"Action"},{"name":"Science Fiction"}],
             "production_companies":[{"name":"Marvel Studios"}],
             "production_countries":[{"name":"United States of America"}],
             "spoken_languages":[{"english_name":"English"}],
             "belongs_to_collection":{"id":86311,"name":"Avengers Collection"},
             "credits":{"cast":[{"name":"Robert Downey Jr.","character":"Doctor Doom",
               "profile_path":"/rdj.jpg"}],
               "crew":[{"name":"Anthony Russo","job":"Director","profile_path":null}]},
             "videos":{"results":[{"name":"Official Trailer","key":"abc123",
               "site":"YouTube","type":"Trailer"}]},
             "images":{"backdrops":[{"file_path":"/bd.jpg"}],
               "posters":[{"file_path":"/po.jpg"}],"logos":[{"file_path":"/lo.png"}]},
             "release_dates":{"results":[{"iso_3166_1":"IN","release_dates":[
               {"release_date":"2026-12-18T00:00:00.000Z","type":3,"certification":"UA"}]}]},
             "watch/providers":{"results":{"IN":{"link":"https://tmdb/watch",
               "flatrate":[{"provider_name":"JioHotstar","logo_path":"/jh.png"}],
               "rent":[{"provider_name":"Apple TV","logo_path":"/ap.png"}]}}},
             "recommendations":{"results":[{"id":10138,"title":"Iron Man 2",
               "release_date":"2010-04-28","poster_path":"/im2.jpg",
               "vote_average":6.9,"vote_count":100}]},
             "similar":{"results":[]},
             "keywords":{"keywords":[{"name":"superhero"}]}}
            """.trimIndent()
        ).asJsonObject
        val d = parseTmdbDetail(root, movie("Avengers: Doomsday", 2026), "India")
        assertNotNull(d)
        assertEquals(400_000_000L, d!!.budgetUsd)
        assertEquals(1_681_636_133L, d.revenueUsd)
        assertEquals("Avengers Collection", d.collectionName)
        assertEquals("https://image.tmdb.org/t/p/w500/p.jpg", d.poster)
        assertEquals("https://image.tmdb.org/t/p/original/b.jpg", d.backdrop)
        assertTrue(d.cast.any { it.name == "Robert Downey Jr." && it.role == "Doctor Doom" })
        assertTrue(d.cast.any { it.role == "Director" })
        assertEquals("Official Trailer", d.videos.first().name)
        assertEquals(1, d.releases.size)
        assertEquals("IN", d.releases.first().country)
        assertNotNull(d.providers)
        assertTrue(d.providers!!.groups.any { g ->
            g.label == "Stream" && g.offers.any { it.provider == "JioHotstar" }
        })
        assertEquals(10138L, d.related.first().tmdb)
        assertEquals(listOf("superhero"), d.keywords)
    }

    @Test
    fun tmdbShowSeasonsParse() {
        val root = JsonParser.parseString(
            """
            {"id":60948,"name":"12 Monkeys","overview":"Time travel.",
             "episode_run_time":[43],"status":"Ended",
             "seasons":[{"season_number":0,"name":"Specials","episode_count":17},
                        {"season_number":3,"name":"Season 3","episode_count":10,
                         "poster_path":"/s3.jpg","overview":""}],
             "external_ids":{"imdb_id":"tt3148266"}}
            """.trimIndent()
        ).asJsonObject
        val show = MediaItem(type = "show", traktId = 2, title = "12 Monkeys", year = 2015)
        val d = parseTmdbDetail(root, show, "India")
        assertNotNull(d)
        assertEquals(43, d!!.runtimeMin)
        assertEquals(2, d.seasons.size)
        assertEquals("tt3148266", d.imdbId)
    }

    @Test
    fun tmdbFailureFallsBack() {
        assertNull(parseTmdbDetail(null, movie("X", 2020)))
        assertNull(parseTmdbDetail(JsonParser.parseString("{}").asJsonObject, movie("X", 2020)))
        assertNull(tmdbImage(null))
        assertNull(mergeAvailability(null, null))
    }

    @Test
    fun odysseyFiguresShape() {
        // Live TMDB 2027-01-02: Odyssey budget $250M revenue $1.81B.
        val root = JsonParser.parseString(
            """{"id":1368337,"title":"The Odyssey","budget":250000000,
                "revenue":1812772097,"runtime":173,"status":"Released"}"""
        ).asJsonObject
        val d = parseTmdbDetail(root, movie("The Odyssey", 2026))
        assertEquals(250_000_000L, d!!.budgetUsd)
        assertEquals(1_812_772_097L, d.revenueUsd)
    }
}
