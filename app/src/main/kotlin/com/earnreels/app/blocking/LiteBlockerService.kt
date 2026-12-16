package com.earnreels.app.blocking

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import com.earnreels.app.MainActivity
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class LiteBlockerService : Service() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        stopPolling()
    }
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob() + exceptionHandler)
    private var pollingJob: Job? = null

    private lateinit var preferences: UserPreferences
    private lateinit var rewardsRepo: RewardsRepository
    private lateinit var coordinator: BlockingSessionCoordinator
    private val blockerGuard = BlockerGuard()

    @Volatile
    private var isScreenOn: Boolean = true

    @Volatile
    private var lastKnownForegroundPackage: String? = null

    @Volatile
    private var lastEventQueryTimeMs: Long = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> {
                    isScreenOn = true
                    ensurePollingIfNeeded()
                }
                Intent.ACTION_SCREEN_OFF -> {
                    isScreenOn = false
                    lastKnownForegroundPackage = null
                    lastEventQueryTimeMs = 0L
                    stopPolling()
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        val db = EarnReelsDatabase.getInstance(applicationContext)
        preferences = UserPreferences(applicationContext)
        rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), preferences)
        coordinator = BlockingSessionCoordinator(
            rewardsRepo = rewardsRepo,
            blockerGuard = blockerGuard,
            scope = serviceScope,
            elapsedRealtimeMs = { SystemClock.elapsedRealtime() },
            onTriggerBlocker = { launchBlocker() }
        )

        val powerManager = getSystemService(Context.POWER_SERVICE) as? PowerManager
        isScreenOn = powerManager?.isInteractive ?: true

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_SCREEN_OFF)
        }
        registerReceiver(screenReceiver, filter)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopPolling()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }

        startForeground(NOTIFICATION_ID, buildNotification())
        ensurePollingIfNeeded()
        return START_STICKY
    }

    private fun ensurePollingIfNeeded() {
        if (!isScreenOn) return
        if (pollingJob?.isActive == true) return

        pollingJob = serviceScope.launch(Dispatchers.IO) {
            while (isScreenOn) {
                val settings = preferences.appSettingsFlow.first()
                val shouldRun = settings.blockingEnabled &&
                    settings.blockingMode == BlockingMode.LITE &&
                    (settings.liteMeterInstagram || settings.liteMeterYouTube)

                if (!shouldRun) {
                    coordinator.stopTicker()
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    break
                }

                if (LitePermissionHelper.hasUsageStatsPermission(applicationContext)) {
                    val fgPkg = queryForegroundPackage()
                    val isTarget = LiteUsageDetector.isPackageMetered(
                        packageName = fgPkg,
                        meterInstagram = settings.liteMeterInstagram,
                        meterYouTube = settings.liteMeterYouTube
                    )
                    coordinator.evaluateTarget(isTarget, settings.dailyReelsCap)
                } else {
                    coordinator.stopTicker()
                }

                delay(POLL_INTERVAL_MS)
            }
        }
    }

    private fun queryForegroundPackage(): String? {
        val usageStatsManager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return null
        val end = System.currentTimeMillis()
        val start = if (lastEventQueryTimeMs > 0L && lastKnownForegroundPackage != null) {
            minOf(end - 5_000L, lastEventQueryTimeMs - 2_000L)
        } else {
            end - INITIAL_LOOKBACK_MS
        }
        val usageEvents = usageStatsManager.queryEvents(start, end)
        val collected = mutableListOf<Pair<String, Int>>()
        if (usageEvents != null) {
            val event = UsageEvents.Event()
            while (usageEvents.hasNextEvent()) {
                usageEvents.getNextEvent(event)
                val pkg = event.packageName ?: continue
                collected.add(pkg to event.eventType)
            }
        }
        lastEventQueryTimeMs = end
        var resolved = LiteUsageDetector.resolveForegroundPackageFromEvents(
            events = collected,
            previousPackage = lastKnownForegroundPackage
        )
        if (resolved == null) {
            val stats = usageStatsManager.queryUsageStats(
                UsageStatsManager.INTERVAL_DAILY,
                end - STATS_FALLBACK_MS,
                end
            )
            resolved = stats
                ?.filter { !it.packageName.isNullOrBlank() && it.lastTimeUsed > 0L }
                ?.maxByOrNull { it.lastTimeUsed }
                ?.packageName
        }
        lastKnownForegroundPackage = resolved
        return resolved
    }

    private fun launchBlocker() {
        if (!LitePermissionHelper.hasOverlayPermission(applicationContext)) return
        val intent = Intent(this, BlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        runCatching { startActivity(intent) }
    }

    private fun stopPolling() {
        pollingJob?.cancel()
        pollingJob = null
        if (::coordinator.isInitialized) coordinator.stopTicker()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Lite Blocker",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Monitors selected apps in Lite mode without Accessibility"
            setShowBadge(false)
        }
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("EarnReels Lite Blocking Active")
            .setContentText("Monitoring selected apps without Accessibility")
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pendingIntent)
            .build()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(screenReceiver) }
        stopPolling()
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val CHANNEL_ID = "earnreels_lite_blocker"
        private const val NOTIFICATION_ID = 1003
        const val POLL_INTERVAL_MS = 2_000L
        private const val INITIAL_LOOKBACK_MS = 900_000L
        private const val STATS_FALLBACK_MS = 3_600_000L
        const val ACTION_START = "com.earnreels.app.action.START_LITE_BLOCKER"
        const val ACTION_STOP = "com.earnreels.app.action.STOP_LITE_BLOCKER"

        fun syncState(context: Context, settings: AppSettings) {
            val shouldRun = settings.blockingEnabled &&
                settings.blockingMode == BlockingMode.LITE &&
                (settings.liteMeterInstagram || settings.liteMeterYouTube)
            if (shouldRun) {
                val intent = Intent(context, LiteBlockerService::class.java).apply {
                    action = ACTION_START
                }
                runCatching { context.startForegroundService(intent) }
            } else {
                val intent = Intent(context, LiteBlockerService::class.java).apply {
                    action = ACTION_STOP
                }
                runCatching { context.stopService(intent) }
            }
        }
    }
}
