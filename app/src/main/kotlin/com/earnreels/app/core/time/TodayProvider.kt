package com.earnreels.app.core.time

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate

/**
 * Provides the current local date as a reactive [StateFlow] so ViewModels and repositories
 * never cache a stale date across midnight or date/timezone changes.
 */
class TodayProvider(
    private val clock: Clock = Clock.systemDefaultZone()
) {
    private val _todayDate = MutableStateFlow(LocalDate.now(clock))
    val todayDate: StateFlow<LocalDate> = _todayDate.asStateFlow()

    private val _today = MutableStateFlow(_todayDate.value.toString())
    val today: StateFlow<String> = _today.asStateFlow()

    fun currentDate(): LocalDate {
        refresh()
        return _todayDate.value
    }

    fun currentDateString(): String {
        refresh()
        return _today.value
    }

    fun refresh() {
        val now = LocalDate.now(clock)
        if (_todayDate.value != now) {
            _todayDate.value = now
            _today.value = now.toString()
        }
    }

    companion object {
        val shared: TodayProvider by lazy { TodayProvider() }
    }
}
