package com.earnreels.app.features.settings

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class Step3GoalsLimitsTest {

    @Test
    fun `validateSteps enforces 3000 to 30000 range`() {
        assertNotNull(GoalsLimitsValidator.validateSteps(null))
        assertNotNull(GoalsLimitsValidator.validateSteps(2999))
        assertNull(GoalsLimitsValidator.validateSteps(3000))
        assertNull(GoalsLimitsValidator.validateSteps(8500))
        assertNull(GoalsLimitsValidator.validateSteps(30000))
        assertNotNull(GoalsLimitsValidator.validateSteps(30001))
    }

    @Test
    fun `validateBedtime accepts any valid 24h time and rejects invalid hours or minutes`() {
        assertNull(GoalsLimitsValidator.validateBedtime(0, 0))
        assertNull(GoalsLimitsValidator.validateBedtime(23, 59))
        assertNotNull(GoalsLimitsValidator.validateBedtime(-1, 0))
        assertNotNull(GoalsLimitsValidator.validateBedtime(24, 0))
        assertNotNull(GoalsLimitsValidator.validateBedtime(22, 60))
    }

    @Test
    fun `validateMinSleepMinutes enforces 5h to 12h in 15m steps`() {
        assertNotNull(GoalsLimitsValidator.validateMinSleepMinutes(285))
        assertNull(GoalsLimitsValidator.validateMinSleepMinutes(300))
        assertNull(GoalsLimitsValidator.validateMinSleepMinutes(435))
        assertNull(GoalsLimitsValidator.validateMinSleepMinutes(720))
        assertNotNull(GoalsLimitsValidator.validateMinSleepMinutes(735))
        assertNotNull(GoalsLimitsValidator.validateMinSleepMinutes(425))
    }

    @Test
    fun `validateToleranceMinutes enforces 10 to 90 in 5m steps`() {
        assertNotNull(GoalsLimitsValidator.validateToleranceMinutes(5))
        assertNull(GoalsLimitsValidator.validateToleranceMinutes(10))
        assertNull(GoalsLimitsValidator.validateToleranceMinutes(30))
        assertNull(GoalsLimitsValidator.validateToleranceMinutes(90))
        assertNotNull(GoalsLimitsValidator.validateToleranceMinutes(95))
        assertNotNull(GoalsLimitsValidator.validateToleranceMinutes(12))
    }

    @Test
    fun `validateDailyCapMinutes enforces 10 to 120 in 5m steps`() {
        assertNotNull(GoalsLimitsValidator.validateDailyCapMinutes(5))
        assertNull(GoalsLimitsValidator.validateDailyCapMinutes(10))
        assertNull(GoalsLimitsValidator.validateDailyCapMinutes(45))
        assertNull(GoalsLimitsValidator.validateDailyCapMinutes(120))
        assertNotNull(GoalsLimitsValidator.validateDailyCapMinutes(125))
        assertNotNull(GoalsLimitsValidator.validateDailyCapMinutes(33))
    }
}
