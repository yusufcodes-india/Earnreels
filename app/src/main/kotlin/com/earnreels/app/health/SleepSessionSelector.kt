package com.earnreels.app.health

import java.time.Instant
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit

data class SleepStageSegment(
    val startTime: Instant,
    val endTime: Instant,
    val isAwake: Boolean
)

/**
 * Pure helper for merging fragmented overnight sleep segments and selecting the main sleep session.
 */
object SleepSessionSelector {

    const val DEFAULT_MAX_GAP_MINUTES = 60L

    /**
     * Computes actual sleep duration in minutes from a session's stages.
     * Excludes AWAKE stages when stage data is present; falls back to full span when stages are empty.
     */
    fun computeDurationMinutes(
        sessionStart: Instant,
        sessionEnd: Instant,
        stages: List<SleepStageSegment>
    ): Long {
        if (!sessionEnd.isAfter(sessionStart)) return 0L
        if (stages.isEmpty()) {
            return ChronoUnit.MINUTES.between(sessionStart, sessionEnd).coerceAtLeast(0L)
        }
        val asleepMillis = stages
            .filter { !it.isAwake && it.endTime.isAfter(it.startTime) }
            .sumOf { ChronoUnit.MILLIS.between(it.startTime, it.endTime).coerceAtLeast(0L) }
        return (asleepMillis / 60_000L).coerceAtLeast(0L)
    }

    /**
     * Merges sleep sessions separated by gaps <= [maxGapMinutes] (e.g. brief night awakenings),
     * then returns the longest merged session (ties broken by earliest start time).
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
        var currentStartOffset: ZoneOffset? = valid.first().startZoneOffset
        var currentEndOffset: ZoneOffset? = valid.first().endZoneOffset

        for (i in 1 until valid.size) {
            val next = valid[i]
            val gapMinutes = ChronoUnit.MINUTES.between(currentEnd, next.startTime)

            if (gapMinutes <= maxGapMinutes) {
                if (gapMinutes < 0) {
                    val overlapMinutes = ChronoUnit.MINUTES.between(next.startTime, minOf(currentEnd, next.endTime))
                    val added = (next.durationMinutes - overlapMinutes).coerceAtLeast(0)
                    currentDuration += added
                } else {
                    currentDuration += next.durationMinutes
                }
                if (next.endTime.isAfter(currentEnd)) {
                    currentEnd = next.endTime
                    currentEndOffset = next.endZoneOffset
                }
            } else {
                merged.add(
                    SleepSessionResult(
                        startTime = currentStart,
                        endTime = currentEnd,
                        durationMinutes = currentDuration,
                        startZoneOffset = currentStartOffset,
                        endZoneOffset = currentEndOffset
                    )
                )
                currentStart = next.startTime
                currentEnd = next.endTime
                currentDuration = next.durationMinutes
                currentStartOffset = next.startZoneOffset
                currentEndOffset = next.endZoneOffset
            }
        }

        merged.add(
            SleepSessionResult(
                startTime = currentStart,
                endTime = currentEnd,
                durationMinutes = currentDuration,
                startZoneOffset = currentStartOffset,
                endZoneOffset = currentEndOffset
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
