package com.earnreels.app.health

import java.time.Instant
import java.time.temporal.ChronoUnit

/**
 * Pure helper for merging fragmented overnight sleep segments and selecting the main sleep session.
 */
object SleepSessionSelector {

    const val DEFAULT_MAX_GAP_MINUTES = 60L

    /**
     * Merges sleep sessions separated by gaps <= [maxGapMinutes] (e.g. brief night awakenings),
     * then returns the longest merged session so short daytime naps do not override main sleep.
     */
    fun selectMainSleep(
        sessions: List<SleepSessionResult>,
        maxGapMinutes: Long = DEFAULT_MAX_GAP_MINUTES
    ): SleepSessionResult? {
        val valid = sessions
            .filter { it.endTime.isAfter(it.startTime) && it.durationMinutes > 0 }
            .sortedBy { it.startTime }

        if (valid.isEmpty()) return null

        val merged = mutableListOf<SleepSessionResult>()
        var currentStart = valid.first().startTime
        var currentEnd = valid.first().endTime
        var currentDuration = valid.first().durationMinutes

        for (i in 1 until valid.size) {
            val next = valid[i]
            val gapMinutes = ChronoUnit.MINUTES.between(currentEnd, next.startTime)

            if (gapMinutes <= maxGapMinutes) {
                if (gapMinutes < 0) {
                    // Overlapping session: only add the non-overlapping tail
                    val overlapMinutes = ChronoUnit.MINUTES.between(next.startTime, minOf(currentEnd, next.endTime))
                    val added = (next.durationMinutes - overlapMinutes).coerceAtLeast(0)
                    currentDuration += added
                } else {
                    currentDuration += next.durationMinutes
                }
                if (next.endTime.isAfter(currentEnd)) {
                    currentEnd = next.endTime
                }
            } else {
                merged.add(
                    SleepSessionResult(
                        startTime = currentStart,
                        endTime = currentEnd,
                        durationMinutes = currentDuration
                    )
                )
                currentStart = next.startTime
                currentEnd = next.endTime
                currentDuration = next.durationMinutes
            }
        }

        merged.add(
            SleepSessionResult(
                startTime = currentStart,
                endTime = currentEnd,
                durationMinutes = currentDuration
            )
        )

        return merged.maxByOrNull { it.durationMinutes }
    }

    suspend fun checkPermissionsSafely(
        required: Set<String>,
        fetchGranted: suspend () -> Set<String>
    ): Boolean {
        return try {
            fetchGranted().containsAll(required)
        } catch (_: Exception) {
            false
        }
    }
}
