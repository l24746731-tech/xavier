package com.example.zeno.network

import com.example.zeno.settings.ConnectionMode
import com.example.zeno.settings.MASettings

/**
 * Detailed network connection state for ZENO UI and backend routing.
 */
enum class ConnectionStatus(val isConnected: Boolean) {
    CONNECTED_LAN(true),
    CONNECTED_REMOTE(true),
    OFFLINE(false),
    TIMEOUT(false),
    SERVER_ERROR(false);

    /**
     * Backward compatibility helper for boolean checks.
     */
    val isOnline: Boolean get() = isConnected
}

/**
 * Safe connection diagnostics (contains no secrets/keys).
 */
data class ConnectionDiagnostics(
    val activeRoute: String = "LAN",
    val lastSuccessfulRoute: String? = null,
    val lastLatencyMs: Long = 0L,
    val lastStatusCode: Int? = null,
    val lastErrorMessage: String? = null,
    val isAuthRequired: Boolean = false
)

class NetworkManager {

    /**
     * Cache the last known working route ("LAN" or "REMOTE").
     */
    @Volatile
    var lastActiveRoute: String = "LAN"
        private set

    /**
     * Runtime connection telemetry for UI diagnostics.
     */
    @Volatile
    var diagnostics: ConnectionDiagnostics = ConnectionDiagnostics()
        private set

    /**
     * Create an OmenConnection for a specific target URL and timeout.
     */
    private fun createConnection(baseUrl: String, connectTimeoutMs: Int): OmenConnection {
        return OmenConnection(
            baseUrl = baseUrl,
            apiKey = MASettings.API_KEY,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = MASettings.OMEN_READ_TIMEOUT_MS
        )
    }

    /**
     * Determine connection status according to MASettings.CONNECTION_MODE.
     * In AUTO mode:
     *   1. Checks LAN first with 2.0s timeout.
     *   2. If LAN fails and REMOTE_BASE_URL is set, checks REMOTE with 4.0s timeout.
     *   3. If both fail, reports granular OFFLINE, TIMEOUT, or SERVER_ERROR.
     */
    fun checkOmen(): ConnectionStatus {
        return try {
            when (MASettings.CONNECTION_MODE) {
                ConnectionMode.LAN_ONLY -> {
                    val conn = createConnection(MASettings.LAN_BASE_URL, MASettings.LAN_CONNECT_TIMEOUT_MS)
                    when (val res = conn.probeHealth()) {
                        is HealthCheckResult.Success -> {
                            lastActiveRoute = "LAN"
                            diagnostics = diagnostics.copy(
                                activeRoute = "LAN",
                                lastSuccessfulRoute = "LAN",
                                lastLatencyMs = res.latencyMs,
                                isAuthRequired = res.authRequired,
                                lastErrorMessage = null,
                                lastStatusCode = 200
                            )
                            ConnectionStatus.CONNECTED_LAN
                        }
                        is HealthCheckResult.Error -> {
                            diagnostics = diagnostics.copy(
                                lastStatusCode = res.statusCode,
                                lastErrorMessage = res.message
                            )
                            when {
                                res.isTimeout -> ConnectionStatus.TIMEOUT
                                res.statusCode != null && res.statusCode in 500..599 -> ConnectionStatus.SERVER_ERROR
                                else -> ConnectionStatus.OFFLINE
                            }
                        }
                    }
                }
                ConnectionMode.REMOTE_ONLY -> {
                    if (MASettings.REMOTE_BASE_URL.isBlank()) {
                        diagnostics = diagnostics.copy(lastErrorMessage = "Remote URL is not configured")
                        ConnectionStatus.OFFLINE
                    } else {
                        val conn = createConnection(MASettings.REMOTE_BASE_URL, MASettings.REMOTE_CONNECT_TIMEOUT_MS)
                        when (val res = conn.probeHealth()) {
                            is HealthCheckResult.Success -> {
                                lastActiveRoute = "REMOTE"
                                diagnostics = diagnostics.copy(
                                    activeRoute = "REMOTE",
                                    lastSuccessfulRoute = "REMOTE",
                                    lastLatencyMs = res.latencyMs,
                                    isAuthRequired = res.authRequired,
                                    lastErrorMessage = null,
                                    lastStatusCode = 200
                                )
                                ConnectionStatus.CONNECTED_REMOTE
                            }
                            is HealthCheckResult.Error -> {
                                diagnostics = diagnostics.copy(
                                    lastStatusCode = res.statusCode,
                                    lastErrorMessage = res.message
                                )
                                when {
                                    res.isTimeout -> ConnectionStatus.TIMEOUT
                                    res.statusCode != null && res.statusCode in 500..599 -> ConnectionStatus.SERVER_ERROR
                                    else -> ConnectionStatus.OFFLINE
                                }
                            }
                        }
                    }
                }
                ConnectionMode.AUTO -> {
                    // 1. Try LAN first (fast 2.0s probe)
                    val lanConn = createConnection(MASettings.LAN_BASE_URL, MASettings.LAN_CONNECT_TIMEOUT_MS)
                    val lanRes = lanConn.probeHealth()
                    if (lanRes is HealthCheckResult.Success) {
                        lastActiveRoute = "LAN"
                        diagnostics = diagnostics.copy(
                            activeRoute = "LAN",
                            lastSuccessfulRoute = "LAN",
                            lastLatencyMs = lanRes.latencyMs,
                            isAuthRequired = lanRes.authRequired,
                            lastErrorMessage = null,
                            lastStatusCode = 200
                        )
                        return ConnectionStatus.CONNECTED_LAN
                    }

                    // 2. Fallback to Remote Tailscale URL if configured
                    if (MASettings.REMOTE_BASE_URL.isNotBlank()) {
                        val remoteConn = createConnection(MASettings.REMOTE_BASE_URL, MASettings.REMOTE_CONNECT_TIMEOUT_MS)
                        val remoteRes = remoteConn.probeHealth()
                        if (remoteRes is HealthCheckResult.Success) {
                            lastActiveRoute = "REMOTE"
                            diagnostics = diagnostics.copy(
                                activeRoute = "REMOTE",
                                lastSuccessfulRoute = "REMOTE",
                                lastLatencyMs = remoteRes.latencyMs,
                                isAuthRequired = remoteRes.authRequired,
                                lastErrorMessage = null,
                                lastStatusCode = 200
                            )
                            return ConnectionStatus.CONNECTED_REMOTE
                        }

                        // Both failed -> evaluate error cause
                        val remoteErr = remoteRes as? HealthCheckResult.Error
                        diagnostics = diagnostics.copy(
                            lastStatusCode = remoteErr?.statusCode,
                            lastErrorMessage = remoteErr?.message
                        )
                        return when {
                            remoteErr?.isTimeout == true -> ConnectionStatus.TIMEOUT
                            remoteErr?.statusCode != null && remoteErr.statusCode in 500..599 -> ConnectionStatus.SERVER_ERROR
                            else -> ConnectionStatus.OFFLINE
                        }
                    }

                    // No remote configured, evaluate LAN error
                    val lanErr = lanRes as? HealthCheckResult.Error
                    diagnostics = diagnostics.copy(
                        lastStatusCode = lanErr?.statusCode,
                        lastErrorMessage = lanErr?.message
                    )
                    when {
                        lanErr?.isTimeout == true -> ConnectionStatus.TIMEOUT
                        lanErr?.statusCode != null && lanErr.statusCode in 500..599 -> ConnectionStatus.SERVER_ERROR
                        else -> ConnectionStatus.OFFLINE
                    }
                }
            }
        } catch (_: Exception) {
            ConnectionStatus.SERVER_ERROR
        }
    }

    /**
     * Send a message to OMEN with automatic failover between LAN and REMOTE.
     */
    fun sendToOmen(message: String, sessionId: String? = null): OmenResult {
        val result = when (MASettings.CONNECTION_MODE) {
            ConnectionMode.LAN_ONLY -> {
                val conn = createConnection(MASettings.LAN_BASE_URL, MASettings.LAN_CONNECT_TIMEOUT_MS)
                conn.chat(message, sessionId, connectionTag = "LAN")
            }
            ConnectionMode.REMOTE_ONLY -> {
                if (MASettings.REMOTE_BASE_URL.isBlank()) {
                    OmenResult.Error("Remote Tailscale URL is not configured.")
                } else {
                    val conn = createConnection(MASettings.REMOTE_BASE_URL, MASettings.REMOTE_CONNECT_TIMEOUT_MS)
                    conn.chat(message, sessionId, connectionTag = "REMOTE")
                }
            }
            ConnectionMode.AUTO -> {
                // If last active route was REMOTE and configured, try REMOTE first for low latency;
                // Otherwise try LAN first, then fallback to REMOTE.
                if (lastActiveRoute == "REMOTE" && MASettings.REMOTE_BASE_URL.isNotBlank()) {
                    val remoteConn = createConnection(MASettings.REMOTE_BASE_URL, MASettings.REMOTE_CONNECT_TIMEOUT_MS)
                    val res = remoteConn.chat(message, sessionId, connectionTag = "REMOTE")
                    if (res is OmenResult.Success) {
                        res
                    } else {
                        // Remote failed, try LAN
                        val lanConn = createConnection(MASettings.LAN_BASE_URL, MASettings.LAN_CONNECT_TIMEOUT_MS)
                        val lanRes = lanConn.chat(message, sessionId, connectionTag = "LAN")
                        if (lanRes is OmenResult.Success) {
                            lastActiveRoute = "LAN"
                        }
                        lanRes
                    }
                } else {
                    // Try LAN first
                    val lanConn = createConnection(MASettings.LAN_BASE_URL, MASettings.LAN_CONNECT_TIMEOUT_MS)
                    val lanRes = lanConn.chat(message, sessionId, connectionTag = "LAN")
                    if (lanRes is OmenResult.Success) {
                        lastActiveRoute = "LAN"
                        lanRes
                    } else if (MASettings.REMOTE_BASE_URL.isNotBlank()) {
                        val remoteConn = createConnection(MASettings.REMOTE_BASE_URL, MASettings.REMOTE_CONNECT_TIMEOUT_MS)
                        val remoteRes = remoteConn.chat(message, sessionId, connectionTag = "REMOTE")
                        if (remoteRes is OmenResult.Success) {
                            lastActiveRoute = "REMOTE"
                        }
                        remoteRes
                    } else {
                        lanRes
                    }
                }
            }
        }

        // Update diagnostics telemetry
        when (result) {
            is OmenResult.Success -> {
                diagnostics = diagnostics.copy(
                    activeRoute = result.connectionType,
                    lastSuccessfulRoute = result.connectionType,
                    lastLatencyMs = result.processingMs,
                    lastStatusCode = 200,
                    lastErrorMessage = null
                )
            }
            is OmenResult.Error -> {
                diagnostics = diagnostics.copy(
                    lastStatusCode = result.statusCode,
                    lastErrorMessage = result.message
                )
            }
        }

        return result
    }

    /**
     * Check whether the phone has working Internet access.
     */
    fun hasInternet(): Boolean {
        return try {
            createConnection(MASettings.LAN_BASE_URL, 3_000).hasInternet()
        } catch (_: Exception) {
            false
        }
    }
}