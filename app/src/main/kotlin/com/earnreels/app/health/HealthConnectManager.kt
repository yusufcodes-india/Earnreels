package com.earnreels.app.health

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

enum class HealthConnectStatus {
    AVAILABLE,
    NOT_INSTALLED,
    NEEDS_UPDATE,
    NOT_SUPPORTED
}

sealed interface HealthReadResult<out T> {
    data class Success<T>(val data: T) : HealthReadResult<T>
    data object NoData : HealthReadResult<Nothing>
    data object PermissionMissing : HealthReadResult<Nothing>
    data object NotInstalled : HealthReadResult<Nothing>
    data object NeedsUpdate : HealthReadResult<Nothing>
    data object NotSupported : HealthReadResult<Nothing>
    data class Error(val exceptionClass: String) : HealthReadResult<Nothing>
}

data class SleepSessionResult(
    val startTime: Instant,
    val endTime: Instant,
    val durationMinutes: Long,
    val startZoneOffset: ZoneOffset? = null,
    val endZoneOffset: ZoneOffset? = null
)

class HealthConnectManager(private val context: Context) {

    val stepsPermission: String = HealthPermission.getReadPermission(StepsRecord::class)
    val sleepPermission: String = HealthPermission.getReadPermission(SleepSessionRecord::class)

    val permissions = setOf(stepsPermission, sleepPermission)

    fun checkAvailability(): HealthConnectStatus {
        return when (HealthConnectClient.getSdkStatus(context)) {
            HealthConnectClient.SDK_AVAILABLE -> HealthConnectStatus.AVAILABLE
            HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> {
                if (isHealthConnectPackageInstalled()) {
                    HealthConnectStatus.NEEDS_UPDATE
                } else {
                    HealthConnectStatus.NOT_INSTALLED
                }
            }
            else -> HealthConnectStatus.NOT_SUPPORTED
        }
    }

    private fun isHealthConnectPackageInstalled(): Boolean {
        return try {
            context.packageManager.getPackageInfo(HEALTH_CONNECT_PACKAGE, 0)
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    private fun getClientOrNull(): HealthConnectClient? {
        return if (checkAvailability() == HealthConnectStatus.AVAILABLE) {
            HealthConnectClient.getOrCreate(context)
        } else {
            null
        }
    }

    private fun unavailableResult(): HealthReadResult<Nothing> {
        return when (checkAvailability()) {
            HealthConnectStatus.AVAILABLE -> HealthReadResult.NotSupported
            HealthConnectStatus.NOT_INSTALLED -> HealthReadResult.NotInstalled
            HealthConnectStatus.NEEDS_UPDATE -> HealthReadResult.NeedsUpdate
            HealthConnectStatus.NOT_SUPPORTED -> HealthReadResult.NotSupported
        }
    }

    suspend fun hasStepsPermission(): Boolean {
        val client = getClientOrNull() ?: return false
        return SleepSessionSelector.checkPermissionsSafely(setOf(stepsPermission)) {
            client.permissionController.getGrantedPermissions()
        }
    }

    suspend fun hasSleepPermission(): Boolean {
        val client = getClientOrNull() ?: return false
        return SleepSessionSelector.checkPermissionsSafely(setOf(sleepPermission)) {
            client.permissionController.getGrantedPermissions()
        }
    }

    suspend fun hasAllPermissions(): Boolean {
        val client = getClientOrNull() ?: return false
        return SleepSessionSelector.checkPermissionsSafely(permissions) {
            client.permissionController.getGrantedPermissions()
        }
    }

    /**
     * Reads today's total steps using aggregate query to avoid double counting.
     */
    suspend fun readTodayStepsResult(): HealthReadResult<Long> {
        val client = getClientOrNull() ?: return unavailableResult()
        if (!hasStepsPermission()) return HealthReadResult.PermissionMissing

        val zone = ZoneId.systemDefault()
        val startOfToday = LocalDate.now(zone).atStartOfDay(zone).toInstant()
        val endOfToday = Instant.now()

        return try {
            val response = client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfToday, endOfToday)
                )
            )
            val total = response[StepsRecord.COUNT_TOTAL]
            if (total == null) {
                HealthReadResult.NoData
            } else {
                HealthReadResult.Success(total)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Steps read failed: ${e::class.java.simpleName}")
            HealthReadResult.Error(e::class.java.simpleName)
        }
    }

    /**
     * Reads sleep sessions from previous local day 18:00 to current local day 18:00,
     * merges segments separated by <= 60m, excludes AWAKE stages when present,
     * and returns the longest sleep block (ties broken by earliest start time).
     */
    suspend fun readLastNightSleepResult(): HealthReadResult<SleepSessionResult> {
        val client = getClientOrNull() ?: return unavailableResult()
        if (!hasSleepPermission()) return HealthReadResult.PermissionMissing

        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val windowStart = today.minusDays(1).atTime(18, 0).atZone(zone).toInstant()
        val windowEnd = today.atTime(18, 0).atZone(zone).toInstant()

        return try {
            val response = client.readRecords(
                ReadRecordsRequest(
                    recordType = SleepSessionRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(windowStart, windowEnd)
                )
            )
            val sessions = response.records.map { record ->
                val stageSegments = record.stages.map { stage ->
                    SleepStageSegment(
                        startTime = stage.startTime,
                        endTime = stage.endTime,
                        isAwake = stage.stage == SleepSessionRecord.STAGE_TYPE_AWAKE
                    )
                }
                val durationMinutes = SleepSessionSelector.computeDurationMinutes(
                    sessionStart = record.startTime,
                    sessionEnd = record.endTime,
                    stages = stageSegments
                )
                SleepSessionResult(
                    startTime = record.startTime,
                    endTime = record.endTime,
                    durationMinutes = durationMinutes,
                    startZoneOffset = record.startZoneOffset,
                    endZoneOffset = record.endZoneOffset
                )
            }
            val selected = SleepSessionSelector.selectMainSleep(sessions)
            if (selected == null) {
                HealthReadResult.NoData
            } else {
                HealthReadResult.Success(selected)
            }
        } catch (e: Exception) {
            Log.w(TAG, "Sleep read failed: ${e::class.java.simpleName}")
            HealthReadResult.Error(e::class.java.simpleName)
        }
    }

    fun openHealthConnectSettingsIntent(): Intent {
        return Intent(HealthConnectClient.ACTION_HEALTH_CONNECT_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
    }

    companion object {
        private const val TAG = "HealthConnectManager"
        const val HEALTH_CONNECT_PACKAGE = "com.google.android.apps.healthdata"
        const val PLAY_STORE_HEALTH_CONNECT_URL =
            "https://play.google.com/store/apps/details?id=$HEALTH_CONNECT_PACKAGE"
    }
}
