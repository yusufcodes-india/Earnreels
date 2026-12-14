package com.earnreels.app.blocking

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.earnreels.app.MainActivity

class EarnReelsTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        refreshTile()
    }

    override fun onClick() {
        super.onClick()
        if (AccessibilitySecureToggle.hasWriteSecureSettings(this)) {
            val currentlyEnabled = AccessibilitySecureToggle.isServiceEnabled(this)
            AccessibilitySecureToggle.setServiceEnabled(this, !currentlyEnabled)
            refreshTile()
        } else {
            val intent = Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_OPEN_SETTINGS, true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val pendingIntent = android.app.PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    android.app.PendingIntent.FLAG_UPDATE_CURRENT or android.app.PendingIntent.FLAG_IMMUTABLE
                )
                startActivityAndCollapse(pendingIntent)
            } else {
                @Suppress("DEPRECATION")
                @SuppressLint("StartActivityAndCollapseDeprecated")
                startActivityAndCollapse(intent)
            }
        }
    }

    private fun refreshTile() {
        val tile = qsTile ?: return
        tile.label = "EarnReels blocking"
        if (AccessibilitySecureToggle.hasWriteSecureSettings(this)) {
            val enabled = AccessibilitySecureToggle.isServiceEnabled(this)
            tile.state = if (enabled) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            tile.subtitle = if (enabled) "On" else "Off"
        } else {
            tile.state = Tile.STATE_INACTIVE
            tile.subtitle = "Setup required"
        }
        tile.updateTile()
    }

    companion object {
        const val EXTRA_OPEN_SETTINGS = "extra_open_settings"
    }
}
