package com.earnreels.app.features.rewards

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.local.EarnReelsDatabase
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.domain.model.AppSettings
import com.earnreels.app.domain.model.ReelsAllowance
import com.earnreels.app.domain.model.RewardTransaction
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

class RewardsViewModel(
    private val rewardsRepository: RewardsRepository,
    private val preferences: UserPreferences,
    private val todayProvider: TodayProvider = TodayProvider.shared
) : ViewModel() {

    @OptIn(ExperimentalCoroutinesApi::class)
    val allowance: StateFlow<ReelsAllowance> = todayProvider.today
        .flatMapLatest { date -> rewardsRepository.getAllowanceForDate(date) }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            ReelsAllowance(date = todayProvider.today.value)
        )

    @OptIn(ExperimentalCoroutinesApi::class)
    val transactions: StateFlow<List<RewardTransaction>> = todayProvider.today
        .flatMapLatest { date -> rewardsRepository.getTransactionsForDate(date) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val settings: StateFlow<AppSettings> = preferences.appSettingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    companion object {
        fun create(context: Context): RewardsViewModel {
            val db = EarnReelsDatabase.getInstance(context)
            val prefs = UserPreferences(context)
            val rewardsRepo = RewardsRepository(db.reelsAllowanceDao(), db.rewardTransactionDao(), prefs)
            return RewardsViewModel(rewardsRepo, prefs, TodayProvider.shared)
        }
    }
}
