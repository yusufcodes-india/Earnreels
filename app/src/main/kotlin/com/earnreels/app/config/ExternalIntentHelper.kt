package com.earnreels.app.config

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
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
