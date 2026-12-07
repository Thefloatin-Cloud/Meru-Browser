package com.merubrowser.app.network

import com.merubrowser.app.model.WireGuardProfile
import com.wireguard.config.Config
import java.io.BufferedReader
import java.io.StringReader

/**
 * Parses, validates, and formats standard WireGuard `.conf` files using both structured
 * extraction (for Meru's UI summary) and the official WireGuard `Config.parse(...)` validator.
 */
object WireGuardConfigParser {

    sealed interface ParseResult {
        data class Success(val profile: WireGuardProfile, val nativeConfig: Config) : ParseResult
        data class Error(val message: String) : ParseResult
    }

    fun parse(rawText: String, profileName: String = ""): ParseResult {
        val cleaned = rawText.replace("\r\n", "\n").trim()
        if (cleaned.isEmpty()) {
            return ParseResult.Error("WireGuard configuration is empty")
        }

        val nativeConfig = try {
            Config.parse(BufferedReader(StringReader(cleaned)))
        } catch (e: Exception) {
            val detail = e.message?.takeIf { it.isNotBlank() }
                ?: "Invalid WireGuard .conf format. Ensure [Interface] and [Peer] sections are valid."
            return ParseResult.Error(detail)
        }

        val iface = nativeConfig.`interface`
        val firstPeer = nativeConfig.peers.firstOrNull()
            ?: return ParseResult.Error("Configuration must include at least one [Peer] section")

        val addresses = iface.addresses.map { it.toString() }
        if (addresses.isEmpty()) {
            return ParseResult.Error("[Interface] must specify at least one Address (e.g., 10.66.66.2/32)")
        }

        val endpoint = firstPeer.endpoint.map { it.toString() }.orElse("")
        if (endpoint.isBlank()) {
            return ParseResult.Error("[Peer] must specify an Endpoint (host:port)")
        }

        val dnsServers = iface.dnsServers.map { it.hostAddress ?: it.toString() }
        val allowedIps = firstPeer.allowedIps.map { it.toString() }.ifEmpty {
            listOf("0.0.0.0/0", "::/0")
        }
        val mtu = iface.mtu.orElse(1280)
        val keepalive = firstPeer.persistentKeepalive.orElse(25)
        val presharedKey = firstPeer.preSharedKey.map { it.toBase64() }.orElse("")

        val resolvedName = profileName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .removeSuffix(".conf")
            .trim()
            .ifBlank {
                endpoint.substringBefore(':').ifBlank { "WireGuard Tunnel" }
            }

        val profile = WireGuardProfile(
            name = resolvedName,
            privateKey = iface.keyPair.privateKey.toBase64(),
            addresses = addresses,
            dnsServers = dnsServers,
            mtu = mtu,
            peerPublicKey = firstPeer.publicKey.toBase64(),
            presharedKey = presharedKey,
            endpoint = endpoint,
            allowedIps = allowedIps,
            persistentKeepalive = keepalive,
            rawConfig = cleaned
        )

        return ParseResult.Success(profile = profile, nativeConfig = nativeConfig)
    }

    fun toConfigText(profile: WireGuardProfile): String {
        if (profile.rawConfig.isNotBlank()) {
            val validated = runCatching {
                Config.parse(BufferedReader(StringReader(profile.rawConfig)))
            }.isSuccess
            if (validated) return profile.rawConfig
        }
        return buildString {
            appendLine("[Interface]")
            appendLine("PrivateKey = ${profile.privateKey.trim()}")
            if (profile.addresses.isNotEmpty()) {
                appendLine("Address = ${profile.addresses.joinToString(", ")}")
            }
            if (profile.dnsServers.isNotEmpty()) {
                appendLine("DNS = ${profile.dnsServers.joinToString(", ")}")
            }
            if (profile.mtu > 0) {
                appendLine("MTU = ${profile.mtu}")
            }
            appendLine()
            appendLine("[Peer]")
            appendLine("PublicKey = ${profile.peerPublicKey.trim()}")
            if (profile.presharedKey.isNotBlank()) {
                appendLine("PresharedKey = ${profile.presharedKey.trim()}")
            }
            appendLine("Endpoint = ${profile.endpoint.trim()}")
            val allowed = profile.allowedIps.ifEmpty { listOf("0.0.0.0/0", "::/0") }
            appendLine("AllowedIPs = ${allowed.joinToString(", ")}")
            if (profile.persistentKeepalive > 0) {
                appendLine("PersistentKeepalive = ${profile.persistentKeepalive}")
            }
        }
    }

    fun parseProfileToNativeConfig(profile: WireGuardProfile): Config {
        val text = toConfigText(profile)
        return Config.parse(BufferedReader(StringReader(text)))
    }
}
