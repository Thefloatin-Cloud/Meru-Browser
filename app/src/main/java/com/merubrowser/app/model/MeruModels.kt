package com.merubrowser.app.model

import kotlinx.serialization.Serializable

@Serializable
enum class AppearanceMode(val label: String) {
    SYSTEM("System"),
    DARK("Obsidian Dark"),
    LIGHT("Light")
}

@Serializable
enum class MeruAccentPalette(
    val label: String,
    val darkPrimaryHex: Long,
    val darkStrongHex: Long,
    val lightPrimaryHex: Long,
    val lightStrongHex: Long
) {
    GRAPHITE("Graphite", 0xFFE4E7EC, 0xFFC7CDD6, 0xFF181B20, 0xFF0F1115),
    TITANIUM_SLATE("Titanium Slate", 0xFFA3B1C6, 0xFF7B8CA3, 0xFF334155, 0xFF1E293B),
    WARM_STONE("Warm Stone", 0xFFD6CEC2, 0xFFB0A699, 0xFF57534E, 0xFF3F3B37),
    STEEL_BLUE("Muted Steel Blue", 0xFF8AAFD0, 0xFF668EB3, 0xFF2E5275, 0xFF1E3A5F),
    EMERALD("Emerald", 0xFF2DD4A0, 0xFF10B981, 0xFF059669, 0xFF047857)
}

@Serializable
enum class MeruAppIconStyle(
    val label: String,
    val aliasClassName: String
) {
    DEFAULT("Emerald", "com.merubrowser.app.LauncherDefault"),
    IRIS("Midnight Iris", "com.merubrowser.app.LauncherIris"),
    GLACIER("Glacier Light", "com.merubrowser.app.LauncherGlacier"),
    MONO("Minimal Mono", "com.merubrowser.app.LauncherMono")
}

@Serializable
enum class AutoCloseTabsOption(
    val label: String,
    val thresholdMillis: Long?
) {
    NEVER("Never", null),
    ONE_DAY("After 1 Day", 24L * 60L * 60L * 1000L),
    ONE_WEEK("After 1 Week", 7L * 24L * 60L * 60L * 1000L),
    ONE_MONTH("After 1 Month", 30L * 24L * 60L * 60L * 1000L)
}

@Serializable
enum class ToolbarLayout(val label: String, val subtitle: String) {
    TOP("Top", "Single top bar with address pill & quick actions"),
    BOTTOM("Bottom", "Single thumb-friendly bottom bar above gestures"),
    SPLIT("Split", "Full-width top address bar + 4-icon bottom bar")
}

@Serializable
data class PinnedSite(
    val id: String,
    val title: String,
    val url: String,
    val accentHex: Long = 0xFF94A3B8
)

@Serializable
data class SearchEngine(
    val id: String,
    val name: String,
    val queryUrl: String,
    val badgeText: String,
    val accentHex: Long
)

data class ConsoleEntry(
    val id: String,
    val level: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis()
)

data class SniffedMediaItem(
    val url: String,
    val kind: String,
    val detectedAt: Long = System.currentTimeMillis()
)

data class PageLoadError(
    val uri: String,
    val title: String,
    val message: String,
    val errorCodeLabel: String,
    val isSecurityError: Boolean = false,
    val isOffline: Boolean = false
)

@Serializable
enum class TabGroupColor(
    val label: String,
    val darkHex: Long,
    val lightHex: Long
) {
    SLATE("Slate", 0xFF94A3B8, 0xFF475569),
    STEEL("Steel", 0xFF7FA6C9, 0xFF2E5275),
    SAGE("Sage", 0xFF7BA693, 0xFF3A6B57),
    SAND("Sand", 0xFFC9A679, 0xFF8A6534),
    DUSK("Dusk", 0xFF9D8EC4, 0xFF5D4D8A),
    CLAY("Clay", 0xFFC48B8E, 0xFF8A4B50),
    STONE("Stone", 0xFFA8A29E, 0xFF57534E)
}

@Serializable
data class TabGroup(
    val id: String,
    val title: String = "Tab Group",
    val color: TabGroupColor = TabGroupColor.SLATE,
    val createdAt: Long = System.currentTimeMillis()
)

data class PagePwaMetadata(
    val isPwaCompatible: Boolean = false,
    val manifestUrl: String = "",
    val appName: String = "",
    val startUrl: String = "",
    val themeColorHex: Long? = null
)

data class BrowserTab(
    val id: String,
    val url: String = "",
    val title: String = "New Tab",
    val isPrivate: Boolean = false,
    val groupId: String? = null,
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = false,
    val isDesktopMode: Boolean = false,
    val isReaderMode: Boolean = false,
    val blockedCount: Int = 0,
    val consoleLogs: List<ConsoleEntry> = emptyList(),
    val sniffedMedia: List<SniffedMediaItem> = emptyList(),
    val lastCustomCss: String = "",
    val openerTabId: String? = null,
    val loadError: PageLoadError? = null,
    val pwaMetadata: PagePwaMetadata? = null,
    val lastActiveAt: Long = System.currentTimeMillis()
) {
    val isStartPage: Boolean
        get() = openerTabId == null && (url.isBlank() || url.equals("about:blank", ignoreCase = true))
}

@Serializable
data class SavedTabRecord(
    val id: String,
    val url: String,
    val title: String,
    val lastActiveAt: Long,
    val groupId: String? = null
)

data class LinkContextPrompt(
    val url: String,
    val title: String? = null
)

@Serializable
data class SiteOverrideRule(
    val host: String,
    val shieldsUp: Boolean = true,
    val spoofChromeUa: Boolean = false
)

@Serializable
enum class DohProviderPreset(
    val label: String,
    val subtitle: String,
    val endpointUrl: String,
    val bootstrapIp: String
) {
    CLOUDFLARE(
        label = "Cloudflare",
        subtitle = "1.1.1.1 · Fast global privacy DNS",
        endpointUrl = "https://mozilla.cloudflare-dns.com/dns-query",
        bootstrapIp = "1.1.1.1"
    ),
    QUAD9(
        label = "Quad9",
        subtitle = "9.9.9.9 · Malware & phishing blocking",
        endpointUrl = "https://dns.quad9.net/dns-query",
        bootstrapIp = "9.9.9.9"
    ),
    MULLVAD(
        label = "Mullvad",
        subtitle = "No-logging encrypted privacy DNS",
        endpointUrl = "https://dns.mullvad.net/dns-query",
        bootstrapIp = "194.242.2.2"
    ),
    ADGUARD(
        label = "AdGuard",
        subtitle = "Blocks ads, trackers & phishing domains",
        endpointUrl = "https://dns.adguard-dns.com/dns-query",
        bootstrapIp = "94.140.14.14"
    ),
    NEXTDNS(
        label = "NextDNS",
        subtitle = "Modern customizable encrypted DNS",
        endpointUrl = "https://dns.nextdns.io",
        bootstrapIp = "45.90.28.0"
    ),
    CUSTOM(
        label = "Custom",
        subtitle = "Use your own HTTPS DoH resolver endpoint",
        endpointUrl = "",
        bootstrapIp = ""
    )
}

@Serializable
enum class DohProtectionMode(
    val label: String,
    val subtitle: String,
    val trrMode: Int
) {
    AUTOMATIC(
        label = "Automatic",
        subtitle = "Fallback to System DNS if DoH is unreachable",
        trrMode = 2
    ),
    STRICT(
        label = "Strict",
        subtitle = "Block unencrypted DNS fallback completely",
        trrMode = 3
    )
}

@Serializable
enum class ProxyConnectionMode(
    val label: String,
    val badgeLabel: String,
    val subtitle: String
) {
    DIRECT(
        label = "Direct",
        badgeLabel = "Direct",
        subtitle = "Standard network routing without proxy or tunnel overrides"
    ),
    CUSTOM_PROXY(
        label = "Custom Proxy",
        badgeLabel = "Proxy Active",
        subtitle = "Route GeckoView through HTTP, HTTPS, or SOCKS5"
    ),
    TOR(
        label = "Tor",
        badgeLabel = "Tor Connected",
        subtitle = "Route traffic through a local Tor SOCKS5 bridge (Orbot)"
    ),
    WIREGUARD(
        label = "WireGuard VPN",
        badgeLabel = "WireGuard Active",
        subtitle = "Encrypted WireGuard tunnel via Android VpnService"
    ),
    TOR_OVER_VPN(
        label = "Tor over VPN",
        badgeLabel = "Tor over VPN",
        subtitle = "Two-hop chain: WireGuard VPN + Tor SOCKS5 exit"
    )
}

@Serializable
enum class CustomProxyScheme(
    val label: String,
    val geckoType: String,
    val defaultPort: Int
) {
    HTTP("HTTP", "http", 8080),
    HTTPS("HTTPS", "https", 443),
    SOCKS5("SOCKS5", "socks", 1080)
}

@Serializable
data class CustomProxyConfig(
    val scheme: CustomProxyScheme = CustomProxyScheme.SOCKS5,
    val host: String = "",
    val port: Int = 1080,
    val username: String = "",
    val password: String = "",
    val proxyDnsOverSocks5: Boolean = true
) {
    val isValid: Boolean
        get() = host.trim().isNotEmpty() && !host.any { it.isWhitespace() } && port in 1..65535
}

@Serializable
data class TorBridgeConfig(
    val host: String = "127.0.0.1",
    val port: Int = 9050
) {
    val isValid: Boolean
        get() = host.trim().isNotEmpty() && !host.any { it.isWhitespace() } && port in 1..65535
}

@Serializable
data class WireGuardProfile(
    val name: String = "",
    val privateKey: String = "",
    val addresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList(),
    val mtu: Int = 1280,
    val peerPublicKey: String = "",
    val presharedKey: String = "",
    val endpoint: String = "",
    val allowedIps: List<String> = listOf("0.0.0.0/0", "::/0"),
    val persistentKeepalive: Int = 25,
    val rawConfig: String = ""
) {
    val isConfigured: Boolean
        get() = privateKey.isNotBlank() &&
            peerPublicKey.isNotBlank() &&
            endpoint.isNotBlank() &&
            addresses.isNotEmpty()
}

@Serializable
data class ProxyHubConfig(
    val mode: ProxyConnectionMode = ProxyConnectionMode.DIRECT,
    val customProxy: CustomProxyConfig = CustomProxyConfig(),
    val torBridge: TorBridgeConfig = TorBridgeConfig(),
    val wireGuardProfile: WireGuardProfile = WireGuardProfile()
)

data class TorDaemonStatus(
    val isChecking: Boolean = false,
    val isReachable: Boolean = false,
    val isOrbotInstalled: Boolean = false,
    val checkedHost: String = "127.0.0.1",
    val checkedPort: Int = 9050,
    val lastCheckedAt: Long = 0L,
    val detail: String = ""
)

data class WireGuardRuntimeState(
    val isRunning: Boolean = false,
    val isConnecting: Boolean = false,
    val chainedWithTor: Boolean = false,
    val activeProfileName: String = "",
    val activeEndpoint: String = "",
    val interfaceAddresses: List<String> = emptyList(),
    val connectedSinceMs: Long = 0L,
    val lastError: String? = null
)

data class IpCheckResult(
    val isTesting: Boolean = false,
    val ip: String = "",
    val country: String = "",
    val countryCode: String = "",
    val ispOrOrg: String = "",
    val isTorExit: Boolean? = null,
    val latencyMs: Long = 0L,
    val routeSummary: String = "",
    val error: String? = null,
    val checkedAt: Long = 0L
)

@Serializable
data class PrivacySettings(
    val etpEnabled: Boolean = true,
    val strictBlocking: Boolean = false,
    val httpsOnly: Boolean = true,
    val blockAiSummaries: Boolean = true,
    val blockedTotal: Long = 0L,
    val siteOverrides: List<SiteOverrideRule> = emptyList(),
    val fingerprintProtectionEnabled: Boolean = false,
    val disableWebGl: Boolean = true,
    val canvasProtection: Boolean = true,
    val timingApiProtection: Boolean = true,
    val hideTimezone: Boolean = true,
    val randomizeUserAgent: Boolean = false,
    val activeRandomUaId: String = "",
    val randomUaRotatedDate: String = "",
    val blockQuic: Boolean = false,
    val disableWebRtc: Boolean = false,
    val dohEnabled: Boolean = false,
    val dohProvider: DohProviderPreset = DohProviderPreset.CLOUDFLARE,
    val dohCustomUrl: String = "",
    val dohProtectionMode: DohProtectionMode = DohProtectionMode.AUTOMATIC,
    val proxyHub: ProxyHubConfig = ProxyHubConfig()
)

@Serializable
enum class RemoteSyncProvider(val label: String) {
    WEBDAV("WebDAV"),
    GITHUB_GIST("GitHub Gist")
}

@Serializable
data class SyncRemoteConfig(
    val provider: RemoteSyncProvider = RemoteSyncProvider.WEBDAV,
    val webDavUrl: String = "",
    val webDavUsername: String = "",
    val gistId: String = "",
    val lastSyncedAt: Long = 0L
)

@Serializable
data class PasswordManagerSettings(
    val offerToSavePasswords: Boolean = true,
    val autoFillLogins: Boolean = true,
    val authenticateBeforeAutofill: Boolean = true
)

@Serializable
data class SavedLogin(
    val id: String,
    val origin: String,
    val formActionOrigin: String = "",
    val httpRealm: String = "",
    val username: String = "",
    val password: String = "",
    val title: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastUsedAt: Long = 0L,
    val timesUsed: Int = 0
)

@Serializable
enum class AutoplayPolicy(
    val label: String,
    val subtitle: String,
    val geckoPrefValue: Int
) {
    ALLOW_ALL(
        label = "Allow All",
        subtitle = "Videos and audio streams can start automatically",
        geckoPrefValue = 0
    ),
    ALLOW_MUTED(
        label = "Allow Muted Only",
        subtitle = "Silent video previews play; audio waits for your tap",
        geckoPrefValue = 1
    ),
    BLOCK_ALL(
        label = "Block All Audio & Video",
        subtitle = "Pause all autoplay media until you press play",
        geckoPrefValue = 5
    )
}

@Serializable
enum class MediaDownloadDirectory(
    val label: String,
    val subtitle: String,
    val publicDirType: String,
    val subFolder: String = ""
) {
    DOWNLOADS(
        label = "Downloads",
        subtitle = "Standard device Downloads folder",
        publicDirType = "Download"
    ),
    MOVIES(
        label = "Movies",
        subtitle = "Dedicated Movies / Video library folder",
        publicDirType = "Movies"
    ),
    MUSIC(
        label = "Music",
        subtitle = "Dedicated Music / Audio library folder",
        publicDirType = "Music"
    ),
    MERU_MEDIA(
        label = "Downloads / MeruMedia",
        subtitle = "Organized subfolder inside Downloads",
        publicDirType = "Download",
        subFolder = "MeruMedia"
    )
}

@Serializable
data class MediaSettings(
    val backgroundAudioPlayback: Boolean = true,
    val autoPictureInPicture: Boolean = true,
    val autoplayPolicy: AutoplayPolicy = AutoplayPolicy.ALLOW_MUTED,
    val fullscreenBrightnessGesture: Boolean = true,
    val fullscreenVolumeGesture: Boolean = true,
    val fullscreenSeekGesture: Boolean = true,
    val defaultPlaybackSpeed: Float = 1.0f,
    val protectedMediaDrmEnabled: Boolean = true,
    val mediaGrabberAutoDetect: Boolean = true,
    val mediaGrabberDirectory: MediaDownloadDirectory = MediaDownloadDirectory.DOWNLOADS
)

@Serializable
data class BrowserPreferences(
    val appearance: AppearanceMode = AppearanceMode.DARK,
    val accentPalette: MeruAccentPalette = MeruAccentPalette.GRAPHITE,
    val toolbarLayout: ToolbarLayout = ToolbarLayout.TOP,
    val showBackButton: Boolean = false,
    val searchEngineId: String = "duckduckgo",
    val privacy: PrivacySettings = PrivacySettings(),
    val media: MediaSettings = MediaSettings(),
    val passwordManager: PasswordManagerSettings = PasswordManagerSettings(),
    val syncConfig: SyncRemoteConfig = SyncRemoteConfig(),
    val pinnedSites: List<PinnedSite> = emptyList(),
    val pinnedSitesInitialized: Boolean = false,
    val updateRepoSlug: String = "Thefloatin-Cloud/meru-browser-",
    val engineBannerDismissed: Boolean = false,
    val homeAmbientGradientEnabled: Boolean = true,
    val forceDarkWebsites: Boolean = false,
    val appIconStyle: MeruAppIconStyle = MeruAppIconStyle.DEFAULT,
    val openTabsInBackground: Boolean = false,
    val autoCloseTabs: AutoCloseTabsOption = AutoCloseTabsOption.NEVER,
    val confirmBeforeExit: Boolean = false,
    val appLanguageTag: String = ""
)

@Serializable
data class BookmarkItem(
    val id: String,
    val title: String,
    val url: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class HistoryItem(
    val id: String,
    val title: String,
    val url: String,
    val visitedAt: Long = System.currentTimeMillis()
)

@Serializable
data class DownloadItem(
    val id: String,
    val fileName: String,
    val url: String,
    val mimeType: String = "",
    val contentLength: Long = -1L,
    val status: String = "Queued",
    val createdAt: Long = System.currentTimeMillis()
)

@Serializable
data class SyncSnapshotPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val preferences: BrowserPreferences = BrowserPreferences(),
    val openTabUrls: List<String> = emptyList()
)

@Serializable
data class EncryptedSyncEnvelope(
    val format: String = "meru-vault-v1",
    val cipher: String = "AES-256-GCM",
    val kdf: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 120_000,
    val saltB64: String,
    val ivB64: String,
    val ciphertextB64: String
)

data class UpdateEntry(
    val id: String,
    val date: String,
    val title: String,
    val description: String
)

enum class SuggestionKind {
    DIRECT_URL,
    WEB_QUERY,
    PINNED_SITE,
    BOOKMARK,
    HISTORY
}

data class SearchSuggestion(
    val id: String,
    val kind: SuggestionKind,
    val title: String,
    val subtitle: String,
    val targetValue: String
)

data class AppUpdateState(
    val currentVersion: String = "1.1.0",
    val repoSlug: String = "Thefloatin-Cloud/meru-browser-",
    val isChecking: Boolean = false,
    val latestVersion: String? = null,
    val releaseTitle: String? = null,
    val releaseNotes: String? = null,
    val releasePageUrl: String? = null,
    val apkDownloadUrl: String? = null,
    val apkFileName: String? = null,
    val updateAvailable: Boolean = false,
    val errorMessage: String? = null,
    val lastCheckedAt: Long = 0L
)

enum class SettingsFocusSection {
    GENERAL,
    PRIVACY_VAULT
}

enum class SettingsCategory(val title: String) {
    PERSONALIZATION("Personalization"),
    BROWSING("Browsing"),
    PRIVACY_SECURITY("Privacy & Security"),
    PROXY_HUB("Proxy Hub"),
    MEDIA("Media"),
    SYNC_ECOSYSTEM("Sync & Ecosystem"),
    SEARCH_ENGINE("Search Engine"),
    ABOUT("About")
}

sealed interface AppScreen {
    data object Browser : AppScreen
    data object Bookmarks : AppScreen
    data object History : AppScreen
    data object Downloads : AppScreen
    data object Extensions : AppScreen
    data object Passwords : AppScreen
    data object WebApps : AppScreen
    data class StandaloneWebApp(val appId: String) : AppScreen
    data object Settings : AppScreen
    data object EncryptedSync : AppScreen
    data object Info : AppScreen
}

data class FindInPageState(
    val visible: Boolean = false,
    val query: String = "",
    val activeMatchIndex: Int = 0,
    val totalMatches: Int = 0
)

data class PendingExternalIntent(
    val uri: String,
    val scheme: String,
    val appLabel: String? = null,
    val fallbackUrl: String? = null,
    val launchIntent: android.content.Intent? = null
)

data class SnackbarNotice(
    val id: Long = System.nanoTime(),
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

data class FullscreenState(
    val isFullscreen: Boolean = false,
    val tabId: String? = null,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0
)

data class ActiveMediaState(
    val tabId: String? = null,
    val isActive: Boolean = false,
    val isPlaying: Boolean = false,
    val isPrivate: Boolean = false,
    val title: String = "",
    val artist: String = "",
    val host: String = "",
    val durationMs: Long = -1L,
    val positionMs: Long = 0L,
    val playbackRate: Float = 1f,
    val hasVideo: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val features: Long = 0L,
    val artwork: android.graphics.Bitmap? = null
)

enum class SitePermissionKind {
    LOCATION,
    CAMERA,
    MICROPHONE,
    CAMERA_AND_MIC,
    NOTIFICATIONS,
    STORAGE,
    OTHER
}

data class PendingSitePermission(
    val uri: String,
    val host: String,
    val permissionLabel: String,
    val kind: SitePermissionKind = SitePermissionKind.OTHER,
    val requiredAndroidPermissions: List<String> = emptyList(),
    val allowPartialAndroidGrant: Boolean = false,
    val onDecision: (Boolean) -> Unit
)

data class PendingAndroidPermissionRequest(
    val permissions: List<String>,
    val onResult: (Boolean) -> Unit
)

data class WebPromptChoiceItem(
    val id: String,
    val label: String,
    val selected: Boolean = false,
    val disabled: Boolean = false,
    val separator: Boolean = false,
    val isGroupHeader: Boolean = false,
    val indented: Boolean = false
)

enum class WebChoiceMode {
    MENU,
    SINGLE,
    MULTIPLE
}

enum class WebDateTimeKind {
    DATE,
    MONTH,
    WEEK,
    TIME,
    DATETIME_LOCAL
}

sealed interface PendingWebPrompt {
    val host: String
    val onDismiss: () -> Unit

    data class Alert(
        override val host: String,
        val title: String,
        val message: String,
        val onConfirm: () -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class Confirm(
        override val host: String,
        val title: String,
        val message: String,
        val positiveLabel: String = "OK",
        val negativeLabel: String = "Cancel",
        val onConfirm: (Boolean) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class TextInput(
        override val host: String,
        val title: String,
        val message: String,
        val defaultValue: String,
        val onConfirm: (String) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class HttpAuth(
        override val host: String,
        val title: String,
        val message: String,
        val defaultUsername: String,
        val defaultPassword: String,
        val onlyPassword: Boolean,
        val onConfirm: (username: String, password: String) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class Choice(
        override val host: String,
        val title: String,
        val message: String,
        val mode: WebChoiceMode,
        val items: List<WebPromptChoiceItem>,
        val onConfirmSingle: (String) -> Unit,
        val onConfirmMultiple: (List<String>) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class DateTime(
        override val host: String,
        val title: String,
        val kind: WebDateTimeKind,
        val defaultValue: String,
        val minValue: String,
        val maxValue: String,
        val onConfirm: (String) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class FileUpload(
        override val host: String,
        val title: String,
        val allowMultiple: Boolean,
        val mimeTypes: List<String>,
        val onConfirmUris: (List<android.net.Uri>) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class ColorPicker(
        override val host: String,
        val title: String,
        val defaultHex: String,
        val onConfirm: (String) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt

    data class Popup(
        override val host: String,
        val targetUri: String,
        val onConfirm: (Boolean) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingWebPrompt
}

data class AutofillLoginCandidate(
    val id: String,
    val origin: String,
    val username: String,
    val password: String,
    val title: String
)

sealed interface PendingLoginPrompt {
    val id: Long
    val tabId: String
    val host: String
    val origin: String
    val onDismiss: () -> Unit

    data class SaveOrUpdate(
        override val id: Long = System.nanoTime(),
        override val tabId: String,
        override val host: String,
        override val origin: String,
        val isUpdate: Boolean,
        val existingLoginId: String?,
        val username: String,
        val password: String,
        val onConfirm: (username: String, password: String) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingLoginPrompt

    data class SelectAutofill(
        override val id: Long = System.nanoTime(),
        override val tabId: String,
        override val host: String,
        override val origin: String,
        val candidates: List<AutofillLoginCandidate>,
        val requireBiometric: Boolean,
        val onSelect: (AutofillLoginCandidate) -> Unit,
        override val onDismiss: () -> Unit
    ) : PendingLoginPrompt
}

@Serializable
data class InstalledWebApp(
    val id: String,
    val name: String,
    val startUrl: String,
    val host: String,
    val accentHex: Long = 0xFF94A3B8,
    val contextId: String? = null,
    val isClone: Boolean = false,
    val cloneLabel: String = "",
    val parentAppId: String? = null,
    val themeColorHex: Long? = null,
    val installedAt: Long = System.currentTimeMillis(),
    val lastLaunchedAt: Long = 0L
) {
    val isIsolatedContainer: Boolean
        get() = !contextId.isNullOrBlank()
}

data class StandaloneWebAppSessionState(
    val appId: String? = null,
    val url: String = "",
    val title: String = "",
    val isLoading: Boolean = false,
    val progress: Int = 0,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val isSecure: Boolean = true,
    val loadError: PageLoadError? = null
)

enum class WebAppDiscoverCategory(val label: String) {
    ALL("All"),
    PRIVACY("Privacy"),
    PRODUCTIVITY("Productivity"),
    SOCIAL("Social"),
    MEDIA("Media"),
    DEVELOPER("Developer")
}

data class DiscoverWebApp(
    val id: String,
    val name: String,
    val url: String,
    val host: String,
    val category: WebAppDiscoverCategory,
    val description: String,
    val accentHex: Long,
    val supportsDualCloneHint: Boolean = false
)

object DiscoverWebAppsCatalog {
    val items: List<DiscoverWebApp> = listOf(
        DiscoverWebApp(
            id = "discover_wikipedia",
            name = "Wikipedia",
            url = "https://en.m.wikipedia.org",
            host = "en.m.wikipedia.org",
            category = WebAppDiscoverCategory.PRODUCTIVITY,
            description = "Free open-knowledge encyclopedia with clean offline-ready reading.",
            accentHex = 0xFF94A3B8L
        ),
        DiscoverWebApp(
            id = "discover_github",
            name = "GitHub",
            url = "https://github.com",
            host = "github.com",
            category = WebAppDiscoverCategory.DEVELOPER,
            description = "Code repositories, issues, pull requests, and release tracking.",
            accentHex = 0xFF8B949EL,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_proton",
            name = "Proton Mail",
            url = "https://mail.proton.me",
            host = "mail.proton.me",
            category = WebAppDiscoverCategory.PRIVACY,
            description = "End-to-end encrypted email, calendar, and privacy workspace.",
            accentHex = 0xFF8B82C4L,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_reddit",
            name = "Reddit",
            url = "https://www.reddit.com",
            host = "reddit.com",
            category = WebAppDiscoverCategory.SOCIAL,
            description = "Communities, discussions, and news without native app tracking.",
            accentHex = 0xFFC98A6BL,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_notion",
            name = "Notion",
            url = "https://www.notion.so",
            host = "notion.so",
            category = WebAppDiscoverCategory.PRODUCTIVITY,
            description = "Notes, wikis, databases, and collaborative workspaces.",
            accentHex = 0xFFA8A29EL,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_youtube",
            name = "YouTube",
            url = "https://m.youtube.com",
            host = "m.youtube.com",
            category = WebAppDiscoverCategory.MEDIA,
            description = "Distraction-free video streaming with Meru Shields & background playback.",
            accentHex = 0xFFC47A7EL
        ),
        DiscoverWebApp(
            id = "discover_whatsapp",
            name = "WhatsApp Web",
            url = "https://web.whatsapp.com",
            host = "web.whatsapp.com",
            category = WebAppDiscoverCategory.SOCIAL,
            description = "Standalone messaging companion — ideal for dual work & personal clones.",
            accentHex = 0xFF7BA693L,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_x",
            name = "X",
            url = "https://x.com",
            host = "x.com",
            category = WebAppDiscoverCategory.SOCIAL,
            description = "Real-time feed in a sandboxed web app without native SDK trackers.",
            accentHex = 0xFF94A3B8L,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_duckduckgo",
            name = "DuckDuckGo",
            url = "https://duckduckgo.com",
            host = "duckduckgo.com",
            category = WebAppDiscoverCategory.PRIVACY,
            description = "Private web search app with zero tracking profile.",
            accentHex = 0xFFC99375L
        ),
        DiscoverWebApp(
            id = "discover_mastodon",
            name = "Mastodon",
            url = "https://mastodon.social",
            host = "mastodon.social",
            category = WebAppDiscoverCategory.PRIVACY,
            description = "Open-source decentralized social network powered by ActivityPub.",
            accentHex = 0xFF8C86C9L,
            supportsDualCloneHint = true
        ),
        DiscoverWebApp(
            id = "discover_excalidraw",
            name = "Excalidraw",
            url = "https://excalidraw.com",
            host = "excalidraw.com",
            category = WebAppDiscoverCategory.PRODUCTIVITY,
            description = "Local-first end-to-end encrypted virtual whiteboard & diagrams.",
            accentHex = 0xFF7FA6C9L
        ),
        DiscoverWebApp(
            id = "discover_mdn",
            name = "MDN Web Docs",
            url = "https://developer.mozilla.org",
            host = "developer.mozilla.org",
            category = WebAppDiscoverCategory.DEVELOPER,
            description = "Reference documentation for HTML, CSS, JavaScript, and Web APIs.",
            accentHex = 0xFF7B9AB8L
        )
    )
}
