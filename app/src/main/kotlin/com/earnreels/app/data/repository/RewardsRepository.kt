package com.earnreels.app.data.repository

import com.earnreels.app.data.local.dao.ReelsAllowanceDao
import com.earnreels.app.data.local.dao.RewardTransactionDao
import com.earnreels.app.data.local.entity.ReelsAllowanceEntity
import com.earnreels.app.data.local.entity.RewardTransactionEntity
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.domain.model.ReelsAllowance
import com.earnreels.app.domain.model.RewardTransaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class RewardsRepository(
    private val reelsAllowanceDao: ReelsAllowanceDao,
    private val rewardTransactionDao: RewardTransactionDao,
    private val dailyCapProvider: suspend () -> Int = { AppSettings.DEFAULT_DAILY_CAP },
    private val dailyCapFlow: Flow<Int> = flowOf(AppSettings.DEFAULT_DAILY_CAP)
) {
    constructor(
        reelsAllowanceDao: ReelsAllowanceDao,
        rewardTransactionDao: RewardTransactionDao,
        preferences: UserPreferences
    ) : this(
        reelsAllowanceDao = reelsAllowanceDao,
        rewardTransactionDao = rewardTransactionDao,
        dailyCapProvider = { preferences.appSettingsFlow.first().dailyReelsCap },
        dailyCapFlow = preferences.appSettingsFlow.map { it.dailyReelsCap }
    )

    fun getAllowanceForDate(date: String): Flow<ReelsAllowance> {
        return combine(
            reelsAllowanceDao.getAllowanceForDate(date),
            dailyCapFlow
        ) { entity, configuredCap ->
            val domain = entity?.toDomain()
            domain?.copy(maxDailyCap = configuredCap)
                ?: ReelsAllowance(date = date, maxDailyCap = configuredCap)
        }
    }

    suspend fun getAllowanceForDateSync(
        date: String,
        defaultMaxCap: Int? = null
    ): ReelsAllowance {
        val effectiveCap = defaultMaxCap ?: dailyCapProvider()
        val existing = reelsAllowanceDao.getAllowanceForDateSync(date)
        return existing?.toDomain()?.copy(maxDailyCap = effectiveCap)
            ?: ReelsAllowance(date = date, maxDailyCap = effectiveCap)
    }

    /**
     * Awards Reels minutes for a completed habit.
     * Prevents duplicate rewards for single-award habits on the same day.
     * Respects the configured daily cap without ever subtracting already-earned minutes.
     * Returns the actual minutes awarded (may be less than requested if hitting the cap).
     */
    suspend fun awardReward(
        date: String,
        habitType: HabitRewardType,
        rewardMinutes: Int,
        description: String,
        maxDailyCap: Int? = null,
        allowMultipleSameDay: Boolean = false
    ): Int {
        if (!allowMultipleSameDay && rewardTransactionDao.hasRewardForDate(date, habitType.name)) {
            // Already awarded today
            return 0
        }

        val effectiveCap = maxDailyCap ?: dailyCapProvider()
        val currentAllowance = getAllowanceForDateSync(date, effectiveCap)
        val remainingCap = (effectiveCap - currentAllowance.totalEarnedToday).coerceAtLeast(0)
        val actualMinutesToAward = minOf(rewardMinutes, remainingCap)

        if (actualMinutesToAward > 0) {
            val updatedAllowance = currentAllowance.copy(
                currentAllowanceMinutes = currentAllowance.currentAllowanceMinutes + actualMinutesToAward,
                totalEarnedToday = currentAllowance.totalEarnedToday + actualMinutesToAward,
                maxDailyCap = effectiveCap
            )
            reelsAllowanceDao.upsertAllowance(ReelsAllowanceEntity.fromDomain(updatedAllowance))

            val transaction = RewardTransaction(
                date = date,
                habitType = habitType,
                amountMinutes = actualMinutesToAward,
                timestamp = System.currentTimeMillis(),
                description = description
            )
            rewardTransactionDao.insertTransaction(RewardTransactionEntity.fromDomain(transaction))
        }

        return actualMinutesToAward
    }

    /**
     * Deducts minutes while the user is watching Reels/Shorts.
     * Clamps remaining allowance to 0.
     * Returns true if allowance remains (> 0), false if allowance has reached zero.
     */
    suspend fun deductMinutes(date: String, minutesToDeduct: Int = 1): Boolean {
        val safeDeduct = minutesToDeduct.coerceAtLeast(0)
        val currentAllowance = getAllowanceForDateSync(date)
        val newBalance = (currentAllowance.currentAllowanceMinutes - safeDeduct).coerceAtLeast(0)
        val newTotalUsed = currentAllowance.totalUsedToday + minOf(safeDeduct, currentAllowance.currentAllowanceMinutes)

        val updated = currentAllowance.copy(
            currentAllowanceMinutes = newBalance,
            totalUsedToday = newTotalUsed
        )
        reelsAllowanceDao.upsertAllowance(ReelsAllowanceEntity.fromDomain(updated))
        return newBalance > 0
    }

    /**
     * Resets the allowance at midnight.
     * Earned minutes expire at midnight and do not carry over.
     */
    suspend fun resetDailyAllowance(newDate: String, maxDailyCap: Int? = null) {
        val effectiveCap = maxDailyCap ?: dailyCapProvider()
        val newAllowance = ReelsAllowance(
            date = newDate,
            currentAllowanceMinutes = 0,
            totalEarnedToday = 0,
            totalUsedToday = 0,
            maxDailyCap = effectiveCap
        )
        reelsAllowanceDao.upsertAllowance(ReelsAllowanceEntity.fromDomain(newAllowance))
    }

    suspend fun hasRewardForDate(date: String, habitType: HabitRewardType): Boolean {
        return rewardTransactionDao.hasRewardForDate(date, habitType.name)
    }

    fun getTransactionsForDate(date: String): Flow<List<RewardTransaction>> {
        return rewardTransactionDao.getTransactionsForDate(date).map { list ->
            list.map { it.toDomain() }
        }
    }

    fun getTotalEarnedForDate(date: String): Flow<Int> {
        return rewardTransactionDao.getTotalEarnedForDate(date)
    }
}
