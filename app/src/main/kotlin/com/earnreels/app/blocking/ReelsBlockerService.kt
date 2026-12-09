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
import com.earnreels.app.domain.model.BlockingMode
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReelsBlockerService : AccessibilityService() {

    private val exceptionHandler = CoroutineExceptionHandler { _, _ ->
        if (::coordinator.isInitialized) coordinator.stopTicker()
    }
    private val serviceScope = CoroutineScope(Dispatchers.Main + SupervisorJob() + exceptionHandler)

    private lateinit var db: EarnReelsDatabase
    private lateinit var rewardsRepo: RewardsRepository
    private lateinit var preferences: UserPreferences
    private lateinit var coordinator: BlockingSessionCoordinator
    private val blockerGuard = BlockerGuard()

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
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return

        val packageName = event.packageName?.toString() ?: return
        if (packageName != INSTAGRAM_PACKAGE && packageName != YOUTUBE_PACKAGE) {
            if (coordinator.isWatchingMeteredTarget) {
                coordinator.stopTicker()
            }
            return
        }

        serviceScope.launch(Dispatchers.IO) {
            val settings = preferences.appSettingsFlow.first()
            if (!settings.blockingEnabled || settings.blockingMode != BlockingMode.PRECISE) {
                if (coordinator.isWatchingMeteredTarget) coordinator.stopTicker()
                return@launch
            }

            val isTargetScreen = if (settings.strictModeAppBlocking) {
                true
            } else {
                isReelsOrShortsScreen(event)
            }

            coordinator.evaluateTarget(isTargetScreen, settings.dailyReelsCap)
        }
    }

    private fun isReelsOrShortsScreen(event: AccessibilityEvent): Boolean {
        val rootNode = rootInActiveWindow ?: return false
        val pkg = event.packageName?.toString() ?: ""

        return try {
            when (pkg) {
                INSTAGRAM_PACKAGE -> findTextOrDescription(
                    rootNode,
                    listOf("reels", "reel", "watch reels", "audio for this reel", "clips_viewer")
                )
                YOUTUBE_PACKAGE -> findTextOrDescription(
                    rootNode,
                    listOf("shorts", "youtube shorts", "remix this video", "shorts_container", "reel_recycler")
                )
                else -> false
            }
        } catch (_: Exception) {
            false
        } finally {
            recycleNodeCompat(rootNode)
        }
    }

    private fun findTextOrDescription(
        node: AccessibilityNodeInfo?,
        keywords: List<String>,
        depth: Int = 0
    ): Boolean {
        if (node == null || !blockerGuard.isDepthAllowed(depth)) return false

        val text = node.text?.toString()?.lowercase()
        val desc = node.contentDescription?.toString()?.lowercase()
        val viewId = node.viewIdResourceName?.lowercase()

        for (kw in keywords) {
            if (text?.contains(kw) == true || desc?.contains(kw) == true || viewId?.contains(kw) == true) {
                return true
            }
        }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            val found = try {
                findTextOrDescription(child, keywords, depth + 1)
            } finally {
                recycleNodeCompat(child)
            }
            if (found) {
                return true
            }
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
        performGlobalAction(GLOBAL_ACTION_BACK)
        val intent = Intent(this, BlockerActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
        }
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
