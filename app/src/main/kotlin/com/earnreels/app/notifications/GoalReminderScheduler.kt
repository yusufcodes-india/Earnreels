package com.earnreels.app.notifications

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.earnreels.app.MainActivity
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

object GoalReminderScheduler {
    private const val CHANNEL_ID = "earnreels_goal_reminders"
    const val EXTRA_GOAL_ID = "goal_id"
    const val EXTRA_GOAL_TITLE = "goal_title"
    const val EXTRA_HOUR = "reminder_hour"
    const val EXTRA_MINUTE = "reminder_minute"

    fun computeNextTriggerMillis(
        hour: Int,
        minute: Int,
        now: ZonedDateTime = ZonedDateTime.now()
    ): Long {
        var next = now
            .withHour(hour.coerceIn(0, 23))
            .withMinute(minute.coerceIn(0, 59))
            .withSecond(0)
            .withNano(0)
        if (!next.isAfter(now)) {
            next = next.plusDays(1)
        }
        return next.toInstant().toEpochMilli()
    }

    fun schedule(
        context: Context,
        goalId: Long,
        title: String,
        hour: Int,
        minute: Int
    ) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val triggerAt = computeNextTriggerMillis(hour, minute)
        val pendingIntent = createPendingIntent(appContext, goalId, title, hour, minute)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pendingIntent)
    }

    fun cancel(context: Context, goalId: Long) {
        val appContext = context.applicationContext
        val alarmManager = appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createPendingIntent(appContext, goalId, "", 0, 0)
        alarmManager.cancel(pendingIntent)
    }

    private fun createPendingIntent(
        context: Context,
        goalId: Long,
        title: String,
        hour: Int,
        minute: Int
    ): PendingIntent {
        val intent = Intent(context, GoalReminderReceiver::class.java).apply {
            action = "com.earnreels.app.action.GOAL_REMINDER_$goalId"
            putExtra(EXTRA_GOAL_ID, goalId)
            putExtra(EXTRA_GOAL_TITLE, title)
            putExtra(EXTRA_HOUR, hour)
            putExtra(EXTRA_MINUTE, minute)
        }
        return PendingIntent.getBroadcast(
            context,
            (goalId % Int.MAX_VALUE).toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showNotification(
        context: Context,
        goalId: Long,
        title: String,
        remainingMinutes: Int
    ) {
        val appContext = context.applicationContext
        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Goal Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Reminders for your daily study & health goals"
        }
        manager.createNotificationChannel(channel)

        val tapIntent = PendingIntent.getActivity(
            appContext,
            (goalId % Int.MAX_VALUE).toInt(),
            Intent(appContext, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val body = if (remainingMinutes > 0) {
            "$remainingMinutes min remaining today"
        } else {
            "Time to work on your goal"
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Goal reminder: $title")
            .setContentText(body)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(tapIntent)
            .build()

        manager.notify(2000 + (goalId % 10_000).toInt(), notification)
    }
}

class GoalReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val goalId = intent.getLongExtra(GoalReminderScheduler.EXTRA_GOAL_ID, -1L)
        if (goalId <= 0L) return
        val fallbackTitle = intent.getStringExtra(GoalReminderScheduler.EXTRA_GOAL_TITLE).orEmpty()
        val hour = intent.getIntExtra(GoalReminderScheduler.EXTRA_HOUR, 9)
        val minute = intent.getIntExtra(GoalReminderScheduler.EXTRA_MINUTE, 0)

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val appContext = context.applicationContext
                val db = EarnReelsDatabase.getInstance(appContext)
                val prefs = UserPreferences(appContext)
                val reminders = prefs.goalRemindersFlow.first()
                val reminder = reminders[goalId]
                val goal = db.studyGoalDao().getGoalById(goalId)

                if (goal != null && !goal.isCompleted) {
                    val remaining = (goal.targetMinutes - goal.completedMinutes).coerceAtLeast(0)
                    GoalReminderScheduler.showNotification(
                        context = appContext,
                        goalId = goalId,
                        title = goal.title.ifBlank { fallbackTitle },
                        remainingMinutes = remaining
                    )
                }

                if (goal != null && reminder != null && reminder.enabled) {
                    GoalReminderScheduler.schedule(
                        context = appContext,
                        goalId = goalId,
                        title = goal.title.ifBlank { fallbackTitle },
                        hour = hour,
                        minute = minute
                    )
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
