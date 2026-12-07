package com.merubrowser.app.data

import android.content.Context
import com.merubrowser.app.model.AppearanceMode
import com.merubrowser.app.model.AutoCloseTabsOption
import com.merubrowser.app.model.BookmarkItem
import com.merubrowser.app.model.BrowserPreferences
import com.merubrowser.app.model.DownloadItem
import com.merubrowser.app.model.HistoryItem
import com.merubrowser.app.model.InstalledWebApp
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.model.MeruAccentPalette
import com.merubrowser.app.model.MeruAppIconStyle
import com.merubrowser.app.model.PasswordManagerSettings
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.model.PrivacySettings
import com.merubrowser.app.model.SavedTabRecord
import com.merubrowser.app.model.SiteOverrideRule
import com.merubrowser.app.model.SyncRemoteConfig
import com.merubrowser.app.model.SyncSnapshotPayload
import com.merubrowser.app.model.TabGroup
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.privacy.UserAgentPool
import com.merubrowser.app.util.AppUpdateChecker
import com.merubrowser.app.util.UrlResolver
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.merubrowser.app.model.AutoplayPolicy
import com.merubrowser.app.model.CustomProxyScheme
import com.merubrowser.app.model.DohProtectionMode
import com.merubrowser.app.model.DohProviderPreset
import com.merubrowser.app.model.MediaDownloadDirectory
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.RemoteSyncProvider
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.UUID
import kotlin.math.abs

class MeruRepository(context: Context) {

    companion object {
        private val pinAccentPalette = listOf(
            0xFF94A3B8L, // Titanium Slate
            0xFF9288C9L, // Muted Indigo
            0xFF7FA6C9L, // Muted Steel Blue
            0xFFA8A29EL, // Warm Stone
            0xFF64748BL, // Cool Graphite
            0xFF818CF8L  // Soft Periwinkle
        )

        fun defaultStarterPins(): List<PinnedSite> = listOf(
            PinnedSite("pin_wiki", "Wikipedia", "https://en.wikipedia.org", 0xFF64748BL),
            PinnedSite("pin_github", "GitHub", "https://github.com", 0xFF8B949EL),
            PinnedSite("pin_ddg", "DuckDuckGo", "https://duckduckgo.com", 0xFFDE5833L),
            PinnedSite("pin_proton", "Proton", "https://proton.me", 0xFF8B82C4L),
            PinnedSite("pin_mdn", "MDN Docs", "https://developer.mozilla.org", 0xFF7FA6C9L),
            PinnedSite("pin_arch", "Arch Wiki", "https://wiki.archlinux.org", 0xFF6B8EB3L)
        )

        fun accentForHost(hostOrUrl: String): Long {
            val host = UrlResolver.hostFromUrl(hostOrUrl).ifBlank { hostOrUrl.trim().lowercase() }
            return pinAccentPalette[abs(host.hashCode()) % pinAccentPalette.size]
        }

        private val migrationJson = Json {
            ignoreUnknownKeys = true
            isLenient = true
        }

        private val legacyAccentAliases = setOf(
            "ALPINE_EMERALD",
            "MONOCHROME",
            "DEEP_IRIS",
            "GLACIER_BLUE",
            "SUMMIT_CORAL",
            "ALPINE_AMBER"
        )

        private val validAppearanceNames = AppearanceMode.entries.map { it.name }.toSet()
        private val validAccentNames = MeruAccentPalette.entries.map { it.name }.toSet()
        private val validToolbarNames = ToolbarLayout.entries.map { it.name }.toSet()
        private val validAppIconNames = MeruAppIconStyle.entries.map { it.name }.toSet()
        private val validAutoCloseNames = AutoCloseTabsOption.entries.map { it.name }.toSet()
        private val validDohProviderNames = DohProviderPreset.entries.map { it.name }.toSet()
        private val validDohModeNames = DohProtectionMode.entries.map { it.name }.toSet()
        private val validProxyModeNames = ProxyConnectionMode.entries.map { it.name }.toSet()
        private val validProxySchemeNames = CustomProxyScheme.entries.map { it.name }.toSet()
        private val validAutoplayNames = AutoplayPolicy.entries.map { it.name }.toSet()
        private val validMediaDirNames = MediaDownloadDirectory.entries.map { it.name }.toSet()
        private val validSyncProviderNames = RemoteSyncProvider.entries.map { it.name }.toSet()

        private fun sanitizePreferencesObject(root: JsonObject): Pair<JsonObject, Boolean> {
            var changed = false
            val mutable = root.toMutableMap()

            fun sanitizeEnum(
                map: MutableMap<String, JsonElement>,
                key: String,
                validValues: Set<String>,
                fallbackValue: String? = null
            ) {
                val raw = (map[key] as? JsonPrimitive)?.takeIf { it.isString }?.content ?: return
                if (raw !in validValues) {
                    changed = true
                    if (fallbackValue != null) {
                        map[key] = JsonPrimitive(fallbackValue)
                    } else {
                        map.remove(key)
                    }
                }
            }

            val rawAccent = (mutable["accentPalette"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (rawAccent != null && (rawAccent in legacyAccentAliases || rawAccent !in validAccentNames)) {
                mutable["accentPalette"] = JsonPrimitive(MeruAccentPalette.GRAPHITE.name)
                changed = true
            }
            sanitizeEnum(mutable, "appearance", validAppearanceNames)
            sanitizeEnum(mutable, "toolbarLayout", validToolbarNames)
            sanitizeEnum(mutable, "appIconStyle", validAppIconNames)
            sanitizeEnum(mutable, "autoCloseTabs", validAutoCloseNames)

            (mutable["privacy"] as? JsonObject)?.let { privacyObj ->
                val privacyMap = privacyObj.toMutableMap()
                sanitizeEnum(privacyMap, "dohProvider", validDohProviderNames)
                sanitizeEnum(privacyMap, "dohProtectionMode", validDohModeNames)
                (privacyMap["proxyHub"] as? JsonObject)?.let { proxyHubObj ->
                    val proxyHubMap = proxyHubObj.toMutableMap()
                    sanitizeEnum(proxyHubMap, "mode", validProxyModeNames)
                    (proxyHubMap["customProxy"] as? JsonObject)?.let { customProxyObj ->
                        val customProxyMap = customProxyObj.toMutableMap()
                        sanitizeEnum(customProxyMap, "scheme", validProxySchemeNames)
                        proxyHubMap["customProxy"] = JsonObject(customProxyMap)
                    }
                    privacyMap["proxyHub"] = JsonObject(proxyHubMap)
                }
                mutable["privacy"] = JsonObject(privacyMap)
            }

            (mutable["media"] as? JsonObject)?.let { mediaObj ->
                val mediaMap = mediaObj.toMutableMap()
                sanitizeEnum(mediaMap, "autoplayPolicy", validAutoplayNames)
                sanitizeEnum(mediaMap, "mediaGrabberDirectory", validMediaDirNames)
                mutable["media"] = JsonObject(mediaMap)
            }

            (mutable["syncConfig"] as? JsonObject)?.let { syncObj ->
                val syncMap = syncObj.toMutableMap()
                sanitizeEnum(syncMap, "provider", validSyncProviderNames)
                mutable["syncConfig"] = JsonObject(syncMap)
            }

            val savedSlug = (mutable["updateRepoSlug"] as? JsonPrimitive)?.takeIf { it.isString }?.content
            if (savedSlug == "meru-browser/meru-android") {
                mutable["updateRepoSlug"] = JsonPrimitive(UrlResolver.DEFAULT_UPDATE_REPO)
                changed = true
            }

            return JsonObject(mutable) to changed
        }

        fun migratePreferencesJson(rawJson: String): Pair<String, Boolean> {
            return runCatching {
                val parsed = migrationJson.parseToJsonElement(rawJson).jsonObject
                val (sanitized, changed) = sanitizePreferencesObject(parsed)
                if (changed) sanitized.toString() to true else rawJson to false
            }.getOrDefault(rawJson to false)
        }

        fun migrateSyncSnapshotJson(rawJson: String): String {
            return runCatching {
                val root = migrationJson.parseToJsonElement(rawJson).jsonObject
                val prefsObj = root["preferences"] as? JsonObject ?: return rawJson
                val (sanitizedPrefs, changed) = sanitizePreferencesObject(prefsObj)
                if (!changed) return rawJson
                val mutableRoot = root.toMutableMap()
                mutableRoot["preferences"] = sanitizedPrefs
                JsonObject(mutableRoot).toString()
            }.getOrDefault(rawJson)
        }
    }

    private val storageDir = File(context.filesDir, "meru_store").apply { mkdirs() }
    private val prefsFile = File(storageDir, "preferences.json")
    private val bookmarksFile = File(storageDir, "bookmarks.json")
    private val historyFile = File(storageDir, "history.json")
    private val downloadsFile = File(storageDir, "downloads.json")
    private val savedTabsFile = File(storageDir, "tabs.json")
    private val tabGroupsFile = File(storageDir, "tab_groups.json")
    private val webAppsFile = File(storageDir, "web_apps.json")

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        prettyPrint = false
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

    private val webAppsLoadLock = Any()

    @Volatile
    private var webAppsLoadedFromDisk = false

    @Volatile
    private var bookmarksClearedBeforeLoad = false

    @Volatile
    private var historyClearedBeforeLoad = false

    @Volatile
    private var downloadsClearedBeforeLoad = false

    private val _preferences = MutableStateFlow(loadPreferences())
    val preferences: StateFlow<BrowserPreferences> = _preferences.asStateFlow()

    private val _bookmarks = MutableStateFlow<List<BookmarkItem>>(emptyList())
    val bookmarks: StateFlow<List<BookmarkItem>> = _bookmarks.asStateFlow()

    private val _history = MutableStateFlow<List<HistoryItem>>(emptyList())
    val history: StateFlow<List<HistoryItem>> = _history.asStateFlow()

    private val _downloads = MutableStateFlow<List<DownloadItem>>(emptyList())
    val downloads: StateFlow<List<DownloadItem>> = _downloads.asStateFlow()

    private val _installedWebApps = MutableStateFlow<List<InstalledWebApp>>(emptyList())
    val installedWebApps: StateFlow<List<InstalledWebApp>> = _installedWebApps.asStateFlow()

    init {
        ioScope.launch {
            hydrateSecondaryStores()
        }
    }

    private fun hydrateSecondaryStores() {
        val diskBookmarks = loadBookmarks()
        if (!bookmarksClearedBeforeLoad && diskBookmarks.isNotEmpty()) {
            _bookmarks.update { current ->
                if (current.isEmpty()) diskBookmarks
                else (current + diskBookmarks).distinctBy { it.id }
            }
        }
        val diskHistory = loadHistory()
        if (!historyClearedBeforeLoad && diskHistory.isNotEmpty()) {
            _history.update { current ->
                if (current.isEmpty()) diskHistory
                else (current + diskHistory).distinctBy { it.id }.take(500)
            }
        }
        val diskDownloads = loadDownloads()
        if (!downloadsClearedBeforeLoad && diskDownloads.isNotEmpty()) {
            _downloads.update { current ->
                if (current.isEmpty()) diskDownloads
                else (current + diskDownloads).distinctBy { it.id }.take(200)
            }
        }
        ensureWebAppsLoadedSync()
    }

    private fun ensureWebAppsLoadedSync() {
        if (webAppsLoadedFromDisk) return
        synchronized(webAppsLoadLock) {
            if (webAppsLoadedFromDisk) return
            val diskApps = loadInstalledWebApps()
            if (diskApps.isNotEmpty()) {
                _installedWebApps.update { current ->
                    if (current.isEmpty()) diskApps
                    else (current + diskApps).distinctBy { it.id }
                }
            }
            webAppsLoadedFromDisk = true
        }
    }

    private fun loadPreferences(): BrowserPreferences {
        var migratedFromLegacy = false
        val loaded = runCatching {
            if (prefsFile.exists()) {
                val raw = prefsFile.readText()
                val (migratedJson, wasMigrated) = migratePreferencesJson(raw)
                migratedFromLegacy = wasMigrated
                json.decodeFromString<BrowserPreferences>(migratedJson)
            } else {
                BrowserPreferences()
            }
        }.getOrDefault(BrowserPreferences())

        val seeded = if (!loaded.pinnedSitesInitialized) {
            loaded.copy(
                pinnedSites = defaultStarterPins(),
                pinnedSitesInitialized = true
            )
        } else {
            loaded
        }

        val rotatedPrivacy = UserAgentPool.ensureDailyRotation(seeded.privacy)
        val finalPrefs = if (rotatedPrivacy != seeded.privacy) {
            seeded.copy(privacy = rotatedPrivacy)
        } else {
            seeded
        }

        if (migratedFromLegacy || finalPrefs != loaded) {
            persistPreferences(finalPrefs)
        }
        return finalPrefs
    }

    private fun loadBookmarks(): List<BookmarkItem> = runCatching {
        if (bookmarksFile.exists()) json.decodeFromString<List<BookmarkItem>>(bookmarksFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    private fun loadHistory(): List<HistoryItem> = runCatching {
        if (historyFile.exists()) json.decodeFromString<List<HistoryItem>>(historyFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    private fun loadDownloads(): List<DownloadItem> = runCatching {
        if (downloadsFile.exists()) json.decodeFromString<List<DownloadItem>>(downloadsFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    private fun loadInstalledWebApps(): List<InstalledWebApp> = runCatching {
        if (webAppsFile.exists()) json.decodeFromString<List<InstalledWebApp>>(webAppsFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    private fun persistPreferences(value: BrowserPreferences) {
        ioScope.launch { runCatching { prefsFile.writeText(json.encodeToString(value)) } }
    }

    private fun persistBookmarks(value: List<BookmarkItem>) {
        ioScope.launch { runCatching { bookmarksFile.writeText(json.encodeToString(_bookmarks.value)) } }
    }

    private fun persistHistory(value: List<HistoryItem>) {
        ioScope.launch { runCatching { historyFile.writeText(json.encodeToString(_history.value)) } }
    }

    private fun persistDownloads(value: List<DownloadItem>) {
        ioScope.launch { runCatching { downloadsFile.writeText(json.encodeToString(_downloads.value)) } }
    }

    private fun persistInstalledWebApps(value: List<InstalledWebApp>) {
        ioScope.launch { runCatching { webAppsFile.writeText(json.encodeToString(_installedWebApps.value)) } }
    }

    fun setAppearance(mode: AppearanceMode) {
        _preferences.update { it.copy(appearance = mode).also(::persistPreferences) }
    }

    fun setToolbarLayout(layout: ToolbarLayout) {
        _preferences.update { it.copy(toolbarLayout = layout).also(::persistPreferences) }
    }

    fun setShowBackButton(show: Boolean) {
        _preferences.update { it.copy(showBackButton = show).also(::persistPreferences) }
    }

    fun setSearchEngine(engineId: String) {
        val valid = UrlResolver.getEngine(engineId).id
        _preferences.update { it.copy(searchEngineId = valid).also(::persistPreferences) }
    }

    fun setUpdateRepoSlug(rawSlug: String) {
        val normalized = AppUpdateChecker.normalizeRepoSlug(rawSlug)
        if (normalized.isNotBlank()) {
            _preferences.update { it.copy(updateRepoSlug = normalized).also(::persistPreferences) }
        }
    }

    fun dismissEngineBanner() {
        _preferences.update { it.copy(engineBannerDismissed = true).also(::persistPreferences) }
    }

    fun setHomeAmbientGradientEnabled(enabled: Boolean) {
        _preferences.update { it.copy(homeAmbientGradientEnabled = enabled).also(::persistPreferences) }
    }

    fun setAccentPalette(palette: MeruAccentPalette) {
        _preferences.update { it.copy(accentPalette = palette).also(::persistPreferences) }
    }

    fun setForceDarkWebsites(enabled: Boolean) {
        _preferences.update { it.copy(forceDarkWebsites = enabled).also(::persistPreferences) }
    }

    fun setAppIconStyle(style: MeruAppIconStyle) {
        _preferences.update { it.copy(appIconStyle = style).also(::persistPreferences) }
    }

    fun setOpenTabsInBackground(enabled: Boolean) {
        _preferences.update { it.copy(openTabsInBackground = enabled).also(::persistPreferences) }
    }

    fun setAutoCloseTabs(option: AutoCloseTabsOption) {
        _preferences.update { it.copy(autoCloseTabs = option).also(::persistPreferences) }
    }

    fun setConfirmBeforeExit(enabled: Boolean) {
        _preferences.update { it.copy(confirmBeforeExit = enabled).also(::persistPreferences) }
    }

    fun setAppLanguageTag(languageTag: String) {
        _preferences.update { it.copy(appLanguageTag = languageTag).also(::persistPreferences) }
    }

    fun loadSavedTabs(): List<SavedTabRecord> = runCatching {
        if (savedTabsFile.exists()) json.decodeFromString<List<SavedTabRecord>>(savedTabsFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    fun saveOpenTabs(tabs: List<SavedTabRecord>) {
        ioScope.launch {
            runCatching { savedTabsFile.writeText(json.encodeToString(tabs)) }
        }
    }

    fun loadSavedTabGroups(): List<TabGroup> = runCatching {
        if (tabGroupsFile.exists()) json.decodeFromString<List<TabGroup>>(tabGroupsFile.readText())
        else emptyList()
    }.getOrDefault(emptyList())

    fun saveTabGroups(groups: List<TabGroup>) {
        ioScope.launch {
            runCatching { tabGroupsFile.writeText(json.encodeToString(groups)) }
        }
    }

    fun addOrUpdatePinnedSite(id: String?, title: String, rawUrl: String): Boolean {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) return false
        val normalizedUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }
        if (!UrlResolver.isSafeHttpUrl(normalizedUrl)) return false

        val cleanTitle = title.trim().ifBlank { UrlResolver.titleFromUrl(normalizedUrl) }
        _preferences.update { current ->
            val updated = if (id != null && current.pinnedSites.any { it.id == id }) {
                current.pinnedSites.map { pin ->
                    if (pin.id == id) pin.copy(
                        title = cleanTitle,
                        url = normalizedUrl,
                        accentHex = accentForHost(normalizedUrl)
                    ) else pin
                }
            } else {
                val newPin = PinnedSite(
                    id = UUID.randomUUID().toString(),
                    title = cleanTitle,
                    url = normalizedUrl,
                    accentHex = accentForHost(normalizedUrl)
                )
                (current.pinnedSites + newPin).take(16)
            }
            current.copy(
                pinnedSites = updated,
                pinnedSitesInitialized = true
            ).also(::persistPreferences)
        }
        return true
    }

    fun pinUrlIfAbsent(title: String, url: String): Boolean {
        if (!UrlResolver.isSafeHttpUrl(url)) return false
        val alreadyPinned = _preferences.value.pinnedSites.any { UrlResolver.urlsMatch(it.url, url) }
        if (alreadyPinned) return false
        return addOrUpdatePinnedSite(null, title, url)
    }

    fun removePinnedSite(id: String) {
        _preferences.update { current ->
            current.copy(
                pinnedSites = current.pinnedSites.filterNot { it.id == id },
                pinnedSitesInitialized = true
            ).also(::persistPreferences)
        }
    }

    fun updatePrivacy(transform: (PrivacySettings) -> PrivacySettings) {
        _preferences.update {
            it.copy(privacy = transform(it.privacy)).also(::persistPreferences)
        }
    }

    fun updateMedia(transform: (MediaSettings) -> MediaSettings) {
        _preferences.update {
            it.copy(media = transform(it.media)).also(::persistPreferences)
        }
    }

    fun updatePasswordManager(transform: (PasswordManagerSettings) -> PasswordManagerSettings) {
        _preferences.update {
            it.copy(passwordManager = transform(it.passwordManager)).also(::persistPreferences)
        }
    }

    fun updateSyncConfig(transform: (SyncRemoteConfig) -> SyncRemoteConfig) {
        _preferences.update {
            it.copy(syncConfig = transform(it.syncConfig)).also(::persistPreferences)
        }
    }

    fun updateSiteOverride(
        host: String,
        shieldsUp: Boolean? = null,
        spoofChromeUa: Boolean? = null
    ) {
        val cleanHost = host.trim().lowercase().removePrefix("www.")
        if (cleanHost.isEmpty()) return
        updatePrivacy { current ->
            val existing = current.siteOverrides.firstOrNull {
                it.host.equals(cleanHost, ignoreCase = true)
            }
            val updated = SiteOverrideRule(
                host = cleanHost,
                shieldsUp = shieldsUp ?: (existing?.shieldsUp ?: true),
                spoofChromeUa = spoofChromeUa ?: (existing?.spoofChromeUa ?: false)
            )
            val others = current.siteOverrides.filterNot { it.host.equals(cleanHost, ignoreCase = true) }
            val nextList = if (updated.shieldsUp && !updated.spoofChromeUa) {
                others
            } else {
                listOf(updated) + others
            }
            current.copy(siteOverrides = nextList)
        }
    }

    fun removeSiteOverride(host: String) {
        val cleanHost = host.trim().lowercase().removePrefix("www.")
        updatePrivacy { current ->
            current.copy(
                siteOverrides = current.siteOverrides.filterNot {
                    it.host.equals(cleanHost, ignoreCase = true)
                }
            )
        }
    }

    fun incrementBlockedTotal() {
        updatePrivacy { it.copy(blockedTotal = it.blockedTotal + 1L) }
    }

    fun toggleBookmark(url: String, title: String): Boolean {
        if (UrlResolver.isBlankUrl(url)) return false
        var added = false
        _bookmarks.update { current ->
            val existing = current.firstOrNull { UrlResolver.urlsMatch(it.url, url) }
            val next = if (existing != null) {
                added = false
                current.filterNot { it.id == existing.id }
            } else {
                added = true
                listOf(
                    BookmarkItem(
                        id = UUID.randomUUID().toString(),
                        title = title.ifBlank { UrlResolver.titleFromUrl(url) },
                        url = url,
                        createdAt = System.currentTimeMillis()
                    )
                ) + current
            }
            persistBookmarks(next)
            next
        }
        return added
    }

    fun removeBookmark(id: String) {
        _bookmarks.update { current ->
            current.filterNot { it.id == id }.also(::persistBookmarks)
        }
    }

    fun clearBookmarks() {
        bookmarksClearedBeforeLoad = true
        _bookmarks.value = emptyList()
        persistBookmarks(emptyList())
    }

    fun recordVisit(url: String, title: String) {
        if (UrlResolver.isBlankUrl(url)) return
        val now = System.currentTimeMillis()
        val resolvedTitle = title.ifBlank { UrlResolver.titleFromUrl(url) }
        _history.update { current ->
            val filtered = current.filterNot {
                UrlResolver.urlsMatch(it.url, url) && (now - it.visitedAt) < 60_000L
            }
            val item = HistoryItem(
                id = UUID.randomUUID().toString(),
                title = resolvedTitle,
                url = url,
                visitedAt = now
            )
            (listOf(item) + filtered).take(500).also(::persistHistory)
        }
    }

    fun deleteHistoryItems(ids: Set<String>) {
        if (ids.isEmpty()) return
        _history.update { current ->
            current.filterNot { it.id in ids }.also(::persistHistory)
        }
    }

    fun clearHistory() {
        historyClearedBeforeLoad = true
        _history.value = emptyList()
        persistHistory(emptyList())
    }

    fun recordDownload(
        fileName: String,
        url: String,
        mimeType: String,
        contentLength: Long,
        status: String
    ) {
        val item = DownloadItem(
            id = UUID.randomUUID().toString(),
            fileName = fileName.ifBlank { "download" },
            url = url,
            mimeType = mimeType,
            contentLength = contentLength,
            status = status,
            createdAt = System.currentTimeMillis()
        )
        _downloads.update { current ->
            (listOf(item) + current).take(200).also(::persistDownloads)
        }
    }

    fun removeDownload(id: String) {
        _downloads.update { current ->
            current.filterNot { it.id == id }.also(::persistDownloads)
        }
    }

    fun clearDownloads() {
        downloadsClearedBeforeLoad = true
        _downloads.value = emptyList()
        persistDownloads(emptyList())
    }

    fun installWebApp(
        name: String,
        rawUrl: String,
        isolatedContainer: Boolean = false,
        isClone: Boolean = false,
        cloneLabel: String = "",
        parentAppId: String? = null,
        accentHex: Long? = null,
        themeColorHex: Long? = null
    ): InstalledWebApp? {
        val trimmedUrl = rawUrl.trim()
        if (trimmedUrl.isEmpty()) return null
        val normalizedUrl = if (trimmedUrl.startsWith("http://", ignoreCase = true) ||
            trimmedUrl.startsWith("https://", ignoreCase = true)
        ) {
            trimmedUrl
        } else {
            "https://$trimmedUrl"
        }
        if (!UrlResolver.isSafeHttpUrl(normalizedUrl)) return null
        val host = UrlResolver.hostFromUrl(normalizedUrl).ifBlank { return null }
        val cleanName = name.trim().ifBlank { UrlResolver.titleFromUrl(normalizedUrl) }.take(40)
        val cleanCloneLabel = cloneLabel.trim().take(24)
        val appId = UUID.randomUUID().toString()
        val needsContainer = isolatedContainer || isClone
        val contextId = if (needsContainer) "meru_pwa_ctx_${appId.replace("-", "")}" else null
        val created = InstalledWebApp(
            id = appId,
            name = cleanName,
            startUrl = normalizedUrl,
            host = host,
            accentHex = accentHex ?: accentForHost(normalizedUrl),
            contextId = contextId,
            isClone = isClone,
            cloneLabel = cleanCloneLabel,
            parentAppId = parentAppId,
            themeColorHex = themeColorHex,
            installedAt = System.currentTimeMillis(),
            lastLaunchedAt = 0L
        )
        _installedWebApps.update { current ->
            (listOf(created) + current).also(::persistInstalledWebApps)
        }
        return created
    }

    fun cloneWebApp(
        baseApp: InstalledWebApp,
        customName: String = "",
        cloneLabel: String = ""
    ): InstalledWebApp? {
        val existingCount = _installedWebApps.value.count {
            it.host.equals(baseApp.host, ignoreCase = true)
        }
        val resolvedLabel = cloneLabel.trim().ifBlank { "Profile ${existingCount + 1}" }
        val resolvedName = customName.trim().ifBlank { "${baseApp.name} ($resolvedLabel)" }
        return installWebApp(
            name = resolvedName,
            rawUrl = baseApp.startUrl,
            isolatedContainer = true,
            isClone = true,
            cloneLabel = resolvedLabel,
            parentAppId = baseApp.id,
            accentHex = baseApp.accentHex,
            themeColorHex = baseApp.themeColorHex
        )
    }

    fun findWebAppById(id: String): InstalledWebApp? {
        if (!webAppsLoadedFromDisk) {
            ensureWebAppsLoadedSync()
        }
        return _installedWebApps.value.firstOrNull { it.id == id }
    }

    fun recordWebAppLaunch(id: String) {
        val now = System.currentTimeMillis()
        _installedWebApps.update { current ->
            current.map { app ->
                if (app.id == id) app.copy(lastLaunchedAt = now) else app
            }.also(::persistInstalledWebApps)
        }
    }

    fun removeWebApp(id: String): InstalledWebApp? {
        var removed: InstalledWebApp? = null
        _installedWebApps.update { current ->
            removed = current.firstOrNull { it.id == id }
            current.filterNot { it.id == id }.also(::persistInstalledWebApps)
        }
        return removed
    }

    fun buildSyncSnapshot(openTabUrls: List<String>): SyncSnapshotPayload {
        return SyncSnapshotPayload(
            exportedAt = System.currentTimeMillis(),
            bookmarks = _bookmarks.value,
            preferences = _preferences.value,
            openTabUrls = openTabUrls.filter { UrlResolver.isSafeHttpUrl(it) }
        )
    }

    fun applySyncSnapshot(snapshot: SyncSnapshotPayload, replaceExisting: Boolean) {
        _bookmarks.update { current ->
            val next = if (replaceExisting) {
                snapshot.bookmarks
            } else {
                val merged = LinkedHashMap<String, BookmarkItem>()
                snapshot.bookmarks.forEach { merged[it.url.lowercase()] = it }
                current.forEach { merged.putIfAbsent(it.url.lowercase(), it) }
                merged.values.toList()
            }
            persistBookmarks(next)
            next
        }
        _preferences.update { current ->
            val restored = snapshot.preferences.copy(
                syncConfig = current.syncConfig.copy(lastSyncedAt = System.currentTimeMillis()),
                pinnedSitesInitialized = true
            )
            persistPreferences(restored)
            restored
        }
    }
}
