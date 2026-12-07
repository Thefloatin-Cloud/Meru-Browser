package com.merubrowser.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.merubrowser.app.model.PendingExternalIntent
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.model.SearchEngine
import com.merubrowser.app.model.UpdateEntry
import kotlin.math.abs

object UrlResolver {
    const val DEFAULT_ENGINE_ID = "duckduckgo"
    const val DEFAULT_UPDATE_REPO = "Thefloatin-Cloud/meru-browser-"

    const val CHROME_ANDROID_UA =
        "Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/135.0.0.0 Mobile Safari/537.36"

    val searchEngines: List<SearchEngine> = listOf(
        SearchEngine("duckduckgo", "DuckDuckGo", "https://duckduckgo.com/?q=", "D", 0xFFDE5833),
        SearchEngine("brave", "Brave", "https://search.brave.com/search?q=", "B", 0xFFFB542B),
        SearchEngine("startpage", "Startpage", "https://www.startpage.com/sp/search?query=", "S", 0xFF6573FF),
        SearchEngine("google", "Google", "https://www.google.com/search?q=", "G", 0xFF4285F4),
        SearchEngine("qwant", "Qwant", "https://www.qwant.com/?q=", "Q", 0xFF5C97FF),
        SearchEngine("ecosia", "Ecosia", "https://www.ecosia.org/search?q=", "E", 0xFF36AC57),
        SearchEngine("bing", "Bing", "https://www.bing.com/search?q=", "b", 0xFF008373)
    )

    // Curated starter pins (editable & unpinnable) with obsidian-safe accents (no electric cyan / amber gold)
    fun defaultPinnedSites(): List<PinnedSite> = listOf(
        PinnedSite(
            id = "pin-wikipedia",
            title = "Wikipedia",
            url = "https://www.wikipedia.org",
            accentHex = 0xFF64748B
        ),
        PinnedSite(
            id = "pin-github",
            title = "GitHub",
            url = "https://github.com",
            accentHex = 0xFF475569
        ),
        PinnedSite(
            id = "pin-duckduckgo",
            title = "DuckDuckGo",
            url = "https://duckduckgo.com",
            accentHex = 0xFFDE5833
        ),
        PinnedSite(
            id = "pin-proton",
            title = "Proton",
            url = "https://proton.me",
            accentHex = 0xFF7C69F6
        ),
        PinnedSite(
            id = "pin-mdn",
            title = "MDN Docs",
            url = "https://developer.mozilla.org",
            accentHex = 0xFF7FA6C9
        ),
        PinnedSite(
            id = "pin-archwiki",
            title = "Arch Wiki",
            url = "https://wiki.archlinux.org",
            accentHex = 0xFF3B82F6
        )
    )

    private val pinPalette = listOf(
        0xFF2DD4A0L, // Alpine Emerald
        0xFF9B8AFBL, // Deep Iris
        0xFF64748BL, // Slate
        0xFFEC4899L, // Rose
        0xFF10B981L, // Jade
        0xFF6366F1L, // Indigo
        0xFFF43F5EL, // Crimson
        0xFF3B82F6L  // Cobalt
    )

    fun accentHexForHost(hostOrUrl: String): Long {
        val host = hostFromUrl(hostOrUrl).ifBlank { hostOrUrl.trim().lowercase() }
        if (host.isEmpty()) return pinPalette.first()
        return pinPalette[abs(host.hashCode()) % pinPalette.size]
    }

    fun monogramForSite(title: String, url: String): String {
        val clean = title.trim().ifBlank { hostFromUrl(url) }
        val first = clean.firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()
        return first?.toString() ?: "M"
    }

    val releaseUpdates: List<UpdateEntry> = listOf(
        UpdateEntry(
            id = "meru-home-overhaul-2026-11",
            date = "2026-11-26",
            title = "Meru Browser 1.1 — Home Overhaul & 3-Way Toolbar",
            description = "Added persistent Top, Bottom, and Split toolbar layouts with an optional Accessibility Back button, Chrome-style resting Home with animated search focus and unified suggestions, Private Tab & Safe Vault quick pills, customizable Pinned Sites, and GitHub Releases APK update checking."
        ),
        UpdateEntry(
            id = "meru-gecko-rebrand-2026-11",
            date = "2026-11-25",
            title = "Meru Browser 1.1 — GeckoView, Power Tools & Encrypted Sync",
            description = "Rebranded to Meru Browser with an Obsidian AMOLED + Alpine Emerald theme, migrated the rendering engine to Mozilla GeckoView, added built-in WebExtension power tools (Edit Page, JS Console, Media Sniffer, QR Share, AI Summary Blocker, Chrome UA Spoofing), and introduced open-source AES-256-GCM Encrypted Sync (SAF, WebDAV, GitHub Gist)."
        ),
        UpdateEntry(
            id = "browsing-data-controls-2026-10-09",
            date = "2026-10-09",
            title = "Clear browsing data",
            description = "The app menu and settings can clear visit history, cookies, and cached site data with confirmation while keeping bookmarks and downloads intact."
        )
    )

    private val schemeRegex = Regex("^[a-z][a-z0-9+.-]*://", RegexOption.IGNORE_CASE)
    private val localhostRegex = Regex("^localhost([:/]|$)", RegexOption.IGNORE_CASE)
    private val ipv4Regex = Regex("^(\\d{1,3}\\.){3}\\d{1,3}(:\\d+)?(/|$)")
    private val domainRegex = Regex("^[a-z0-9-]+(\\.[a-z0-9-]+)+([/:?#].*)?$", RegexOption.IGNORE_CASE)
    private val blockedInternalSchemes = setOf(
        "javascript", "file", "content", "chrome", "resource", "view-source", "jar", "moz-extension"
    )
    private val safeSchemeNameRegex = Regex("^[a-z][a-z0-9+.-]{0,31}$")
    private val repoSlugRegex = Regex("^[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+$")

    fun isValidRepoSlug(slug: String): Boolean = repoSlugRegex.matches(slug.trim())

    fun compareSemver(candidate: String, current: String): Int {
        fun parseParts(raw: String): List<Int> {
            val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore("-")
            return cleaned.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        }
        val a = parseParts(candidate)
        val b = parseParts(current)
        val maxLen = maxOf(a.size, b.size)
        for (i in 0 until maxLen) {
            val av = a.getOrElse(i) { 0 }
            val bv = b.getOrElse(i) { 0 }
            if (av != bv) return av.compareTo(bv)
        }
        return 0
    }

    fun getEngine(id: String?): SearchEngine {
        return searchEngines.firstOrNull { it.id == id }
            ?: searchEngines.first { it.id == DEFAULT_ENGINE_ID }
    }

    fun orderedEngines(selectedId: String): List<SearchEngine> {
        val selected = getEngine(selectedId)
        return listOf(selected) + searchEngines.filter { it.id != selected.id }
    }

    fun looksLikeUrl(raw: String): Boolean {
        val v = raw.trim()
        if (v.isEmpty()) return false
        if (schemeRegex.containsMatchIn(v)) return true
        if (localhostRegex.containsMatchIn(v)) return true
        if (ipv4Regex.containsMatchIn(v)) return true
        if (domainRegex.matches(v) && !v.any { it.isWhitespace() }) return true
        return false
    }

    fun normalizeUserUrl(raw: String): String? {
        val v = raw.trim()
        if (v.isEmpty()) return null
        val withScheme = if (schemeRegex.containsMatchIn(v)) v else "https://$v"
        return if (isSafeHttpUrl(withScheme)) withScheme else null
    }

    fun toNavigationUrl(raw: String, engineId: String): String? {
        val value = raw.trim()
        if (value.isEmpty()) return null
        if (looksLikeUrl(value)) {
            return if (schemeRegex.containsMatchIn(value)) value else "https://$value"
        }
        val engine = getEngine(engineId)
        return "${engine.queryUrl}${Uri.encode(value)}"
    }

    fun isSafeHttpUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return try {
            val uri = Uri.parse(url.trim())
            val scheme = uri.scheme?.lowercase().orEmpty()
            (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
        } catch (_: Exception) {
            false
        }
    }

    fun isPromptableExternalScheme(scheme: String?): Boolean {
        val normalized = scheme?.lowercase().orEmpty()
        if (normalized.isBlank() || normalized in blockedInternalSchemes) return false
        if (normalized in setOf("http", "https", "about", "data", "blob")) return false
        return safeSchemeNameRegex.matches(normalized)
    }

    /**
     * Safely parses `intent://`, `market://`, `mailto:`, `tel:`, `vnd.youtube://`, and other
     * external app deep links while stripping unsafe components/selectors per Android browser security guidelines.
     */
    fun buildExternalIntentPrompt(context: Context, rawUri: String): PendingExternalIntent? {
        val trimmed = rawUri.trim()
        if (trimmed.isEmpty() || trimmed.length > 4096) return null
        val scheme = runCatching { Uri.parse(trimmed).scheme?.lowercase().orEmpty() }.getOrDefault("")
        if (!isPromptableExternalScheme(scheme)) return null

        val pm = context.packageManager
        val ownPkg = context.packageName

        if (scheme == "intent" || scheme == "android-app") {
            val parsed = runCatching {
                Intent.parseUri(trimmed, Intent.URI_INTENT_SCHEME)
            }.getOrNull() ?: return null

            // Sanitize parsed intent to prevent arbitrary internal component launches
            parsed.component = null
            parsed.selector = null
            parsed.addCategory(Intent.CATEGORY_BROWSABLE)
            parsed.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

            val dataScheme = parsed.data?.scheme?.lowercase().orEmpty()
            if (dataScheme in blockedInternalSchemes) return null

            val fallbackUrl = parsed.getStringExtra("browser_fallback_url")
                ?.takeIf { isSafeHttpUrl(it) }
            val targetPkg = parsed.`package`?.takeIf { it.isNotBlank() && it != ownPkg }

            val resolved = runCatching {
                pm.resolveActivity(parsed, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrNull()

            if (resolved != null && resolved.activityInfo?.packageName != ownPkg) {
                val appLabel = runCatching {
                    resolved.loadLabel(pm).toString().takeIf { it.isNotBlank() }
                }.getOrNull()
                return PendingExternalIntent(
                    uri = parsed.dataString ?: trimmed,
                    scheme = dataScheme.ifBlank { scheme },
                    appLabel = appLabel,
                    fallbackUrl = fallbackUrl,
                    launchIntent = parsed
                )
            }

            // If target app isn't installed, offer Play Store if a package was specified
            if (targetPkg != null) {
                val playIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("market://details?id=$targetPkg")
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return PendingExternalIntent(
                    uri = "market://details?id=$targetPkg",
                    scheme = "market",
                    appLabel = "Google Play",
                    fallbackUrl = fallbackUrl ?: "https://play.google.com/store/apps/details?id=$targetPkg",
                    launchIntent = playIntent
                )
            }

            // If there's only a fallback web URL, pass it back so caller can load it in Meru
            if (fallbackUrl != null) {
                return PendingExternalIntent(
                    uri = trimmed,
                    scheme = scheme,
                    appLabel = null,
                    fallbackUrl = fallbackUrl,
                    launchIntent = null
                )
            }
            return null
        }

        val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)).apply {
            addCategory(Intent.CATEGORY_BROWSABLE)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val resolved = runCatching {
            pm.resolveActivity(viewIntent, PackageManager.MATCH_DEFAULT_ONLY)
        }.getOrNull()
        val appLabel = if (resolved != null && resolved.activityInfo?.packageName != ownPkg) {
            runCatching { resolved.loadLabel(pm).toString().takeIf { it.isNotBlank() } }.getOrNull()
        } else {
            when (scheme) {
                "market" -> "Google Play"
                "vnd.youtube", "youtube" -> "YouTube"
                "mailto" -> "Email"
                "tel" -> "Phone"
                "sms", "smsto" -> "Messages"
                "geo" -> "Maps"
                else -> null
            }
        }
        return PendingExternalIntent(
            uri = trimmed,
            scheme = scheme,
            appLabel = appLabel,
            fallbackUrl = null,
            launchIntent = viewIntent
        )
    }

    fun sanitizeIncomingIntentUrl(uri: Uri?): String? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https") return null
        if (uri.host.isNullOrBlank()) return null
        val candidate = uri.toString().trim()
        if (candidate.length > 4096 || candidate.any { it.isISOControl() }) return null
        return candidate
    }

    fun isBlankUrl(url: String?): Boolean {
        val v = url?.trim()?.lowercase().orEmpty()
        return v.isEmpty() || v == "about:blank" || v.startsWith("about:blank?")
    }

    fun hostFromUrl(url: String?): String {
        if (isBlankUrl(url)) return ""
        return try {
            val uri = Uri.parse(url)
            val scheme = uri.scheme?.lowercase().orEmpty()
            if (scheme != "http" && scheme != "https") return ""
            uri.host.orEmpty().lowercase().removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    fun titleFromUrl(url: String?): String {
        if (isBlankUrl(url)) return "New Tab"
        val host = hostFromUrl(url)
        return host.ifEmpty { url?.trim().orEmpty().ifEmpty { "New Tab" } }
    }

    private val commonSecondLevelTlds = setOf(
        "co.uk", "org.uk", "ac.uk", "gov.uk",
        "com.au", "net.au", "org.au",
        "co.jp", "ne.jp", "or.jp",
        "co.in", "org.in", "net.in",
        "com.br", "com.mx", "com.sg", "com.hk", "co.nz", "co.za"
    )

    /**
     * Returns (subdomainPrefix, rootDomain) stripped of scheme and leading "www.".
     * Example: "https://en.wikipedia.org/wiki/Mount_Meru" -> ("en.", "wikipedia.org")
     * Example: "https://www.github.com/org/repo" -> ("", "github.com")
     */
    fun splitHostForDisplay(url: String?): Pair<String, String> {
        val host = hostFromUrl(url)
        if (host.isBlank()) {
            val raw = url?.trim().orEmpty()
                .removePrefix("https://")
                .removePrefix("http://")
                .removePrefix("www.")
            return "" to raw
        }
        if (ipv4Regex.matches(host) || !host.contains('.')) {
            return "" to host
        }
        val parts = host.split('.').filter { it.isNotBlank() }
        if (parts.size <= 2) {
            return "" to host
        }
        val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
        val rootPartCount = if (lastTwo in commonSecondLevelTlds && parts.size >= 3) 3 else 2
        if (parts.size <= rootPartCount) {
            return "" to host
        }
        val sub = parts.subList(0, parts.size - rootPartCount).joinToString(".") + "."
        val root = parts.subList(parts.size - rootPartCount, parts.size).joinToString(".")
        return sub to root
    }

    fun suggestedPdfFileName(title: String, url: String): String {
        val base = title.ifBlank { hostFromUrl(url) }.ifBlank { "meru-page" }
        val sanitized = base
            .replace(Regex("[^A-Za-z0-9._ -]"), "")
            .trim()
            .replace(Regex("\\s+"), "-")
            .take(48)
            .ifBlank { "meru-page" }
        return if (sanitized.endsWith(".pdf", ignoreCase = true)) sanitized else "$sanitized.pdf"
    }

    fun urlsMatch(a: String?, b: String?): Boolean {
        if (a.isNullOrBlank() || b.isNullOrBlank()) return false
        if (a == b) return true
        return try {
            val ua = Uri.parse(a).buildUpon().fragment(null).build().toString()
            val ub = Uri.parse(b).buildUpon().fragment(null).build().toString()
            ua == ub
        } catch (_: Exception) {
            false
        }
    }
}
