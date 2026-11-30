package com.earnreels.app.config

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.core.content.pm.PackageInfoCompat

data class AppVersionInfo(
    val versionName: String,
    val versionCode: Long
)

object ExternalIntentHelper {

    fun createBrowserIntent(url: String): Intent {
        return Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
        }
    }

    fun openExternalUrl(context: Context, url: String): Boolean {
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
        return Intent(Intent.ACTION_DELETE, Uri.parse("package:$packageName"))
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
