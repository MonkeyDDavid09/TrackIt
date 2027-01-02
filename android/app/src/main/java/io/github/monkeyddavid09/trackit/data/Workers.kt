package io.github.monkeyddavid09.trackit.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.github.monkeyddavid09.trackit.MainActivity
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/**
 * Push notifications + automatic local backup via WorkManager (alpha9).
 * The worker reads the snapshot Store persists after each sync
 * (calendar/in-progress/watchlist) — it never invents releases.
 * Followed-people / now-playing have no data source in TrackIt yet;
 * their toggles are stored and the worker honestly skips them.
 */
object WorkScheduler {
    fun scheduleNotifications(context: Context, enabled: Boolean) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork("trackit_notifications")
            return
        }
        val req = PeriodicWorkRequestBuilder<NotifyWorker>(6, TimeUnit.HOURS).build()
        wm.enqueueUniquePeriodicWork(
            "trackit_notifications", ExistingPeriodicWorkPolicy.UPDATE, req,
        )
    }

    fun scheduleAutoBackup(context: Context, enabled: Boolean, freq: String) {
        val wm = WorkManager.getInstance(context)
        if (!enabled) {
            wm.cancelUniqueWork("trackit_auto_backup")
            return
        }
        val days = when (freq) { "Daily" -> 1L; "Monthly" -> 30L; else -> 7L }
        val req = PeriodicWorkRequestBuilder<BackupWorker>(days, TimeUnit.DAYS).build()
        wm.enqueueUniquePeriodicWork(
            "trackit_auto_backup", ExistingPeriodicWorkPolicy.UPDATE, req,
        )
    }
}

private fun notifyHour(prefs: android.content.SharedPreferences): Int {
    val raw = prefs.getString("notify_time", "9:00 AM") ?: "9:00 AM"
    val hour = raw.substringBefore(":").trim().toIntOrNull() ?: 9
    return when {
        raw.contains("PM", true) && hour < 12 -> hour + 12
        raw.contains("AM", true) && hour == 12 -> 0
        else -> hour
    }
}

class NotifyWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        PrefsSanitizer.sanitize(applicationContext)
        val prefs = applicationContext
            .getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
        // Respect "when to notify": only fire at/after the chosen hour,
        // once per topic per day.
        if (LocalTime.now().hour < notifyHour(prefs)) return Result.success()
        val today = LocalDate.now().toString()
        val tomorrow = LocalDate.now().plusDays(1).toString()

        fun oncePerDay(key: String): Boolean {
            val stamp = prefs.getString("notif_sent_$key", null)
            if (stamp == today) return false
            prefs.edit().putString("notif_sent_$key", today).apply()
            return true
        }

        val calendar = runCatching {
            JsonParser.parseString(prefs.getString("notif_calendar", "[]"))
                as? JsonArray
        }.getOrNull()?.toList()?.mapNotNull { it as? JsonObject } ?: emptyList()

        if (prefs.getBoolean("notif_episodes", false) && oncePerDay("episodes")) {
            val due = calendar.filter {
                it.s("type") == "show" && it.s("date") in setOf(today, tomorrow)
            }
            due.take(3).forEach { e ->
                val whenLabel = if (e.s("date") == today) "today" else "tomorrow"
                post(
                    "New episode $whenLabel",
                    "${e.s("title")} S${e.i("season")}E${e.i("episode")}" +
                        (e.s("episode_title")?.let { " — $it" } ?: ""),
                    e.hashCode(),
                )
            }
        }
        if ((prefs.getBoolean("notif_movies", false) ||
                prefs.getBoolean("notif_availability", false)) && oncePerDay("movies")
        ) {
            val due = calendar.filter {
                it.s("type") == "movie" && it.s("date") in setOf(today, tomorrow)
            }
            due.take(3).forEach { e ->
                post(
                    if (e.s("date") == today) "Out today" else "Out tomorrow",
                    e.s("title") ?: "A watchlist movie",
                    e.hashCode(),
                )
            }
        }
        if (prefs.getBoolean("notif_onhold", false) && oncePerDay("onhold")) {
            val cutoff = LocalDate.now().minusDays(14).toString()
            (prefs.getString("notif_inprogress", "") ?: "")
                .split("|").filter { it.isNotBlank() }
                .map { it.split("::") }
                .filter { parts -> parts.size >= 2 && parts[1].take(10) in "2000-01-01"..cutoff }
                .take(2)
                .forEach { parts ->
                    post("Still in progress", "${parts[0]} — pick up where you left off",
                        parts[0].hashCode())
                }
        }
        if (prefs.getBoolean("notif_watchlist_enabled", false) &&
            LocalDate.now().dayOfWeek.value == 1 && oncePerDay("watchlist")
        ) {
            val stale = (prefs.getString("notif_watchlist_titles", "") ?: "")
                .split("|").filter { it.isNotBlank() }
            if (stale.isNotEmpty()) {
                post("Watchlist waiting", "${stale.first()} and ${stale.size - 1} more not started",
                    4242)
            }
        }
        // notif_followed / notif_nowplaying: no data source yet — stored
        // toggles, worker skips (labelled honestly in Settings).
        return Result.success()
    }

    private fun post(title: String, text: String, id: Int) {
        val nm = applicationContext
            .getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel("trackit_releases") == null) {
            nm.createNotificationChannel(
                NotificationChannel(
                    "trackit_releases", "Releases & reminders",
                    NotificationManager.IMPORTANCE_DEFAULT,
                )
            )
        }
        val intent = PendingIntent.getActivity(
            applicationContext, 0,
            Intent(applicationContext, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(applicationContext, "trackit_releases")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(intent)
            .setAutoCancel(true)
            .build()
        runCatching { nm.notify(id, notification) }
    }
}

class BackupWorker(context: Context, params: WorkerParameters) :
    CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        PrefsSanitizer.sanitize(applicationContext)
        val prefs = applicationContext
            .getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
        val folderUri = prefs.getString("backup_folder", null) ?: return Result.success()
        val snapshot = prefs.getString("backup_snapshot", null) ?: return Result.success()
        return runCatching {
            val folder = runCatching { DocumentFile.fromTreeUri(applicationContext, Uri.parse(folderUri)) }.getOrNull()
                ?: return Result.success()
            val name = "trackit-backup-${LocalDate.now()}.json"
            folder.findFile(name)?.delete()
            val file = folder.createFile("application/json", name)
                ?: return Result.retry()
            applicationContext.contentResolver.openOutputStream(file.uri)?.use {
                it.write(snapshot.toByteArray(Charsets.UTF_8))
            } ?: return Result.retry()
            prefs.edit().putLong("last_backup_at", System.currentTimeMillis()).apply()
            Result.success()
        }.getOrDefault(Result.retry())
    }
}
