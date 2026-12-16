package com.earnreels.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.earnreels.app.blocking.EarnReelsTileService
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.remote.GoogleTasksSyncManager
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.ui.theme.EarnReelsTheme
import com.earnreels.app.worker.MidnightResetWorker
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val dateChangedReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            TodayProvider.shared.refresh()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        TodayProvider.shared.refresh()
        // Ensure midnight reset worker is scheduled
        MidnightResetWorker.scheduleMidnightReset(applicationContext)
        handleGoogleOAuthRedirect(intent)

        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_DATE_CHANGED)
            addAction(Intent.ACTION_TIME_CHANGED)
            addAction(Intent.ACTION_TIMEZONE_CHANGED)
        }
        ContextCompat.registerReceiver(
            this,
            dateChangedReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val isHealthRationaleIntent = intent?.action == ACTION_SHOW_PERMISSIONS_RATIONALE ||
            intent?.action == ACTION_VIEW_PERMISSION_USAGE
        val openSettingsFromTile = intent?.getBooleanExtra(EarnReelsTileService.EXTRA_OPEN_SETTINGS, false) == true

        setContent {
            EarnReelsTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainNavigation(
                        initialKey = when {
                            isHealthRationaleIntent -> HealthRationaleNavKey
                            openSettingsFromTile -> SettingsNavKey
                            else -> TodayNavKey
                        }
                    )
                }
            }
        }
    }

    companion object {
        private const val ACTION_SHOW_PERMISSIONS_RATIONALE =
            "androidx.health.ACTION_SHOW_PERMISSIONS_RATIONALE"
        private const val ACTION_VIEW_PERMISSION_USAGE =
            "android.intent.action.VIEW_PERMISSION_USAGE"
    }

    override fun onResume() {
        super.onResume()
        TodayProvider.shared.refresh()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleGoogleOAuthRedirect(intent)
    }

    private fun handleGoogleOAuthRedirect(intent: Intent?) {
        val data = intent?.data ?: return
        if (data.scheme == "com.earnreels.app" && (data.host == "oauth2redirect" || data.path == "/oauth2redirect")) {
            val code = data.getQueryParameter("code")
            val error = data.getQueryParameter("error")
            val prefs = UserPreferences(applicationContext)
            val db = EarnReelsDatabase.getInstance(applicationContext)
            val goalRepo = StudyGoalRepository(db.studyGoalDao())
            val syncManager = GoogleTasksSyncManager(prefs, goalRepo)
            lifecycleScope.launch {
                if (!code.isNullOrBlank()) {
                    syncManager.completeAuthFromCode(code)
                } else if (!error.isNullOrBlank()) {
                    prefs.updateGoogleTasksSyncResult(null, "Google sign-in canceled ($error)")
                }
            }
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(dateChangedReceiver) }
        super.onDestroy()
    }
}
