package io.github.monkeyddavid09.trackit.data

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.widget.RemoteViews
import io.github.monkeyddavid09.trackit.MainActivity
import io.github.monkeyddavid09.trackit.R

/** Home-screen Up Next widget. Opacity comes from Settings (alpha9). */
class TrackItWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        ids.forEach { id -> manager.updateAppWidget(id, views(context)) }
    }

    companion object {
        fun views(context: Context): RemoteViews {
            PrefsSanitizer.sanitize(context)
            val prefs = context.getSharedPreferences("trackit_prefs", Context.MODE_PRIVATE)
            val upNext = prefs.getString("widget_upnext", "Open TrackIt to sync")
            val count = prefs.getInt("widget_inprogress_count", 0)
            val opacity = prefs.getFloat("widget_opacity", 0.92f)
                .let { if (it.isFinite()) it.coerceIn(0.1f, 1f) else 0.92f }
            val views = RemoteViews(context.packageName, R.layout.widget_trackit)
            views.setTextViewText(R.id.widget_upnext, upNext)
            views.setTextViewText(
                R.id.widget_count,
                if (count == 1) "1 show in progress" else "$count shows in progress",
            )
            views.setInt(
                R.id.widget_root, "setBackgroundColor",
                Color.argb((opacity * 255).toInt(), 0x17, 0x18, 0x1A),
            )
            val intent = PendingIntent.getActivity(
                context, 0, Intent(context, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
            views.setOnClickPendingIntent(R.id.widget_root, intent)
            return views
        }

        fun updateAll(context: Context) {
            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val ids = manager.getAppWidgetIds(
                    ComponentName(context, TrackItWidget::class.java)
                )
                ids.forEach { manager.updateAppWidget(it, views(context)) }
            }
        }
    }
}
