package com.example.zeno.network

import org.json.JSONObject
import java.net.ConnectException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

// ============================================================
// OMEN RESULT — carries session tracking + route + network metadata
// ============================================================

sealed class OmenResult {

    data class Success(
        val reply: String,
        val route: String = "chat",
        val action: String? = null,
        val status: String = "completed",
        val sessionId: String? = null,          // persistent session tracking
        val processingMs: Long = 0L,            // server processing time
        val connectionType: String = "direct"   // "LAN" or "REMOTE"
    ) : OmenResult()

    data class Error(
        val message: String,
        val statusCode: Int? = null,
        val isTimeout: Boolean = false,
        val isOffline: Boolean = false,
        val isAuthError: Boolean = false
    ) : OmenResult()
}

// ============================================================
// HEALTH CHECK RESULT — detailed diagnostic probe
// ============================================================

sealed class HealthCheckResult {
    data class Success(
        val authRequired: Boolean = false,
        val version: String = "0.4.0",
        val latencyMs: Long = 0L
    ) : HealthCheckResult()

    data class Error(
        val message: String,
        val statusCode: Int? = null,
        val isTimeout: Boolean = false,
        val isOffline: Boolean = false,
        val isAuthError: Boolean = false
    ) : HealthCheckResult()
}

// ============================================================
// OMEN CONNECTION
// Version: 3.1 — dual-route support, auth headers & diagnostics
// ============================================================

class OmenConnection(
    private val baseUrl: String,
    private val apiKey: String = "",
    private val connectTimeoutMs: Int = 3_000,
    private val readTimeoutMs: Int = 120_000
) {

    private val cleanBaseUrl: String
        get() = baseUrl.trim().removeSuffix("/")

    /**
     * Actively probes /health to determine server reachability, latency, and auth requirement.
     */
    fun probeHealth(): HealthCheckResult {
        var connection: HttpURLConnection? = null
        val startTime = System.currentTimeMillis()

        return try {
            val url = URL("$cleanBaseUrl/health")

            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = connectTimeoutMs
                readTimeout = connectTimeoutMs
                useCaches = false
                setRequestProperty("Accept", "application/json")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("X-MA-Key", apiKey)
                }
            }

            val statusCode = connection.responseCode
            val elapsedMs = System.currentTimeMillis() - startTime

            if (statusCode in 200..299) {
                val body = connection.inputStream.bufferedReader().use { it.readText() }
                val json = try { JSONObject(body) } catch (_: Exception) { null }
                val authReq = json?.optBoolean("auth_required", false) ?: false
                val ver = json?.optString("version", "0.4.0") ?: "0.4.0"
                HealthCheckResult.Success(authRequired = authReq, version = ver, latencyMs = elapsedMs)
            } else if (statusCode == 401 || statusCode == 403) {
                HealthCheckResult.Error("Authentication required or invalid key (HTTP $statusCode)", statusCode = statusCode, isAuthError = true)
            } else if (statusCode in 500..599) {
                HealthCheckResult.Error("Server error (HTTP $statusCode)", statusCode = statusCode)
            } else {
                HealthCheckResult.Error("HTTP $statusCode", statusCode = statusCode)
            }
        } catch (_: SocketTimeoutException) {
            HealthCheckResult.Error("Connection timed out", isTimeout = true)
        } catch (_: ConnectException) {
            HealthCheckResult.Error("Host unreachable", isOffline = true)
        } catch (e: Exception) {
            HealthCheckResult.Error(e.localizedMessage ?: "Offline", isOffline = true)
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Backward compatibility check.
     */
    fun isAvailable(): Boolean {
        return probeHealth() is HealthCheckResult.Success
    }

    /**
     * Send a chat message to OMEN MA Backend.
     * Includes API key header (X-MA-Key) if configured and session_id.
     */
    fun chat(
        message: String,
        sessionId: String? = null,
        connectionTag: String = "direct"
    ): OmenResult {
        var connection: HttpURLConnection? = null

        return try {
            val trimmedMessage = message.trim()

            if (trimmedMessage.isEmpty()) {
                return OmenResult.Error("Message cannot be empty.")
            }

            val url = URL("$cleanBaseUrl/chat")

            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs.coerceAtLeast(5_000)
                readTimeout = readTimeoutMs
                doOutput = true
                useCaches = false
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("Accept", "application/json")
                if (apiKey.isNotBlank()) {
                    setRequestProperty("X-MA-Key", apiKey)
                }
            }

            val requestBody = JSONObject().apply {
                put("message", trimmedMessage)
                if (sessionId != null) put("session_id", sessionId)
            }.toString()

            val startTime = System.currentTimeMillis()

            connection.outputStream.use { output ->
                output.write(requestBody.toByteArray(Charsets.UTF_8))
                output.flush()
            }

            val statusCode = connection.responseCode
            val elapsedMs = System.currentTimeMillis() - startTime

            if (statusCode !in 200..299) {
                val serverMessage =
                    connection.errorStream
                        ?.bufferedReader()
                        ?.use { it.readText() }
                        ?.takeIf { it.isNotBlank() }

                val isAuth = (statusCode == 401 || statusCode == 403)
                return OmenResult.Error(
                    message = serverMessage ?: "OMEN returned HTTP $statusCode",
                    statusCode = statusCode,
                    isAuthError = isAuth
                )
            }

            val responseText =
                connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

            if (responseText.isBlank()) {
                return OmenResult.Error(
                    message = "OMEN returned an empty response.",
                    statusCode = statusCode
                )
            }

            val json = try {
                JSONObject(responseText)
            } catch (_: Exception) {
                null
            }

            val reply = json?.optString("reply")
                ?.takeIf { it.isNotBlank() }
                ?: responseText

            val route = json?.optString("route")
                ?.takeIf { it.isNotBlank() }
                ?: "chat"

            val action = json?.optString("action")
                ?.takeIf { it.isNotBlank() }

            val status = json?.optString("status")
                ?.takeIf { it.isNotBlank() }
                ?: "completed"

            // Extract the session_id that the backend assigned/confirmed
            val returnedSessionId = json?.optString("session_id")
                ?.takeIf { it.isNotBlank() }

            OmenResult.Success(
                reply = reply,
                route = route,
                action = action,
                status = status,
                sessionId = returnedSessionId ?: sessionId,
                processingMs = elapsedMs,
                connectionType = connectionTag
            )

        } catch (e: SocketTimeoutException) {
            OmenResult.Error("OMEN request timed out.", isTimeout = true)

        } catch (e: ConnectException) {
            OmenResult.Error("Could not connect to OMEN ($cleanBaseUrl).", isOffline = true)

        } catch (e: Exception) {
            OmenResult.Error(
                e.localizedMessage ?: "Failed to communicate with OMEN."
            )

        } finally {
            connection?.disconnect()
        }
    }

    fun hasInternet(): Boolean {
        var connection: HttpURLConnection? = null

        return try {
            val url = URL("https://clients3.google.com/generate_204")

            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 3_000
                readTimeout = 3_000
                instanceFollowRedirects = false
                useCaches = false
            }

            val code = connection.responseCode
            code == 204 || code in 200..299

        } catch (_: Exception) {
            false

        } finally {
            connection?.disconnect()
        }
    }
}