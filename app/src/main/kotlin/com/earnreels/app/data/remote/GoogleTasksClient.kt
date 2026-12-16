package com.earnreels.app.data.remote

import org.json.JSONObject
import java.io.BufferedReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

data class GoogleTaskItem(
    val id: String,
    val title: String = "",
    val notes: String? = null,
    val status: String = "needsAction",
    val due: String? = null
)

data class GoogleTokenResponse(
    val access_token: String,
    val expires_in: Long = 3600L,
    val refresh_token: String? = null,
    val token_type: String? = null
)

interface GoogleTasksApi {
    suspend fun exchangeCodeForTokens(
        clientId: String,
        code: String,
        codeVerifier: String,
        redirectUri: String
    ): GoogleTokenResponse

    suspend fun refreshAccessToken(
        clientId: String,
        refreshToken: String
    ): GoogleTokenResponse

    suspend fun fetchUserEmail(accessToken: String): String?

    suspend fun listTasks(accessToken: String, taskListId: String = "@default"): List<GoogleTaskItem>

    suspend fun createTask(
        accessToken: String,
        title: String,
        notes: String?,
        status: String = "needsAction",
        taskListId: String = "@default"
    ): GoogleTaskItem

    suspend fun updateTaskStatus(
        accessToken: String,
        taskId: String,
        status: String,
        taskListId: String = "@default"
    ): GoogleTaskItem

    suspend fun deleteTask(
        accessToken: String,
        taskId: String,
        taskListId: String = "@default"
    )
}

class HttpGoogleTasksClient : GoogleTasksApi {

    override suspend fun exchangeCodeForTokens(
        clientId: String,
        code: String,
        codeVerifier: String,
        redirectUri: String
    ): GoogleTokenResponse {
        val body = listOf(
            "client_id" to clientId,
            "code" to code,
            "code_verifier" to codeVerifier,
            "redirect_uri" to redirectUri,
            "grant_type" to "authorization_code"
        ).joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val response = request(
            method = "POST",
            urlString = "https://oauth2.googleapis.com/token",
            contentType = "application/x-www-form-urlencoded",
            body = body
        )
        return parseTokenResponse(response)
    }

    override suspend fun refreshAccessToken(
        clientId: String,
        refreshToken: String
    ): GoogleTokenResponse {
        val body = listOf(
            "client_id" to clientId,
            "refresh_token" to refreshToken,
            "grant_type" to "refresh_token"
        ).joinToString("&") { (k, v) ->
            "${URLEncoder.encode(k, "UTF-8")}=${URLEncoder.encode(v, "UTF-8")}"
        }
        val response = request(
            method = "POST",
            urlString = "https://oauth2.googleapis.com/token",
            contentType = "application/x-www-form-urlencoded",
            body = body
        )
        return parseTokenResponse(response)
    }

    override suspend fun fetchUserEmail(accessToken: String): String? {
        return runCatching {
            val response = request(
                method = "GET",
                urlString = "https://www.googleapis.com/oauth2/v2/userinfo",
                accessToken = accessToken
            )
            JSONObject(response).optString("email").takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    override suspend fun listTasks(accessToken: String, taskListId: String): List<GoogleTaskItem> {
        val encodedList = URLEncoder.encode(taskListId, "UTF-8")
        val response = request(
            method = "GET",
            urlString = "https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks?showCompleted=true&showHidden=false&maxResults=100",
            accessToken = accessToken
        )
        val obj = JSONObject(response)
        val arr = obj.optJSONArray("items") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                add(parseTaskItem(item))
            }
        }
    }

    override suspend fun createTask(
        accessToken: String,
        title: String,
        notes: String?,
        status: String,
        taskListId: String
    ): GoogleTaskItem {
        val encodedList = URLEncoder.encode(taskListId, "UTF-8")
        val payload = JSONObject().apply {
            put("title", title)
            if (!notes.isNullOrBlank()) put("notes", notes)
            put("status", status)
        }.toString()
        val response = request(
            method = "POST",
            urlString = "https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks",
            accessToken = accessToken,
            contentType = "application/json",
            body = payload
        )
        return parseTaskItem(JSONObject(response))
    }

    override suspend fun updateTaskStatus(
        accessToken: String,
        taskId: String,
        status: String,
        taskListId: String
    ): GoogleTaskItem {
        val encodedList = URLEncoder.encode(taskListId, "UTF-8")
        val encodedTask = URLEncoder.encode(taskId, "UTF-8")
        val payload = JSONObject().apply {
            put("id", taskId)
            put("status", status)
        }.toString()
        val response = request(
            method = "PATCH",
            urlString = "https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks/$encodedTask",
            accessToken = accessToken,
            contentType = "application/json",
            body = payload
        )
        return parseTaskItem(JSONObject(response))
    }

    override suspend fun deleteTask(accessToken: String, taskId: String, taskListId: String) {
        val encodedList = URLEncoder.encode(taskListId, "UTF-8")
        val encodedTask = URLEncoder.encode(taskId, "UTF-8")
        request(
            method = "DELETE",
            urlString = "https://tasks.googleapis.com/tasks/v1/lists/$encodedList/tasks/$encodedTask",
            accessToken = accessToken
        )
    }

    private fun parseTokenResponse(raw: String): GoogleTokenResponse {
        val obj = JSONObject(raw)
        return GoogleTokenResponse(
            access_token = obj.getString("access_token"),
            expires_in = obj.optLong("expires_in", 3600L),
            refresh_token = obj.optString("refresh_token").takeIf { it.isNotBlank() },
            token_type = obj.optString("token_type").takeIf { it.isNotBlank() }
        )
    }

    private fun parseTaskItem(obj: JSONObject): GoogleTaskItem {
        return GoogleTaskItem(
            id = obj.getString("id"),
            title = obj.optString("title", ""),
            notes = obj.optString("notes").takeIf { it.isNotBlank() },
            status = obj.optString("status", "needsAction"),
            due = obj.optString("due").takeIf { it.isNotBlank() }
        )
    }

    private fun request(
        method: String,
        urlString: String,
        accessToken: String? = null,
        contentType: String? = null,
        body: String? = null
    ): String {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = if (method == "PATCH") "POST" else method
            if (method == "PATCH") {
                setRequestProperty("X-HTTP-Method-Override", "PATCH")
            }
            connectTimeout = 10_000
            readTimeout = 10_000
            if (!accessToken.isNullOrBlank()) {
                setRequestProperty("Authorization", "Bearer $accessToken")
            }
            if (!contentType.isNullOrBlank()) {
                setRequestProperty("Content-Type", contentType)
            }
            if (body != null) {
                doOutput = true
                OutputStreamWriter(outputStream, StandardCharsets.UTF_8).use { writer ->
                    writer.write(body)
                }
            }
        }
        try {
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.bufferedReader(StandardCharsets.UTF_8)?.use(BufferedReader::readText).orEmpty()
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code: ${text.take(200)}")
            }
            return text
        } finally {
            conn.disconnect()
        }
    }
}
