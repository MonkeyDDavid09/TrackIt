package io.github.monkeyddavid09.trackit.data

import android.content.Context
import kotlinx.coroutines.CancellationException

/**
 * Alpha12 crash capture. Rohit reported alpha11.1 closing on ANY movie
 * open with no visible cause. Two jobs:
 *  1. An uncaught-exception handler that synchronously records the last
 *     crash (thread, exception, stack) before chaining to the system
 *     handler, so Settings > Support can show/share exactly what died.
 *  2. Non-fatal section-failure records: every detail enrichment section
 *     is guarded (see DetailScreen safeLaunch + fetcher wrappers), so a
 *     bad source hides its section instead of closing the app — and the
 *     failure is still recorded here for diagnosis.
 * Nothing leaves the device; the log is only shown/shared by the user.
 */
object CrashLog {
    private const val PREFS = "trackit_crash"
    private const val KEY_CRASH = "last_crash"
    private const val KEY_SECTION = "last_section_error"
    private const val MAX_CHARS = 6000

    @Volatile private var installed = false

    fun format(where: String, thread: String, t: Throwable): String =
        buildString {
            append(where).append(" on ").append(thread).append('\n')
            append(t.javaClass.name).append(": ").append(t.message ?: "").append('\n')
            append(t.stackTraceToString())
        }.take(MAX_CHARS)

    fun install(context: Context) {
        if (installed) return
        installed = true
        val app = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching {
                app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(
                        KEY_CRASH,
                        "${System.currentTimeMillis()}\n" +
                            format("Crash", thread.name, throwable),
                    )
                    .commit() // synchronous: process is about to die
            }
            if (previous != null) previous.uncaughtException(thread, throwable)
            else {
                android.os.Process.killProcess(android.os.Process.myPid())
                kotlin.system.exitProcess(10)
            }
        }
    }

    /** Record a guarded (non-fatal) section failure. Never throws. */
    fun recordSection(context: Context, where: String, t: Throwable) {
        if (t is CancellationException) return
        runCatching {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(
                    KEY_SECTION,
                    "${System.currentTimeMillis()}\n" +
                        format(where, Thread.currentThread().name, t),
                )
                .apply()
        }
    }

    fun lastCrash(context: Context): String? = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CRASH, null)
    }.getOrNull()

    fun lastSectionError(context: Context): String? = runCatching {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SECTION, null)
    }.getOrNull()

    fun clear(context: Context) {
        runCatching {
            context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().clear().apply()
        }
    }
}

/** Run a detail-section fetch so ANY failure hides the section and is
 *  recorded, instead of propagating out of LaunchedEffect and closing
 *  the app (the alpha11.1 any-movie crash class). Cancellation passes. */
suspend fun <T> guardedSection(
    context: Context, where: String, block: suspend () -> T,
): T? = try {
    block()
} catch (e: CancellationException) {
    throw e
} catch (t: Throwable) {
    CrashLog.recordSection(context, where, t)
    null
}
