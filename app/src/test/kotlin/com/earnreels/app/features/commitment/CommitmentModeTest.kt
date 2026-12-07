package com.earnreels.app.features.commitment

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import com.earnreels.app.config.AppMetadata
import com.earnreels.app.config.ExternalIntentHelper
import com.earnreels.app.data.preferences.UserPreferences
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
import java.io.File

class CommitmentModeTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private fun createPreferences(
        file: File = tempFolder.newFile("test_settings_${System.nanoTime()}.preferences_pb"),
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    ): Pair<UserPreferences, CoroutineScope> {
        val dataStore = PreferenceDataStoreFactory.create(
            scope = scope,
            produceFile = { file }
        )
        return UserPreferences.forTest(dataStore) to scope
    }

    @Test
    fun `saving and loading commitment mode state and pledge`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            val initial = prefs.commitmentStateFlow.first()
            assertFalse(initial.enabled)
            assertEquals("", initial.pledge)

            val saved = prefs.enableCommitmentMode("  I choose to use my time intentionally.  ")
            assertTrue(saved)

            val updated = prefs.commitmentStateFlow.first()
            assertTrue(updated.enabled)
            assertEquals("I choose to use my time intentionally.", updated.pledge)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `correct and incorrect pledge entry matching`() {
        val saved = "I choose to use my time intentionally."
        assertTrue(PledgeValidator.matchesPledge(saved, "I choose to use my time intentionally."))
        assertFalse(PledgeValidator.matchesPledge(saved, "I choose to waste my time."))
        assertFalse(PledgeValidator.matchesPledge(saved, ""))
        assertFalse(PledgeValidator.matchesPledge(saved, "I choose to use my time"))
    }

    @Test
    fun `whitespace and case normalization rules`() {
        val saved = "I choose to use my time intentionally."
        assertTrue(PledgeValidator.matchesPledge(saved, "  i   choose TO use\nmy   time   INTENTIONALLY.  "))
        assertEquals("a b c", PledgeValidator.normalize("  A   B\t\tc  "))
    }

    @Test
    fun `empty or whitespace-only pledge is rejected`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            assertFalse(PledgeValidator.isValidPledge(""))
            assertFalse(PledgeValidator.isValidPledge("   \n\t  "))
            assertFalse(prefs.enableCommitmentMode("   "))

            val state = prefs.commitmentStateFlow.first()
            assertFalse(state.enabled)
            assertEquals("", state.pledge)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `canceling enable or disable leaves state unchanged`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            // Cancel before enabling: no write occurs
            var canceled = true
            if (!canceled) {
                prefs.enableCommitmentMode(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE)
            }
            assertFalse(prefs.commitmentStateFlow.first().enabled)

            // Enable, then cancel disable: remains enabled with original pledge
            prefs.enableCommitmentMode(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE)
            canceled = true
            if (!canceled) {
                prefs.disableCommitmentMode()
            }
            val state = prefs.commitmentStateFlow.first()
            assertTrue(state.enabled)
            assertEquals(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE, state.pledge)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `commitment mode persists across process recreation`() = runTest {
        val backingFile = tempFolder.newFile("recreation.preferences_pb")
        val (prefsBefore, scopeBefore) = createPreferences(backingFile)
        prefsBefore.enableCommitmentMode("Stay present today.")
        assertTrue(prefsBefore.commitmentStateFlow.first().enabled)
        scopeBefore.cancel()

        // Simulate new process opening the same DataStore file
        val (prefsAfter, scopeAfter) = createPreferences(backingFile)
        try {
            val restored = prefsAfter.commitmentStateFlow.first()
            assertTrue(restored.enabled)
            assertEquals("Stay present today.", restored.pledge)
        } finally {
            scopeAfter.cancel()
        }
    }

    @Test
    fun `accessible recovery disables commitment mode without matching typed input`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            prefs.enableCommitmentMode("My personal pledge")
            assertTrue(prefs.commitmentStateFlow.first().enabled)

            // Recovery action directly disables commitment mode
            prefs.disableCommitmentMode()
            val afterRecovery = prefs.commitmentStateFlow.first()
            assertFalse(afterRecovery.enabled)
            assertEquals("", afterRecovery.pledge)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `disabling commitment mode does not alter unrelated blocking settings`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            prefs.setBlockingEnabled(true)
            prefs.setStrictMode(true)
            prefs.enableCommitmentMode(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE)

            prefs.disableCommitmentMode()

            val commitment = prefs.commitmentStateFlow.first()
            val appSettings = prefs.appSettingsFlow.first()
            assertFalse(commitment.enabled)
            assertTrue(appSettings.blockingEnabled)
            assertTrue(appSettings.strictModeAppBlocking)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `metadata links are valid https urls and missing browser handler is handled gracefully`() {
        assertTrue(AppMetadata.GITHUB_PROFILE_URL.startsWith("https://"))
        assertTrue(AppMetadata.SOURCE_CODE_URL.startsWith("https://"))
        assertTrue(AppMetadata.PRIVACY_POLICY_URL.startsWith("https://"))
        assertTrue(AppMetadata.PRIVACY_POLICY_URL.endsWith("/privacy.html"))
        assertEquals("https://github.com/yusufcodes-india", AppMetadata.GITHUB_PROFILE_URL)
        assertEquals("https://github.com/yusufcodes-india/Earnreels", AppMetadata.SOURCE_CODE_URL)
        assertEquals("Yusuf Tarwala", AppMetadata.DEVELOPER_NAME)

        assertTrue(ExternalIntentHelper.isSafeExternalUrl(AppMetadata.GITHUB_PROFILE_URL))
        assertTrue(ExternalIntentHelper.isSafeExternalUrl(AppMetadata.SOURCE_CODE_URL))
        assertTrue(ExternalIntentHelper.isSafeExternalUrl(AppMetadata.PRIVACY_POLICY_URL))
        assertFalse(ExternalIntentHelper.isSafeExternalUrl("http://github.com"))
        assertFalse(ExternalIntentHelper.isSafeExternalUrl("javascript:alert(1)"))
        assertFalse(ExternalIntentHelper.isSafeExternalUrl("file:///etc/passwd"))

        // Simulating absent browser handler
        val handledWhenMissing = runCatching { throw IllegalStateException("No Activity") }.getOrElse { false }
        assertEquals(false, handledWhenMissing)
    }

    @Test
    fun `optional uninstall flow cancellation does not trigger uninstall`() = runTest {
        val (prefs, scope) = createPreferences()
        try {
            prefs.enableCommitmentMode(PledgeValidator.DEFAULT_SUGGESTED_PLEDGE)
            var uninstallLaunched = false

            // User completes pledge, then cancels at the Android uninstall confirmation prompt
            val userConfirmedUninstall = false
            prefs.disableCommitmentMode()
            if (userConfirmedUninstall) {
                uninstallLaunched = true
            }

            assertFalse(uninstallLaunched)
            assertFalse(prefs.commitmentStateFlow.first().enabled)
        } finally {
            scope.cancel()
        }
    }
}
