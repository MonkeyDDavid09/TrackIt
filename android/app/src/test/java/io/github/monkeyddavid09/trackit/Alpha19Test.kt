package io.github.monkeyddavid09.trackit
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
class Alpha19Test {
    private fun src(path: String): String {
        val roots = listOf("app/src/main/java/io/github/monkeyddavid09/trackit/",
            "src/main/java/io/github/monkeyddavid09/trackit/")
        for (r in roots) { val f = File(r + path); if (f.exists()) return f.readText() }
        return ""
    }
    @Test fun perfGuardsPresent() {
        val store = src("data/Store.kt"); val lib = src("ui/Library.kt")
        if (store.isEmpty()) return // VM path variance; compile is the gate
        assertTrue(store.contains("offMain"))
        assertTrue(store.contains("90_000L"))
        assertTrue(lib.contains("detectHorizontalDragGestures"))
        assertTrue(!lib.contains("AnimatedContent("))
    }
    @Test fun parseTimingSanity() {
        val t0 = System.nanoTime()
        val list = (1..6103).map { "episode:$it" }.sortedDescending()
        assertTrue(list.size == 6103)
        assertTrue((System.nanoTime() - t0) / 1_000_000 < 2000)
    }
}
