package com.earnreels.app.data

import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.emptyPreferences
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.domain.model.AppSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class DataIntegrityTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun `corrupted preferences file falls back to sensible defaults`() = runTest {
        val file = tempFolder.newFile("corrupt.preferences_pb")
        file.writeBytes(byteArrayOf(0x00, 0x01, 0x7F, -1, 0x55, 0x22))

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = scope,
                produceFile = { file }
            )
            val prefs = UserPreferences.forTest(dataStore)
            val settings = prefs.appSettingsFlow.first()
            val commitment = prefs.commitmentStateFlow.first()

            assertEquals(AppSettings(), settings)
            assertFalse(commitment.enabled)
            assertEquals("", commitment.pledge)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `clearAll resets all preferences including commitment mode and custom goals`() = runTest {
        val file = tempFolder.newFile("reset_all.preferences_pb")
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        try {
            val dataStore = PreferenceDataStoreFactory.create(
                scope = scope,
                produceFile = { file }
            )
            val prefs = UserPreferences.forTest(dataStore)
            prefs.updateDailyStepGoal(12000)
            prefs.setStrictMode(true)
            prefs.enableCommitmentMode("Stay focused")

            assertTrue(prefs.commitmentStateFlow.first().enabled)
            assertEquals(12000, prefs.appSettingsFlow.first().dailyStepGoal)

            prefs.clearAll()

            assertFalse(prefs.commitmentStateFlow.first().enabled)
            assertEquals("", prefs.commitmentStateFlow.first().pledge)
            assertEquals(AppSettings(), prefs.appSettingsFlow.first())
        } finally {
            scope.cancel()
        }
    }
}
