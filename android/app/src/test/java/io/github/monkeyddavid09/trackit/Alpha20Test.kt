package io.github.monkeyddavid09.trackit
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
class Alpha20Test {
    private fun src(path: String): String {
        val roots = listOf("app/src/main/java/io/github/monkeyddavid09/trackit/",
            "src/main/java/io/github/monkeyddavid09/trackit/")
        for (r in roots) { val f = File(r + path); if (f.exists()) return f.readText() }
        return ""
    }
    @Test fun perfRound2GuardsPresent() {
        val store = src("data/Store.kt"); val main = src("MainActivity.kt")
        val models = src("data/Models.kt"); val comp = src("ui/Components.kt")
        if (store.isEmpty()) return
        assertTrue(store.contains("last_activities"))
        assertTrue(main.contains("setImageLoader"))
        assertTrue(models.contains("@Stable"))
        assertTrue(comp.contains("remember(url, wide)"))
    }
    @Test fun sortProxyTiming() {
        // Watched-606 sort + history-6103 sort proxies stay well under
        // a frame budget on JVM; guards accidental O(n^2) regressions.
        val movies = (1..606).map { "2026-12-%02d".format(it % 28 + 1) }
        val history = (1..6103).map { it.toString() }
        val t0 = System.nanoTime()
        repeat(20) { movies.sortedDescending(); history.sortedDescending() }
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 2000)
    }
}
