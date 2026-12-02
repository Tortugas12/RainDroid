package com.raindroid.app.widget

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

data class WebhookExecutionResult(
    val statusCode: Int,
    val statusLabel: String,
    val isSuccess: Boolean,
    val checkedEpochMs: Long,
)

/**
 * Lightweight zero-dependency HTTP webhook & server health-ping executor (6s timeout on Dispatchers.IO).
 */
object WebhookHttpExecutor {
    private const val TIMEOUT_MS = 6_000

    suspend fun execute(
        urlString: String,
        method: String = "POST",
        authHeaderName: String = "",
        authHeaderValue: String = "",
    ): WebhookExecutionResult = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val trimmedUrl = urlString.trim()
        if (trimmedUrl.isBlank()) {
            return@withContext WebhookExecutionResult(
                statusCode = 0,
                statusLabel = "No URL set",
                isSuccess = false,
                checkedEpochMs = now,
            )
        }
        val normalizedMethod = if (method.equals("GET", ignoreCase = true)) "GET" else "POST"
        var conn: HttpURLConnection? = null
        try {
            val url = URL(trimmedUrl)
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = normalizedMethod
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "RainDroid/2.0")
                if (authHeaderName.isNotBlank() && authHeaderValue.isNotBlank()) {
                    setRequestProperty(authHeaderName.trim(), authHeaderValue.trim())
                }
                if (normalizedMethod == "POST") {
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json")
                    outputStream.use { it.write("{}".toByteArray(Charsets.UTF_8)) }
                }
            }
            val code = conn.responseCode
            val message = conn.responseMessage?.takeIf { it.isNotBlank() } ?: if (code in 200..299) "OK" else "Error"
            val ok = code in 200..299
            WebhookExecutionResult(
                statusCode = code,
                statusLabel = "$code $message",
                isSuccess = ok,
                checkedEpochMs = System.currentTimeMillis(),
            )
        } catch (_: Exception) {
            WebhookExecutionResult(
                statusCode = 0,
                statusLabel = "Offline",
                isSuccess = false,
                checkedEpochMs = System.currentTimeMillis(),
            )
        } finally {
            conn?.disconnect()
        }
    }
}
