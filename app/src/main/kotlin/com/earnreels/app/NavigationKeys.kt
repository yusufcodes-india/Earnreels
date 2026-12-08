package com.earnreels.app

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

@Serializable data object TodayNavKey : NavKey
@Serializable data object RewardsNavKey : NavKey
@Serializable data object HistoryNavKey : NavKey
@Serializable data object FocusNavKey : NavKey
@Serializable data object SettingsNavKey : NavKey
@Serializable data object GoalsSettingsNavKey : NavKey
@Serializable data object AboutNavKey : NavKey
@Serializable data object CommitmentEnableNavKey : NavKey
@Serializable data class CommitmentDisableNavKey(val proceedToUninstall: Boolean = false) : NavKey
@Serializable data object GoalsNavKey : NavKey
@Serializable data object GoalsAddNavKey : NavKey
@Serializable data object HealthRationaleNavKey : NavKey
