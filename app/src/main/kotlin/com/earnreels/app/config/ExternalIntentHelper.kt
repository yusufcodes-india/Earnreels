package com.earnreels.app.config

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.core.content.pm.PackageInfoCompat
import androidx.core.net.toUri

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Long
)

object ExternalIntentHelper {

    fun isSafeExternalUrl(url: String): Boolean {
        return url.trim().startsWith("https://", ignoreCase = true)
    }

    fun createBrowserIntent(url: String): Intent {
        return Intent(Intent.ACTION_VIEW, url.trim().toUri()).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
        if (!isSafeExternalUrl(url)) return false
        return try {
            context.startActivity(createBrowserIntent(url))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    fun createUninstallIntent(packageName: String): Intent {
        return Intent(Intent.ACTION_DELETE, "package:$packageName".toUri())
    }

    fun openAppUninstall(context: Context): Boolean {
        return try {
            context.startActivity(createUninstallIntent(context.packageName))
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    private const val GOOGLE_TASKS_PACKAGE = "com.google.android.apps.tasks"
    private const val GOOGLE_TASKS_WEB_URL = "https://tasks.google.com"

    fun openGoogleTasks(
        context: Context,
        taskTitle: String = "",
        targetMinutes: Int? = null
    ): Boolean {
        val trimmed = taskTitle.trim()
        val formatted = when {
            trimmed.isEmpty() -> ""
            targetMinutes != null && targetMinutes > 0 -> "$trimmed ($targetMinutes min)"
            else -> trimmed
        }
        if (formatted.isNotEmpty()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText("EarnReels Goal", formatted))
        }

        if (formatted.isNotEmpty()) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, formatted)
                setPackage(GOOGLE_TASKS_PACKAGE)
            }
            val launchedSend = runCatching {
                context.startActivity(sendIntent)
                true
            }.getOrDefault(false)
            if (launchedSend) return true
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(GOOGLE_TASKS_PACKAGE)
        if (launchIntent != null) {
            if (formatted.isNotEmpty()) {
                Toast.makeText(
                    context,
                    "Goal copied — paste in Google Tasks to set reminder",
                    Toast.LENGTH_SHORT
                ).show()
            }
            val launched = runCatching {
                context.startActivity(launchIntent)
                true
            }.getOrDefault(false)
            if (launched) return true
        }

        if (formatted.isNotEmpty()) {
            Toast.makeText(
                context,
                "Goal copied — opening Google Tasks in browser",
                Toast.LENGTH_SHORT
            ).show()
        }
        return openExternalUrl(context, GOOGLE_TASKS_WEB_URL)
    }

    fun getAppVersionInfo(context: Context): AppVersionInfo {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            AppVersionInfo(
                versionName = packageInfo.versionName ?: "1.0",
                versionCode = PackageInfoCompat.getLongVersionCode(packageInfo)
            )
        } catch (_: PackageManager.NameNotFoundException) {
            AppVersionInfo(versionName = "1.0", versionCode = 1L)
        }
    }
}
