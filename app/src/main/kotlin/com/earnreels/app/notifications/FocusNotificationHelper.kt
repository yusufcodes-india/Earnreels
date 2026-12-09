package com.earnreels.app.notifications

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.earnreels.app.MainActivity
import com.earnreels.app.features.focus.FocusTimerService
import java.util.Locale

object FocusNotificationHelper {
    const val CHANNEL_ID = "earnreels_focus_timer"
    const val NOTIFICATION_ID = 1001
    const val COMPLETION_NOTIFICATION_ID = 1002

    fun createNotificationChannel(context: Context) {
        val name = "Focus Timer"
        val descriptionText = "Displays ongoing Pomodoro focus session"
        val importance = NotificationManager.IMPORTANCE_LOW
        val channel = NotificationChannel(CHANNEL_ID, name, importance).apply {
            description = descriptionText
            setShowBadge(false)
        }
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }

    fun buildNotification(
        context: Context,
        remainingSeconds: Int,
        totalSeconds: Int,
        isPaused: Boolean
    ): Notification {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        val timeFormatted = String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)

        val pendingIntent = createMainPendingIntent(context)
        val contentTitle = if (isPaused) "Focus Timer Paused" else "Focus Session in Progress"
        val contentText = "$timeFormatted remaining"

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle(contentTitle)
            .setContentText(contentText)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(!isPaused)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .setProgress(totalSeconds, totalSeconds - remainingSeconds, false)
            .build()
    }

    fun buildStopwatchNotification(
        context: Context,
        startWallClockMillis: Long
    ): Notification {
        val pendingIntent = createMainPendingIntent(context)

        val stopIntent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_STOP_AND_FINISH
        }
        val stopPendingIntent = PendingIntent.getService(
            context,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val discardIntent = Intent(context, FocusTimerService::class.java).apply {
            action = FocusTimerService.ACTION_CANCEL
        }
        val discardPendingIntent = PendingIntent.getService(
            context,
            2,
            discardIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Focus Stopwatch Running")
            .setContentText("Counting up")
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setUsesChronometer(true)
            .setWhen(startWallClockMillis)
            .setChronometerCountDown(false)
            .setContentIntent(pendingIntent)
            .addAction(0, "Stop & finish", stopPendingIntent)
            .addAction(0, "Discard", discardPendingIntent)
            .build()
    }

    fun buildStopwatchAutoFinishNotification(
        context: Context,
        elapsedMinutes: Int,
        earnedMinutes: Int
    ): Notification {
        val pendingIntent = createMainPendingIntent(context)
        val text = if (earnedMinutes > 0) {
            "Reached ${elapsedMinutes}m limit • Earned +${earnedMinutes}m Reels time"
        } else {
            "Reached ${elapsedMinutes}m limit"
        }
        return NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("Focus Stopwatch Complete")
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun createMainPendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
