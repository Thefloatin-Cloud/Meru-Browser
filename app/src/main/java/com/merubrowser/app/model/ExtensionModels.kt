package com.merubrowser.app.model

import android.graphics.Bitmap
import org.mozilla.geckoview.GeckoSession

data class InstalledExtensionInfo(
    val id: String,
    val name: String,
    val description: String = "",
    val fullDescription: String = "",
    val version: String = "",
    val creatorName: String = "",
    val creatorUrl: String = "",
    val homepageUrl: String = "",
    val amoListingUrl: String = "",
    val optionsPageUrl: String = "",
    val openOptionsPageInTab: Boolean = true,
    val enabled: Boolean = true,
    val allowedInPrivateBrowsing: Boolean = false,
    val incognitoMode: String = "spanning",
    val requiredPermissions: List<String> = emptyList(),
    val requiredOrigins: List<String> = emptyList(),
    val iconBitmap: Bitmap? = null,
    val hasAction: Boolean = false,
    val actionTitle: String = "",
    val actionBadgeText: String = "",
    val actionBadgeBgColor: Int? = null,
    val actionBadgeTextColor: Int? = null,
    val actionEnabled: Boolean = true,
    val actionIconBitmap: Bitmap? = null
) {
    val supportsPrivateBrowsing: Boolean
        get() = !incognitoMode.equals("not_allowed", ignoreCase = true)

    val hasOptionsPage: Boolean
        get() = optionsPageUrl.isNotBlank()
}

data class CuratedExtensionItem(
    val slug: String,
    val expectedIds: Set<String>,
    val name: String,
    val summary: String,
    val category: String,
    val downloadUrl: String = "https://addons.mozilla.org/firefox/downloads/latest/$slug/latest.xpi",
    val amoPageUrl: String = "https://addons.mozilla.org/android/addon/$slug/"
)

object CuratedExtensionsCatalog {
    const val AMO_BROWSE_URL = "https://addons.mozilla.org/android/"

    val items: List<CuratedExtensionItem> = listOf(
        CuratedExtensionItem(
            slug = "ublock-origin",
            expectedIds = setOf("uBlock0@raymondhill.net"),
            name = "uBlock Origin",
            summary = "Wide-spectrum content, ad, and tracker blocker with per-site controls.",
            category = "Privacy"
        ),
        CuratedExtensionItem(
            slug = "darkreader",
            expectedIds = setOf("addon@darkreader.org"),
            name = "Dark Reader",
            summary = "Smart dark mode for any website with brightness and contrast sliders.",
            category = "Appearance"
        ),
        CuratedExtensionItem(
            slug = "privacy-badger17",
            expectedIds = setOf("jid1-MnnxcxisBPnSXQ@jetpack"),
            name = "Privacy Badger",
            summary = "Automatically learns to block invisible third-party trackers by EFF.",
            category = "Privacy"
        ),
        CuratedExtensionItem(
            slug = "clearurls",
            expectedIds = setOf("{74145f27-f039-47ce-a470-a662b129930a}"),
            name = "ClearURLs",
            summary = "Strips tracking parameters and referral tokens from links automatically.",
            category = "Privacy"
        ),
        CuratedExtensionItem(
            slug = "decentraleyes",
            expectedIds = setOf("jid1-BoFifL9Vbdl2zQ@jetpack"),
            name = "Decentraleyes",
            summary = "Emulates common CDN libraries locally to prevent centralized tracking.",
            category = "Privacy"
        ),
        CuratedExtensionItem(
            slug = "bitwarden-password-manager",
            expectedIds = setOf("{446900e4-71c2-419f-a6a7-df9c091e268b}"),
            name = "Bitwarden",
            summary = "Open-source encrypted password manager and passkey autofill vault.",
            category = "Security"
        )
    )
}

sealed interface ExtensionPromptRequest {
    val extensionId: String
    val extensionName: String
    val iconBitmap: Bitmap?

    data class InstallPrompt(
        override val extensionId: String,
        override val extensionName: String,
        val version: String,
        val creatorName: String,
        override val iconBitmap: Bitmap?,
        val permissions: List<String>,
        val origins: List<String>,
        val supportsPrivateBrowsing: Boolean,
        val onConfirm: (allowInPrivate: Boolean) -> Unit,
        val onDeny: () -> Unit
    ) : ExtensionPromptRequest

    data class UpdatePrompt(
        override val extensionId: String,
        override val extensionName: String,
        val currentVersion: String,
        val newVersion: String,
        override val iconBitmap: Bitmap?,
        val newPermissions: List<String>,
        val newOrigins: List<String>,
        val onApprove: () -> Unit,
        val onDeny: () -> Unit
    ) : ExtensionPromptRequest

    data class OptionalPermissionPrompt(
        override val extensionId: String,
        override val extensionName: String,
        override val iconBitmap: Bitmap?,
        val permissions: List<String>,
        val origins: List<String>,
        val onApprove: () -> Unit,
        val onDeny: () -> Unit
    ) : ExtensionPromptRequest
}

data class ActiveExtensionPopup(
    val extensionId: String,
    val extensionName: String,
    val iconBitmap: Bitmap?,
    val session: GeckoSession
)

object ExtensionPermissionFormatter {
    fun formatPermissions(permissions: List<String>, origins: List<String>): List<String> {
        val formatted = LinkedHashSet<String>()

        val allSites = origins.any { origin ->
            val trimmed = origin.trim()
            trimmed == "<all_urls>" ||
                trimmed == "*://*/*" ||
                trimmed == "http://*/*" ||
                trimmed == "https://*/*"
        }
        if (allSites) {
            formatted.add("Access your data for all websites")
        } else {
            val hosts = origins
                .mapNotNull { extractHostLabel(it) }
                .distinct()
            when {
                hosts.size == 1 -> formatted.add("Access your data for ${hosts.first()}")
                hosts.size in 2..4 -> formatted.add("Access your data for ${hosts.joinToString(", ")}")
                hosts.size > 4 -> formatted.add(
                    "Access your data for ${hosts.take(3).joinToString(", ")} and ${hosts.size - 3} more sites"
                )
            }
        }

        permissions.forEach { raw ->
            val description = mapPermission(raw.trim())
            if (description != null) {
                formatted.add(description)
            }
        }

        return formatted.toList()
    }

    private fun extractHostLabel(pattern: String): String? {
        val cleaned = pattern.trim()
        if (cleaned.isEmpty() || cleaned == "<all_urls>") return null
        val afterScheme = cleaned.substringAfter("://", cleaned)
        val hostPart = afterScheme.substringBefore("/")
            .removePrefix("*.")
            .trim()
        return hostPart.takeIf { it.isNotBlank() && it != "*" }
    }

    private fun mapPermission(permission: String): String? {
        return when (permission) {
            "tabs" -> "Access browser tabs and URLs"
            "activeTab" -> "Access the active tab when you invoke the extension"
            "webRequest", "webRequestBlocking" -> "Inspect and filter network requests"
            "webNavigation" -> "Access browser activity during navigation"
            "cookies" -> "Read and modify website cookies"
            "history" -> "Access browsing history"
            "bookmarks" -> "Read and modify bookmarks"
            "downloads", "downloads.open" -> "Download files and read download history"
            "clipboardRead" -> "Get data from the clipboard"
            "clipboardWrite" -> "Input data to the clipboard"
            "notifications" -> "Display notifications to you"
            "privacy" -> "Read and modify browser privacy settings"
            "proxy" -> "Control browser proxy settings"
            "dns" -> "Resolve domain names via DNS"
            "browsingData" -> "Clear recent browsing history, cookies, and related data"
            "storage", "unlimitedStorage" -> "Store extension data on this device"
            "contextMenus", "menus" -> "Add items to browser menus"
            "scripting" -> "Run scripts on permitted pages"
            "sessions" -> "Access recently closed tabs"
            "topSites" -> "Access frequently visited sites"
            "geolocation" -> "Access your location"
            "management" -> "Monitor extension usage and manage themes"
            "nativeMessaging" -> "Exchange messages with other programs"
            "alarms", "idle", "theme", "contextualIdentities", "declarativeNetRequest",
            "declarativeNetRequestWithHostAccess", "declarativeNetRequestFeedback" -> null
            else -> if (permission.contains("://") || permission == "<all_urls>") {
                null
            } else {
                "Use \"$permission\" browser capability"
            }
        }
    }
}
