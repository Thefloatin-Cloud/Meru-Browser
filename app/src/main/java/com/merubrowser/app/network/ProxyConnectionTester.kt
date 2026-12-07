package com.merubrowser.app.network

import android.util.Base64
import com.merubrowser.app.model.CustomProxyScheme
import com.merubrowser.app.model.IpCheckResult
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.ProxyHubConfig
import com.merubrowser.app.model.WireGuardRuntimeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.Authenticator
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.PasswordAuthentication
import java.net.Proxy
import java.net.URL

/**
 * Fetches live egress IP address, country, and ISP/Org over the currently active Proxy Hub route
 * (Direct, Custom HTTP/HTTPS/SOCKS5 proxy, Tor SOCKS5 bridge, WireGuard VPN, or Tor over VPN).
 */
object ProxyConnectionTester {

    suspend fun testConnection(
        config: ProxyHubConfig,
        wireGuardState: WireGuardRuntimeState
    ): IpCheckResult = withContext(Dispatchers.IO) {
        val startedAt = System.currentTimeMillis()
        val routeSummary = buildRouteSummary(config, wireGuardState)

        // Pre-flight validation for misconfigured routes
        when (config.mode) {
            ProxyConnectionMode.CUSTOM_PROXY -> {
                if (!config.customProxy.isValid) {
                    return@withContext IpCheckResult(
                        isTesting = false,
                        routeSummary = routeSummary,
                        error = "Configure a valid proxy host and port before testing.",
                        checkedAt = System.currentTimeMillis()
                    )
                }
            }
            ProxyConnectionMode.TOR -> {
                if (!config.torBridge.isValid) {
                    return@withContext IpCheckResult(
                        isTesting = false,
                        routeSummary = routeSummary,
                        error = "Configure a valid Tor SOCKS5 host and port before testing.",
                        checkedAt = System.currentTimeMillis()
                    )
                }
            }
            ProxyConnectionMode.WIREGUARD -> {
                if (!wireGuardState.isRunning) {
                    return@withContext IpCheckResult(
                        isTesting = false,
                        routeSummary = routeSummary,
                        error = "WireGuard tunnel is not connected yet. Connect WireGuard first.",
                        checkedAt = System.currentTimeMillis()
                    )
                }
            }
            ProxyConnectionMode.TOR_OVER_VPN -> {
                if (!wireGuardState.isRunning) {
                    return@withContext IpCheckResult(
                        isTesting = false,
                        routeSummary = routeSummary,
                        error = "WireGuard tunnel is not active. Connect Tor over VPN first.",
                        checkedAt = System.currentTimeMillis()
                    )
                }
                if (!config.torBridge.isValid) {
                    return@withContext IpCheckResult(
                        isTesting = false,
                        routeSummary = routeSummary,
                        error = "Configure a valid Tor SOCKS5 bridge port before testing.",
                        checkedAt = System.currentTimeMillis()
                    )
                }
            }
            ProxyConnectionMode.DIRECT -> Unit
        }

        val (javaProxy, proxyUsername, proxyPassword) = resolveJavaProxy(config)
        val appliedAuth = proxyUsername.isNotEmpty()
        if (appliedAuth) {
            Authenticator.setDefault(object : Authenticator() {
                override fun getPasswordAuthentication(): PasswordAuthentication {
                    return PasswordAuthentication(proxyUsername, proxyPassword.toCharArray())
                }
            })
        }

        try {
            val geo = fetchGeoIp(javaProxy, proxyUsername, proxyPassword)
                ?: return@withContext IpCheckResult(
                    isTesting = false,
                    routeSummary = routeSummary,
                    error = buildFriendlyError(config.mode),
                    checkedAt = System.currentTimeMillis()
                )

            val torVerified = if (
                config.mode == ProxyConnectionMode.TOR ||
                config.mode == ProxyConnectionMode.TOR_OVER_VPN
            ) {
                verifyTorExit(javaProxy)
            } else {
                null
            }

            val latency = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            IpCheckResult(
                isTesting = false,
                ip = geo.ip,
                country = geo.country,
                countryCode = geo.countryCode,
                ispOrOrg = geo.org,
                isTorExit = torVerified,
                latencyMs = latency,
                routeSummary = routeSummary,
                error = null,
                checkedAt = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            IpCheckResult(
                isTesting = false,
                routeSummary = routeSummary,
                error = e.message?.takeIf { it.isNotBlank() } ?: buildFriendlyError(config.mode),
                checkedAt = System.currentTimeMillis()
            )
        } finally {
            if (appliedAuth) {
                Authenticator.setDefault(null)
            }
        }
    }

    private data class GeoPayload(
        val ip: String,
        val country: String,
        val countryCode: String,
        val org: String
    )

    private fun resolveJavaProxy(config: ProxyHubConfig): Triple<Proxy, String, String> {
        return when (config.mode) {
            ProxyConnectionMode.DIRECT, ProxyConnectionMode.WIREGUARD -> {
                Triple(Proxy.NO_PROXY, "", "")
            }
            ProxyConnectionMode.CUSTOM_PROXY -> {
                val cp = config.customProxy
                val type = when (cp.scheme) {
                    CustomProxyScheme.SOCKS5 -> Proxy.Type.SOCKS
                    CustomProxyScheme.HTTP, CustomProxyScheme.HTTPS -> Proxy.Type.HTTP
                }
                val addr = InetSocketAddress.createUnresolved(cp.host.trim(), cp.port)
                Triple(Proxy(type, addr), cp.username, cp.password)
            }
            ProxyConnectionMode.TOR, ProxyConnectionMode.TOR_OVER_VPN -> {
                val tor = config.torBridge
                val addr = InetSocketAddress(tor.host.trim(), tor.port)
                Triple(Proxy(Proxy.Type.SOCKS, addr), "", "")
            }
        }
    }

    private fun fetchGeoIp(
        proxy: Proxy,
        proxyUser: String,
        proxyPass: String
    ): GeoPayload? {
        // Endpoint 1: ipwho.is (HTTPS, no key, rich JSON)
        runCatching {
            val raw = httpGetJson("https://ipwho.is/", proxy, proxyUser, proxyPass)
            if (raw != null) {
                val json = JSONObject(raw)
                val ip = json.optString("ip", "").trim()
                if (ip.isNotEmpty() && json.optBoolean("success", true)) {
                    val conn = json.optJSONObject("connection")
                    val org = conn?.optString("isp", "")?.ifBlank {
                        conn.optString("org", "")
                    }.orEmpty()
                    return GeoPayload(
                        ip = ip,
                        country = json.optString("country", "Unknown"),
                        countryCode = json.optString("country_code", ""),
                        org = org
                    )
                }
            }
        }

        // Endpoint 2: api.ip.sb/geoip
        runCatching {
            val raw = httpGetJson("https://api.ip.sb/geoip", proxy, proxyUser, proxyPass)
            if (raw != null) {
                val json = JSONObject(raw)
                val ip = json.optString("ip", "").trim()
                if (ip.isNotEmpty()) {
                    return GeoPayload(
                        ip = ip,
                        country = json.optString("country", "Unknown"),
                        countryCode = json.optString("country_code", ""),
                        org = json.optString("organization", json.optString("isp", ""))
                    )
                }
            }
        }

        // Endpoint 3: api.ipify.org (minimal fallback)
        runCatching {
            val raw = httpGetJson("https://api.ipify.org?format=json", proxy, proxyUser, proxyPass)
            if (raw != null) {
                val json = JSONObject(raw)
                val ip = json.optString("ip", "").trim()
                if (ip.isNotEmpty()) {
                    return GeoPayload(
                        ip = ip,
                        country = "Unknown",
                        countryCode = "",
                        org = ""
                    )
                }
            }
        }

        return null
    }

    private fun verifyTorExit(proxy: Proxy): Boolean? {
        return runCatching {
            val raw = httpGetJson("https://check.torproject.org/api/ip", proxy, "", "")
            if (raw != null) {
                JSONObject(raw).optBoolean("IsTor", false)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun httpGetJson(
        urlString: String,
        proxy: Proxy,
        proxyUser: String,
        proxyPass: String
    ): String? {
        val conn = (URL(urlString).openConnection(proxy) as? HttpURLConnection) ?: return null
        return try {
            conn.requestMethod = "GET"
            conn.connectTimeout = 9_000
            conn.readTimeout = 9_000
            conn.setRequestProperty("Accept", "application/json")
            conn.setRequestProperty("User-Agent", "MeruBrowser/1.1")
            if (proxy.type() == Proxy.Type.HTTP && proxyUser.isNotEmpty()) {
                val token = Base64.encodeToString(
                    "$proxyUser:$proxyPass".toByteArray(Charsets.UTF_8),
                    Base64.NO_WRAP
                )
                conn.setRequestProperty("Proxy-Authorization", "Basic $token")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                BufferedReader(InputStreamReader(conn.inputStream)).use { it.readText() }
            } else {
                null
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun buildRouteSummary(
        config: ProxyHubConfig,
        wireGuardState: WireGuardRuntimeState
    ): String {
        return when (config.mode) {
            ProxyConnectionMode.DIRECT -> "Direct system network"
            ProxyConnectionMode.CUSTOM_PROXY ->
                "${config.customProxy.scheme.label} · ${config.customProxy.host}:${config.customProxy.port}"
            ProxyConnectionMode.TOR ->
                "Tor SOCKS5 · ${config.torBridge.host}:${config.torBridge.port}"
            ProxyConnectionMode.WIREGUARD ->
                "WireGuard · ${wireGuardState.activeEndpoint.ifBlank { config.wireGuardProfile.endpoint }}"
            ProxyConnectionMode.TOR_OVER_VPN ->
                "WireGuard (${wireGuardState.activeEndpoint.ifBlank { config.wireGuardProfile.endpoint }}) → Tor :${config.torBridge.port}"
        }
    }

    private fun buildFriendlyError(mode: ProxyConnectionMode): String {
        return when (mode) {
            ProxyConnectionMode.DIRECT -> "Could not reach IP check service. Check your internet connection."
            ProxyConnectionMode.CUSTOM_PROXY -> "Proxy connection failed. Verify host, port, scheme, and credentials."
            ProxyConnectionMode.TOR -> "Could not reach network through Tor SOCKS5. Make sure Orbot is connected."
            ProxyConnectionMode.WIREGUARD -> "No response over WireGuard tunnel. Verify your peer endpoint, keys, and AllowedIPs."
            ProxyConnectionMode.TOR_OVER_VPN -> "Two-hop check failed. Verify both WireGuard tunnel and Orbot Tor daemon are running."
        }
    }
}
