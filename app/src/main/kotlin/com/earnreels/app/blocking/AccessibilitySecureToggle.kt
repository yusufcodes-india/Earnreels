package com.earnreels.app.blocking

import android.Manifest
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.content.ContextCompat

object AccessibilitySecureToggle {

    fun updateEnabledServicesList(
        currentRaw: String?,
        targetComponent: String,
        enable: Boolean
    ): String {
        val targetNormalized = targetComponent.trim()
        val parsed = (currentRaw ?: "")
            .split(':')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toMutableList()

        if (enable) {
            if (parsed.none { it.equals(targetNormalized, ignoreCase = false) }) {
                parsed.add(targetNormalized)
            }
        } else {
            val shortForm = targetNormalized.let { raw ->
                val slashIdx = raw.indexOf('/')
                if (slashIdx > 0) {
                    val pkg = raw.substring(0, slashIdx)
                    val cls = raw.substring(slashIdx + 1)
                    if (cls.startsWith(pkg)) "$pkg/${cls.removePrefix(pkg)}" else raw
                } else raw
            }
            parsed.removeAll { it == targetNormalized || it == shortForm }
        }
        return parsed.joinToString(":")
    }

    fun hasWriteSecureSettings(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_SECURE_SETTINGS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun componentString(context: Context): String {
        return ComponentName(context, ReelsBlockerService::class.java).flattenToString()
    }

    fun isServiceEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val full = componentString(context)
        val short = ComponentName(context, ReelsBlockerService::class.java).flattenToShortString()
        return enabled.split(':').any { it.trim() == full || it.trim() == short }
    }

    fun setServiceEnabled(context: Context, enable: Boolean): Boolean {
        if (!hasWriteSecureSettings(context)) return false
        return try {
            val current = Settings.Secure.getString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
            )
            val updated = updateEnabledServicesList(current, componentString(context), enable)
            Settings.Secure.putString(
                context.contentResolver,
                Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                updated
            )
            Settings.Secure.putInt(
                context.contentResolver,
                Settings.Secure.ACCESSIBILITY_ENABLED,
                if (updated.isNotEmpty()) 1 else 0
            )
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun adbGrantCommand(packageName: String): String {
        return "adb shell pm grant $packageName android.permission.WRITE_SECURE_SETTINGS"
    }
}
