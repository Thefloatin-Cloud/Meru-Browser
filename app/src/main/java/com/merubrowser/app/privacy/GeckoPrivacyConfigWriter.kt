package com.merubrowser.app.privacy

import android.content.Context
import com.merubrowser.app.model.CustomProxyScheme
import com.merubrowser.app.model.DohProviderPreset
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.model.PasswordManagerSettings
import com.merubrowser.app.model.PrivacySettings
import com.merubrowser.app.model.ProxyConnectionMode
import org.json.JSONObject
import java.io.File
import java.net.URI

/**
 * Persists GeckoView runtime YAML preferences (loaded via GeckoRuntimeSettings.Builder.configFilePath)
 * and constructs live privacy + proxy guard payloads for Meru's built-in WebExtension.
 */
object GeckoPrivacyConfigWriter {

    private const val CONFIG_FILE_NAME = "meru-geckoview-config.yaml"

    fun configFile(context: Context): File {
        val dir = File(context.applicationContext.filesDir, "meru_store").apply { mkdirs() }
        return File(dir, CONFIG_FILE_NAME)
    }

    fun isValidDohUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty() || trimmed.any { it.isWhitespace() }) return false
        if (!trimmed.startsWith("https://", ignoreCase = true)) return false
        return runCatching {
            val uri = URI(trimmed)
            val host = uri.host?.trim().orEmpty()
            uri.scheme.equals("https", ignoreCase = true) &&
                host.isNotEmpty() &&
                (host.contains('.') || host.contains(':')) &&
                !host.startsWith('.') &&
                !host.endsWith('.')
        }.getOrDefault(false)
    }

    fun resolveEffectiveDohUrl(privacy: PrivacySettings): String {
        return when (privacy.dohProvider) {
            DohProviderPreset.CUSTOM -> {
                val custom = privacy.dohCustomUrl.trim()
                if (isValidDohUrl(custom)) custom else ""
            }
            else -> privacy.dohProvider.endpointUrl
        }
    }

    fun resolveEffectiveBootstrapIp(privacy: PrivacySettings): String {
        return if (privacy.dohProvider == DohProviderPreset.CUSTOM) "" else privacy.dohProvider.bootstrapIp
    }

    fun resolveEffectiveTrrMode(privacy: PrivacySettings): Int {
        // When routing through Tor or SOCKS5 with remote DNS, avoid bypassing proxy DNS via TRR.
        val proxyHub = privacy.proxyHub
        val usesRemoteProxyDns = when (proxyHub.mode) {
            ProxyConnectionMode.TOR, ProxyConnectionMode.TOR_OVER_VPN -> proxyHub.torBridge.isValid
            ProxyConnectionMode.CUSTOM_PROXY -> proxyHub.customProxy.isValid &&
                proxyHub.customProxy.scheme == CustomProxyScheme.SOCKS5 &&
                proxyHub.customProxy.proxyDnsOverSocks5
            else -> false
        }
        if (usesRemoteProxyDns) return 0
        if (!privacy.dohEnabled) return 0
        val effectiveUri = resolveEffectiveDohUrl(privacy)
        if (effectiveUri.isBlank()) return 0
        return privacy.dohProtectionMode.trrMode
    }

    private fun escapeYamlString(value: String): String {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
    }

    fun writeConfigFile(
        context: Context,
        privacy: PrivacySettings,
        passwordSettings: PasswordManagerSettings = PasswordManagerSettings(),
        mediaSettings: MediaSettings = MediaSettings()
    ): File {
        val file = configFile(context)
        val fpMaster = privacy.fingerprintProtectionEnabled
        val disableWebGl = fpMaster && privacy.disableWebGl
        val canvasProtection = fpMaster && privacy.canvasProtection
        val timingProtection = fpMaster && privacy.timingApiProtection
        val hideTimezone = fpMaster && privacy.hideTimezone

        val fppTargets = buildList {
            if (canvasProtection) add("+CanvasRandomization")
            if (timingProtection) add("+JSTimerPrecision")
            if (hideTimezone) add("+JSDateTimeUTC")
            if (disableWebGl) add("+WebGLRenderCapability")
        }
        val anyFppTarget = fppTargets.isNotEmpty()
        val fppOverridesValue = if (anyFppTarget) fppTargets.joinToString(",") else ""

        val trrMode = resolveEffectiveTrrMode(privacy)
        val dohUri = resolveEffectiveDohUrl(privacy)
        val bootstrapIp = resolveEffectiveBootstrapIp(privacy)
        val proxyHub = privacy.proxyHub

        val yaml = buildString {
            appendLine("prefs:")
            // Fingerprint protection & granular GeckoView FPP targets
            appendLine("  privacy.fingerprintingProtection: $anyFppTarget")
            appendLine("  privacy.fingerprintingProtection.pbmode: $anyFppTarget")
            appendLine("  privacy.fingerprintingProtection.overrides: \"${escapeYamlString(fppOverridesValue)}\"")
            appendLine("  webgl.disabled: $disableWebGl")
            appendLine("  privacy.reduceTimerPrecision: $timingProtection")
            appendLine("  privacy.resistFingerprinting.reduceTimerPrecision.microseconds: ${if (timingProtection) 10000 else 1000}")
            // Network hardening: HTTP/3 (QUIC) & WebRTC
            val http3Enabled = !privacy.blockQuic
            appendLine("  network.http.http3.enable: $http3Enabled")
            appendLine("  network.http.http3.enabled: $http3Enabled")
            val webRtcEnabled = !privacy.disableWebRtc
            appendLine("  media.peerconnection.enabled: $webRtcEnabled")
            appendLine("  media.peerconnection.ice.default_address_only: ${privacy.disableWebRtc}")
            appendLine("  media.peerconnection.ice.no_host: ${privacy.disableWebRtc}")
            // Encrypted DNS (DNS-over-HTTPS / Gecko Trusted Recursive Resolver)
            appendLine("  network.trr.mode: $trrMode")
            appendLine("  network.trr.uri: \"${escapeYamlString(dohUri)}\"")
            appendLine("  network.trr.custom_uri: \"${escapeYamlString(dohUri)}\"")
            appendLine("  network.trr.default_provider_uri: \"${escapeYamlString(dohUri)}\"")
            appendLine("  network.trr.bootstrapAddr: \"${escapeYamlString(bootstrapIp)}\"")
            appendLine("  network.trr.bootstrapAddress: \"${escapeYamlString(bootstrapIp)}\"")
            appendLine("  doh-rollout.disable-heuristics: ${trrMode != 0}")
            // Built-in Password Manager & Autofill
            appendLine("  signon.rememberSignons: ${passwordSettings.offerToSavePasswords}")
            appendLine("  signon.autofillForms: ${passwordSettings.autoFillLogins}")
            appendLine("  signon.autofillForms.http: false")
            appendLine("  signon.generation.enabled: true")
            // Media Playback: Autoplay Policy, Hardware Video Decoding, Codecs & Protected Media (DRM / EME)
            val blockAllMedia = mediaSettings.autoplayPolicy == com.merubrowser.app.model.AutoplayPolicy.BLOCK_ALL
            appendLine("  media.autoplay.default: ${mediaSettings.autoplayPolicy.geckoPrefValue}")
            appendLine("  media.autoplay.blocking_policy: ${if (blockAllMedia) 2 else 0}")
            appendLine("  media.autoplay.block-webaudio: $blockAllMedia")
            appendLine("  media.hardware-video-decoding.enabled: true")
            appendLine("  media.mediasource.enabled: true")
            appendLine("  media.mediasource.mp4.enabled: true")
            appendLine("  media.mediasource.webm.enabled: true")
            appendLine("  media.av1.enabled: true")
            appendLine("  media.eme.enabled: ${mediaSettings.protectedMediaDrmEnabled}")
            appendLine("  media.drm.enabled: ${mediaSettings.protectedMediaDrmEnabled}")
            appendLine("  media.eme.require-app-approval: false")
            // High Refresh Rate (90/120/144 Hz): follow native hardware VSync without 60 fps cap
            appendLine("  layout.frame_rate: -1")
            appendLine("  gfx.vsync.refreshdriver: true")
            appendLine("  apz.android.chrome_fling_physics.enabled: true")

            // Proxy Hub: GeckoView manual proxy settings for startup persistence
            when (proxyHub.mode) {
                ProxyConnectionMode.CUSTOM_PROXY -> {
                    val cp = proxyHub.customProxy
                    if (cp.isValid) {
                        val host = escapeYamlString(cp.host.trim())
                        appendLine("  network.proxy.type: 1")
                        appendLine("  network.proxy.no_proxies_on: \"localhost, 127.0.0.1\"")
                        if (cp.scheme == CustomProxyScheme.SOCKS5) {
                            appendLine("  network.proxy.socks: \"$host\"")
                            appendLine("  network.proxy.socks_port: ${cp.port}")
                            appendLine("  network.proxy.socks_version: 5")
                            appendLine("  network.proxy.socks_remote_dns: ${cp.proxyDnsOverSocks5}")
                            appendLine("  network.proxy.http: \"\"")
                            appendLine("  network.proxy.http_port: 0")
                            appendLine("  network.proxy.ssl: \"\"")
                            appendLine("  network.proxy.ssl_port: 0")
                        } else {
                            appendLine("  network.proxy.http: \"$host\"")
                            appendLine("  network.proxy.http_port: ${cp.port}")
                            appendLine("  network.proxy.ssl: \"$host\"")
                            appendLine("  network.proxy.ssl_port: ${cp.port}")
                            appendLine("  network.proxy.share_proxy_settings: true")
                            appendLine("  network.proxy.socks: \"\"")
                            appendLine("  network.proxy.socks_port: 0")
                            appendLine("  network.proxy.socks_remote_dns: false")
                        }
                        appendLine("  network.dns.blockDotOnion: true")
                    } else {
                        appendDirectProxyPrefs(this)
                    }
                }

                ProxyConnectionMode.TOR, ProxyConnectionMode.TOR_OVER_VPN -> {
                    val tor = proxyHub.torBridge
                    if (tor.isValid) {
                        val host = escapeYamlString(tor.host.trim())
                        appendLine("  network.proxy.type: 1")
                        appendLine("  network.proxy.socks: \"$host\"")
                        appendLine("  network.proxy.socks_port: ${tor.port}")
                        appendLine("  network.proxy.socks_version: 5")
                        appendLine("  network.proxy.socks_remote_dns: true")
                        appendLine("  network.proxy.http: \"\"")
                        appendLine("  network.proxy.http_port: 0")
                        appendLine("  network.proxy.ssl: \"\"")
                        appendLine("  network.proxy.ssl_port: 0")
                        appendLine("  network.proxy.no_proxies_on: \"localhost, 127.0.0.1\"")
                        appendLine("  network.dns.blockDotOnion: false")
                    } else {
                        appendDirectProxyPrefs(this)
                    }
                }

                ProxyConnectionMode.DIRECT, ProxyConnectionMode.WIREGUARD -> {
                    appendDirectProxyPrefs(this)
                }
            }
        }

        runCatching { file.writeText(yaml) }
        return file
    }

    private fun appendDirectProxyPrefs(sb: StringBuilder) {
        sb.appendLine("  network.proxy.type: 0")
        sb.appendLine("  network.proxy.http: \"\"")
        sb.appendLine("  network.proxy.http_port: 0")
        sb.appendLine("  network.proxy.ssl: \"\"")
        sb.appendLine("  network.proxy.ssl_port: 0")
        sb.appendLine("  network.proxy.socks: \"\"")
        sb.appendLine("  network.proxy.socks_port: 0")
        sb.appendLine("  network.proxy.socks_remote_dns: false")
        sb.appendLine("  network.dns.blockDotOnion: true")
    }

    fun buildExtensionPrivacyPayload(privacy: PrivacySettings, type: String): JSONObject {
        val fpMaster = privacy.fingerprintProtectionEnabled
        val proxyHub = privacy.proxyHub
        val proxyJson = JSONObject().apply {
            when (proxyHub.mode) {
                ProxyConnectionMode.CUSTOM_PROXY -> {
                    val cp = proxyHub.customProxy
                    put("enabled", cp.isValid)
                    put("geckoType", cp.scheme.geckoType)
                    put("host", cp.host.trim())
                    put("port", cp.port)
                    put("username", cp.username)
                    put("password", cp.password)
                    put("proxyDns", cp.scheme == CustomProxyScheme.SOCKS5 && cp.proxyDnsOverSocks5)
                }

                ProxyConnectionMode.TOR, ProxyConnectionMode.TOR_OVER_VPN -> {
                    val tor = proxyHub.torBridge
                    put("enabled", tor.isValid)
                    put("geckoType", "socks")
                    put("host", tor.host.trim())
                    put("port", tor.port)
                    put("username", "")
                    put("password", "")
                    put("proxyDns", true)
                }

                ProxyConnectionMode.DIRECT, ProxyConnectionMode.WIREGUARD -> {
                    put("enabled", false)
                    put("geckoType", "direct")
                    put("host", "")
                    put("port", 0)
                    put("username", "")
                    put("password", "")
                    put("proxyDns", false)
                }
            }
        }

        return JSONObject().apply {
            put("type", type)
            put("fingerprintProtectionEnabled", fpMaster)
            put("disableWebGl", fpMaster && privacy.disableWebGl)
            put("canvasProtection", fpMaster && privacy.canvasProtection)
            put("timingApiProtection", fpMaster && privacy.timingApiProtection)
            put("hideTimezone", fpMaster && privacy.hideTimezone)
            put("disableWebRtc", privacy.disableWebRtc)
            put("blockQuic", privacy.blockQuic)
            put("proxy", proxyJson)
        }
    }
}
