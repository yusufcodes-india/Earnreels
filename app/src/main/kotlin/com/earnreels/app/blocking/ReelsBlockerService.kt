package com.earnreels.app.blocking

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.BlockingMode
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object ReelsScreenDetector {
    private val instagramViewIds = listOf(
        "clips_viewer",
        "clips_video_container",
        "clips_media_component",
        "clips_right_action_bar",
        "clips_ufi",
        "clips_author_",
        "reel_viewer"
    )
    private val instagramPlayerPhrases = listOf(
        "audio for this reel",
        "watch more reels",
        "original audio",
        "reel by ",
        "watch reels"
    )
    private val youtubeViewIds = listOf(
        "reel_recycler",
        "reel_watch",
        "shorts_container",
        "shorts_player",
        "shorts_video",
        "reel_player"
    )
    private val youtubePlayerPhrases = listOf(
        "remix this video",
        "youtube shorts"
    )

    fun matchesInstagramNode(
        text: String?,
        contentDescription: String?,
        viewIdResourceName: String?,
        isSelected: Boolean
    ): Boolean {
        val normViewId = viewIdResourceName?.lowercase()
        if (normViewId != null && instagramViewIds.any { normViewId.contains(it) }) return true

        val normText = text?.trim()?.lowercase()
        val normDesc = contentDescription?.trim()?.lowercase()
        if (normText != null && instagramPlayerPhrases.any { normText.contains(it) }) return true
        if (normDesc != null && instagramPlayerPhrases.any { normDesc.contains(it) }) return true

        return isSelected && (normText == "reels" || normDesc == "reels")
    }

    fun matchesYouTubeNode(
        text: String?,
        contentDescription: String?,
        viewIdResourceName: String?,
        isSelected: Boolean
    ): Boolean {
        val normViewId = viewIdResourceName?.lowercase()
        if (normViewId != null && youtubeViewIds.any { normViewId.contains(it) }) return true

        val normText = text?.trim()?.lowercase()
        val normDesc = contentDescription?.trim()?.lowercase()
        if (normText != null && youtubePlayerPhrases.any { normText.contains(it) }) return true
        if (normDesc != null && youtubePlayerPhrases.any { normDesc.contains(it) }) return true

        return isSelected && (normText == "shorts" || normDesc == "shorts")
    }
}

class ReelsBlockerService : AccessibilityService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        if (::coordinator.isInitialized) coordinator.stopTicker()
    }
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob() + exceptionHandler)
    private val evaluateMutex = Mutex()

    private lateinit var db: EarnReelsDatabase
    private lateinit var rewardsRepo: RewardsRepository
    private lateinit var preferences: UserPreferences
    private lateinit var coordinator: BlockingSessionCoordinator
    private val blockerGuard = BlockerGuard()

    @Volatile
    private var cachedSettings: AppSettings = AppSettings()

    override fun onCreate() {
        super.onCreate()
        db = EarnReelsDatabase.getInstance(applicationContext)
        preferences = UserPreferences(applicationContext)
        rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), preferences)
        coordinator = BlockingSessionCoordinator(
            rewardsRepo = rewardsRepo,
            blockerGuard = blockerGuard,
            scope = serviceScope,
            elapsedRealtimeMs = { SystemClock.elapsedRealtime() },
            onTriggerBlocker = { launchBlocker() }
        )
        serviceScope.launch {
            preferences.appSettingsFlow.collect { settings ->
                cachedSettings = settings
                if (!settings.blockingEnabled || settings.blockingMode != BlockingMode.PRECISE) {
                    if (coordinator.isWatchingMeteredTarget) coordinator.stopTicker()
                }
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val settings = cachedSettings
        if (!settings.blockingEnabled || settings.blockingMode != BlockingMode.PRECISE) {
            if (coordinator.isWatchingMeteredTarget) {
                coordinator.stopTicker()
            }
            return
        }

        val packageName = event.packageName?.toString() ?: return
        if (packageName != INSTAGRAM_PACKAGE && packageName != YOUTUBE_PACKAGE) {
            if (coordinator.isWatchingMeteredTarget) {
                coordinator.stopTicker()
            }
            return
        }

        // Inspect the active window synchronously on the accessibility callback thread so
        // rootInActiveWindow matches the current event without DataStore/IO races.
        val isTargetScreen = if (settings.strictModeAppBlocking) {
            true
        } else {
            isReelsOrShortsScreen(packageName)
        }

        serviceScope.launch(Dispatchers.IO) {
            evaluateMutex.withLock {
                coordinator.evaluateTarget(isTargetScreen, settings.dailyReelsCap)
            }
        }
    }

    private fun isReelsOrShortsScreen(pkg: String): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        return try {
            findMatchingNode(rootNode, pkg, depth = 0)
        } catch (_: Exception) {
            false
        } finally {
            recycleNodeCompat(rootNode)
        }
    }

    private fun findMatchingNode(
        node: AccessibilityNodeInfo?,
        pkg: String,
        depth: Int
    ): Boolean {
        if (node == null || !blockerGuard.isDepthAllowed(depth)) return false

        val matched = when (pkg) {
            INSTAGRAM_PACKAGE -> ReelsScreenDetector.matchesInstagramNode(
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                viewIdResourceName = node.viewIdResourceName,
                isSelected = node.isSelected
            )
            YOUTUBE_PACKAGE -> ReelsScreenDetector.matchesYouTubeNode(
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
                viewIdResourceName = node.viewIdResourceName,
                isSelected = node.isSelected
            )
            else -> false
        }
        if (matched) return true

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = try {
                findMatchingNode(child, pkg, depth + 1)
            } finally {
                recycleNodeCompat(child)
            }
            if (found) return true
        }
        return false
    }

    @Suppress("DEPRECATION")
    private fun recycleNodeCompat(node: AccessibilityNodeInfo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            try {
                node.recycle()
            } catch (_: Exception) {
            }
        }
    }

    private fun launchBlocker() {
        val intent = Intent(this, BlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
        performGlobalAction(GLOBAL_ACTION_BACK)
    }

    override fun onInterrupt() {
        if (::coordinator.isInitialized) coordinator.stopTicker()
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::coordinator.isInitialized) coordinator.stopTicker()
        serviceScope.cancel()
    }

    companion object {
        const val INSTAGRAM_PACKAGE = LiteUsageDetector.INSTAGRAM_PACKAGE
        const val YOUTUBE_PACKAGE = LiteUsageDetector.YOUTUBE_PACKAGE
    }
}
