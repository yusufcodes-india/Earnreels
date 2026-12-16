package com.earnreels.app.data.remote

import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.earnreels.app.core.time.TodayProvider
import com.earnreels.app.data.preferences.UserPreferences
import com.earnreels.app.data.repository.StudyGoalRepository
import com.earnreels.app.domain.model.StudyGoalCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.security.MessageDigest
import java.security.SecureRandom

class GoogleTasksSyncManager(
    private val preferences: UserPreferences,
    private val goalRepository: StudyGoalRepository,
    private val api: GoogleTasksApi = HttpGoogleTasksClient(),
    private val todayProvider: TodayProvider = TodayProvider.shared,
    private val nowMillis: () -> Long = { System.currentTimeMillis() }
) {
    suspend fun buildAuthIntent(clientId: String): Intent {
        val trimmedClientId = clientId.trim()
        require(trimmedClientId.isNotEmpty()) { "Enter your Google OAuth Client ID first" }
        preferences.setGoogleTasksClientId(trimmedClientId)

        val verifier = generateCodeVerifier()
        preferences.saveGoogleTasksCodeVerifier(verifier)
        val challenge = sha256Base64Url(verifier)

        val authUri = Uri.Builder()
            .scheme("https")
            .authority("accounts.google.com")
            .path("/o/oauth2/v2/auth")
            .appendQueryParameter("client_id", trimmedClientId)
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("scope", OAUTH_SCOPE)
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("access_type", "offline")
            .appendQueryParameter("prompt", "consent")
            .build()

        return Intent(Intent.ACTION_VIEW, authUri)
    }

    suspend fun completeAuthFromCode(code: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val state = preferences.googleTasksStateFlow.first()
            val clientId = state.clientId.trim()
            val verifier = state.pendingCodeVerifier
            require(clientId.isNotEmpty()) { "Google OAuth Client ID missing" }
            require(!verifier.isNullOrBlank()) { "OAuth session expired; please tap Connect again" }

            val tokenResp = api.exchangeCodeForTokens(
                clientId = clientId,
                code = code,
                codeVerifier = verifier,
                redirectUri = REDIRECT_URI
            )
            val expiresAt = nowMillis() + tokenResp.expires_in * 1000L
            val email = api.fetchUserEmail(tokenResp.access_token)
            preferences.saveGoogleTasksTokens(
                accessToken = tokenResp.access_token,
                refreshToken = tokenResp.refresh_token,
                expiresAtMs = expiresAt,
                accountEmail = email
            )
        }.onFailure { err ->
            preferences.updateGoogleTasksSyncResult(null, err.message ?: "Google sign-in failed")
        }.map { Unit }.also { result ->
            if (result.isSuccess) {
                syncNow()
            }
        }
    }

    suspend fun syncNow(): Result<Unit> = withContext(Dispatchers.IO) {
        val result = runCatching {
            val accessToken = getValidAccessToken() ?: throw IllegalStateException("Not connected to Google Tasks")
            val today = todayProvider.currentDateString()
            val remoteTasks = api.listTasks(accessToken)
            val remoteById = remoteTasks.associateBy { it.id }

            val existingMap = preferences.goalToGoogleTaskMapFlow.first()
            val mappedTaskIds = existingMap.values.toSet()

            // 1. Pull new open Google Tasks into today's goals
            for (task in remoteTasks) {
                if (task.title.isBlank()) continue
                if (task.status == STATUS_NEEDS_ACTION && task.id !in mappedTaskIds) {
                    val newGoalId = goalRepository.addGoal(
                        title = task.title.trim(),
                        targetMinutes = DEFAULT_IMPORTED_MINUTES,
                        category = StudyGoalCategory.STUDY,
                        date = today
                    )
                    preferences.setGoalGoogleTaskMapping(newGoalId, task.id)
                }
            }

            // 2. Sync completion status for mapped goals & push unmapped local goals
            val updatedMap = preferences.goalToGoogleTaskMapFlow.first()
            val localGoals = goalRepository.getGoalsForDate(today).first()
            for (goal in localGoals) {
                val mappedId = updatedMap[goal.id]
                if (mappedId == null) {
                    val created = api.createTask(
                        accessToken = accessToken,
                        title = goal.title,
                        notes = "EarnReels goal (${goal.targetMinutes} min)",
                        status = if (goal.isCompleted) STATUS_COMPLETED else STATUS_NEEDS_ACTION
                    )
                    preferences.setGoalGoogleTaskMapping(goal.id, created.id)
                } else {
                    val remote = remoteById[mappedId]
                    if (remote != null) {
                        if (remote.status == STATUS_COMPLETED && !goal.isCompleted) {
                            goalRepository.markGoalCompleted(goal.id)
                        } else if (goal.isCompleted && remote.status != STATUS_COMPLETED) {
                            api.updateTaskStatus(accessToken, mappedId, STATUS_COMPLETED)
                        }
                    }
                }
            }

            preferences.updateGoogleTasksSyncResult(nowMillis(), null)
        }

        result.onFailure { err ->
            preferences.updateGoogleTasksSyncResult(null, err.message ?: "Google Tasks sync failed")
        }
        result.map { Unit }
    }

    suspend fun pushGoalCreated(goalId: Long, title: String, targetMinutes: Int) = withContext(Dispatchers.IO) {
        val state = preferences.googleTasksStateFlow.first()
        if (!state.isConnected) return@withContext
        runCatching {
            val token = getValidAccessToken() ?: return@withContext
            val created = api.createTask(
                accessToken = token,
                title = title,
                notes = "EarnReels goal ($targetMinutes min)",
                status = STATUS_NEEDS_ACTION
            )
            preferences.setGoalGoogleTaskMapping(goalId, created.id)
            preferences.updateGoogleTasksSyncResult(nowMillis(), null)
        }
    }

    suspend fun pushGoalCompleted(goalId: Long) = withContext(Dispatchers.IO) {
        val state = preferences.googleTasksStateFlow.first()
        if (!state.isConnected) return@withContext
        val taskId = preferences.goalToGoogleTaskMapFlow.first()[goalId] ?: return@withContext
        runCatching {
            val token = getValidAccessToken() ?: return@withContext
            api.updateTaskStatus(token, taskId, STATUS_COMPLETED)
            preferences.updateGoogleTasksSyncResult(nowMillis(), null)
        }
    }

    suspend fun pushGoalDeleted(goalId: Long) = withContext(Dispatchers.IO) {
        val taskId = preferences.goalToGoogleTaskMapFlow.first()[goalId]
        preferences.removeGoalGoogleTaskMapping(goalId)
        val state = preferences.googleTasksStateFlow.first()
        if (!state.isConnected || taskId == null) return@withContext
        runCatching {
            val token = getValidAccessToken() ?: return@withContext
            api.deleteTask(token, taskId)
        }
    }

    private suspend fun getValidAccessToken(): String? {
        val state = preferences.googleTasksStateFlow.first()
        if (!state.isConnected) return null
        val now = nowMillis()
        if (!state.accessToken.isNullOrBlank() && state.tokenExpiryMs > now + 60_000L) {
            return state.accessToken
        }
        val refreshToken = state.refreshToken ?: return state.accessToken
        val refreshed = api.refreshAccessToken(state.clientId, refreshToken)
        val expiresAt = now + refreshed.expires_in * 1000L
        preferences.saveGoogleTasksTokens(
            accessToken = refreshed.access_token,
            refreshToken = refreshed.refresh_token ?: refreshToken,
            expiresAtMs = expiresAt,
            accountEmail = state.accountEmail
        )
        return refreshed.access_token
    }

    companion object {
        const val REDIRECT_URI = "com.earnreels.app://oauth2redirect"
        const val OAUTH_SCOPE =
            "https://www.googleapis.com/auth/tasks https://www.googleapis.com/auth/userinfo.email"
        const val STATUS_NEEDS_ACTION = "needsAction"
        const val STATUS_COMPLETED = "completed"
        const val DEFAULT_IMPORTED_MINUTES = 25

        private fun generateCodeVerifier(): String {
            val bytes = ByteArray(32)
            SecureRandom().nextBytes(bytes)
            return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }

        private fun sha256Base64Url(input: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.US_ASCII))
            return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        }
    }
}
