package com.example.config

import com.example.BuildConfig

object VpsConfig {
    val apiBaseUrl: String
        get() = BuildConfig.VPS_API_BASE_URL.trim().let { raw ->
            if (isValidHttpUrl(raw)) {
                if (raw.endsWith("/")) raw else "$raw/"
            } else {
                ""
            }
        }

    val isBackendConfigured: Boolean
        get() = apiBaseUrl.isNotEmpty()

    val apiToken: String
        get() = BuildConfig.VPS_API_TOKEN.trim().takeUnless {
            it.isEmpty() || it.startsWith("YOUR_")
        }.orEmpty()

    val relayHost: String
        get() = BuildConfig.VPS_RELAY_HOST.trim().takeUnless {
            it.isEmpty() || it.startsWith("YOUR_")
        } ?: extractHostFromUrl(apiBaseUrl)

    val relayUdpPort: Int
        get() = BuildConfig.VPS_RELAY_UDP_PORT.trim().toIntOrNull()?.takeIf { it in 1..65535 } ?: 19132

    private fun isValidHttpUrl(url: String): Boolean {
        if (url.isBlank() || url.startsWith("YOUR_")) return false
        return url.startsWith("http://") || url.startsWith("https://")
    }

    private fun extractHostFromUrl(url: String): String {
        if (url.isBlank()) return ""
        return runCatching {
            java.net.URI(url).host.orEmpty()
        }.getOrDefault("")
    }
}
