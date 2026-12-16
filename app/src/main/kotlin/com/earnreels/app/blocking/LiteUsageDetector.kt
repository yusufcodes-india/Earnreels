package com.earnreels.app.blocking

import android.app.usage.UsageEvents

object LiteUsageDetector {
    const val INSTAGRAM_PACKAGE = "com.instagram.android"
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    fun isPackageMetered(
        packageName: String?,
        meterInstagram: Boolean,
        meterYouTube: Boolean
    ): Boolean {
        if (packageName.isNullOrBlank()) return false
        return (packageName == INSTAGRAM_PACKAGE && meterInstagram) ||
            (packageName == YOUTUBE_PACKAGE && meterYouTube)
    }

    fun resolveForegroundPackageFromEvents(
        events: List<Pair<String, Int>>,
        previousPackage: String? = null
    ): String? {
        var latestResumed: String? = null
        @Suppress("DEPRECATION")
        val moveToForeground = UsageEvents.Event.MOVE_TO_FOREGROUND
        for ((pkg, eventType) in events) {
            if ((eventType == UsageEvents.Event.ACTIVITY_RESUMED || eventType == moveToForeground) && pkg.isNotBlank()) {
                latestResumed = pkg
            }
        }
        return latestResumed ?: previousPackage
    }
}
