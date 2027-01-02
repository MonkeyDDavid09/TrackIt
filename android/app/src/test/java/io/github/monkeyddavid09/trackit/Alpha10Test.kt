package io.github.monkeyddavid09.trackit

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.ComponentActivity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.ui.SettingsScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Alpha10 launch-recovery + back-stack + manifest tests (Robolectric).
 * The seeded prefs reproduce Rohit's broken alpha9 state exactly.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class Alpha10Test {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private fun app(): Application = RuntimeEnvironment.getApplication()

    private fun seedBrokenAlpha9() {
        app().getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
            .edit().clear()
            .putString("theme", "AMOLED")
            .putBoolean("liquid_glass", true)
            // Snapshot string overwrote the Boolean toggle (crash loop).
            .putString("notif_watchlist", "A|B")
            .putString("app_icon", "Pink")
            .commit()
    }

    @Test
    fun seededBrokenPrefsStoreOpensAndRelaunches() {
        seedBrokenAlpha9()
        val store = Store(app())
        assertEquals("AMOLED", store.themeName)
        assertTrue(store.liquidGlass)
        assertFalse(store.notifWatchlist) // toggle default; titles migrated
        assertEquals("Default", store.appIcon)
        val prefs = app().getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
        assertEquals("A|B", prefs.getString("notif_watchlist_titles", null))
        assertFalse(prefs.contains("notif_watchlist"))

        // Sync snapshot write must not re-poison the toggle key...
        store.persistSnapshots()
        // ...and the next cold start must open (the alpha9 crash loop).
        val relaunched = Store(app())
        assertEquals("AMOLED", relaunched.themeName)
        assertTrue(relaunched.liquidGlass)
        assertFalse(relaunched.notifWatchlist)
        assertTrue(prefs.getString("notif_watchlist_titles", null) != null)
    }

    @Test
    fun manifestSingleLauncherOnMainActivity() {
        val pm = app().packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val launchers = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName == app().packageName }
        assertEquals(1, launchers.size)
        assertEquals(
            MainActivity::class.java.name,
            launchers.single().activityInfo.name,
        )
        // Icon-variant aliases are gone (broken alpha9 recovers on update).
        for (alias in listOf("IconDefault", "IconPink", "IconGreen", "IconMono")) {
            try {
                pm.getActivityInfo(
                    ComponentName(app().packageName, "${app().packageName}.$alias"), 0,
                )
                fail("alias $alias still in manifest")
            } catch (expected: PackageManager.NameNotFoundException) {
                // expected
            }
        }
    }

    @Test
    fun settingsBackGoesSubpageToRootAndClosesSearch() {
        seedBrokenAlpha9()
        val store = Store(app()).apply { loggedIn = true; loaded = true }
        var rootBacks = 0
        rule.setContent {
            MaterialTheme(colorScheme = darkColorScheme(background = Color.Black)) {
                SettingsScreen(
                    store, onBack = { rootBacks++ }, onLogin = {},
                    initialPage = "appearance",
                )
            }
        }
        rule.onNodeWithText("Appearance & display").assertIsDisplayed()
        pressBack()
        // One page back to settings root, NOT out to Profile.
        rule.onNodeWithText("Sync & backup").assertIsDisplayed()
        assertEquals(0, rootBacks)

        // Search open -> back closes search first, stays on root.
        rule.onNodeWithContentDescription("Search settings").performClick()
        rule.onNodeWithText("Search settings").assertIsDisplayed()
        pressBack()
        rule.onNodeWithText("Sync & backup").assertIsDisplayed()
        assertEquals(0, rootBacks)
    }

    private fun pressBack() {
        rule.runOnUiThread {
            (rule.activity as ComponentActivity)
                .onBackPressedDispatcher.onBackPressed()
        }
        rule.waitForIdle()
    }
}
