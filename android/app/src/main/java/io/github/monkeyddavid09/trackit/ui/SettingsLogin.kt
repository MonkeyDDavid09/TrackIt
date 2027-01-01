package io.github.monkeyddavid09.trackit.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.monkeyddavid09.trackit.data.Store

@Composable
fun LoginScreen(store: Store, onBrowse: () -> Unit) {
    val context = LocalContext.current
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Starfield(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(110.dp))
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(24.dp))
                    .background(
                        androidx.compose.ui.graphics.Brush.linearGradient(
                            listOf(Color(0xFF7C5CFF), Color(0xFF4B7BFF))
                        )
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Text("▶", color = Color.White, fontSize = 40.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text("TrackIt", color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                "Your movies and shows, exactly where you left them. Sign in with Trakt to load your library.",
                color = C.Muted, fontSize = 16.sp, lineHeight = 22.sp,
            )
            Spacer(Modifier.height(40.dp))
            if (store.deviceUserCode != null) {
                Text("Enter this code at trakt.tv/activate", color = C.Muted, fontSize = 16.sp)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(C.Card)
                        .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 32.dp, vertical = 20.dp)
                ) {
                    Text(
                        store.deviceUserCode!!, color = Color.White,
                        fontSize = 38.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Box(
                    Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(999.dp))
                        .background(C.Pill)
                        .clickable {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse(store.deviceUrl))
                                )
                            }
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Open trakt.tv/activate", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(16.dp))
                Text("Waiting for you to approve on Trakt...", color = C.Muted, fontSize = 15.sp)
            } else {
                Box(
                    Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(999.dp))
                        .background(C.Pill)
                        .clickable(enabled = !store.loginBusy) { store.startDeviceLogin() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (store.loginBusy) "Getting your code..." else "Login with Trakt",
                        color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            store.loginError?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = Color(0xFFE5484D), fontSize = 15.sp)
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "Browse trending without login",
                color = C.Accent, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBrowse() }.padding(10.dp),
            )
        }
    }
}

private data class SettingEntry(
    val icon: ImageVector, val title: String, val subtitle: String, val key: String,
)

@Composable
fun SettingsScreen(store: Store, onBack: () -> Unit, onLogin: () -> Unit) {
    var page by remember { mutableStateOf<String?>(null) }
    val entries = listOf(
        SettingEntry(Icons.Filled.Sync, "Sync & backup", "Choose where your library lives", "sync"),
        SettingEntry(Icons.Filled.SwapVert, "Import & export", "Bring your history in, or take your library out", "import"),
        SettingEntry(Icons.Filled.Palette, "Appearance & display", "Theme, Accent color, Seasonal themes", "appearance"),
        SettingEntry(Icons.Filled.Tune, "Customization", "Default tab, Default category, Content types", "custom"),
        SettingEntry(Icons.Filled.Public, "Language & region", "Language, Region, 24-hour time", "language"),
        SettingEntry(Icons.Filled.Settings, "Tracking & content", "Show specials, Track progress as, Hide Caught Up", "tracking"),
        SettingEntry(Icons.Filled.Settings, "Integrations", "Show Stremio button, Show Nuvio button, Show Plex button", "integrations"),
        SettingEntry(Icons.Filled.Notifications, "Push notifications", "Releases, availability, and playback alerts", "notifications"),
    )

    if (page != null) {
        SettingsSubPage(store, page!!, onBack = { page = null }, onLogin = onLogin)
        return
    }

    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        item {
            Spacer(Modifier.height(48.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Spacer(Modifier.width(18.dp))
                Text("Settings", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(56.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Search, "Search settings", tint = Color.White)
                }
            }
            Spacer(Modifier.height(26.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp)).background(C.Card)
                    .padding(vertical = 10.dp)
            ) {
                entries.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().clickable { page = e.key }
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(e.icon, null, tint = Color.White, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(3.dp))
                            Text(e.subtitle, color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "Privacy", color = C.Accent, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
            Spacer(Modifier.height(14.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp)).background(C.Card)
                    .padding(horizontal = 22.dp, vertical = 20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("🐞", fontSize = 26.sp)
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(1f)) {
                        Text("Crash reports", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "Share anonymous crash data to help us fix bugs faster",
                            color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp,
                        )
                    }
                    Switch(
                        checked = store.crashReports,
                        onCheckedChange = {
                            store.crashReports = it; store.savePref("crash_reports", it)
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = C.Accent,
                        ),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "TrackIt 2.0.0-alpha1",
                color = C.Muted2, fontSize = 14.sp,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        }
    }
}

@Composable
private fun SettingsSubPage(store: Store, page: String, onBack: () -> Unit, onLogin: () -> Unit) {
    val context = LocalContext.current
    var toast by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(store.exportJson().toByteArray(Charsets.UTF_8))
                }
                toast = "Library exported"
            }.onFailure { toast = "Export failed" }
        }
    }
    val title = when (page) {
        "sync" -> "Sync & backup"
        "import" -> "Import & export"
        "appearance" -> "Appearance & display"
        "custom" -> "Customization"
        "language" -> "Language & region"
        "tracking" -> "Tracking & content"
        "integrations" -> "Integrations"
        else -> "Push notifications"
    }
    LazyColumn(
        Modifier.fillMaxSize().background(Color.Black),
        contentPadding = PaddingValues(bottom = 60.dp),
    ) {
        item {
            Spacer(Modifier.height(48.dp))
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    Modifier.size(56.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { onBack() },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.ArrowBack, "Back", tint = Color.White)
                }
                Spacer(Modifier.width(18.dp))
                Text(title, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(26.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp)).background(C.Card)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                when (page) {
                    "sync" -> {
                        if (store.loggedIn) {
                            SettingTextRow(
                                "Trakt",
                                "Signed in as @${store.profile?.username ?: ""} · library syncs with Trakt",
                            )
                            SettingActionRow("Sync now") { store.loadAll(force = true); toast = "Syncing..." }
                            SettingActionRow("Sign out of Trakt") { store.logout(); onLogin() }
                        } else {
                            SettingTextRow("Trakt", "Not signed in")
                            SettingActionRow("Login with Trakt") { onLogin() }
                        }
                    }
                    "import" -> {
                        SettingTextRow(
                            "Export library",
                            "Save watched, watchlist and ratings as JSON",
                        )
                        SettingActionRow("Export JSON") {
                            exportLauncher.launch("trackit-library.json")
                        }
                        SettingTextRow(
                            "Import",
                            "Your library already lives on Trakt — signing in imports it automatically.",
                        )
                    }
                    "appearance" -> {
                        SettingTextRow("Theme", "Dark (matches reference)")
                        listOf("Blue", "Purple", "Pink", "Green").forEach { accent ->
                            SettingChoiceRow("Accent: $accent", store.accentName == accent) {
                                store.accentName = accent; store.savePref("accent", accent)
                            }
                        }
                    }
                    "custom" -> {
                        SettingTextRow("Default tab", "Opens when TrackIt starts")
                        listOf("home" to "Home", "library" to "Library", "search" to "Search", "profile" to "Profile")
                            .forEach { (key, label) ->
                                SettingChoiceRow(label, store.defaultTab == key) {
                                    store.defaultTab = key; store.savePref("default_tab", key)
                                }
                            }
                    }
                    "language" -> {
                        SettingTextRow("Language", "English")
                        SettingTextRow("Region", store.profile?.location ?: "India")
                        SettingToggleRow("24-hour time", store.use24h) {
                            store.use24h = it; store.savePref("use24h", it)
                        }
                    }
                    "tracking" -> {
                        SettingToggleRow("Show specials", store.showSpecials) {
                            store.showSpecials = it; store.savePref("show_specials", it)
                        }
                        SettingToggleRow("Hide Caught Up", store.hideCaughtUp) {
                            store.hideCaughtUp = it; store.savePref("hide_caught_up", it)
                        }
                        SettingTextRow("Track progress as", "Episodes watched")
                    }
                    "integrations" -> {
                        SettingTextRow("Stremio / Nuvio / Plex buttons", "Off — TrackIt keeps detail pages clean")
                    }
                    else -> {
                        SettingToggleRow("Release notifications", store.notifications) {
                            store.notifications = it; store.savePref("notifications", it)
                            toast = if (it) "Release reminders on" else "Release reminders off"
                        }
                        SettingTextRow(
                            "Releases, availability, and playback alerts",
                            "Based on your Trakt calendar",
                        )
                    }
                }
            }
            toast?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = C.Accent, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 22.dp))
            }
        }
    }
}

@Composable
private fun SettingTextRow(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Text(title, color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(3.dp))
        Text(subtitle, color = C.Muted, fontSize = 15.sp, lineHeight = 20.sp)
    }
}

@Composable
private fun SettingActionRow(label: String, onClick: () -> Unit) {
    Text(
        label, color = C.Accent, fontSize = 18.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp),
    )
}

@Composable
private fun SettingChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
        if (selected) Text("✓", color = C.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SettingToggleRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = Color.White, fontSize = 18.sp, modifier = Modifier.weight(1f))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White, checkedTrackColor = C.Accent,
            ),
        )
    }
}
