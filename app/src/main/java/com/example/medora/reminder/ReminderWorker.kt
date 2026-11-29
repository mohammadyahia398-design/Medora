package com.example.medora.reminder

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.medora.MainActivity
import com.example.medora.R
import com.example.medora.data.AppNotification
import com.example.medora.data.MedoraDatabase
import com.example.medora.widget.MedoraWidget

// Runs once a day. Sends a notification only if there are cards due for review.
class ReminderWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        return try {
            if (!ReminderScheduler.isEnabled(applicationContext)) return Result.success()
            val db = MedoraDatabase.get(applicationContext)
            val dueCount = db.cardDao().getDue(System.currentTimeMillis(), 999).size
            val openTasks = db.taskDao().countOpenOn(todayStart())
            // The notifications center keeps a line for each reminder, even if the phone
            // notification is switched off.
            if (dueCount > 0) {
                db.notificationDao().insert(AppNotification(kind = AppNotification.KIND_REVIEW, value = dueCount))
                notifyDue(dueCount)
            }
            if (openTasks > 0) {
                db.notificationDao().insert(AppNotification(kind = AppNotification.KIND_TASK, value = openTasks))
            }
            // Streak at risk: studied on the days before, nothing yet today.
            val streak = streakAtRisk(db)
            if (streak >= 2) {
                db.notificationDao().insert(AppNotification(kind = AppNotification.KIND_STREAK, value = streak))
            }
            MedoraWidget.refresh(applicationContext)
            Result.success()
        } catch (e: Exception) {
            Result.success()
        }
    }

    // Days in a row (ending yesterday) with at least one review, or 0 if today already has one.
    private suspend fun streakAtRisk(db: MedoraDatabase): Int {
        val today = todayStart()
        val days = db.statsDao().getAllLogs()
            .map { dayIndex(it.reviewedAt, today) }
            .filter { it >= 0 }
            .toSet()
        if (0 in days) return 0
        var d = 1
        var streak = 0
        while (d in days) { streak++; d++ }
        return streak
    }

    private fun dayStart(t: Long): Long = java.util.Calendar.getInstance().apply {
        timeInMillis = t
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    // Whole days back from today (local time). Rounding fixes the 23 and 25 hour days.
    private fun dayIndex(t: Long, today: Long): Int =
        Math.round((today - dayStart(t)).toDouble() / 86_400_000.0).toInt()

    private fun todayStart(): Long = java.util.Calendar.getInstance().apply {
        set(java.util.Calendar.HOUR_OF_DAY, 0)
        set(java.util.Calendar.MINUTE, 0)
        set(java.util.Calendar.SECOND, 0)
        set(java.util.Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun notifyDue(count: Int) {
        val manager = NotificationManagerCompat.from(applicationContext)
        if (!manager.areNotificationsEnabled()) return
        ReminderScheduler.ensureChannel(applicationContext)
        val intent = Intent(applicationContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val pending = PendingIntent.getActivity(
            applicationContext,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(applicationContext, ReminderScheduler.CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(applicationContext.getString(R.string.reminder_notif_title))
            .setContentText(applicationContext.getString(R.string.reminder_notif_text, count))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        try {
            manager.notify(1001, notification)
        } catch (e: SecurityException) {
            // Notification permission was removed; ignore.
        }
    }
}
