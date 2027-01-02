package io.github.monkeyddavid09.trackit.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ChevronRight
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
    Box(Modifier.fillMaxSize().background(C.Bg)) {
        Starfield(Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(110.dp))
            Box(
                Modifier.size(92.dp).clip(RoundedCornerShape(24.dp))
                    .background(Color.Black)
                    .border(1.dp, C.Line, RoundedCornerShape(24.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text("▶", color = Color.White, fontSize = 32.sp)
            }
            Spacer(Modifier.height(24.dp))
            Text("TrackIt", color = C.Text, fontSize = 32.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(10.dp))
            Text(
                "Your movies and shows, exactly where you left them. Sign in with Trakt to load your library.",
                color = C.Muted, fontSize = 14.sp, lineHeight = 18.sp,
            )
            if (store.needsRelogin) {
                Spacer(Modifier.height(18.dp))
                Box(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                        .background(C.Card).border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    Text(
                        "TrackIt now uses its production Trakt app. Sign in " +
                            "once more to reconnect — your library, settings " +
                            "and downloads stay exactly as they are.",
                        color = C.Text, fontSize = 13.sp, lineHeight = 17.sp,
                    )
                }
            }
            Spacer(Modifier.height(40.dp))
            if (store.deviceUserCode != null) {
                Text("Enter this code at trakt.tv/activate", color = C.Muted, fontSize = 14.sp)
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.clip(RoundedCornerShape(16.dp)).background(C.Card)
                        .border(1.dp, C.Line, RoundedCornerShape(16.dp))
                        .padding(horizontal = 32.dp, vertical = 20.dp)
                ) {
                    Text(
                        store.deviceUserCode!!, color = C.Text,
                        fontSize = 30.sp, fontWeight = FontWeight.Bold, letterSpacing = 4.sp,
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
                    Text("Open trakt.tv/activate", color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(16.dp))
                Text("Waiting for you to approve on Trakt...", color = C.Muted, fontSize = 13.sp)
            } else {
                Box(
                    Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(999.dp))
                        .background(C.Pill)
                        .clickable(enabled = !store.loginBusy) { store.startDeviceLogin() },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (store.loginBusy) "Getting your code..." else "Login with Trakt",
                        color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
            }
            store.loginError?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = Color(0xFFE5484D), fontSize = 13.sp)
            }
            Spacer(Modifier.height(26.dp))
            Text(
                "Browse trending without login",
                color = C.Accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable { onBrowse() }.padding(10.dp),
            )
        }
    }
}

private data class SettingEntry(
    val icon: ImageVector, val title: String, val subtitle: String, val key: String,
)

@Composable
fun SettingsScreen(
    store: Store, onBack: () -> Unit, onLogin: () -> Unit,
    initialPage: String? = null, // QA screenshots
) {
    var page by remember { mutableStateOf(initialPage) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    val entries = listOf(
        SettingEntry(Icons.Filled.Sync, "Sync & backup", "Trakt, Simkl, MDBList, WeTrakr, local backup", "sync"),
        SettingEntry(Icons.Filled.SwapVert, "Import & export", "TV Time, Trakt, Simkl, Letterboxd, IMDb, any file", "import"),
        SettingEntry(Icons.Filled.Palette, "Appearance & display", "Theme, accent color, seasonal themes, display", "appearance"),
        SettingEntry(Icons.Filled.Tune, "Customization", "Default tab, content types, reorder sections", "custom"),
        SettingEntry(Icons.Filled.Public, "Language & region", "Language, region, 24-hour time, anime titles", "language"),
        SettingEntry(Icons.Filled.Settings, "Tracking & content", "Show specials, track progress as, hide caught up", "tracking"),
        SettingEntry(Icons.Filled.Settings, "Integrations", "Stremio, Nuvio, Plex, trailer, Trakt metadata", "integrations"),
        SettingEntry(Icons.Filled.Notifications, "Push notifications", "Releases, availability, and playback alerts", "notifications"),
        SettingEntry(Icons.Filled.Settings, "Privacy", "Crash reports and analytics", "privacy"),
        SettingEntry(Icons.Filled.Settings, "Storage", "Image cache and library data", "storage"),
        SettingEntry(Icons.Filled.Settings, "Support & about", "Version, feedback, licenses", "support"),
    )

    // Alpha10 back stack: settings subpage -> settings root -> profile.
    // Without this, back in a subpage fell through to the activity-level
    // handler and jumped straight to Profile.
    BackHandler(enabled = page != null) { page = null }
    BackHandler(enabled = page == null && searching) {
        searching = false; query = ""
    }

    if (page != null) {
        SettingsSubPage(store, page!!, onBack = { page = null }, onLogin = onLogin)
        return
    }

    val visible = entries.filter {
        query.isBlank() || it.title.contains(query, true) || it.subtitle.contains(query, true)
    }
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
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
                    Icon(Icons.Filled.ArrowBack, "Back", tint = C.Text)
                }
                Spacer(Modifier.width(18.dp))
                Text("Settings", color = C.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Box(
                    Modifier.size(56.dp).clip(CircleShape).border(1.dp, C.Line, CircleShape)
                        .clickable { searching = !searching; if (!searching) query = "" },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Search, "Search settings", tint = C.Text)
                }
            }
            if (searching) {
                Spacer(Modifier.height(16.dp))
                androidx.compose.material3.OutlinedTextField(
                    value = query, onValueChange = { query = it },
                    placeholder = { Text("Search settings", color = C.Muted) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                        focusedTextColor = C.Text, unfocusedTextColor = C.Text,
                        focusedBorderColor = C.Accent, unfocusedBorderColor = C.Line,
                    ),
                )
            }
            Spacer(Modifier.height(26.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp)).background(C.cardGlass)
                    .padding(vertical = 10.dp)
            ) {
                visible.forEach { e ->
                    Row(
                        Modifier.fillMaxWidth().clickable { page = e.key }
                            .padding(horizontal = 22.dp, vertical = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(e.icon, null, tint = C.Text, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(20.dp))
                        Column(Modifier.weight(1f)) {
                            Text(e.title, color = C.Text, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                            Spacer(Modifier.height(3.dp))
                            Text(e.subtitle, color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp)
                        }
                        Icon(Icons.Filled.ChevronRight, null, tint = C.Muted)
                    }
                }
                if (visible.isEmpty()) {
                    Text(
                        "No settings match \"$query\"", color = C.Muted, fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 18.dp),
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            Text(
                "TrackIt 2.0.0-alpha12",
                color = C.Muted2, fontSize = 13.sp,
                modifier = Modifier.padding(horizontal = 22.dp),
            )
        }
    }
}

@Composable
private fun SettingsSubPage(store: Store, page: String, onBack: () -> Unit, onLogin: () -> Unit) {
    val context = LocalContext.current
    var toast by remember { mutableStateOf<String?>(null) }
    var pendingExport by remember { mutableStateOf("") }
    var pendingImport by remember {
        mutableStateOf<Pair<String, List<io.github.monkeyddavid09.trackit.data.ImportEntry>>?>(null)
    }
    var showSignOut by remember { mutableStateOf(false) }
    var backupFiles by remember { mutableStateOf<List<Pair<String, Uri>>>(emptyList()) }
    var showBackups by remember { mutableStateOf(false) }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(pendingExport.toByteArray(Charsets.UTF_8))
                }
                toast = "Exported"
            }.onFailure { toast = "Export failed" }
        }
    }
    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use {
                    it.write(pendingExport.toByteArray(Charsets.UTF_8))
                }
                toast = "Exported"
            }.onFailure { toast = "Export failed" }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val name = androidx.documentfile.provider.DocumentFile
                    .fromSingleUri(context, uri)?.name ?: ""
                val text = context.contentResolver.openInputStream(uri)
                    ?.bufferedReader()?.readText().orEmpty()
                val (label, entries) =
                    io.github.monkeyddavid09.trackit.data.ImportExport.parseImport(text, name)
                if (entries.isEmpty()) toast = "No titles found in that file ($label)"
                else pendingImport = label to entries
            }.onFailure { toast = "Could not read that file" }
        }
    }
    val backupFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
                )
            }
            store.backupFolderUri = uri.toString()
            store.savePref("backup_folder", uri.toString())
            toast = "Backup folder set"
        }
    }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        toast = if (granted) "Notifications allowed" else "Notification permission denied"
    }
    fun ensureNotifPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            notifPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    fun backUpNow() {
        val folderUri = store.backupFolderUri
        if (folderUri == null) {
            pendingExport = store.backupJson()
            exportJsonLauncher.launch("trackit-backup-${java.time.LocalDate.now()}.json")
            return
        }
        runCatching {
            val folder = androidx.documentfile.provider.DocumentFile
                .fromTreeUri(context, Uri.parse(folderUri))
                ?: error("folder unavailable")
            val name = "trackit-backup-${java.time.LocalDate.now()}.json"
            folder.findFile(name)?.delete()
            val file = folder.createFile("application/json", name) ?: error("create failed")
            context.contentResolver.openOutputStream(file.uri)?.use {
                it.write(store.backupJson().toByteArray(Charsets.UTF_8))
            } ?: error("write failed")
            store.lastBackupAt = System.currentTimeMillis()
            store.savePref("last_backup_at", store.lastBackupAt)
            toast = "Backed up to your folder"
        }.onFailure { toast = "Backup failed — pick the folder again" }
    }
    fun browseBackups() {
        val folderUri = store.backupFolderUri
        if (folderUri == null) { toast = "Choose a backup folder first"; return }
        runCatching {
            val folder = androidx.documentfile.provider.DocumentFile
                .fromTreeUri(context, Uri.parse(folderUri))
            backupFiles = folder?.listFiles()
                ?.filter { (it.name ?: "").endsWith(".json") }
                ?.sortedByDescending { it.lastModified() }
                ?.map { (it.name ?: "backup.json") to it.uri }
                ?: emptyList()
            showBackups = true
            if (backupFiles.isEmpty()) toast = "No backups in that folder yet"
        }.onFailure { toast = "Could not read backup folder" }
    }

    val title = when (page) {
        "sync" -> "Sync & backup"
        "import" -> "Import & export"
        "appearance" -> "Appearance & display"
        "custom" -> "Customization"
        "language" -> "Language & region"
        "tracking" -> "Tracking & content"
        "integrations" -> "Integrations"
        "notifications" -> "Push notifications"
        "privacy" -> "Privacy"
        "storage" -> "Storage"
        else -> "Support & about"
    }
    LazyColumn(
        Modifier.fillMaxSize().background(C.Bg),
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
                    Icon(Icons.Filled.ArrowBack, "Back", tint = C.Text)
                }
                Spacer(Modifier.width(18.dp))
                Text(title, color = C.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(26.dp))
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    .clip(RoundedCornerShape(26.dp)).background(C.cardGlass)
                    .padding(horizontal = 22.dp, vertical = 12.dp)
            ) {
                when (page) {
                    "sync" -> SyncPage(
                        store,
                        onLogin = onLogin,
                        onSignOut = { showSignOut = true },
                        onPickFolder = { backupFolderLauncher.launch(null) },
                        onBackUpNow = { backUpNow() },
                        onBrowse = { browseBackups() },
                        toast = { toast = it },
                    )
                    "import" -> ImportPage(
                        store,
                        onImport = { importLauncher.launch(arrayOf("*/*")) },
                        onExportLetterboxd = {
                            pendingExport = io.github.monkeyddavid09.trackit.data.ImportExport
                                .letterboxdCsv(store)
                            exportCsvLauncher.launch("letterboxd-watched.csv")
                        },
                        onExportSpreadsheet = {
                            pendingExport = io.github.monkeyddavid09.trackit.data.ImportExport
                                .spreadsheetCsv(store)
                            exportCsvLauncher.launch("trackit-library.csv")
                        },
                        onExportBackup = {
                            pendingExport = store.backupJson()
                            exportJsonLauncher.launch("trackit-backup.json")
                        },
                    )
                    "appearance" -> AppearancePage(store) { toast = it }
                    "custom" -> CustomizationPage(store)
                    "language" -> LanguagePage(store)
                    "tracking" -> TrackingPage(store)
                    "integrations" -> IntegrationsPage(store)
                    "notifications" -> NotificationsPage(store) { ensureNotifPermission() }
                    "privacy" -> PrivacyPage(store)
                    "storage" -> StoragePage(store) { toast = it }
                    else -> SupportPage(store)
                }
            }
            val status = toast ?: store.importStatus
            status?.let {
                Spacer(Modifier.height(16.dp))
                Text(it, color = C.Accent, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 22.dp))
            }
        }
    }

    pendingImport?.let { (label, entries) ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { pendingImport = null },
            containerColor = C.Card,
            title = { Text("Import from $label?", color = C.Text) },
            text = {
                Text(
                    "${entries.size} titles found " +
                        "(${entries.count { it.watched }} watched, " +
                        "${entries.count { it.watchlist }} watchlist, " +
                        "${entries.count { it.rating > 0 }} rated). " +
                        "They will be matched on Trakt and added to your library.",
                    color = C.Muted,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    pendingImport = null
                    store.importEntries(entries, label)
                }) { Text("Import", color = C.Accent) }
            },
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { pendingImport = null }) {
                    Text("Cancel", color = C.Muted)
                }
            },
        )
    }
    if (showSignOut) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showSignOut = false },
            containerColor = C.Card,
            title = { Text("Sign out of Trakt?", color = C.Text) },
            text = {
                Text(
                    "Keep local data (posters, progress, settings) or erase " +
                        "everything TrackIt stored on this device?",
                    color = C.Muted,
                )
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = {
                    showSignOut = false
                    store.logout(); onLogin()
                }) { Text("Sign out, keep data", color = C.Accent) }
            },
            dismissButton = {
                Row {
                    androidx.compose.material3.TextButton(onClick = {
                        showSignOut = false
                        // Erase: tokens, caches, prefs, ratings/metadata.
                        store.clearRatingsCache()
                        context.getSharedPreferences("trackit_prefs", android.content.Context.MODE_PRIVATE)
                            .edit().clear().apply()
                        store.logout(); onLogin()
                    }) { Text("Erase all", color = C.Red) }
                    androidx.compose.material3.TextButton(onClick = { showSignOut = false }) {
                        Text("Cancel", color = C.Muted)
                    }
                }
            },
        )
    }
    if (showBackups && backupFiles.isNotEmpty()) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showBackups = false },
            containerColor = C.Card,
            title = { Text("Restore backup", color = C.Text) },
            text = {
                Column {
                    backupFiles.take(10).forEach { (name, uri) ->
                        Text(
                            name, color = C.Text, fontSize = 14.sp,
                            modifier = Modifier.fillMaxWidth().clickable {
                                showBackups = false
                                runCatching {
                                    val text = context.contentResolver
                                        .openInputStream(uri)?.bufferedReader()
                                        ?.readText().orEmpty()
                                    val (label, entries) = io.github.monkeyddavid09
                                        .trackit.data.ImportExport.parseImport(text, name)
                                    if (entries.isEmpty()) toast = "That backup has no titles"
                                    else pendingImport = label to entries
                                }.onFailure { toast = "Could not read backup" }
                            }.padding(vertical = 12.dp),
                        )
                    }
                }
            },
            confirmButton = {
                androidx.compose.material3.TextButton(onClick = { showBackups = false }) {
                    Text("Close", color = C.Accent)
                }
            },
        )
    }
}

@Composable
private fun SyncPage(
    store: Store, onLogin: () -> Unit, onSignOut: () -> Unit,
    onPickFolder: () -> Unit, onBackUpNow: () -> Unit, onBrowse: () -> Unit,
    toast: (String) -> Unit,
) {
    if (store.loggedIn) {
        SettingTextRow(
            "Trakt — active",
            "Signed in as @${store.profile?.username ?: ""} · library syncs with Trakt",
        )
        SettingTextRow(
            "Pending changes",
            if (store.pendingWrites > 0) "${store.pendingWrites} write(s) in flight"
            else "None — everything is synced",
        )
        SettingTextRow(
            "Last sync",
            if (store.lastSyncAt > 0) {
                java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)
                    .format(java.util.Date(store.lastSyncAt))
            } else "Not yet this install",
        )
        SettingToggleRow("Instant sync", "Refresh tracking every time you open TrackIt",
            store.instantSync) {
            store.instantSync = it; store.savePref("instant_sync", it)
        }
        SettingToggleRow("Sync deletions", "Removing titles also removes them on Trakt",
            store.syncDeletions) {
            store.syncDeletions = it; store.savePref("sync_deletions", it)
        }
        SettingToggleRow("Confirm deletions", "Ask before removing or dropping titles",
            store.confirmDeletions) {
            store.confirmDeletions = it; store.savePref("confirm_deletions", it)
        }
        SettingActionRow("Force sync now") { store.loadAll(force = true); toast("Syncing…") }
        SettingTextRow(
            "Usage",
            "${store.watchedMovies.size} movies · ${store.watchedShows.size} shows · " +
                "${store.lastEpisodes} episodes · ${store.ratingsCount} ratings · " +
                store.storageUsage(),
        )
        SettingActionRow("Sign out of Trakt") { onSignOut() }
    } else {
        SettingTextRow("Trakt", "Not signed in")
        SettingActionRow("Login with Trakt") { onLogin() }
    }
    SettingSectionLabel("Simkl")
    SettingTextRow(
        if (store.simklConnected) "Simkl — connected" else "Simkl",
        store.simklStatus,
    )
    SettingTextRow(
        "How Simkl sync works",
        "Trakt stays your main library. Simkl is additive only: " +
            "TrackIt uploads your history to Simkl and merges new marks " +
            "both ways. An empty Simkl can never wipe or replace your " +
            "Trakt library, and nothing is deleted from Simkl automatically.",
    )
    if (store.simklPin != null) {
        SettingTextRow(
            "Your Simkl PIN: ${store.simklPin}",
            "Enter it at simkl.com/pin — TrackIt is waiting for approval.",
        )
    }
    if (!store.simklConnected) {
        SettingActionRow("Connect Simkl") { store.simklConnect() }
    } else {
        store.simklPreview?.let { preview ->
            SettingTextRow(
                "First upload preview",
                "To Simkl: ${preview.moviesToUpload} movies · " +
                    "${preview.episodesToUpload} episodes · " +
                    "${preview.ratingsToUpload} ratings · " +
                    "${preview.watchlistToUpload} watchlist. " +
                    "Already on Simkl: ${preview.simklMovies} movies · " +
                    "${preview.simklShows} shows.",
            )
        }
        if (store.simklProgress >= 0f) {
            SettingTextRow(
                "Uploading to Simkl… ${(store.simklProgress * 100).toInt()}%",
                "Direction: TrackIt/Trakt → Simkl. Keep TrackIt open.",
            )
        } else {
            SettingActionRow(
                if (store.simkl.initialUploadDone) "Upload again (duplicates ignored)"
                else "Confirm — back up locally & upload to Simkl",
            ) { store.simklInitialUpload() }
        }
        if (store.simkl.lastSyncAt > 0) {
            SettingTextRow(
                "Last Simkl sync",
                java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)
                    .format(java.util.Date(store.simkl.lastSyncAt)),
            )
        }
        SettingActionRow("Disconnect Simkl") { store.simklDisconnect() }
    }
    SettingSectionLabel("Other providers")
    listOf(
        "MDBList" to "Not connected — MDBList needs a personal API key. " +
            "TrackIt ratings work without any key, so nothing to enter here.",
        "WeTrakr" to "Not connected — no public sign-in route for TrackIt yet.",
        "Google Drive backup" to "Not connected — Drive backup needs Google " +
            "sign-in for TrackIt, which isn't set up. Local folder backup below works today.",
    ).forEach { (name, note) -> SettingTextRow(name, note) }
    SettingSectionLabel("Local backup")
    SettingTextRow(
        "Backup folder",
        store.backupFolderUri?.let {
            Uri.parse(it).lastPathSegment ?: it
        } ?: "Not chosen — Back up now will ask where to save",
    )
    SettingActionRow("Choose backup folder") { onPickFolder() }
    SettingToggleRow("Automatic backup", "Back up your library to the folder on a schedule",
        store.autoBackup) {
        store.autoBackup = it; store.savePref("auto_backup", it)
        if (it && store.backupFolderUri == null) toast("Choose a backup folder first")
    }
    listOf("Daily", "Weekly", "Monthly").forEach { freq ->
        SettingChoiceRow("Back up $freq", store.backupFreq == freq) {
            store.backupFreq = freq; store.savePref("backup_freq", freq)
        }
    }
    SettingTextRow(
        "Last backup",
        if (store.lastBackupAt > 0) {
            java.text.SimpleDateFormat("d MMM yyyy, h:mm a", java.util.Locale.ENGLISH)
                .format(java.util.Date(store.lastBackupAt))
        } else "Never",
    )
    SettingActionRow("Back up now") { onBackUpNow() }
    SettingActionRow("Browse backups / restore") { onBrowse() }
}

@Composable
private fun ImportPage(
    store: Store, onImport: () -> Unit,
    onExportLetterboxd: () -> Unit, onExportSpreadsheet: () -> Unit,
    onExportBackup: () -> Unit,
) {
    SettingSectionLabel("Import")
    SettingTextRow(
        "Import from a file",
        "TV Time, Trakt, Simkl, Letterboxd, IMDb — or any CSV/JSON file. " +
            "Titles are matched on Trakt before anything is added.",
    )
    SettingActionRow("Choose import file") { onImport() }
    store.importStatus?.let { SettingTextRow("Import status", it) }
    SettingSectionLabel("Export")
    SettingTextRow("Letterboxd CSV", "Watched movies with your ratings, Letterboxd format")
    SettingActionRow("Export Letterboxd CSV") { onExportLetterboxd() }
    SettingTextRow("Spreadsheet CSV", "Whole library — watched, watchlist, dropped")
    SettingActionRow("Export spreadsheet CSV") { onExportSpreadsheet() }
    SettingTextRow("TrackIt backup JSON", "Full library backup you can restore later")
    SettingActionRow("Export backup JSON") { onExportBackup() }
}

@Composable
private fun AppearancePage(store: Store, toast: (String) -> Unit) {
    val context = LocalContext.current
    SettingSectionLabel("Theme")
    listOf("Light", "Dark", "AMOLED", "System").forEach { theme ->
        SettingChoiceRow(theme, store.themeName == theme) {
            store.themeName = theme; store.savePref("theme", theme)
        }
    }
    SettingSectionLabel("Accent color")
    val accents = listOf(
        "Blue" to Color(0xFFA8C7FA), "Purple" to Color(0xFFC4A8FA),
        "Pink" to Color(0xFFF7A8C4), "Green" to Color(0xFF7BD88F),
        "Orange" to Color(0xFFFFB84D), "Red" to Color(0xFFFF8A80),
        "Teal" to Color(0xFF7FE3D0),
    )
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        accents.forEach { (name, color) ->
            Box(
                Modifier.size(34.dp).clip(CircleShape).background(color)
                    .border(
                        if (store.accentName == name) 3.dp else 1.dp,
                        if (store.accentName == name) C.Text else C.Line, CircleShape,
                    )
                    .clickable {
                        store.accentName = name; store.savePref("accent", name)
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (store.accentName == name) {
                    Icon(Icons.Filled.Check, name, tint = Color.Black, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
    SettingChoiceRow("Accent from wallpaper", store.accentName == "Wallpaper") {
        store.accentName = "Wallpaper"; store.savePref("accent", "Wallpaper")
    }
    SettingSectionLabel("Per-service accent")
    listOf("Trakt", "IMDb", "Moctale").forEach { service ->
        SettingChoiceRow("$service accent", store.accentName == service) {
            store.accentName = service; store.savePref("accent", service)
        }
    }
    SettingSectionLabel("Seasonal themes")
    listOf("Off", "Auto", "Diwali", "Christmas", "Halloween", "Spring").forEach { season ->
        SettingChoiceRow(season, store.seasonalTheme == season) {
            store.seasonalTheme = season; store.savePref("seasonal_theme", season)
        }
    }
    // Alpha10: app-icon variants removed — alias switching broke launch
    // on Realme. The launcher icon is fixed; nothing to choose here.
    SettingSectionLabel("Display")
    SettingToggleRow("Liquid Glass", "Translucent glass cards and bottom bar",
        store.liquidGlass) {
        store.liquidGlass = it; store.savePref("liquid_glass", it)
    }
    SettingToggleRow("Background gradients", "Starfield gradient behind library screens",
        store.bgGradients) {
        store.bgGradients = it; store.savePref("bg_gradients", it)
    }
    SettingToggleRow("Haptic feedback", "Vibrate on tab taps", store.haptics) {
        store.haptics = it; store.savePref("haptics", it)
    }
    SettingSectionLabel("Status badges on posters")
    SettingToggleRow("Your rating badge", "", store.badgeRating) {
        store.badgeRating = it; store.savePref("badge_rating", it)
    }
    SettingToggleRow("Watched check badge", "", store.badgeCheck) {
        store.badgeCheck = it; store.savePref("badge_check", it)
    }
    SettingToggleRow("Watchlist bookmark badge", "", store.badgeBookmark) {
        store.badgeBookmark = it; store.savePref("badge_bookmark", it)
    }
    SettingToggleRow("Favourite heart badge", "", store.badgeHeart) {
        store.badgeHeart = it; store.savePref("badge_heart", it)
    }
    SettingSectionLabel("Home-screen widget")
    SettingTextRow(
        "Widget opacity",
        "Up Next widget background — ${(store.widgetOpacity * 100).toInt()}%",
    )
    androidx.compose.material3.Slider(
        value = store.widgetOpacity,
        onValueChange = {
            store.widgetOpacity = it; store.savePref("widget_opacity", it)
        },
        onValueChangeFinished = {
            io.github.monkeyddavid09.trackit.data.TrackItWidget.updateAll(context)
        },
        valueRange = 0.1f..1f,
        colors = androidx.compose.material3.SliderDefaults.colors(
            thumbColor = C.Accent, activeTrackColor = C.Accent,
        ),
    )
}

@Composable
private fun CustomizationPage(store: Store) {
    SettingSectionLabel("Default tab")
    listOf("home" to "Home", "library" to "Library", "search" to "Search", "profile" to "Profile")
        .forEach { (key, label) ->
            SettingChoiceRow(label, store.defaultTab == key) {
                store.defaultTab = key; store.savePref("default_tab", key)
            }
        }
    SettingSectionLabel("Default category")
    listOf("Movies", "Shows").forEach { cat ->
        SettingChoiceRow(cat, store.defaultCategory == cat) {
            store.defaultCategory = cat; store.savePref("default_category", cat)
        }
    }
    ReorderSection(
        "Content types", store.contentOrder,
        onMove = { i, d -> store.moveOrder("content", i, d) },
        hidden = store.contentHidden,
        onToggleVisible = { store.toggleContentType(it) },
    )
    ReorderSection(
        "Action buttons", store.actionOrder,
        onMove = { i, d -> store.moveOrder("actions", i, d) },
    )
    ReorderSection(
        "Progress tabs", store.progressTabOrder,
        onMove = { i, d -> store.moveOrder("progress", i, d) },
    )
    ReorderSection(
        "Profile sections", store.profileSectionOrder,
        onMove = { i, d -> store.moveOrder("profile", i, d) },
    )
    ReorderSection(
        "Ratings order", store.ratingsOrder,
        onMove = { i, d -> store.moveOrder("ratings", i, d) },
    )
    ReorderSection(
        "Detail sections", store.detailSectionOrder,
        onMove = { i, d -> store.moveOrder("detail", i, d) },
    )
    SettingTextRow(
        "Moctale Meter",
        "Always sits directly below the ratings row on detail pages.",
    )
}

@Composable
private fun LanguagePage(store: Store) {
    SettingSectionLabel("Language")
    listOf("English", "Hindi", "Tamil", "Telugu", "Malayalam", "Kannada", "Bengali", "Marathi")
        .forEach { lang ->
            SettingChoiceRow(lang, store.language == lang) {
                store.language = lang; store.savePref("language", lang)
            }
        }
    SettingTextRow(
        "About language",
        "Applies to dates and metadata preference. TrackIt's own labels stay English for now.",
    )
    SettingSectionLabel("Region")
    listOf("India", "United States", "United Kingdom", "Canada", "Australia", "UAE", "Singapore")
        .forEach { region ->
            SettingChoiceRow(region, store.region == region) {
                store.region = region; store.savePref("region", region)
            }
        }
    SettingToggleRow("24-hour time", "Show times like 22:00 instead of 10:00 PM",
        store.use24h) {
        store.use24h = it; store.savePref("use24h", it)
    }
    SettingSectionLabel("Anime title language")
    listOf("English", "Romaji", "Native").forEach { lang ->
        SettingChoiceRow(lang, store.animeTitleLang == lang) {
            store.animeTitleLang = lang; store.savePref("anime_title_lang", lang)
        }
    }
    SettingToggleRow("Ignore articles in sort", "\"The Chaser\" sorts under C, not T",
        store.ignoreArticles) {
        store.ignoreArticles = it; store.savePref("ignore_articles", it)
    }
}

@Composable
private fun TrackingPage(store: Store) {
    SettingToggleRow("Show specials", "Season 0 specials in season lists",
        store.showSpecials) {
        store.showSpecials = it; store.savePref("show_specials", it)
    }
    SettingSectionLabel("Track progress as")
    listOf("Episodes", "Percentage").forEach { mode ->
        SettingChoiceRow(mode, store.trackProgressAs == mode) {
            store.trackProgressAs = mode; store.savePref("track_progress_as", mode)
        }
    }
    SettingToggleRow(
        "Hide filler episodes",
        "Anime detail hides Filler/Recap episodes (badges stay on Canon/Mixed). " +
            "Nothing is auto-skipped or deleted.",
        store.hideFiller,
    ) {
        store.hideFiller = it; store.savePref("hide_filler", it)
    }
    SettingToggleRow(
        "Hide Caught Up",
        "Off shows caught-up returning shows in their own Watching section",
        store.hideCaughtUp,
    ) {
        store.hideCaughtUp = it; store.savePref("hide_caught_up", it)
    }
}

@Composable
private fun IntegrationsPage(store: Store) {
    SettingToggleRow("Show Stremio button", "Open titles in Stremio from detail pages",
        store.showStremio) {
        store.showStremio = it; store.savePref("btn_stremio", it)
    }
    SettingToggleRow("Show Nuvio button", "Find titles on Nuvio from detail pages",
        store.showNuvio) {
        store.showNuvio = it; store.savePref("btn_nuvio", it)
    }
    SettingToggleRow("Show Plex button", "Search titles on Plex from detail pages",
        store.showPlex) {
        store.showPlex = it; store.savePref("btn_plex", it)
    }
    SettingToggleRow("In-app trailer playback", "Play YouTube trailers inside TrackIt",
        store.inAppTrailer) {
        store.inAppTrailer = it; store.savePref("inapp_trailer", it)
    }
    SettingToggleRow(
        "Use Trakt for metadata",
        "Off (recommended): TMDB artwork and details, Trakt only for tracking. " +
            "On: posters and details come from Trakt.",
        store.useTraktMetadata,
    ) {
        store.useTraktMetadata = it; store.savePref("use_trakt_metadata", it)
    }
}

@Composable
private fun NotificationsPage(store: Store, ensurePermission: () -> Unit) {
    fun toggle(set: (Boolean) -> Unit): (Boolean) -> Unit = { value ->
        set(value)
        if (value) ensurePermission()
    }
    SettingToggleRow("Upcoming episodes", "New episodes of shows you follow",
        store.notifEpisodes, toggle {
            store.notifEpisodes = it; store.savePref("notif_episodes", it)
        })
    SettingToggleRow("Upcoming movies", "Watchlist movies releasing soon",
        store.notifMovies, toggle {
            store.notifMovies = it; store.savePref("notif_movies", it)
        })
    SettingToggleRow("On-hold reminders", "In-progress shows untouched for 2 weeks",
        store.notifOnHold, toggle {
            store.notifOnHold = it; store.savePref("notif_onhold", it)
        })
    SettingToggleRow("Watchlist not started", "Weekly nudge for unstarted watchlist titles",
        store.notifWatchlist, toggle {
            store.notifWatchlist = it; store.savePref("notif_watchlist_enabled", it)
        })
    SettingToggleRow("Availability", "When a watchlist movie releases",
        store.notifAvailability, toggle {
            store.notifAvailability = it; store.savePref("notif_availability", it)
        })
    SettingToggleRow(
        "Followed people",
        "Stored, but TrackIt has no followed-people feed yet — nothing will send",
        store.notifFollowed, toggle {
            store.notifFollowed = it; store.savePref("notif_followed", it)
        })
    SettingToggleRow(
        "Now playing",
        "Stored, but TrackIt can't see playback in other apps — nothing will send",
        store.notifNowPlaying, toggle {
            store.notifNowPlaying = it; store.savePref("notif_nowplaying", it)
        })
    SettingSectionLabel("When to notify")
    listOf("8:00 AM", "9:00 AM", "12:00 PM", "6:00 PM", "9:00 PM").forEach { time ->
        SettingChoiceRow(time, store.notifyTime == time) {
            store.notifyTime = time; store.savePref("notify_time", time)
        }
    }
}

@Composable
private fun PrivacyPage(store: Store) {
    SettingToggleRow(
        "Crash reports",
        "Share anonymous crash data to help fix bugs faster. " +
            "Stored on this device — TrackIt sends nothing today.",
        store.crashReports,
    ) {
        store.crashReports = it; store.savePref("crash_reports", it)
    }
    SettingToggleRow(
        "Analytics",
        "Anonymous usage analytics. Stored on this device — TrackIt sends nothing today.",
        store.analytics,
    ) {
        store.analytics = it; store.savePref("analytics", it)
    }
    SettingTextRow(
        "Your data",
        "Library and tracking live on Trakt. Tokens stay in Android Keystore; " +
            "no API keys are asked for or stored.",
    )
}

@Composable
private fun StoragePage(store: Store, toast: (String) -> Unit) {
    SettingTextRow("Storage usage", store.storageUsage())
    SettingActionRow("Clear image cache") {
        store.clearImageCache { toast(it) }
    }
    SettingActionRow("Clear ratings & metadata cache") {
        store.clearRatingsCache()
        toast("Ratings cache cleared — scores refetch on next detail open")
    }
    SettingTextRow(
        "Library database",
        "Cached Trakt responses for instant opening. Signing out clears it.",
    )
}

@Composable
private fun SupportPage(store: Store) {
    val context = LocalContext.current
    SettingTextRow("TrackIt 2.0.0-alpha12", "Movie & show tracking, Cinopsys-style")
    SettingActionRow("Share TrackIt with your circle") {
        shareTrackItApp(context)
    }
    SettingActionRow("GitHub — MonkeyDDavid09/TrackIt") {
        runCatching {
            context.startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/MonkeyDDavid09/TrackIt"))
            )
        }
    }
    SettingActionRow("Report a bug / feedback") {
        runCatching {
            context.startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://github.com/MonkeyDDavid09/TrackIt/issues")
                )
            )
        }
    }
    SettingTextRow(
        "Data sources",
        "Trakt (library & tracking), TMDB-derived artwork via Cinemeta/Metahub, " +
            "IMDb/Metacritic/Rotten Tomatoes/AniList/TVmaze ratings, Moctale Meter, " +
            "JustWatch availability, Wikipedia/Wikidata/Sacnilk box office. " +
            "No API keys needed.",
    )
    // Alpha12: last crash / guarded section failure, shareable for
    // diagnosis. Nothing is sent anywhere unless the user shares it.
    val lastCrash = io.github.monkeyddavid09.trackit.data.CrashLog.lastCrash(context)
    val lastSection = io.github.monkeyddavid09.trackit.data.CrashLog.lastSectionError(context)
    if (lastCrash != null || lastSection != null) {
        SettingActionRow("Share last crash / error log") {
            val text = listOfNotNull(
                lastCrash?.let { "LAST CRASH\n$it" },
                lastSection?.let { "LAST SECTION ERROR (app stayed open)\n$it" },
            ).joinToString("\n\n")
            runCatching {
                context.startActivity(
                    Intent.createChooser(
                        Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "TrackIt crash log")
                            putExtra(Intent.EXTRA_TEXT, text)
                        },
                        "Share crash log",
                    )
                )
            }
        }
        SettingActionRow("Clear crash log") {
            io.github.monkeyddavid09.trackit.data.CrashLog.clear(context)
        }
    } else {
        SettingTextRow("Crash log", "No crashes recorded on this device.")
    }
    SettingTextRow(
        "Licenses",
        "Built with Kotlin, Jetpack Compose, Coil, OkHttp, Room and WorkManager " +
            "(Apache-2.0 / MIT). Artwork belongs to its owners.",
    )
}

@Composable
private fun SettingSectionLabel(label: String) {
    Text(
        label, color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 20.dp, bottom = 4.dp),
    )
}

@Composable
private fun ReorderSection(
    title: String, items: List<String>,
    onMove: (Int, Int) -> Unit,
    hidden: Set<String> = emptySet(),
    onToggleVisible: ((String) -> Unit)? = null,
) {
    SettingSectionLabel(title)
    items.forEachIndexed { index, name ->
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                name, color = if (name in hidden) C.Muted2 else C.Text,
                fontSize = 15.sp, modifier = Modifier.weight(1f),
            )
            if (onToggleVisible != null) {
                Text(
                    if (name in hidden) "Show" else "Hide",
                    color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.clickable { onToggleVisible(name) }
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                )
            }
            Text(
                "↑", color = if (index == 0) C.Muted2 else C.Accent,
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(enabled = index > 0) { onMove(index, -1) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
            Text(
                "↓", color = if (index == items.lastIndex) C.Muted2 else C.Accent,
                fontSize = 18.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.clickable(enabled = index < items.lastIndex) {
                    onMove(index, 1)
                }.padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun SettingTextRow(title: String, subtitle: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 14.dp)) {
        Text(title, color = C.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(3.dp))
            Text(subtitle, color = C.Muted, fontSize = 13.sp, lineHeight = 17.sp)
        }
    }
}

@Composable
private fun SettingActionRow(label: String, onClick: () -> Unit) {
    Text(
        label, color = C.Accent, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 16.dp),
    )
}

@Composable
private fun SettingChoiceRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, color = C.Text, fontSize = 15.sp, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(Icons.Filled.Check, "Selected", tint = C.Accent, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    label: String, subtitle: String, checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, color = C.Text, fontSize = 15.sp)
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(subtitle, color = C.Muted, fontSize = 12.sp, lineHeight = 16.sp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = C.Accent,
            ),
        )
    }
}
