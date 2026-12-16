package com.earnreels.app.blocking

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.earnreels.app.MainActivity
import com.earnreels.app.data.preferences.UserPreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

object PaymentPauseScheduler {
    private const val CHANNEL_ID = "earnreels_payment_pause"
    const val NOTIFICATION_ID = 1004
    private const val WORK_NAME = "earnreels_payment_pause_resume"
    const val ACTION_RESUME_FROM_PAUSE = "com.earnreels.app.action.RESUME_FROM_PAYMENT_PAUSE"

    fun computeResumeTimestamp(nowMillis: Long, durationMinutes: Int): Long {
        return nowMillis + durationMinutes.coerceAtLeast(1) * 60_000L
    }

    fun isPauseExpired(pauseUntilMillis: Long?, nowMillis: Long): Boolean {
        return pauseUntilMillis != null && pauseUntilMillis > 0L && nowMillis >= pauseUntilMillis
    }

    fun pauseForPayments(
        context: Context,
        durationMinutes: Int?,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        val appContext = context.applicationContext
        val untilMillis = durationMinutes?.let { computeResumeTimestamp(nowMillis, it) } ?: Long.MAX_VALUE

        AccessibilitySecureToggle.setServiceEnabled(appContext, false)

        CoroutineScope(Dispatchers.IO).launch {
            val prefs = UserPreferences(appContext)
            prefs.setBlockingEnabled(false)
            prefs.setPaymentPauseUntilMillis(untilMillis)
            val updated = prefs.appSettingsFlow.first()
            LiteBlockerService.syncState(appContext, updated)
        }

        showPausedNotification(appContext, durationMinutes, untilMillis)

        if (durationMinutes != null) {
            scheduleResume(appContext, durationMinutes, untilMillis)
        } else {
            cancelScheduledResume(appContext)
        }
    }

    fun resumeFromPause(context: Context) {
        val appContext = context.applicationContext
        cancelScheduledResume(appContext)
        AccessibilitySecureToggle.setServiceEnabled(appContext, true)

        CoroutineScope(Dispatchers.IO).launch {
            val prefs = UserPreferences(appContext)
            prefs.setBlockingEnabled(true)
            prefs.setPaymentPauseUntilMillis(null)
            val updated = prefs.appSettingsFlow.first()
            LiteBlockerService.syncState(appContext, updated)
        }

        val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.cancel(NOTIFICATION_ID)
    }

    private fun scheduleResume(context: Context, durationMinutes: Int, triggerAtMillis: Long) {
        val work = OneTimeWorkRequestBuilder<PaymentPauseResumeWorker>()
            .setInitialDelay(durationMinutes.toLong(), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_NAME,
            ExistingWorkPolicy.REPLACE,
            work
        )

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val pendingIntent = createResumePendingIntent(context)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
    }

    private fun cancelScheduledResume(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_NAME)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        alarmManager.cancel(createResumePendingIntent(context))
    }

    private fun showPausedNotification(context: Context, durationMinutes: Int?, untilMillis: Long) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Payment Pause Status",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Notifies when EarnReels blocking is paused for payments"
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)

        val body = if (durationMinutes != null && untilMillis < Long.MAX_VALUE) {
            val formatted = Instant.ofEpochMilli(untilMillis)
                .atZone(ZoneId.systemDefault())
                .toLocalTime()
                .format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault()))
            "Paused for payments until $formatted"
        } else {
            "Paused for payments until you resume"
        }

        val mainPendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setContentTitle("EarnReels Blocking Paused")
            .setContentText(body)
            .setSmallIcon(android.R.drawable.ic_media_pause)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(mainPendingIntent)
            .addAction(0, "Resume now", createResumePendingIntent(context))
            .build()

        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun createResumePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, PaymentPauseReceiver::class.java).apply {
            action = ACTION_RESUME_FROM_PAUSE
        }
        return PendingIntent.getBroadcast(
            context,
            401,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}

class PaymentPauseReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action == PaymentPauseScheduler.ACTION_RESUME_FROM_PAUSE) {
            PaymentPauseScheduler.resumeFromPause(context)
        }
    }
}

class PaymentPauseResumeWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        PaymentPauseScheduler.resumeFromPause(applicationContext)
        return Result.success()
    }
}
