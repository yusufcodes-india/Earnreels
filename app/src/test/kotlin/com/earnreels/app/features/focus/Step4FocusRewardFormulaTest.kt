package com.earnreels.app.features.focus

import com.earnreels.app.domain.model.FocusSession
import com.earnreels.app.domain.model.HabitRewardType
import com.earnreels.app.domain.usecase.CalculateRewardUseCase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Step4FocusRewardFormulaTest {

    private val calc = CalculateRewardUseCase()

    @Test
    fun `forFocusSession matches exact piecewise linear values and 20m cap`() {
        val expected = mapOf(
            0 to 0,
            9 to 0,
            10 to 2,
            12 to 2,
            15 to 3,
            20 to 4,
            25 to 5,
            45 to 8,
            50 to 8,
            60 to 10,
            90 to 15,
            120 to 20,
            419 to 20
        )

        expected.forEach { (duration, reward) ->
            assertEquals("Unexpected reward for ${duration}m", reward, calc.forFocusSession(duration))
        }
    }

    @Test
    fun `focus session duration validation allows 1 to 419 minutes`() {
        assertFalse(FocusSession.isValidDuration(0))
        assertTrue(FocusSession.isValidDuration(1))
        assertTrue(FocusSession.isValidDuration(25))
        assertTrue(FocusSession.isValidDuration(419))
        assertFalse(FocusSession.isValidDuration(420))
    }

    @Test
    fun `habit reward type maps presets and custom focus durations`() {
        assertEquals(HabitRewardType.FOCUS_15, HabitRewardType.fromFocusDuration(15))
        assertEquals(HabitRewardType.FOCUS_25, HabitRewardType.fromFocusDuration(25))
        assertEquals(HabitRewardType.FOCUS_45, HabitRewardType.fromFocusDuration(45))
        assertEquals(HabitRewardType.FOCUS_60, HabitRewardType.fromFocusDuration(60))
        assertEquals(HabitRewardType.FOCUS_CUSTOM, HabitRewardType.fromFocusDuration(37))
        assertEquals(HabitRewardType.FOCUS_CUSTOM, HabitRewardType.fromFocusDuration(90))
    }
}
