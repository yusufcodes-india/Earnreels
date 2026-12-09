package com.earnreels.app.blocking

import android.app.usage.UsageEvents
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.FakeReelsAllowanceDao
import com.earnreels.app.data.repository.FakeRewardTransactionDao
import com.earnreels.app.data.repository.RewardsRepository
import com.earnreels.app.domain.model.BlockingMode
import com.earnreels.app.domain.model.HabitRewardType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class LiteBlockingModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `switching blocking modes preserves wallet and reward history`() = runTest {
        val clock = Clock.fixed(Instant.parse("2026-12-09T10:00:00Z"), ZoneOffset.UTC)
        val todayProvider = TodayProvider(clock)
        val dataStore = PreferenceDataStoreFactory.create(
            scope = backgroundScope,
            produceFile = { File(tempFolder.root, "mode_switch_${System.nanoTime()}.preferences_pb") }
        )
        val prefs = UserPreferences.forTest(dataStore, todayProvider)
        val rewardsRepo = RewardsRepository(FakeReelsAllowanceDao(), FakeRewardTransactionDao(), prefs)

        rewardsRepo.awardReward("2026-12-09", HabitRewardType.WORKOUT, 15, "Workout")
        assertEquals(15, rewardsRepo.getAllowanceForDateSync("2026-12-09").currentAllowanceMinutes)

        prefs.setBlockingMode(BlockingMode.LITE)
        assertEquals(BlockingMode.LITE, prefs.appSettingsFlow.first().blockingMode)
        assertEquals(15, rewardsRepo.getAllowanceForDateSync("2026-12-09").currentAllowanceMinutes)
        assertEquals(1, rewardsRepo.getTransactionsForDate("2026-12-09").first().size)

        prefs.setBlockingMode(BlockingMode.PRECISE)
        assertEquals(BlockingMode.PRECISE, prefs.appSettingsFlow.first().blockingMode)
        assertEquals(15, rewardsRepo.getAllowanceForDateSync("2026-12-09").currentAllowanceMinutes)
    }

    @Test
    fun `lite usage detector only meters selected apps and never payment apps`() {
        assertTrue(LiteUsageDetector.isPackageMetered(LiteUsageDetector.INSTAGRAM_PACKAGE, true, false))
        assertFalse(LiteUsageDetector.isPackageMetered(LiteUsageDetector.INSTAGRAM_PACKAGE, false, true))
        assertTrue(LiteUsageDetector.isPackageMetered(LiteUsageDetector.YOUTUBE_PACKAGE, false, true))
        assertFalse(LiteUsageDetector.isPackageMetered(LiteUsageDetector.YOUTUBE_PACKAGE, true, false))

        // Google Pay / banking / system apps must never be metered
        assertFalse(LiteUsageDetector.isPackageMetered("com.google.android.apps.nbu.paisa.user", true, true))
        assertFalse(LiteUsageDetector.isPackageMetered("com.phonepe.app", true, true))
        assertFalse(LiteUsageDetector.isPackageMetered(null, true, true))
    }

    @Test
    fun `resolveForegroundPackageFromEvents picks latest resumed activity`() {
        val events = listOf(
            LiteUsageDetector.INSTAGRAM_PACKAGE to UsageEvents.Event.ACTIVITY_RESUMED,
            LiteUsageDetector.INSTAGRAM_PACKAGE to UsageEvents.Event.ACTIVITY_PAUSED,
            "com.google.android.apps.nbu.paisa.user" to UsageEvents.Event.ACTIVITY_RESUMED
        )
        assertEquals(
            "com.google.android.apps.nbu.paisa.user",
            LiteUsageDetector.resolveForegroundPackageFromEvents(events)
        )
    }

    @Test
    fun `blocker guard 2-second cooldown prevents launch loops`() {
        val guard = BlockerGuard(cooldownMs = 2000L)
        assertTrue(guard.tryAcquireTrigger(10_000L))
        assertFalse(guard.tryAcquireTrigger(10_500L))
        assertFalse(guard.tryAcquireTrigger(11_999L))
        assertTrue(guard.tryAcquireTrigger(12_000L))
    }
}
