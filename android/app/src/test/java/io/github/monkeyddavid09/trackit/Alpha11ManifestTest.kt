package io.github.monkeyddavid09.trackit

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.AdaptiveIconDrawable
import io.github.monkeyddavid09.trackit.data.Store
import io.github.monkeyddavid09.trackit.data.TraktConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Alpha11: monochrome icon, single launcher, production Trakt app,
 *  fresh-install defaults (no seeded personal data). */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h780dp-xhdpi")
class Alpha11ManifestTest {

    @Test
    fun monochromeAdaptiveIconAndSingleLauncher() {
        val app = RuntimeEnvironment.getApplication()
        val icon = app.getDrawable(R.mipmap.ic_launcher)
        assertTrue(icon is AdaptiveIconDrawable)
        val adaptive = icon as AdaptiveIconDrawable
        assertNotNull(adaptive.background)
        assertNotNull(adaptive.foreground)
        assertNotNull("monochrome layer missing", adaptive.monochrome)
        val round = app.getDrawable(R.mipmap.ic_launcher_round)
        assertTrue(round is AdaptiveIconDrawable)
        assertNotNull((round as AdaptiveIconDrawable).monochrome)

        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = app.packageManager.queryIntentActivities(
            intent, PackageManager.MATCH_ALL,
        ).filter { it.activityInfo.packageName == app.packageName }
        assertEquals(1, resolved.size)
        assertTrue(resolved[0].activityInfo.name.endsWith("MainActivity"))
    }

    @Test
    fun productionTraktClientAndFreshDefaults() {
        assertEquals("y9mwbpcHOLWGIlfAvGkI1ew42xYcPTeFDALDOSZPztM", TraktConfig.CLIENT_ID)
        val app = RuntimeEnvironment.getApplication()
        app.getSharedPreferences("trackit_prefs", android.content.Context.MODE_PRIVATE)
            .edit().clear().commit()
        val store = Store(app)
        // Fresh install: logged out, no profile, no seeded name/data.
        assertFalse(store.loggedIn)
        assertFalse(store.needsRelogin)
        assertEquals(null, store.profile)
        assertTrue(store.watchedMovies.isEmpty())
        assertTrue(store.watchedShows.isEmpty())
        assertTrue(store.history.isEmpty())
        assertEquals(0, store.lastEpisodes)
        // Detail sections: new ones present, In lists gone.
        assertTrue("Where to watch" in store.detailSectionOrder)
        assertTrue("Box office" in store.detailSectionOrder)
        assertTrue("Franchise" in store.detailSectionOrder)
        assertFalse("In lists" in store.detailSectionOrder)
    }
}
