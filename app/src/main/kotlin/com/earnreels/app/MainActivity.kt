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
import com.earnreels.app.blocking.EarnReelsTileService
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.ui.theme.EarnReelsTheme
import com.earnreels.app.worker.MidnightResetWorker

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

    override fun onDestroy() {
        runCatching { unregisterReceiver(dateChangedReceiver) }
        super.onDestroy()
    }
}
