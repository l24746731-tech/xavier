package com.example.zeno.settings

/**
 * Connection modes for reaching the MA Backend.
 */
enum class ConnectionMode {
    /**
     * Tries LAN first with a short timeout (2s); if unreachable,
     * seamlessly falls back to Remote/Tailscale URL.
     */
    AUTO,

    /**
     * Strict local Wi-Fi only.
     */
    LAN_ONLY,

    /**
     * Strict remote / Tailscale only.
     */
    REMOTE_ONLY
}

/**
 * Central configuration for the ZENO phone application.
 * Supports dual-connection networking (LAN + Tailscale/Remote) with auth keys.
 */
object MASettings {

    // ---------------------------------------------------------
    // OMEN CONNECTION ENDPOINTS
    // ---------------------------------------------------------

    /**
     * Local Wi-Fi / LAN IP address for OMEN.
     */
    var LAN_BASE_URL: String = "http://10.88.22.45:8000"

    /**
     * Remote Tailscale URL or MagicDNS hostname.
     * e.g. "http://omen.tailnet.ts.net:8000" or "http://100.71.252.95:8000"
     */
    var REMOTE_BASE_URL: String = "http://100.71.252.95:8000"

    /**
     * Backward compatibility alias for OMEN_BASE_URL.
     */
    val OMEN_BASE_URL: String
        get() = if (CONNECTION_MODE == ConnectionMode.REMOTE_ONLY && REMOTE_BASE_URL.isNotBlank()) {
            REMOTE_BASE_URL
        } else {
            LAN_BASE_URL
        }

    /**
     * Active connection strategy.
     */
    var CONNECTION_MODE: ConnectionMode = ConnectionMode.AUTO

    /**
     * Optional pre-shared API key for MA authentication.
     */
    var API_KEY: String = ""

    // ---------------------------------------------------------
    // TIMEOUT CONFIGURATION
    // ---------------------------------------------------------

    /**
     * Fast LAN connection check timeout (2 seconds).
     */
    const val LAN_CONNECT_TIMEOUT_MS = 2_000

    /**
     * Remote / Tailscale connection check timeout (4 seconds).
     */
    const val REMOTE_CONNECT_TIMEOUT_MS = 4_000

    /**
     * Legacy connect timeout fallback.
     */
    const val OMEN_CONNECT_TIMEOUT_MS = 3_000

    /**
     * Maximum time allowed for an OMEN chat / task execution response.
     * AI thinking and code generation can take up to 2 minutes.
     */
    const val OMEN_READ_TIMEOUT_MS = 120_000

    // ---------------------------------------------------------
    // INTERNET & FALLBACK
    // ---------------------------------------------------------

    /**
     * Internet connectivity check timeout.
     */
    const val INTERNET_TIMEOUT_MS = 3_000

    /**
     * Automatically check OMEN when ZENO starts.
     */
    const val AUTO_CONNECT_OMEN = true

    /**
     * Automatically use local AI when OMEN is unavailable.
     */
    const val ENABLE_LOCAL_FALLBACK = true

    // ---------------------------------------------------------
    // DEBUG
    // ---------------------------------------------------------

    const val DEBUG_MODE = true
}