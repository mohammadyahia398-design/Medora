package com.example.medora.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.medora.MainActivity
import com.example.medora.R
import com.example.medora.data.MedoraDatabase
import com.example.medora.settings.AppPrefs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Calendar
import kotlin.math.roundToInt

// Home-screen widget: cards due, day streak, reviews today. Tap opens the app.
class MedoraWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val pending = goAsync()
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                MedoraWidget.render(app, manager, ids)
            } catch (e: Exception) {
                // Keep the old widget content if the database is not ready.
            } finally {
                pending.finish()
            }
        }
    }
}

object MedoraWidget {
    // Fire and forget. Call after reviews, when the app closes and after the daily reminder.
    fun refresh(context: Context) {
        val app = context.applicationContext
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val manager = AppWidgetManager.getInstance(app)
                val ids = manager.getAppWidgetIds(ComponentName(app, MedoraWidgetProvider::class.java))
                if (ids.isNotEmpty()) render(app, manager, ids)
            } catch (e: Exception) {
                // Widget is optional; never crash the app for it.
            }
        }
    }

    suspend fun render(context: Context, manager: AppWidgetManager, ids: IntArray) {
        val db = MedoraDatabase.get(context)
        val now = System.currentTimeMillis()
        val due = db.cardDao().observeDueCount(now).first()
        val times = db.statsDao().observeReviewTimesSince(0L).first()

        val today = dayStart(now)
        val days = times.map { dayIndex(it, today) }.filter { it >= 0 }
        val daySet = days.toSet()
        val reviewedToday = days.count { it == 0 }
        // Same rule as the Home screen: from today, or from yesterday if nothing yet today.
        var d = if (0 in daySet) 0 else 1
        var streak = 0
        while (d in daySet) { streak++; d++ }

        val ctx = AppPrefs.wrap(context)
        val open = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val views = RemoteViews(context.packageName, R.layout.medora_widget).apply {
            setTextViewText(R.id.widget_due_value, due.toString())
            setTextViewText(R.id.widget_due_label, ctx.getString(R.string.widget_due))
            setTextViewText(R.id.widget_streak_value, streak.toString())
            setTextViewText(R.id.widget_streak_label, ctx.getString(R.string.widget_streak))
            setTextViewText(R.id.widget_today_value, reviewedToday.toString())
            setTextViewText(R.id.widget_today_label, ctx.getString(R.string.widget_today))
            setOnClickPendingIntent(R.id.widget_root, open)
        }
        manager.updateAppWidget(ids, views)
    }

    private fun dayStart(t: Long): Long = Calendar.getInstance().apply {
        timeInMillis = t
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // Whole days back from today (local time). Rounding fixes the 23 and 25 hour days.
    private fun dayIndex(t: Long, today: Long): Int =
        ((today - dayStart(t)).toDouble() / 86_400_000.0).roundToInt()
}
