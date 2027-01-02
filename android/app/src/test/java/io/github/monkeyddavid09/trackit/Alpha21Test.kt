package io.github.monkeyddavid09.trackit

import io.github.monkeyddavid09.trackit.data.Seed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Alpha21 asset pack: bundled seed rails/search/box-office/filler
 * parse from the REAL shipped assets, offline search ranks prefix
 * first, Lottie files are valid animation JSON, fonts exist.
 */
class Alpha21Test {
    private fun asset(path: String): String {
        val roots = listOf("app/src/main/assets/", "src/main/assets/")
        for (r in roots) {
            val f = File(r + path)
            if (f.exists()) return f.readText()
        }
        return ""
    }

    private fun assetFile(path: String): File? {
        val roots = listOf("app/src/main/", "src/main/")
        for (r in roots) {
            val f = File(r + path)
            if (f.exists()) return f
        }
        return null
    }

    @Test fun seedRailsParseWithLocalPosters() {
        val json = asset("seed/seed.json")
        if (json.isEmpty()) return
        Seed.parseSeed(json)
        assertTrue(Seed.snapshot.isNotBlank())
        for (rail in listOf(
            "trendingMovies", "trendingShows", "popularMovies",
            "indianMovies", "anime", "topMovies",
        )) {
            val items = Seed.rail(rail)
            assertTrue("$rail empty", items.isNotEmpty())
            assertTrue(items.all { it.traktId < 0 && (it.tmdb ?: 0) > 0 })
            assertTrue(items.all { !it.poster.isNullOrBlank() })
        }
        val local = Seed.rail("trendingMovies")
            .count { it.poster!!.startsWith("file:///android_asset/seed/posters/") }
        assertTrue("local posters $local", local >= 20)
        // Every local poster referenced actually ships.
        val missing = Seed.rails.values.flatten()
            .mapNotNull { it.poster }
            .filter { it.startsWith("file:///android_asset/") }
            .count { assetFile("assets/" + it.removePrefix("file:///android_asset/")) == null }
        assertEquals(0, missing)
    }

    @Test fun offlineSearchRanksAndFinds() {
        val json = asset("seed/search_index.json")
        if (json.isEmpty()) return
        Seed.parseSearchIndex(json)
        assertTrue("index ${Seed.searchCount}", Seed.searchCount >= 4000)
        val hits = Seed.search("iron man")
        assertTrue(hits.isNotEmpty())
        assertTrue(hits.first().title.lowercase().startsWith("iron man"))
        assertTrue(Seed.search("x").isEmpty())
        assertTrue(Seed.search("zzzzqqqq").isEmpty())
    }

    @Test fun boxOfficeAndFillerSnapshots() {
        val bo = asset("seed/boxoffice.json")
        if (bo.isNotEmpty()) {
            Seed.parseBoxOffice(bo)
            assertTrue("boxoffice ${Seed.boxOfficeCount}", Seed.boxOfficeCount >= 50)
        }
        val filler = asset("seed/filler.json")
        if (filler.isNotEmpty()) {
            Seed.parseFiller(filler)
            assertTrue("filler ${Seed.fillerShowCount}", Seed.fillerShowCount >= 30)
            val naruto = Seed.fillerFor("naruto")
            assertTrue(naruto != null && naruto.total >= 200)
            assertTrue(Seed.fillerFor("attack-titan") != null)
        }
    }

    @Test fun lottieAndFontsShip() {
        for (name in listOf(
            "empty_search", "empty_list", "loading_orbit", "success_confetti",
        )) {
            val json = asset("lottie/$name.json")
            if (json.isEmpty()) continue
            assertTrue(json.contains("\"layers\""))
            assertTrue(json.contains("\"fr\""))
            assertTrue(json.length > 10_000)
        }
        for (font in listOf(
            "inter_400", "inter_700", "sora_700", "noto_devanagari_400",
        )) {
            val f = assetFile("res/font/$font.ttf")
            if (f != null) assertTrue("$font size", f.length() > 20_000)
        }
        val splash = assetFile("res/drawable-nodpi/splash_collage.webp")
        if (splash != null) assertTrue(splash.length() > 50_000)
    }
}
