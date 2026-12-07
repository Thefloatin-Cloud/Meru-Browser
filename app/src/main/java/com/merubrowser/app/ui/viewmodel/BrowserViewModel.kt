package com.merubrowser.app.ui.viewmodel

import android.app.Application
import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.webkit.URLUtil
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.merubrowser.app.BuildConfig
import com.merubrowser.app.data.MeruRepository
import com.merubrowser.app.engine.GeckoSessionManager
import com.merubrowser.app.engine.MeruExtensionController
import com.merubrowser.app.media.MeruMediaBridge
import com.merubrowser.app.media.MeruMediaCommandHandler
import com.merubrowser.app.model.ActiveExtensionPopup
import com.merubrowser.app.model.ActiveMediaState
import com.merubrowser.app.model.AppScreen
import com.merubrowser.app.model.AppUpdateState
import com.merubrowser.app.model.AppearanceMode
import com.merubrowser.app.model.AutoCloseTabsOption
import com.merubrowser.app.model.AutoplayPolicy
import com.merubrowser.app.model.BookmarkItem
import com.merubrowser.app.model.BrowserPreferences
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.ConsoleEntry
import com.merubrowser.app.model.CuratedExtensionItem
import com.merubrowser.app.model.CuratedExtensionsCatalog
import com.merubrowser.app.model.CustomProxyConfig
import com.merubrowser.app.model.DiscoverWebApp
import com.merubrowser.app.model.DohProtectionMode
import com.merubrowser.app.model.DohProviderPreset
import com.merubrowser.app.model.DownloadItem
import com.merubrowser.app.model.ExtensionPromptRequest
import com.merubrowser.app.model.FindInPageState
import com.merubrowser.app.model.FullscreenState
import com.merubrowser.app.model.HistoryItem
import com.merubrowser.app.model.InstalledExtensionInfo
import com.merubrowser.app.model.InstalledWebApp
import com.merubrowser.app.model.IpCheckResult
import com.merubrowser.app.model.LinkContextPrompt
import com.merubrowser.app.model.MediaDownloadDirectory
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.model.MeruAccentPalette
import com.merubrowser.app.model.MeruAppIconStyle
import com.merubrowser.app.model.AutofillLoginCandidate
import com.merubrowser.app.model.PageLoadError
import com.merubrowser.app.model.PagePwaMetadata
import com.merubrowser.app.model.PendingAndroidPermissionRequest
import com.merubrowser.app.model.PendingExternalIntent
import com.merubrowser.app.model.PendingLoginPrompt
import com.merubrowser.app.model.PendingSitePermission
import com.merubrowser.app.model.PendingWebPrompt
import com.merubrowser.app.model.PrivacySettings
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.RemoteSyncProvider
import com.merubrowser.app.model.SavedLogin
import com.merubrowser.app.model.SavedTabRecord
import com.merubrowser.app.model.SearchSuggestion
import com.merubrowser.app.model.SettingsFocusSection
import com.merubrowser.app.model.SnackbarNotice
import com.merubrowser.app.model.SniffedMediaItem
import com.merubrowser.app.model.StandaloneWebAppSessionState
import com.merubrowser.app.model.TabGroup
import com.merubrowser.app.model.TabGroupColor
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.model.TorBridgeConfig
import com.merubrowser.app.model.TorDaemonStatus
import com.merubrowser.app.model.WireGuardProfile
import com.merubrowser.app.model.WireGuardRuntimeState
import com.merubrowser.app.network.MeruWireGuardManager
import com.merubrowser.app.network.ProxyConnectionTester
import com.merubrowser.app.network.TorBridgeChecker
import com.merubrowser.app.network.WireGuardConfigParser
import com.merubrowser.app.passwords.MeruPasswordVault
import com.merubrowser.app.passwords.PasswordCsvCodec
import com.merubrowser.app.privacy.CosmeticRulesEngine
import com.merubrowser.app.privacy.GeckoPrivacyConfigWriter
import com.merubrowser.app.privacy.UserAgentPool
import com.merubrowser.app.sync.MeruCryptoSyncEngine
import com.merubrowser.app.util.AppUpdateChecker
import com.merubrowser.app.util.SearchSuggestClient
import com.merubrowser.app.util.SystemSettingsHelper
import com.merubrowser.app.util.UrlResolver
import com.merubrowser.app.util.WebAppShortcutHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.GeckoSession
import java.util.UUID

class BrowserViewModel(application: Application) : AndroidViewModel(application) {

    val repository = MeruRepository(application)
    val passwordVault = MeruPasswordVault(application)
    val cosmeticRulesEngine = CosmeticRulesEngine(application)

    val preferences: StateFlow<BrowserPreferences> = repository.preferences
    val bookmarks: StateFlow<List<BookmarkItem>> = repository.bookmarks
    val history: StateFlow<List<HistoryItem>> = repository.history
    val downloads: StateFlow<List<DownloadItem>> = repository.downloads
    val installedWebApps: StateFlow<List<InstalledWebApp>> = repository.installedWebApps
    val savedLogins: StateFlow<List<SavedLogin>> = passwordVault.logins

    private val _webAppSessionState = MutableStateFlow(StandaloneWebAppSessionState())
    val webAppSessionState: StateFlow<StandaloneWebAppSessionState> = _webAppSessionState.asStateFlow()
    private var webAppReturnScreen: AppScreen = AppScreen.Browser

    private val pendingRestoreUrls = mutableMapOf<String, String>()
    private var launchAutoClosedCount: Int = 0

    private val savedTabGroupsOnLaunch: List<TabGroup> = repository.loadSavedTabGroups()

    private val initialTabs: List<BrowserTab> = run {
        val now = System.currentTimeMillis()
        val saved = repository.loadSavedTabs()
        val validGroupIds = savedTabGroupsOnLaunch.map { it.id }.toSet()
        val threshold = repository.preferences.value.autoCloseTabs.thresholdMillis
        val surviving = if (threshold != null) {
            saved.filter { now - it.lastActiveAt <= threshold }
        } else {
            saved
        }
        launchAutoClosedCount = (saved.size - surviving.size).coerceAtLeast(0)
        if (surviving.isEmpty()) {
            listOf(BrowserTab(id = UUID.randomUUID().toString()))
        } else {
            surviving.map { record ->
                pendingRestoreUrls[record.id] = record.url
                BrowserTab(
                    id = record.id,
                    url = record.url,
                    title = record.title.ifBlank { UrlResolver.titleFromUrl(record.url) },
                    isPrivate = false,
                    groupId = record.groupId?.takeIf { it in validGroupIds },
                    isSecure = record.url.startsWith("https://", ignoreCase = true),
                    lastActiveAt = record.lastActiveAt
                )
            }
        }
    }

    private val initialActiveTab: BrowserTab = initialTabs.maxByOrNull { it.lastActiveAt } ?: initialTabs.first()

    private val _tabs = MutableStateFlow(initialTabs)
    val tabs: StateFlow<List<BrowserTab>> = _tabs.asStateFlow()

    private val _tabGroups = MutableStateFlow(
        run {
            val activeGroupIds = initialTabs.mapNotNull { it.groupId }.toSet()
            savedTabGroupsOnLaunch.filter { it.id in activeGroupIds }
        }
    )
    val tabGroups: StateFlow<List<TabGroup>> = _tabGroups.asStateFlow()

    private val _activeTabId = MutableStateFlow(initialActiveTab.id)
    val activeTabId: StateFlow<String> = _activeTabId.asStateFlow()

    private val _currentScreen = MutableStateFlow<AppScreen>(AppScreen.Browser)
    val currentScreen: StateFlow<AppScreen> = _currentScreen.asStateFlow()

    private val _settingsFocusSection = MutableStateFlow(SettingsFocusSection.GENERAL)
    val settingsFocusSection: StateFlow<SettingsFocusSection> = _settingsFocusSection.asStateFlow()

    private val _findState = MutableStateFlow(FindInPageState())
    val findState: StateFlow<FindInPageState> = _findState.asStateFlow()

    private val _snackbarNotice = MutableStateFlow<SnackbarNotice?>(null)
    val snackbarNotice: StateFlow<SnackbarNotice?> = _snackbarNotice.asStateFlow()

    private val _tabThumbnails = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val tabThumbnails: StateFlow<Map<String, Bitmap>> = _tabThumbnails.asStateFlow()

    private data class ClosedTabUndoRecord(
        val tab: BrowserTab,
        val originalIndex: Int,
        val wasActive: Boolean,
        val autoReplacementId: String?,
        val thumbnail: Bitmap?,
        val prunedGroup: TabGroup? = null
    )

    private var lastClosedTabUndo: ClosedTabUndoRecord? = null

    private val _isSearchFocused = MutableStateFlow(false)
    val isSearchFocused: StateFlow<Boolean> = _isSearchFocused.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _searchSuggestions = MutableStateFlow<List<SearchSuggestion>>(emptyList())
    val searchSuggestions: StateFlow<List<SearchSuggestion>> = _searchSuggestions.asStateFlow()

    private val _showShieldsSheet = MutableStateFlow(false)
    val showShieldsSheet: StateFlow<Boolean> = _showShieldsSheet.asStateFlow()

    private val _showPowerToolsSheet = MutableStateFlow(false)
    val showPowerToolsSheet: StateFlow<Boolean> = _showPowerToolsSheet.asStateFlow()

    private val _showTabSwitcher = MutableStateFlow(false)
    val showTabSwitcher: StateFlow<Boolean> = _showTabSwitcher.asStateFlow()

    private val _showMenuSheet = MutableStateFlow(false)
    val showMenuSheet: StateFlow<Boolean> = _showMenuSheet.asStateFlow()

    private val _showUpdatesSheet = MutableStateFlow(false)
    val showUpdatesSheet: StateFlow<Boolean> = _showUpdatesSheet.asStateFlow()

    private val _showExtensionsActionSheet = MutableStateFlow(false)
    val showExtensionsActionSheet: StateFlow<Boolean> = _showExtensionsActionSheet.asStateFlow()

    private val _appUpdateState = MutableStateFlow(
        AppUpdateState(
            currentVersion = BuildConfig.VERSION_NAME,
            repoSlug = repository.preferences.value.updateRepoSlug
        )
    )
    val appUpdateState: StateFlow<AppUpdateState> = _appUpdateState.asStateFlow()

    private val _pendingExternalIntent = MutableStateFlow<PendingExternalIntent?>(null)
    val pendingExternalIntent: StateFlow<PendingExternalIntent?> = _pendingExternalIntent.asStateFlow()

    private val _fullscreenState = MutableStateFlow(FullscreenState())
    val fullscreenState: StateFlow<FullscreenState> = _fullscreenState.asStateFlow()

    private val _activeMediaState = MutableStateFlow(ActiveMediaState())
    val activeMediaState: StateFlow<ActiveMediaState> = _activeMediaState.asStateFlow()

    private val _pendingSitePermission = MutableStateFlow<PendingSitePermission?>(null)
    val pendingSitePermission: StateFlow<PendingSitePermission?> = _pendingSitePermission.asStateFlow()

    private val _pendingAndroidPermissions = MutableStateFlow<PendingAndroidPermissionRequest?>(null)
    val pendingAndroidPermissions: StateFlow<PendingAndroidPermissionRequest?> = _pendingAndroidPermissions.asStateFlow()

    private val _pendingWebPrompt = MutableStateFlow<PendingWebPrompt?>(null)
    val pendingWebPrompt: StateFlow<PendingWebPrompt?> = _pendingWebPrompt.asStateFlow()

    private val _pendingLoginPrompt = MutableStateFlow<PendingLoginPrompt?>(null)
    val pendingLoginPrompt: StateFlow<PendingLoginPrompt?> = _pendingLoginPrompt.asStateFlow()

    private val _pendingLinkContext = MutableStateFlow<LinkContextPrompt?>(null)
    val pendingLinkContext: StateFlow<LinkContextPrompt?> = _pendingLinkContext.asStateFlow()

    private val _syncInProgress = MutableStateFlow(false)
    val syncInProgress: StateFlow<Boolean> = _syncInProgress.asStateFlow()

    private val _torDaemonStatus = MutableStateFlow(
        TorDaemonStatus(
            checkedHost = repository.preferences.value.privacy.proxyHub.torBridge.host,
            checkedPort = repository.preferences.value.privacy.proxyHub.torBridge.port
        )
    )
    val torDaemonStatus: StateFlow<TorDaemonStatus> = _torDaemonStatus.asStateFlow()

    val wireGuardState: StateFlow<WireGuardRuntimeState> = MeruWireGuardManager.state

    private val _ipCheckResult = MutableStateFlow(IpCheckResult())
    val ipCheckResult: StateFlow<IpCheckResult> = _ipCheckResult.asStateFlow()

    private val _pendingVpnConsentMode = MutableStateFlow<ProxyConnectionMode?>(null)
    val pendingVpnConsentMode: StateFlow<ProxyConnectionMode?> = _pendingVpnConsentMode.asStateFlow()

    private var liveSuggestJob: Job? = null
    private var updateCheckJob: Job? = null
    private var tabSwitcherExitJob: Job? = null
    private var torProbeJob: Job? = null
    private var ipTestJob: Job? = null
    private var proxyModeSwitchJob: Job? = null

    val geckoManager: GeckoSessionManager = GeckoSessionManager(
        appContext = application,
        cosmeticRulesEngine = cosmeticRulesEngine,
        privacySettingsProvider = { repository.preferences.value.privacy },
        mediaSettingsProvider = { repository.preferences.value.media },
        onTabStateUpdate = { tabId, url, title, isLoading, progress, canGoBack, canGoForward, isSecure, resetPageData ->
            if (tabId.startsWith(WEB_APP_SESSION_PREFIX)) {
                val appId = tabId.removePrefix(WEB_APP_SESSION_PREFIX)
                _webAppSessionState.update { current ->
                    if (current.appId != appId) current
                    else current.copy(
                        url = url ?: current.url,
                        title = title ?: current.title,
                        isLoading = isLoading ?: current.isLoading,
                        progress = progress ?: current.progress,
                        canGoBack = canGoBack ?: current.canGoBack,
                        canGoForward = canGoForward ?: current.canGoForward,
                        isSecure = isSecure ?: current.isSecure,
                        loadError = if (resetPageData) null else current.loadError
                    )
                }
            } else {
                _tabs.update { currentTabs ->
                    currentTabs.map { tab ->
                        if (tab.id != tabId) tab
                        else tab.copy(
                            url = url ?: tab.url,
                            title = title ?: tab.title,
                            isLoading = isLoading ?: tab.isLoading,
                            progress = progress ?: tab.progress,
                            canGoBack = canGoBack ?: tab.canGoBack,
                            canGoForward = canGoForward ?: tab.canGoForward,
                            isSecure = isSecure ?: tab.isSecure,
                            isReaderMode = if (resetPageData) false else tab.isReaderMode,
                            blockedCount = if (resetPageData) 0 else tab.blockedCount,
                            consoleLogs = if (resetPageData) emptyList() else tab.consoleLogs,
                            sniffedMedia = if (resetPageData) emptyList() else tab.sniffedMedia,
                            loadError = if (resetPageData) null else tab.loadError,
                            pwaMetadata = if (resetPageData) null else tab.pwaMetadata
                        )
                    }
                }
            }
        },
        onTrackerBlocked = { tabId ->
            repository.incrementBlockedTotal()
            _tabs.update { currentTabs ->
                currentTabs.map { tab ->
                    if (tab.id == tabId) tab.copy(blockedCount = tab.blockedCount + 1) else tab
                }
            }
        },
        onPageCommitted = { tabId, url, title, isPrivate ->
            if (!isPrivate) {
                repository.recordVisit(url, title)
            }
            val now = System.currentTimeMillis()
            _tabs.update { currentTabs ->
                currentTabs.map { tab ->
                    if (tab.id == tabId) tab.copy(lastActiveAt = now) else tab
                }
            }
            persistRegularTabs()
            if (tabId == _activeTabId.value) {
                viewModelScope.launch {
                    delay(350L)
                    if (_activeTabId.value == tabId && !_showTabSwitcher.value) {
                        captureTabThumbnail(tabId)
                    }
                }
            }
        },
        onDownloadStarted = { fileName, url, mimeType, contentLength, status ->
            repository.recordDownload(fileName, url, mimeType, contentLength, status)
            postStatus("Download started: $fileName")
        },
        onFindResult = { tabId, activeMatch, totalMatches ->
            if (tabId == _activeTabId.value) {
                _findState.update {
                    it.copy(activeMatchIndex = activeMatch, totalMatches = totalMatches)
                }
            }
        },
        onConsoleEvent = { tabId, level, message ->
            val entry = ConsoleEntry(
                id = UUID.randomUUID().toString(),
                level = level,
                message = message
            )
            _tabs.update { currentTabs ->
                currentTabs.map { tab ->
                    if (tab.id != tabId) tab
                    else tab.copy(consoleLogs = (tab.consoleLogs + entry).takeLast(200))
                }
            }
        },
        onMediaDetected = { tabId, url, kind ->
            _tabs.update { currentTabs ->
                currentTabs.map { tab ->
                    if (tab.id != tabId) tab
                    else if (tab.sniffedMedia.any { it.url == url }) tab
                    else tab.copy(
                        sniffedMedia = (listOf(SniffedMediaItem(url, kind)) + tab.sniffedMedia).take(50)
                    )
                }
            }
        },
        onExternalSchemePrompt = { extIntent ->
            _pendingExternalIntent.value = extIntent
        },
        onSessionProcessEvent = { msg ->
            postStatus(msg)
        },
        onReaderModeChanged = { tabId, enabled ->
            _tabs.update { list ->
                list.map { if (it.id == tabId) it.copy(isReaderMode = enabled) else it }
            }
        },
        onFullScreenChanged = { tabId, fullScreen, videoWidth, videoHeight ->
            if (fullScreen) {
                dismissSearch()
                _showMenuSheet.value = false
                _showShieldsSheet.value = false
                _showPowerToolsSheet.value = false
                _showTabSwitcher.value = false
                _showUpdatesSheet.value = false
                _showExtensionsActionSheet.value = false
                dismissPendingLoginPrompt()
                extensionController.dismissActivePopup()
                _fullscreenState.update { prev ->
                    FullscreenState(
                        isFullscreen = true,
                        tabId = tabId,
                        videoWidth = if (videoWidth > 0) videoWidth else prev.videoWidth,
                        videoHeight = if (videoHeight > 0) videoHeight else prev.videoHeight
                    )
                }
            } else if (_fullscreenState.value.tabId == tabId || _fullscreenState.value.tabId == null) {
                _fullscreenState.value = FullscreenState()
            }
        },
        onMediaStateChanged = { mediaState ->
            _activeMediaState.value = mediaState
            if (_fullscreenState.value.isFullscreen &&
                _fullscreenState.value.tabId == mediaState.tabId &&
                mediaState.videoWidth > 0 &&
                mediaState.videoHeight > 0
            ) {
                _fullscreenState.update {
                    it.copy(
                        videoWidth = mediaState.videoWidth,
                        videoHeight = mediaState.videoHeight
                    )
                }
            }
            MeruMediaBridge.syncService(getApplication(), mediaState)
        },
        onSitePermissionPrompt = { request ->
            _pendingSitePermission.value?.onDecision?.invoke(false)
            _pendingSitePermission.value = request
        },
        onAndroidPermissionsRequested = { permissions, callback ->
            _pendingAndroidPermissions.value?.onResult?.invoke(false)
            _pendingAndroidPermissions.value = PendingAndroidPermissionRequest(
                permissions = permissions,
                onResult = callback
            )
        },
        onNewWindowRequested = { openerTabId, uri, isPrivate, openInBackground ->
            createTabForNewSession(openerTabId, uri, isPrivate, openInBackground)
        },
        onCloseWindowRequested = { tabId ->
            closeWindowTab(tabId)
        },
        onWebPrompt = { prompt ->
            _pendingWebPrompt.value?.onDismiss?.invoke()
            _pendingWebPrompt.value = prompt
        },
        onLoadError = { tabId, error ->
            if (tabId.startsWith(WEB_APP_SESSION_PREFIX)) {
                val appId = tabId.removePrefix(WEB_APP_SESSION_PREFIX)
                _webAppSessionState.update { current ->
                    if (current.appId != appId) current
                    else current.copy(isLoading = false, progress = 100, loadError = error)
                }
            } else {
                _tabs.update { currentTabs ->
                    currentTabs.map { tab ->
                        if (tab.id != tabId) tab
                        else tab.copy(
                            isLoading = false,
                            progress = 100,
                            loadError = error
                        )
                    }
                }
            }
        },
        forceDarkWebsitesProvider = { repository.preferences.value.forceDarkWebsites },
        openTabsInBackgroundProvider = { repository.preferences.value.openTabsInBackground },
        onLinkContextMenu = { prompt ->
            _pendingLinkContext.value = prompt
        },
        onRuntimeReady = { runtime ->
            extensionController.attachRuntime(runtime)
        },
        onSessionCreated = { tabId, session ->
            extensionController.onSessionCreated(tabId, session)
        },
        onSessionClosed = { tabId, session ->
            extensionController.onSessionClosed(tabId, session)
        },
        onActiveSessionChanged = { tabId, session ->
            extensionController.syncActiveTab(tabId, session)
        },
        onXpiInstallRequested = { url ->
            postStatus("Preparing add-on installation…")
            extensionController.installFromUrl(url)
        },
        passwordManagerSettingsProvider = { repository.preferences.value.passwordManager },
        onFetchLoginsForDomain = { domain ->
            passwordVault.findMatchesForDomain(domain)
        },
        onSaveLoginFromEngine = { origin, formActionOrigin, httpRealm, username, password ->
            passwordVault.addOrUpdateLogin(
                rawOrigin = origin,
                username = username,
                password = password,
                formActionOrigin = formActionOrigin,
                httpRealm = httpRealm
            )
        },
        onLoginUsedFromEngine = { guid ->
            passwordVault.markUsed(guid)
        },
        onLoginPrompt = { prompt ->
            if (prompt.tabId == _activeTabId.value && _currentScreen.value == AppScreen.Browser) {
                _pendingLoginPrompt.value?.onDismiss?.invoke()
                _pendingLoginPrompt.value = prompt
            } else {
                prompt.onDismiss()
            }
        },
        onPwaDetected = { tabId, metadata ->
            if (!tabId.startsWith(WEB_APP_SESSION_PREFIX)) {
                _tabs.update { currentTabs ->
                    currentTabs.map { tab ->
                        if (tab.id == tabId) tab.copy(pwaMetadata = metadata) else tab
                    }
                }
            }
        },
        onSessionEvictedForMemory = { tabId, lastUrl ->
            if (lastUrl.isNotBlank() && !UrlResolver.isBlankUrl(lastUrl) && _tabs.value.any { it.id == tabId && !it.isPrivate }) {
                pendingRestoreUrls[tabId] = lastUrl
            }
        }
    )

    val extensionController: MeruExtensionController = MeruExtensionController(
        scope = viewModelScope,
        runtimeProvider = { geckoManager.getRuntime() },
        activeSessionProvider = { geckoManager.getActiveSessionPair() },
        allSessionsProvider = { geckoManager.getAllSessionsSnapshot() },
        onOpenExtensionTab = { url, isPrivate, active, loadImmediately ->
            openTabForExtension(url, isPrivate, active, loadImmediately)
        },
        onCloseExtensionTab = { tabId ->
            closeTab(tabId, allowUndo = false)
        },
        onSelectExtensionTab = { tabId ->
            switchTab(tabId)
        },
        onStatusMessage = { msg ->
            postStatus(msg)
        }
    )

    val installedExtensions: StateFlow<List<InstalledExtensionInfo>> = extensionController.installedExtensions
    val extensionsLoading: StateFlow<Boolean> = extensionController.isLoading
    val installingExtensionKeys: StateFlow<Set<String>> = extensionController.installingKeys
    val pendingExtensionPrompt: StateFlow<ExtensionPromptRequest?> = extensionController.pendingPrompt
    val activeExtensionPopup: StateFlow<ActiveExtensionPopup?> = extensionController.activePopup

    init {
        MeruMediaBridge.commandHandler = object : MeruMediaCommandHandler {
            override fun onPlay() = mediaPlay()
            override fun onPause() = mediaPause()
            override fun onStop() = mediaStop()
            override fun onSeekTo(positionMs: Long) = mediaSeekTo(positionMs)
            override fun onSeekForward() = mediaSeekForward()
            override fun onSeekBackward() = mediaSeekBackward()
            override fun onNextTrack() = mediaNextTrack()
            override fun onPreviousTrack() = mediaPreviousTrack()
        }
        // Restore active saved tab lazily if present
        pendingRestoreUrls.remove(initialActiveTab.id)?.let { restoreUrl ->
            if (!initialActiveTab.isStartPage) {
                geckoManager.setActiveTab(initialActiveTab.id)
                geckoManager.loadUrl(initialActiveTab.id, false, restoreUrl)
            }
        }
        if (launchAutoClosedCount > 0) {
            persistRegularTabs()
            postStatus(
                "Auto-closed $launchAutoClosedCount inactive tab${if (launchAutoClosedCount == 1) "" else "s"}"
            )
        }
        // Safety: if a previous VPN mode was persisted across process death without an active tunnel,
        // fall back cleanly to Direct so regular browsing never gets stuck offline on launch.
        val savedMode = repository.preferences.value.privacy.proxyHub.mode
        if ((savedMode == ProxyConnectionMode.WIREGUARD || savedMode == ProxyConnectionMode.TOR_OVER_VPN) &&
            !MeruWireGuardManager.state.value.isRunning
        ) {
            repository.updatePrivacy { p ->
                p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.DIRECT))
            }
            geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
        } else if (savedMode == ProxyConnectionMode.TOR) {
            viewModelScope.launch {
                delay(600L)
                checkTorDaemonStatus()
            }
        }

        MeruWireGuardManager.onExternalDisconnect = {
            viewModelScope.launch {
                val activeMode = repository.preferences.value.privacy.proxyHub.mode
                if (activeMode == ProxyConnectionMode.WIREGUARD || activeMode == ProxyConnectionMode.TOR_OVER_VPN) {
                    repository.updatePrivacy { p ->
                        p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.DIRECT))
                    }
                    geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                    _ipCheckResult.value = IpCheckResult()
                    postStatus("VPN disconnected — switched back to Direct")
                }
            }
        }

        // Defer silent background update check until after first frame settles for instant cold start
        viewModelScope.launch {
            delay(3_500L)
            checkForAppUpdates(silent = true)
        }
    }

    fun exitFullscreen() {
        val fs = _fullscreenState.value
        val targetTabId = fs.tabId ?: activeTab().id
        geckoManager.exitFullscreen(targetTabId)
        _fullscreenState.value = FullscreenState()
    }

    fun mediaPlay() {
        geckoManager.mediaPlay(_activeMediaState.value.tabId)
    }

    fun mediaPause() {
        geckoManager.mediaPause(_activeMediaState.value.tabId)
    }

    fun mediaPlayPause() {
        if (_activeMediaState.value.isPlaying) mediaPause() else mediaPlay()
    }

    fun mediaStop() {
        geckoManager.mediaStop(_activeMediaState.value.tabId)
    }

    fun mediaSeekTo(positionMs: Long) {
        geckoManager.mediaSeekTo(positionMs / 1000.0, _activeMediaState.value.tabId)
    }

    fun mediaSeekForward() {
        geckoManager.mediaSeekForward(_activeMediaState.value.tabId)
    }

    fun mediaSeekBackward() {
        geckoManager.mediaSeekBackward(_activeMediaState.value.tabId)
    }

    fun mediaNextTrack() {
        geckoManager.mediaNextTrack(_activeMediaState.value.tabId)
    }

    fun mediaPreviousTrack() {
        geckoManager.mediaPreviousTrack(_activeMediaState.value.tabId)
    }

    fun pauseMediaIfBackgroundDisabled() {
        if (!repository.preferences.value.media.backgroundAudioPlayback) {
            geckoManager.pauseAllPlayingMedia()
            MeruMediaBridge.syncService(getApplication(), ActiveMediaState())
        }
    }

    fun onAppForegrounded() {
        geckoManager.onAppForegrounded()
        when (val screen = _currentScreen.value) {
            AppScreen.Browser -> {
                if (!_showTabSwitcher.value) {
                    activateTabSessionIfNeeded(activeTab())
                }
            }
            is AppScreen.StandaloneWebApp -> {
                geckoManager.setActiveTab(webAppSessionId(screen.appId))
            }
            else -> Unit
        }
    }

    fun onAppBackgrounded(inPictureInPicture: Boolean) {
        if (!inPictureInPicture) {
            pauseMediaIfBackgroundDisabled()
        }
        geckoManager.onAppBackgrounded(inPictureInPicture = inPictureInPicture)
    }

    fun onConfigurationChanged() {
        geckoManager.onConfigurationChanged()
    }

    fun onPictureInPictureModeChanged(inPictureInPicture: Boolean) {
        geckoManager.onConfigurationChanged()
        if (inPictureInPicture) {
            geckoManager.onAppBackgrounded(inPictureInPicture = true)
        } else {
            geckoManager.onAppForegrounded()
        }
    }

    fun setActivePlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 4.0f)
        val targetTabId = _fullscreenState.value.tabId ?: _activeMediaState.value.tabId ?: activeTab().id
        geckoManager.setPlaybackSpeed(targetTabId, clamped)
        val formatted = if (clamped % 1f == 0f) "${clamped.toInt()}×" else "${clamped}×"
        postStatus("Playback speed: $formatted")
    }

    fun seekActiveMediaByDelta(deltaSeconds: Int) {
        if (deltaSeconds == 0) return
        val targetTabId = _fullscreenState.value.tabId ?: _activeMediaState.value.tabId ?: activeTab().id
        geckoManager.seekMediaByDelta(targetTabId, deltaSeconds.toDouble())
    }

    fun downloadGrabbedMedia(url: String, kind: String) {
        if (!UrlResolver.isSafeHttpUrl(url)) {
            postStatus("Only HTTP/HTTPS media streams can be downloaded directly")
            return
        }
        val mediaDir = repository.preferences.value.media.mediaGrabberDirectory
        val inferredExt = when {
            kind.contains("HLS", ignoreCase = true) || url.contains(".m3u8", ignoreCase = true) -> "m3u8"
            kind.contains("DASH", ignoreCase = true) || url.contains(".mpd", ignoreCase = true) -> "mpd"
            kind.contains("MP4", ignoreCase = true) -> "mp4"
            kind.contains("WEBM", ignoreCase = true) -> "webm"
            kind.contains("AUDIO", ignoreCase = true) -> "mp3"
            else -> "mp4"
        }
        val guessedName = runCatching { URLUtil.guessFileName(url, null, null) }
            .getOrNull()
            ?.takeIf { it.isNotBlank() && it != "downloadfile.bin" }
            ?: "meru_media_${System.currentTimeMillis()}.$inferredExt"
        val cleanName = guessedName.replace(Regex("[^A-Za-z0-9._-]"), "_")
        val subPath = if (mediaDir.subFolder.isNotBlank()) "${mediaDir.subFolder}/$cleanName" else cleanName
        val publicDir = when (mediaDir) {
            MediaDownloadDirectory.DOWNLOADS -> Environment.DIRECTORY_DOWNLOADS
            MediaDownloadDirectory.MOVIES -> Environment.DIRECTORY_MOVIES
            MediaDownloadDirectory.MUSIC -> Environment.DIRECTORY_MUSIC
            MediaDownloadDirectory.MERU_MEDIA -> Environment.DIRECTORY_DOWNLOADS
        }
        val mime = when (inferredExt) {
            "m3u8" -> "application/vnd.apple.mpegurl"
            "mpd" -> "application/dash+xml"
            "webm" -> "video/webm"
            "mp3" -> "audio/mpeg"
            else -> "video/mp4"
        }
        runCatching {
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val request = DownloadManager.Request(Uri.parse(url))
                .setTitle(cleanName)
                .setDescription("Meru Media Grabber · ${mediaDir.label}")
                .setMimeType(mime)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(publicDir, subPath)
            dm.enqueue(request)
            repository.recordDownload(
                fileName = cleanName,
                url = url,
                mimeType = mime,
                contentLength = -1L,
                status = "Queued (${mediaDir.label})"
            )
            postStatus("Saving $cleanName to ${mediaDir.label}")
        }.onFailure {
            postStatus("Could not start media download")
        }
    }

    fun setBackgroundAudioPlayback(enabled: Boolean) {
        repository.updateMedia { it.copy(backgroundAudioPlayback = enabled) }
        geckoManager.applyMediaSettings(repository.preferences.value.media)
        postStatus(
            if (enabled) "Background audio playback enabled"
            else "Media will pause when leaving Meru"
        )
    }

    fun setAutoPictureInPicture(enabled: Boolean) {
        repository.updateMedia { it.copy(autoPictureInPicture = enabled) }
        postStatus(
            if (enabled) "Automatic Picture-in-Picture enabled"
            else "Automatic Picture-in-Picture disabled"
        )
    }

    fun setAutoplayPolicy(policy: AutoplayPolicy) {
        repository.updateMedia { it.copy(autoplayPolicy = policy) }
        geckoManager.applyMediaSettings(repository.preferences.value.media)
        if (!activeTab().isStartPage) {
            postSnackbarWithAction(
                message = "Autoplay set to ${policy.label} — reload page to apply",
                actionLabel = "Reload",
                onAction = { refreshActiveTab() }
            )
        } else {
            postStatus("Autoplay policy: ${policy.label}")
        }
    }

    fun setFullscreenBrightnessGesture(enabled: Boolean) {
        repository.updateMedia { it.copy(fullscreenBrightnessGesture = enabled) }
        postStatus(if (enabled) "Left-edge brightness gesture enabled" else "Left-edge brightness gesture disabled")
    }

    fun setFullscreenVolumeGesture(enabled: Boolean) {
        repository.updateMedia { it.copy(fullscreenVolumeGesture = enabled) }
        postStatus(if (enabled) "Right-edge volume gesture enabled" else "Right-edge volume gesture disabled")
    }

    fun setFullscreenSeekGesture(enabled: Boolean) {
        repository.updateMedia { it.copy(fullscreenSeekGesture = enabled) }
        postStatus(if (enabled) "Horizontal seek gesture enabled" else "Horizontal seek gesture disabled")
    }

    fun setDefaultPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        repository.updateMedia { it.copy(defaultPlaybackSpeed = clamped) }
        geckoManager.applyMediaSettings(repository.preferences.value.media)
        if (!activeTab().isStartPage) {
            geckoManager.setPlaybackSpeed(activeTab().id, clamped)
        }
        val formatted = if (clamped % 1f == 0f) "${clamped.toInt()}×" else "${clamped}×"
        postStatus("Default playback speed: $formatted")
    }

    fun setProtectedMediaDrmEnabled(enabled: Boolean) {
        repository.updateMedia { it.copy(protectedMediaDrmEnabled = enabled) }
        geckoManager.applyMediaSettings(repository.preferences.value.media)
        if (!activeTab().isStartPage) {
            postSnackbarWithAction(
                message = if (enabled) {
                    "Protected Media (DRM / EME) enabled — reload to apply"
                } else {
                    "Protected Media (DRM / EME) blocked — reload to apply"
                },
                actionLabel = "Reload",
                onAction = { refreshActiveTab() }
            )
        } else {
            postStatus(
                if (enabled) "Protected Media (DRM / EME) allowed"
                else "Protected Media (DRM / EME) blocked"
            )
        }
    }

    fun setMediaGrabberAutoDetect(enabled: Boolean) {
        repository.updateMedia { it.copy(mediaGrabberAutoDetect = enabled) }
        geckoManager.applyMediaSettings(repository.preferences.value.media)
        postStatus(
            if (enabled) "Auto-detecting media streams on webpages"
            else "Automatic stream detection paused (manual Rescan still works)"
        )
    }

    fun setMediaGrabberDirectory(directory: MediaDownloadDirectory) {
        repository.updateMedia { it.copy(mediaGrabberDirectory = directory) }
        postStatus("Media Grabber folder: ${directory.label}")
    }

    fun resolveSitePermission(allowed: Boolean) {
        val pending = _pendingSitePermission.value ?: return
        _pendingSitePermission.value = null
        pending.onDecision(allowed)
    }

    fun resolveAndroidPermissions(granted: Boolean) {
        val pending = _pendingAndroidPermissions.value ?: return
        _pendingAndroidPermissions.value = null
        pending.onResult(granted)
    }

    fun clearWebPrompt() {
        _pendingWebPrompt.value = null
    }

    fun isActiveTabScrolledToTop(): Boolean {
        val tab = activeTab()
        if (tab.isStartPage) return false
        return geckoManager.isTabScrolledToTop(tab.id)
    }

    fun refreshActiveTab() {
        val tab = activeTab()
        if (tab.isStartPage) return
        val failedUri = tab.loadError?.uri?.takeIf { it.isNotBlank() }
        _tabs.update { currentTabs ->
            currentTabs.map {
                if (it.id == tab.id) it.copy(loadError = null, isLoading = true, progress = 12) else it
            }
        }
        if (failedUri != null && UrlResolver.isSafeHttpUrl(failedUri)) {
            geckoManager.loadUrl(tab.id, tab.isPrivate, failedUri)
        } else {
            geckoManager.reload(tab.id)
        }
    }

    fun dismissLinkContext() {
        _pendingLinkContext.value = null
    }

    fun openUrlInBackgroundTab(url: String, isPrivate: Boolean = false) {
        val cleanUrl = url.trim()
        if (UrlResolver.isBlankUrl(cleanUrl)) return
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            url = cleanUrl,
            title = UrlResolver.titleFromUrl(cleanUrl),
            isPrivate = isPrivate,
            isLoading = true,
            progress = 12,
            isSecure = cleanUrl.startsWith("https://", ignoreCase = true)
        )
        _tabs.update { it + newTab }
        persistRegularTabs()
        geckoManager.loadUrl(newTab.id, newTab.isPrivate, cleanUrl)
        postSnackbarWithAction(
            message = "Opened in background tab",
            actionLabel = "Switch",
            onAction = { switchTab(newTab.id) }
        )
    }

    private fun persistRegularTabs() {
        val records = _tabs.value
            .filter { !it.isPrivate && !it.isStartPage && UrlResolver.isSafeHttpUrl(it.url) }
            .map { tab ->
                SavedTabRecord(
                    id = tab.id,
                    url = tab.url,
                    title = tab.title,
                    lastActiveAt = tab.lastActiveAt,
                    groupId = tab.groupId
                )
            }
        repository.saveOpenTabs(records)
        repository.saveTabGroups(_tabGroups.value)
    }

    private fun pruneEmptyTabGroups(): List<TabGroup> {
        val activeRegularGroupIds = _tabs.value
            .asSequence()
            .filter { !it.isPrivate }
            .mapNotNull { it.groupId }
            .toSet()
        val currentGroups = _tabGroups.value
        val removed = currentGroups.filter { it.id !in activeRegularGroupIds }
        if (removed.isNotEmpty()) {
            _tabGroups.value = currentGroups.filter { it.id in activeRegularGroupIds }
        }
        return removed
    }

    private fun nextDefaultGroupColor(): TabGroupColor {
        val used = _tabGroups.value.map { it.color }.toSet()
        return TabGroupColor.entries.firstOrNull { it !in used }
            ?: TabGroupColor.entries[_tabGroups.value.size % TabGroupColor.entries.size]
    }

    private fun nextDefaultGroupTitle(): String {
        val existingTitles = _tabGroups.value.map { it.title.lowercase() }.toSet()
        var idx = _tabGroups.value.size + 1
        while ("group $idx" in existingTitles) idx++
        return "Group $idx"
    }

    // Tab Groups Management (Strictly scoped to Regular Tabs)
    fun createTabGroup(
        tabIds: List<String>,
        title: String = "",
        color: TabGroupColor? = null
    ): String? {
        val regularIds = _tabs.value
            .filter { !it.isPrivate && it.id in tabIds }
            .map { it.id }
            .toSet()
        if (regularIds.isEmpty()) return null

        val newGroup = TabGroup(
            id = UUID.randomUUID().toString(),
            title = title.trim().ifBlank { nextDefaultGroupTitle() },
            color = color ?: nextDefaultGroupColor()
        )
        _tabGroups.update { it + newGroup }
        _tabs.update { list ->
            list.map { tab ->
                if (tab.id in regularIds) tab.copy(groupId = newGroup.id) else tab
            }
        }
        pruneEmptyTabGroups()
        persistRegularTabs()
        postStatus("Grouped ${regularIds.size} tabs into \"${newGroup.title}\"")
        return newGroup.id
    }

    fun addTabToGroup(tabId: String, groupId: String) {
        val targetGroup = _tabGroups.value.firstOrNull { it.id == groupId } ?: return
        val tab = _tabs.value.firstOrNull { it.id == tabId && !it.isPrivate } ?: return
        if (tab.groupId == groupId) return

        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(groupId = groupId) else it }
        }
        pruneEmptyTabGroups()
        persistRegularTabs()
        postStatus("Added tab to \"${targetGroup.title}\"")
    }

    fun mergeTabsIntoGroup(sourceTabId: String, targetTabId: String) {
        if (sourceTabId == targetTabId) return
        val currentTabs = _tabs.value
        val source = currentTabs.firstOrNull { it.id == sourceTabId && !it.isPrivate } ?: return
        val target = currentTabs.firstOrNull { it.id == targetTabId && !it.isPrivate } ?: return

        when {
            target.groupId != null -> addTabToGroup(source.id, target.groupId)
            source.groupId != null -> addTabToGroup(target.id, source.groupId)
            else -> createTabGroup(listOf(target.id, source.id))
        }
    }

    fun removeTabFromGroup(tabId: String) {
        val tab = _tabs.value.firstOrNull { it.id == tabId } ?: return
        if (tab.groupId == null) return
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(groupId = null) else it }
        }
        pruneEmptyTabGroups()
        persistRegularTabs()
        postStatus("Removed tab from group")
    }

    fun renameAndRecolorGroup(groupId: String, newTitle: String, newColor: TabGroupColor) {
        val cleanTitle = newTitle.trim().ifBlank { "Tab Group" }
        _tabGroups.update { list ->
            list.map { group ->
                if (group.id == groupId) group.copy(title = cleanTitle, color = newColor) else group
            }
        }
        persistRegularTabs()
    }

    fun openNewTabInGroup(groupId: String, initialUrl: String? = null) {
        if (_tabGroups.value.none { it.id == groupId }) {
            openNewTab(isPrivate = false, initialUrl = initialUrl)
            return
        }
        openNewTab(isPrivate = false, initialUrl = initialUrl, groupId = groupId)
    }

    fun ungroupAllTabsInGroup(groupId: String) {
        val group = _tabGroups.value.firstOrNull { it.id == groupId } ?: return
        _tabs.update { list ->
            list.map { if (it.groupId == groupId) it.copy(groupId = null) else it }
        }
        _tabGroups.update { list -> list.filterNot { it.id == groupId } }
        persistRegularTabs()
        postStatus("Ungrouped \"${group.title}\"")
    }

    fun closeTabGroup(groupId: String) {
        val group = _tabGroups.value.firstOrNull { it.id == groupId } ?: return
        val current = _tabs.value
        val toClose = current.filter { !it.isPrivate && it.groupId == groupId }
        if (toClose.isEmpty()) {
            _tabGroups.update { it.filterNot { g -> g.id == groupId } }
            persistRegularTabs()
            return
        }

        lastClosedTabUndo = null
        dismissSearch()
        closeFind()

        val closedIds = toClose.mapTo(mutableSetOf()) { it.id }
        toClose.forEach { tab ->
            geckoManager.closeTabSession(tab.id)
            pendingRestoreUrls.remove(tab.id)
        }
        if (_pendingLoginPrompt.value?.tabId in closedIds) {
            dismissPendingLoginPrompt()
        }
        if (_fullscreenState.value.tabId in closedIds) {
            _fullscreenState.value = FullscreenState()
        }
        _tabThumbnails.update { map -> map.filterKeys { it !in closedIds } }

        val remaining = current.filterNot { it.id in closedIds }
        val remainingRegular = remaining.filter { !it.isPrivate }
        if (remainingRegular.isEmpty()) {
            val freshRegular = BrowserTab(id = UUID.randomUUID().toString(), isPrivate = false)
            _tabs.value = remaining + freshRegular
            if (_activeTabId.value in closedIds) {
                _activeTabId.value = freshRegular.id
                geckoManager.setActiveTab(null)
            }
        } else {
            _tabs.value = remaining
            if (_activeTabId.value in closedIds) {
                val nextTab = remainingRegular.last()
                _activeTabId.value = nextTab.id
                if (!_showTabSwitcher.value) {
                    activateTabSessionIfNeeded(nextTab)
                }
            }
        }
        _tabGroups.update { list -> list.filterNot { it.id == groupId } }
        persistRegularTabs()
        postStatus("Closed group \"${group.title}\" (${toClose.size} ${if (toClose.size == 1) "tab" else "tabs"})")
    }

    private fun createTabForNewSession(
        openerTabId: String,
        uri: String,
        isPrivate: Boolean,
        openInBackground: Boolean
    ): String {
        val initialUri = uri.trim()
        val inheritedGroupId = if (isPrivate) {
            null
        } else {
            _tabs.value.firstOrNull { it.id == openerTabId && !it.isPrivate }?.groupId
        }
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            url = if (UrlResolver.isBlankUrl(initialUri)) "about:blank" else initialUri,
            title = if (UrlResolver.isBlankUrl(initialUri)) {
                if (isPrivate) "Private Window" else "New Window"
            } else {
                UrlResolver.titleFromUrl(initialUri)
            },
            isPrivate = isPrivate,
            groupId = inheritedGroupId,
            isLoading = true,
            progress = 12,
            isSecure = initialUri.startsWith("https://", ignoreCase = true),
            openerTabId = openerTabId
        )
        _tabs.update { it + newTab }
        persistRegularTabs()
        if (openInBackground) {
            postSnackbarWithAction(
                message = "Opened in background tab",
                actionLabel = "Switch",
                onAction = { switchTab(newTab.id) }
            )
            return newTab.id
        }
        captureActiveTabThumbnail()
        dismissSearch()
        _activeTabId.value = newTab.id
        _showTabSwitcher.value = false
        _showMenuSheet.value = false
        _currentScreen.value = AppScreen.Browser
        closeFind()
        return newTab.id
    }

    private fun closeWindowTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val openerId = target.openerTabId
        closeTab(tabId, allowUndo = false)
        if (openerId != null && _tabs.value.any { it.id == openerId }) {
            switchTab(openerId)
        }
    }

    fun activeTab(): BrowserTab {
        val current = _tabs.value
        return current.firstOrNull { it.id == _activeTabId.value }
            ?: current.firstOrNull()
            ?: BrowserTab(id = UUID.randomUUID().toString())
    }

    private fun activateTabSessionIfNeeded(tab: BrowserTab) {
        if (tab.isStartPage) {
            geckoManager.setActiveTab(null)
            return
        }
        val lazyUrl = pendingRestoreUrls.remove(tab.id)
        if (lazyUrl != null && !UrlResolver.isBlankUrl(lazyUrl)) {
            geckoManager.setActiveTab(tab.id)
            geckoManager.loadUrl(tab.id, tab.isPrivate, lazyUrl)
            return
        }
        if (!geckoManager.hasSession(tab.id) && tab.url.isNotBlank() && !UrlResolver.isBlankUrl(tab.url)) {
            geckoManager.setActiveTab(tab.id)
            geckoManager.loadUrl(tab.id, tab.isPrivate, tab.url)
            return
        }
        geckoManager.setActiveTab(tab.id)
    }

    fun getSessionForTab(tab: BrowserTab): GeckoSession {
        return geckoManager.getOrCreateSession(tab.id, tab.isPrivate)
    }

    fun handleIncomingExternalIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == WebAppShortcutHelper.ACTION_LAUNCH_WEB_APP) {
            val appId = intent.getStringExtra(WebAppShortcutHelper.EXTRA_WEB_APP_ID)
            if (!appId.isNullOrBlank()) {
                launchWebApp(appId = appId, returnTo = AppScreen.Browser)
            }
            return
        }
        if (intent.action != Intent.ACTION_VIEW) return
        val safeUrl = UrlResolver.sanitizeIncomingIntentUrl(intent.data) ?: return
        openNewTab(isPrivate = false, initialUrl = safeUrl)
    }

    fun dismissExternalIntentPrompt() {
        _pendingExternalIntent.value = null
    }

    fun postStatus(message: String) {
        _snackbarNotice.value = SnackbarNotice(message = message)
    }

    fun postSnackbarWithAction(message: String, actionLabel: String, onAction: () -> Unit) {
        _snackbarNotice.value = SnackbarNotice(
            message = message,
            actionLabel = actionLabel,
            onAction = onAction
        )
    }

    fun consumeSnackbarNotice() {
        _snackbarNotice.value = null
    }

    fun captureActiveTabThumbnail() {
        val tab = activeTab()
        if (!tab.isStartPage) {
            captureTabThumbnail(tab.id)
        }
    }

    private fun captureTabThumbnail(tabId: String) {
        geckoManager.captureTabThumbnail(tabId) { bitmap ->
            _tabThumbnails.update { current ->
                if (_tabs.value.any { it.id == tabId && !it.isStartPage }) {
                    current + (tabId to bitmap)
                } else {
                    current
                }
            }
        }
    }

    private fun removeTabThumbnail(tabId: String) {
        _tabThumbnails.update { it - tabId }
    }

    fun openScreen(screen: AppScreen) {
        dismissSearch()
        _showMenuSheet.value = false
        _showShieldsSheet.value = false
        _showPowerToolsSheet.value = false
        _showTabSwitcher.value = false
        _showUpdatesSheet.value = false
        _showExtensionsActionSheet.value = false
        extensionController.dismissActivePopup()
        if (screen != AppScreen.Browser) {
            dismissPendingLoginPrompt()
            _pendingLinkContext.value = null
            _pendingWebPrompt.value?.onDismiss?.invoke()
            _pendingWebPrompt.value = null
        }
        if (screen != AppScreen.Settings) {
            _settingsFocusSection.value = SettingsFocusSection.GENERAL
        }
        _currentScreen.value = screen
        if (screen == AppScreen.Extensions) {
            extensionController.ensureAttachedAndRefresh()
        }
        when (screen) {
            AppScreen.Browser -> {
                activateTabSessionIfNeeded(activeTab())
            }
            is AppScreen.StandaloneWebApp -> {
                geckoManager.setActiveTab(webAppSessionId(screen.appId))
            }
            else -> {
                geckoManager.setActiveTab(null)
            }
        }
    }

    // Extensions Manager & Action Popups
    fun setExtensionsActionSheetVisible(visible: Boolean) {
        if (visible) {
            _showMenuSheet.value = false
            _showPowerToolsSheet.value = false
            extensionController.ensureAttachedAndRefresh()
        }
        _showExtensionsActionSheet.value = visible
    }

    fun openExtensionsEntryPoint() {
        _showMenuSheet.value = false
        _showPowerToolsSheet.value = false
        val tab = activeTab()
        val hasEnabledForCurrentMode = installedExtensions.value.any { ext ->
            ext.enabled && (!tab.isPrivate || ext.allowedInPrivateBrowsing)
        }
        if (!tab.isStartPage && hasEnabledForCurrentMode) {
            setExtensionsActionSheetVisible(true)
        } else {
            openScreen(AppScreen.Extensions)
        }
    }

    fun refreshExtensions() = extensionController.ensureAttachedAndRefresh()

    fun installCuratedExtension(item: CuratedExtensionItem) {
        extensionController.installFromUrl(item.downloadUrl, trackingKey = item.slug)
    }

    fun installLocalXpi(uri: Uri, displayName: String?) {
        extensionController.installFromLocalXpiUri(getApplication(), uri, displayName)
    }

    fun setExtensionEnabled(extensionId: String, enabled: Boolean) {
        extensionController.setEnabled(extensionId, enabled)
    }

    fun setExtensionAllowedInPrivate(extensionId: String, allowed: Boolean) {
        extensionController.setAllowedInPrivateBrowsing(extensionId, allowed)
    }

    fun openExtensionOptions(extensionId: String) {
        _showExtensionsActionSheet.value = false
        extensionController.openOptionsPage(extensionId)
    }

    fun updateExtension(extensionId: String) {
        extensionController.updateExtension(extensionId)
    }

    fun uninstallExtension(extensionId: String) {
        extensionController.uninstallExtension(extensionId)
    }

    fun triggerExtensionAction(extensionId: String) {
        _showExtensionsActionSheet.value = false
        extensionController.triggerExtensionAction(extensionId)
    }

    fun dismissExtensionPopup() {
        extensionController.dismissActivePopup()
    }

    fun browseMozillaAddons() {
        openUrlInActiveTab(CuratedExtensionsCatalog.AMO_BROWSE_URL)
    }

    private fun openTabForExtension(
        url: String,
        isPrivate: Boolean,
        active: Boolean,
        loadImmediately: Boolean
    ): Pair<String, GeckoSession> {
        val cleanUrl = url.trim()
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            url = cleanUrl,
            title = if (cleanUrl.isBlank()) {
                if (isPrivate) "Private Tab" else "New Tab"
            } else {
                UrlResolver.titleFromUrl(cleanUrl)
            },
            isPrivate = isPrivate,
            isSecure = cleanUrl.startsWith("https://", ignoreCase = true) ||
                cleanUrl.startsWith("moz-extension://", ignoreCase = true)
        )
        _tabs.update { it + newTab }
        val session = geckoManager.getOrCreateSession(newTab.id, isPrivate)
        if (active) {
            dismissSearch()
            _activeTabId.value = newTab.id
            _showMenuSheet.value = false
            _showPowerToolsSheet.value = false
            _showExtensionsActionSheet.value = false
            _showTabSwitcher.value = false
            _currentScreen.value = AppScreen.Browser
            closeFind()
            geckoManager.setActiveTab(newTab.id)
        }
        if (loadImmediately && cleanUrl.isNotBlank()) {
            geckoManager.loadUrl(newTab.id, isPrivate, cleanUrl)
        }
        persistRegularTabs()
        return newTab.id to session
    }

    fun openSafeVault() {
        _settingsFocusSection.value = SettingsFocusSection.PRIVACY_VAULT
        openScreen(AppScreen.Settings)
    }

    fun consumeSettingsFocusSection() {
        _settingsFocusSection.value = SettingsFocusSection.GENERAL
    }

    fun returnToBrowser() {
        _settingsFocusSection.value = SettingsFocusSection.GENERAL
        _currentScreen.value = AppScreen.Browser
        activateTabSessionIfNeeded(activeTab())
    }

    // Chrome-Style Search Focus & Unified Suggestions
    fun beginSearch(initialQuery: String? = null) {
        val tab = activeTab()
        val seed = initialQuery ?: if (tab.isStartPage) "" else tab.url
        _isSearchFocused.value = true
        _searchQuery.value = seed
        refreshSuggestions(seed)
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
        refreshSuggestions(query)
    }

    fun dismissSearch() {
        liveSuggestJob?.cancel()
        _isSearchFocused.value = false
    }

    fun submitSearch(rawInput: String) {
        val value = rawInput.trim()
        dismissSearch()
        if (value.isNotEmpty()) {
            navigateActiveTab(value)
        }
    }

    private fun refreshSuggestions(rawQuery: String) {
        val prefs = repository.preferences.value
        val tab = activeTab()
        val localSnapshot = SearchSuggestClient.buildSuggestions(
            rawQuery = rawQuery,
            engineId = prefs.searchEngineId,
            pinnedSites = prefs.pinnedSites,
            bookmarks = repository.bookmarks.value,
            history = repository.history.value,
            liveQueries = emptyList()
        )
        _searchSuggestions.value = localSnapshot

        liveSuggestJob?.cancel()
        val trimmed = rawQuery.trim()
        if (tab.isPrivate || trimmed.length < 2 || UrlResolver.looksLikeUrl(trimmed)) return

        liveSuggestJob = viewModelScope.launch {
            delay(220L)
            val live = SearchSuggestClient.fetchLiveSuggestions(
                query = trimmed,
                engineId = prefs.searchEngineId
            )
            if (_isSearchFocused.value && _searchQuery.value.trim() == trimmed) {
                val latestPrefs = repository.preferences.value
                _searchSuggestions.value = SearchSuggestClient.buildSuggestions(
                    rawQuery = trimmed,
                    engineId = latestPrefs.searchEngineId,
                    pinnedSites = latestPrefs.pinnedSites,
                    bookmarks = repository.bookmarks.value,
                    history = repository.history.value,
                    liveQueries = live
                )
            }
        }
    }

    // Sheets
    fun setShieldsSheetVisible(visible: Boolean) {
        _showShieldsSheet.value = visible
    }

    fun setPowerToolsSheetVisible(visible: Boolean) {
        _showPowerToolsSheet.value = visible
        if (visible) {
            val tab = activeTab()
            if (!tab.isStartPage) {
                geckoManager.rescanMedia(tab.id)
            }
        }
    }

    fun setTabSwitcherVisible(visible: Boolean) {
        tabSwitcherExitJob?.cancel()
        if (visible) {
            captureActiveTabThumbnail()
            dismissSearch()
            _showMenuSheet.value = false
            _showShieldsSheet.value = false
            _showPowerToolsSheet.value = false
            _showUpdatesSheet.value = false
            _showExtensionsActionSheet.value = false
            extensionController.dismissActivePopup()
        } else {
            activateTabSessionIfNeeded(activeTab())
        }
        _showTabSwitcher.value = visible
    }

    fun setMenuSheetVisible(visible: Boolean) {
        _showMenuSheet.value = visible
    }

    fun setUpdatesSheetVisible(visible: Boolean) {
        _showMenuSheet.value = false
        _showUpdatesSheet.value = visible
        if (visible) {
            val state = _appUpdateState.value
            val isStale = System.currentTimeMillis() - state.lastCheckedAt > 300_000L
            if (!state.isChecking && (state.lastCheckedAt == 0L || isStale)) {
                checkForAppUpdates(silent = false)
            }
        }
    }

    // App Updates (GitHub Releases)
    fun updateRepoSlugAndCheck(rawSlug: String) {
        val normalized = AppUpdateChecker.normalizeRepoSlug(rawSlug)
        if (!AppUpdateChecker.isValidRepoSlug(normalized)) {
            _appUpdateState.update {
                it.copy(
                    repoSlug = normalized,
                    errorMessage = "Use owner/repo format (e.g. Thefloatin-Cloud/meru-browser-)"
                )
            }
            return
        }
        repository.setUpdateRepoSlug(normalized)
        checkForAppUpdates(silent = false, overrideSlug = normalized)
    }

    fun checkForAppUpdates(silent: Boolean = false, overrideSlug: String? = null) {
        val slug = overrideSlug ?: repository.preferences.value.updateRepoSlug
        updateCheckJob?.cancel()
        updateCheckJob = viewModelScope.launch {
            _appUpdateState.update {
                it.copy(
                    repoSlug = slug,
                    currentVersion = BuildConfig.VERSION_NAME,
                    isChecking = true,
                    errorMessage = null
                )
            }
            val result = AppUpdateChecker.checkLatestRelease(
                repoSlug = slug,
                currentVersion = BuildConfig.VERSION_NAME
            )
            // In silent startup checks, suppress network/404 noise so resting UX stays clean
            val finalState = if (silent && result.errorMessage != null) {
                result.copy(errorMessage = null)
            } else {
                result
            }
            _appUpdateState.value = finalState
        }
    }

    fun downloadUpdateApk() {
        val state = _appUpdateState.value
        val apkUrl = state.apkDownloadUrl
        if (apkUrl.isNullOrBlank() || !UrlResolver.isSafeHttpUrl(apkUrl)) {
            postStatus("No direct APK asset attached to this release")
            return
        }
        val fileName = state.apkFileName?.takeIf { it.isNotBlank() }
            ?: "meru-browser-${state.latestVersion ?: "latest"}.apk"

        runCatching {
            val request = DownloadManager.Request(Uri.parse(apkUrl)).apply {
                setMimeType("application/vnd.android.package-archive")
                setTitle(fileName)
                setDescription("Downloading Meru Browser update")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            }
            val dm = getApplication<Application>().getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
            if (dm != null) {
                dm.enqueue(request)
                repository.recordDownload(
                    fileName = fileName,
                    url = apkUrl,
                    mimeType = "application/vnd.android.package-archive",
                    contentLength = -1L,
                    status = "Downloading"
                )
                postStatus("Downloading $fileName — tap notification to install")
            } else {
                postStatus("Android DownloadManager unavailable")
            }
        }.onFailure { err ->
            postStatus(err.message ?: "Failed to start APK download")
        }
    }

    // Tabs & Navigation
    fun openOrSwitchToPrivateHomeTab() {
        val current = activeTab()
        if (current.isPrivate && current.isStartPage) {
            dismissSearch()
            _showTabSwitcher.value = false
            _showMenuSheet.value = false
            _currentScreen.value = AppScreen.Browser
            return
        }
        val existingBlankPrivate = _tabs.value.firstOrNull { it.isPrivate && it.isStartPage }
        if (existingBlankPrivate != null) {
            switchTab(existingBlankPrivate.id)
        } else {
            openNewTab(isPrivate = true)
        }
    }

    fun openNewTab(isPrivate: Boolean = false, initialUrl: String? = null, groupId: String? = null) {
        val wasTabSwitcherOpen = _showTabSwitcher.value
        if (!wasTabSwitcherOpen) {
            captureActiveTabThumbnail()
        }
        dismissSearch()
        val resolvedGroupId = if (isPrivate) null else groupId?.takeIf { gid ->
            _tabGroups.value.any { it.id == gid }
        }
        val newTab = BrowserTab(
            id = UUID.randomUUID().toString(),
            url = initialUrl.orEmpty(),
            title = if (initialUrl.isNullOrBlank()) {
                if (isPrivate) "Private Tab" else "New Tab"
            } else {
                UrlResolver.titleFromUrl(initialUrl)
            },
            isPrivate = isPrivate,
            groupId = resolvedGroupId,
            isSecure = initialUrl?.startsWith("https://", ignoreCase = true) == true
        )
        _tabs.update { it + newTab }
        _activeTabId.value = newTab.id
        _showMenuSheet.value = false
        _currentScreen.value = AppScreen.Browser
        dismissPendingLoginPrompt()
        closeFind()
        if (!initialUrl.isNullOrBlank()) {
            geckoManager.setActiveTab(newTab.id)
            geckoManager.loadUrl(newTab.id, newTab.isPrivate, initialUrl)
        } else {
            geckoManager.setActiveTab(null)
        }
        persistRegularTabs()
        tabSwitcherExitJob?.cancel()
        if (wasTabSwitcherOpen) {
            tabSwitcherExitJob = viewModelScope.launch {
                delay(36L)
                _showTabSwitcher.value = false
            }
        } else {
            _showTabSwitcher.value = false
        }
    }

    fun switchTab(tabId: String) {
        val target = _tabs.value.firstOrNull { it.id == tabId } ?: return
        val wasTabSwitcherOpen = _showTabSwitcher.value
        val isChangingTab = _activeTabId.value != tabId
        if (!wasTabSwitcherOpen) {
            captureActiveTabThumbnail()
        }
        dismissSearch()
        dismissPendingLoginPrompt()
        closeFind()
        val now = System.currentTimeMillis()
        _tabs.update { list ->
            list.map { if (it.id == tabId) it.copy(lastActiveAt = now) else it }
        }
        _activeTabId.value = tabId
        _currentScreen.value = AppScreen.Browser
        activateTabSessionIfNeeded(target)
        persistRegularTabs()
        tabSwitcherExitJob?.cancel()
        if (wasTabSwitcherOpen) {
            // Give the tapped card's tactile scale-up and the underlying GeckoView surface
            // a brief settle beat before the opaque Tab Switcher scales out cleanly at 120 fps.
            tabSwitcherExitJob = viewModelScope.launch {
                delay(if (isChangingTab) 52L else 24L)
                _showTabSwitcher.value = false
            }
        } else {
            _showTabSwitcher.value = false
        }
    }

    fun closeTab(tabId: String, allowUndo: Boolean = true) {
        val current = _tabs.value
        val index = current.indexOfFirst { it.id == tabId }
        if (index < 0) return

        val closing = current[index]
        val wasActive = _activeTabId.value == tabId
        val savedThumbnail = _tabThumbnails.value[tabId]

        dismissSearch()
        if (_pendingLoginPrompt.value?.tabId == tabId) {
            dismissPendingLoginPrompt()
        }
        if (_fullscreenState.value.tabId == tabId) {
            _fullscreenState.value = FullscreenState()
        }
        geckoManager.closeTabSession(tabId)
        removeTabThumbnail(tabId)

        val remaining = current.filterNot { it.id == tabId }
        val sameModeRemaining = remaining.filter { it.isPrivate == closing.isPrivate }
        var autoReplacementId: String? = null

        if (closing.isPrivate) {
            // Never auto-spawn a private tab when the last private tab closes — show empty Private state
            if (sameModeRemaining.isEmpty()) {
                // Full Private Mode teardown when last private tab closes
                _pendingSitePermission.value?.onDecision?.invoke(false)
                _pendingSitePermission.value = null
                _pendingWebPrompt.value?.onDismiss?.invoke()
                _pendingWebPrompt.value = null
                _pendingLinkContext.value = null
                _pendingExternalIntent.value = null
                extensionController.dismissActivePopup()
            }
            if (remaining.isEmpty()) {
                val freshRegular = BrowserTab(id = UUID.randomUUID().toString(), isPrivate = false)
                autoReplacementId = freshRegular.id
                _tabs.value = listOf(freshRegular)
                _activeTabId.value = freshRegular.id
                geckoManager.setActiveTab(null)
            } else {
                _tabs.value = remaining
                if (wasActive) {
                    val nextTab = sameModeRemaining.lastOrNull() ?: remaining.first()
                    _activeTabId.value = nextTab.id
                    if (!_showTabSwitcher.value) {
                        activateTabSessionIfNeeded(nextTab)
                    }
                }
            }
        } else {
            // Regular tab closed: keep at least one Regular tab available
            if (sameModeRemaining.isEmpty()) {
                val freshRegular = BrowserTab(id = UUID.randomUUID().toString(), isPrivate = false)
                autoReplacementId = freshRegular.id
                _tabs.value = remaining + freshRegular
                if (wasActive) {
                    _activeTabId.value = freshRegular.id
                    geckoManager.setActiveTab(null)
                }
            } else {
                _tabs.value = remaining
                if (wasActive) {
                    val sameModeIndex = current
                        .take(index)
                        .count { !it.isPrivate }
                        .coerceAtMost(sameModeRemaining.lastIndex)
                    val nextTab = sameModeRemaining[sameModeIndex]
                    _activeTabId.value = nextTab.id
                    if (!_showTabSwitcher.value) {
                        activateTabSessionIfNeeded(nextTab)
                    }
                }
            }
        }
        closeFind()
        pendingRestoreUrls.remove(tabId)
        val prunedGroup = pruneEmptyTabGroups().firstOrNull { it.id == closing.groupId }
        persistRegularTabs()

        // Never retain private tab URLs/thumbnails in Undo memory after closing
        if (allowUndo && !closing.isPrivate) {
            lastClosedTabUndo = ClosedTabUndoRecord(
                tab = closing.copy(isLoading = false, progress = 0),
                originalIndex = index,
                wasActive = wasActive,
                autoReplacementId = autoReplacementId,
                thumbnail = savedThumbnail,
                prunedGroup = prunedGroup
            )
            val label = closing.title.ifBlank { "Tab" }
            postSnackbarWithAction(
                message = "Closed \"$label\"",
                actionLabel = "Undo",
                onAction = { undoCloseTab() }
            )
        } else {
            lastClosedTabUndo = null
        }
    }

    fun undoCloseTab() {
        val record = lastClosedTabUndo ?: return
        lastClosedTabUndo = null

        record.prunedGroup?.let { restoredGroup ->
            if (_tabGroups.value.none { it.id == restoredGroup.id }) {
                _tabGroups.update { it + restoredGroup }
            }
        }

        val current = _tabs.value.toMutableList()
        // If closing the last regular tab created a blank fallback tab, replace it cleanly
        record.autoReplacementId?.let { autoId ->
            val autoTab = current.firstOrNull { it.id == autoId }
            if (autoTab != null && autoTab.isStartPage && current.size > 0) {
                current.remove(autoTab)
            }
        }

        val insertAt = record.originalIndex.coerceIn(0, current.size)
        current.add(insertAt, record.tab)
        _tabs.value = current

        record.thumbnail?.let { bmp ->
            if (!bmp.isRecycled) {
                _tabThumbnails.update { it + (record.tab.id to bmp) }
            }
        }

        if (record.wasActive || _tabs.value.size == 1) {
            _activeTabId.value = record.tab.id
        }

        if (!record.tab.isStartPage) {
            geckoManager.loadUrl(record.tab.id, record.tab.isPrivate, record.tab.url)
            if (!_showTabSwitcher.value && _activeTabId.value == record.tab.id) {
                geckoManager.setActiveTab(record.tab.id)
            }
        }
        persistRegularTabs()
    }

    fun closeAllTabsInMode(isPrivate: Boolean) {
        lastClosedTabUndo = null
        dismissSearch()
        closeFind()

        val current = _tabs.value
        val toClose = current.filter { it.isPrivate == isPrivate }
        if (toClose.isEmpty()) return

        toClose.forEach { tab ->
            geckoManager.closeTabSession(tab.id)
            pendingRestoreUrls.remove(tab.id)
        }
        val closedIds = toClose.mapTo(mutableSetOf()) { it.id }
        if (_pendingLoginPrompt.value?.tabId in closedIds) {
            dismissPendingLoginPrompt()
        }
        if (_fullscreenState.value.tabId in closedIds) {
            _fullscreenState.value = FullscreenState()
        }
        _tabThumbnails.update { map -> map.filterKeys { it !in closedIds } }

        val remaining = current.filterNot { it.isPrivate == isPrivate }
        if (isPrivate) {
            // Instant wipe of all private tabs, prompts, and popups — leave private count at 0
            _pendingSitePermission.value?.onDecision?.invoke(false)
            _pendingSitePermission.value = null
            _pendingWebPrompt.value?.onDismiss?.invoke()
            _pendingWebPrompt.value = null
            _pendingLinkContext.value = null
            _pendingExternalIntent.value = null
            extensionController.dismissActivePopup()
            if (remaining.isEmpty()) {
                val freshRegular = BrowserTab(id = UUID.randomUUID().toString(), isPrivate = false)
                _tabs.value = listOf(freshRegular)
                _activeTabId.value = freshRegular.id
                geckoManager.setActiveTab(null)
            } else {
                _tabs.value = remaining
                val nextTab = if (_activeTabId.value in closedIds) {
                    remaining.first().also { _activeTabId.value = it.id }
                } else {
                    remaining.firstOrNull { it.id == _activeTabId.value } ?: remaining.first()
                }
                if (!_showTabSwitcher.value) {
                    activateTabSessionIfNeeded(nextTab)
                }
            }
            postStatus("All private tabs cleared")
        } else {
            // Reset regular tabs to a single fresh Home tab while preserving any open private tabs
            val freshRegular = BrowserTab(id = UUID.randomUUID().toString(), isPrivate = false)
            _tabs.value = remaining + freshRegular
            _tabGroups.value = emptyList()
            if (_activeTabId.value in closedIds) {
                _activeTabId.value = freshRegular.id
                geckoManager.setActiveTab(null)
            }
            postStatus("All regular tabs closed")
        }
        persistRegularTabs()
    }

    fun navigateActiveTab(rawInput: String) {
        val url = UrlResolver.toNavigationUrl(rawInput, preferences.value.searchEngineId) ?: return
        openUrlInActiveTab(url)
    }

    fun openUrlInActiveTab(url: String) {
        if (UrlResolver.isBlankUrl(url)) return
        dismissSearch()
        val tab = activeTab()
        _tabs.update { currentTabs ->
            currentTabs.map {
                if (it.id == tab.id) it.copy(
                    url = url,
                    title = UrlResolver.titleFromUrl(url),
                    isLoading = true,
                    progress = 10,
                    isSecure = url.startsWith("https://", ignoreCase = true),
                    blockedCount = 0,
                    consoleLogs = emptyList(),
                    sniffedMedia = emptyList(),
                    loadError = null,
                    lastActiveAt = System.currentTimeMillis()
                ) else it
            }
        }
        pendingRestoreUrls.remove(tab.id)
        _currentScreen.value = AppScreen.Browser
        closeFind()
        geckoManager.setActiveTab(tab.id)
        geckoManager.loadUrl(tab.id, tab.isPrivate, url)
        persistRegularTabs()
    }

    fun navigateToStartPage() {
        dismissSearch()
        val tab = activeTab()
        if (_fullscreenState.value.tabId == tab.id) {
            _fullscreenState.value = FullscreenState()
        }
        geckoManager.setActiveTab(null)
        geckoManager.closeTabSession(tab.id)
        pendingRestoreUrls.remove(tab.id)
        removeTabThumbnail(tab.id)
        _tabs.update { currentTabs ->
            currentTabs.map {
                if (it.id == tab.id) it.copy(
                    url = "",
                    title = if (tab.isPrivate) "Private Tab" else "New Tab",
                    isLoading = false,
                    progress = 0,
                    canGoBack = false,
                    canGoForward = false,
                    isSecure = false,
                    blockedCount = 0,
                    consoleLogs = emptyList(),
                    sniffedMedia = emptyList(),
                    openerTabId = null,
                    loadError = null,
                    lastActiveAt = System.currentTimeMillis()
                ) else it
            }
        }
        closeFind()
        persistRegularTabs()
    }

    fun goBack(): Boolean {
        if (_isSearchFocused.value) {
            dismissSearch()
            return true
        }
        val tab = activeTab()
        if (tab.isStartPage) return false
        return if (tab.canGoBack) {
            geckoManager.goBack(tab.id)
            true
        } else {
            navigateToStartPage()
            true
        }
    }

    fun goForward() {
        val tab = activeTab()
        if (!tab.isStartPage && tab.canGoForward) {
            geckoManager.goForward(tab.id)
        }
    }

    fun reloadOrStop() {
        val tab = activeTab()
        if (tab.isStartPage) return
        if (tab.isLoading) {
            geckoManager.stop(tab.id)
        } else {
            refreshActiveTab()
        }
    }

    fun toggleBookmarkForActiveTab() {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to bookmark it")
            return
        }
        val added = repository.toggleBookmark(tab.url, tab.title)
        postStatus(if (added) "Bookmark saved" else "Bookmark removed")
    }

    fun pinActiveTabToHome() {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to pin it to Home")
            return
        }
        val added = repository.pinUrlIfAbsent(tab.title, tab.url)
        postStatus(if (added) "Pinned to Home screen" else "Already pinned on Home")
    }

    fun savePinnedSite(id: String?, title: String, url: String): Boolean {
        val ok = repository.addOrUpdatePinnedSite(id, title, url)
        if (ok) {
            postStatus(if (id == null) "Pinned site added" else "Pinned site updated")
        } else {
            postStatus("Enter a valid website address")
        }
        return ok
    }

    fun removePinnedSite(id: String) {
        repository.removePinnedSite(id)
        postStatus("Site unpinned")
    }

    // Layout, Appearance & Privacy Settings
    fun setAppearance(mode: AppearanceMode) = repository.setAppearance(mode)
    fun setAccentPalette(palette: MeruAccentPalette) = repository.setAccentPalette(palette)
    fun setToolbarLayout(layout: ToolbarLayout) = repository.setToolbarLayout(layout)
    fun setShowBackButton(show: Boolean) = repository.setShowBackButton(show)
    fun setHomeAmbientGradientEnabled(enabled: Boolean) = repository.setHomeAmbientGradientEnabled(enabled)
    fun setForceDarkWebsites(enabled: Boolean) {
        repository.setForceDarkWebsites(enabled)
        geckoManager.applyForceDarkWebsites(enabled)
        postStatus(if (enabled) "Force Dark Mode enabled for websites" else "Force Dark Mode disabled")
    }
    fun setAppIconStyle(style: MeruAppIconStyle) {
        val applied = SystemSettingsHelper.applyAppIconStyle(getApplication(), style)
        repository.setAppIconStyle(style)
        if (applied) {
            postStatus("App icon updated to ${style.label}")
        } else {
            postStatus("Could not update launcher icon on this device")
        }
    }
    fun setOpenTabsInBackground(enabled: Boolean) = repository.setOpenTabsInBackground(enabled)
    fun setAutoCloseTabs(option: AutoCloseTabsOption) = repository.setAutoCloseTabs(option)
    fun setConfirmBeforeExit(enabled: Boolean) = repository.setConfirmBeforeExit(enabled)
    fun setAppLanguageTag(tag: String) {
        repository.setAppLanguageTag(tag)
        SystemSettingsHelper.applyAppLanguage(getApplication(), tag)
        postStatus("App language set to ${SystemSettingsHelper.languageLabelForTag(tag)}")
    }
    fun setSearchEngine(engineId: String) = repository.setSearchEngine(engineId)
    fun dismissEngineBanner() = repository.dismissEngineBanner()

    fun isSiteShieldsUp(url: String, privacy: PrivacySettings): Boolean {
        return cosmeticRulesEngine.isSiteShieldsUp(UrlResolver.hostFromUrl(url), privacy)
    }

    fun isChromeUaSpoofed(url: String, privacy: PrivacySettings): Boolean {
        return cosmeticRulesEngine.shouldSpoofChromeUa(UrlResolver.hostFromUrl(url), privacy)
    }

    fun setSiteShieldsForActiveHost(shieldsUp: Boolean) {
        val tab = activeTab()
        val host = UrlResolver.hostFromUrl(tab.url)
        if (host.isEmpty()) return
        repository.updateSiteOverride(host = host, shieldsUp = shieldsUp)
        geckoManager.syncSessionOverrides(tab.id)
        if (!tab.isStartPage) geckoManager.reload(tab.id)
    }

    fun setChromeUaSpoofForActiveHost(spoof: Boolean) {
        val tab = activeTab()
        val host = UrlResolver.hostFromUrl(tab.url)
        if (host.isEmpty()) return
        repository.updateSiteOverride(host = host, spoofChromeUa = spoof)
        geckoManager.syncSessionOverrides(tab.id)
        if (!tab.isStartPage) {
            geckoManager.reload(tab.id)
            postStatus(if (spoof) "Chrome UA enabled for $host" else "Gecko UA restored for $host")
        }
    }

    fun removeSiteOverride(host: String) {
        repository.removeSiteOverride(host)
        geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
    }

    fun setEtpEnabled(enabled: Boolean) {
        repository.updatePrivacy { it.copy(etpEnabled = enabled) }
        geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
        val tab = activeTab()
        if (!tab.isStartPage) geckoManager.reload(tab.id)
    }

    fun setStrictBlocking(strict: Boolean) {
        repository.updatePrivacy { it.copy(strictBlocking = strict) }
        geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
        val tab = activeTab()
        if (!tab.isStartPage) geckoManager.reload(tab.id)
    }

    fun setHttpsOnly(enabled: Boolean) {
        repository.updatePrivacy { it.copy(httpsOnly = enabled) }
        geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
    }

    fun setBlockAiSummaries(enabled: Boolean) {
        repository.updatePrivacy { it.copy(blockAiSummaries = enabled) }
        val tab = activeTab()
        geckoManager.pushCosmeticsToTab(tab.id)
    }

    private fun applyPrivacyEngineAndNotify(statusMessage: String, suggestReload: Boolean = true) {
        geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
        val tab = activeTab()
        if (suggestReload && !tab.isStartPage) {
            postSnackbarWithAction(
                message = statusMessage,
                actionLabel = "Reload",
                onAction = {
                    returnToBrowser()
                    refreshActiveTab()
                }
            )
        } else {
            postStatus(statusMessage)
        }
    }

    fun setFingerprintProtectionEnabled(enabled: Boolean) {
        repository.updatePrivacy { current ->
            if (enabled && !current.disableWebGl && !current.canvasProtection && !current.timingApiProtection && !current.hideTimezone) {
                current.copy(
                    fingerprintProtectionEnabled = true,
                    disableWebGl = true,
                    canvasProtection = true,
                    timingApiProtection = true,
                    hideTimezone = true
                )
            } else {
                current.copy(fingerprintProtectionEnabled = enabled)
            }
        }
        applyPrivacyEngineAndNotify(
            if (enabled) "Fingerprint protection enabled" else "Fingerprint protection disabled"
        )
    }

    fun setDisableWebGl(enabled: Boolean) {
        repository.updatePrivacy { it.copy(disableWebGl = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "WebGL disabled for webpages" else "WebGL re-enabled"
        )
    }

    fun setCanvasProtection(enabled: Boolean) {
        repository.updatePrivacy { it.copy(canvasProtection = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "Canvas readback protection enabled" else "Canvas protection disabled"
        )
    }

    fun setTimingApiProtection(enabled: Boolean) {
        repository.updatePrivacy { it.copy(timingApiProtection = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "Timing API precision reduced" else "Timing API protection disabled"
        )
    }

    fun setHideTimezone(enabled: Boolean) {
        repository.updatePrivacy { it.copy(hideTimezone = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "Browser timezone spoofed to UTC" else "System timezone restored"
        )
    }

    fun setRandomizeUserAgent(enabled: Boolean) {
        repository.updatePrivacy { current ->
            val updated = current.copy(randomizeUserAgent = enabled)
            if (enabled) UserAgentPool.ensureDailyRotation(updated) else updated
        }
        val activeProfile = UserAgentPool.activeProfile(repository.preferences.value.privacy)
        applyPrivacyEngineAndNotify(
            if (enabled) "Daily UA active: ${activeProfile.label}" else "Default Gecko User-Agent restored"
        )
    }

    fun rotateUserAgentNow() {
        repository.updatePrivacy { current ->
            UserAgentPool.rotateNow(current.copy(randomizeUserAgent = true))
        }
        val activeProfile = UserAgentPool.activeProfile(repository.preferences.value.privacy)
        applyPrivacyEngineAndNotify("Rotated UA to ${activeProfile.label}")
    }

    fun setBlockQuic(enabled: Boolean) {
        repository.updatePrivacy { it.copy(blockQuic = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "QUIC / HTTP3 blocked — using TCP/TLS" else "QUIC / HTTP3 re-enabled"
        )
    }

    fun setDisableWebRtc(enabled: Boolean) {
        repository.updatePrivacy { it.copy(disableWebRtc = enabled) }
        applyPrivacyEngineAndNotify(
            if (enabled) "WebRTC disabled to prevent IP leaks" else "WebRTC re-enabled"
        )
    }

    fun setDohEnabled(enabled: Boolean) {
        repository.updatePrivacy { it.copy(dohEnabled = enabled) }
        val updated = repository.preferences.value.privacy
        val effectiveUrl = GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(updated)
        val message = when {
            !enabled -> "Encrypted DNS disabled — using System DNS"
            updated.dohProvider == DohProviderPreset.CUSTOM && effectiveUrl.isBlank() ->
                "Enter a valid Custom HTTPS DoH URL to activate"
            else -> "Encrypted DNS active (${updated.dohProvider.label} · ${updated.dohProtectionMode.label})"
        }
        applyPrivacyEngineAndNotify(message, suggestReload = enabled && effectiveUrl.isNotBlank())
    }

    fun setDohProvider(provider: DohProviderPreset) {
        repository.updatePrivacy { it.copy(dohProvider = provider) }
        val updated = repository.preferences.value.privacy
        val effectiveUrl = GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(updated)
        if (provider == DohProviderPreset.CUSTOM && effectiveUrl.isBlank()) {
            geckoManager.applyRuntimePrivacySettings(updated)
            return
        }
        applyPrivacyEngineAndNotify(
            statusMessage = "DoH resolver set to ${provider.label}",
            suggestReload = updated.dohEnabled
        )
    }

    fun setDohCustomUrl(rawUrl: String): Boolean {
        val trimmed = rawUrl.trim()
        if (!GeckoPrivacyConfigWriter.isValidDohUrl(trimmed)) {
            return false
        }
        repository.updatePrivacy {
            it.copy(
                dohProvider = DohProviderPreset.CUSTOM,
                dohCustomUrl = trimmed,
                dohEnabled = true
            )
        }
        applyPrivacyEngineAndNotify("Custom DoH resolver saved", suggestReload = true)
        return true
    }

    fun setDohProtectionMode(mode: DohProtectionMode) {
        repository.updatePrivacy { it.copy(dohProtectionMode = mode) }
        val updated = repository.preferences.value.privacy
        applyPrivacyEngineAndNotify(
            statusMessage = "DoH protection set to ${mode.label}",
            suggestReload = updated.dohEnabled
        )
    }

    // ── Proxy Hub Connections Manager ───────────────────────────────────────────

    fun selectProxyConnectionMode(mode: ProxyConnectionMode) {
        val app = getApplication<Application>()
        proxyModeSwitchJob?.cancel()
        _ipCheckResult.value = IpCheckResult()

        when (mode) {
            ProxyConnectionMode.DIRECT -> {
                proxyModeSwitchJob = viewModelScope.launch {
                    runCatching { MeruWireGuardManager.disconnect(app) }
                    repository.updatePrivacy { p ->
                        p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.DIRECT))
                    }
                    applyPrivacyEngineAndNotify(
                        statusMessage = "Direct connection active — proxy & VPN cleared",
                        suggestReload = true
                    )
                }
            }

            ProxyConnectionMode.CUSTOM_PROXY -> {
                proxyModeSwitchJob = viewModelScope.launch {
                    runCatching { MeruWireGuardManager.disconnect(app) }
                    repository.updatePrivacy { p ->
                        p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.CUSTOM_PROXY))
                    }
                    val updated = repository.preferences.value.privacy
                    if (updated.proxyHub.customProxy.isValid) {
                        val cp = updated.proxyHub.customProxy
                        applyPrivacyEngineAndNotify(
                            statusMessage = "Custom ${cp.scheme.label} proxy active (${cp.host}:${cp.port})",
                            suggestReload = true
                        )
                    } else {
                        geckoManager.applyRuntimePrivacySettings(updated)
                        postStatus("Enter a proxy host and port below to activate")
                    }
                }
            }

            ProxyConnectionMode.TOR -> {
                proxyModeSwitchJob = viewModelScope.launch {
                    runCatching { MeruWireGuardManager.disconnect(app) }
                    repository.updatePrivacy { p ->
                        p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.TOR))
                    }
                    val updated = repository.preferences.value.privacy
                    val tor = updated.proxyHub.torBridge
                    applyPrivacyEngineAndNotify(
                        statusMessage = "Tor SOCKS5 routing active (${tor.host}:${tor.port})",
                        suggestReload = true
                    )
                    checkTorDaemonStatus()
                }
            }

            ProxyConnectionMode.WIREGUARD -> {
                repository.updatePrivacy { p ->
                    p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.WIREGUARD))
                }
                geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                val profile = repository.preferences.value.privacy.proxyHub.wireGuardProfile
                if (MeruWireGuardManager.state.value.isRunning) {
                    runCatching { MeruWireGuardManager.updateChainedWithTor(app, chainedWithTor = false) }
                    postStatus("WireGuard VPN active (${profile.name.ifBlank { profile.endpoint }})")
                } else if (profile.isConfigured) {
                    requestConnectWireGuard(chainedWithTor = false)
                } else {
                    postStatus("Import or paste a WireGuard .conf profile to connect")
                }
            }

            ProxyConnectionMode.TOR_OVER_VPN -> {
                repository.updatePrivacy { p ->
                    p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.TOR_OVER_VPN))
                }
                geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                checkTorDaemonStatus()
                val profile = repository.preferences.value.privacy.proxyHub.wireGuardProfile
                if (MeruWireGuardManager.state.value.isRunning) {
                    runCatching { MeruWireGuardManager.updateChainedWithTor(app, chainedWithTor = true) }
                    applyPrivacyEngineAndNotify(
                        statusMessage = "Tor over VPN active (WireGuard → Tor SOCKS5)",
                        suggestReload = true
                    )
                } else if (profile.isConfigured) {
                    requestConnectWireGuard(chainedWithTor = true)
                } else {
                    postStatus("Import a WireGuard .conf profile and start Orbot for Tor over VPN")
                }
            }
        }
    }

    fun saveCustomProxyConfig(config: CustomProxyConfig, activate: Boolean = true): Boolean {
        val cleaned = config.copy(
            host = config.host.trim(),
            username = config.username.trim()
        )
        if (!cleaned.isValid) {
            postStatus("Enter a valid proxy host and port (1–65535)")
            return false
        }
        viewModelScope.launch {
            if (activate) {
                MeruWireGuardManager.disconnect(getApplication())
            }
            repository.updatePrivacy { p ->
                val nextMode = if (activate) ProxyConnectionMode.CUSTOM_PROXY else p.proxyHub.mode
                p.copy(proxyHub = p.proxyHub.copy(mode = nextMode, customProxy = cleaned))
            }
            _ipCheckResult.value = IpCheckResult()
            applyPrivacyEngineAndNotify(
                statusMessage = "Custom ${cleaned.scheme.label} proxy saved (${cleaned.host}:${cleaned.port})",
                suggestReload = repository.preferences.value.privacy.proxyHub.mode == ProxyConnectionMode.CUSTOM_PROXY
            )
        }
        return true
    }

    fun saveTorBridgeConfig(host: String, port: Int, activate: Boolean = false): Boolean {
        val cleaned = TorBridgeConfig(host = host.trim().ifBlank { "127.0.0.1" }, port = port)
        if (!cleaned.isValid) {
            postStatus("Enter a valid Tor SOCKS5 host and port (1–65535)")
            return false
        }
        repository.updatePrivacy { p ->
            val nextMode = if (activate) ProxyConnectionMode.TOR else p.proxyHub.mode
            p.copy(proxyHub = p.proxyHub.copy(mode = nextMode, torBridge = cleaned))
        }
        val activeMode = repository.preferences.value.privacy.proxyHub.mode
        val torModeActive = activeMode == ProxyConnectionMode.TOR || activeMode == ProxyConnectionMode.TOR_OVER_VPN
        if (torModeActive) {
            applyPrivacyEngineAndNotify(
                statusMessage = "Tor bridge updated (${cleaned.host}:${cleaned.port})",
                suggestReload = true
            )
        } else {
            geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
        }
        checkTorDaemonStatus()
        return true
    }

    fun checkTorDaemonStatus() {
        val tor = repository.preferences.value.privacy.proxyHub.torBridge
        torProbeJob?.cancel()
        _torDaemonStatus.update {
            it.copy(
                isChecking = true,
                checkedHost = tor.host,
                checkedPort = tor.port
            )
        }
        torProbeJob = viewModelScope.launch {
            val status = TorBridgeChecker.probe(getApplication(), tor.host, tor.port)
            _torDaemonStatus.value = status
        }
    }

    fun importWireGuardConfigText(rawText: String, profileName: String = ""): String? {
        return when (val result = WireGuardConfigParser.parse(rawText, profileName)) {
            is WireGuardConfigParser.ParseResult.Error -> result.message
            is WireGuardConfigParser.ParseResult.Success -> {
                repository.updatePrivacy { p ->
                    p.copy(proxyHub = p.proxyHub.copy(wireGuardProfile = result.profile))
                }
                postStatus("WireGuard profile saved: ${result.profile.name}")
                null
            }
        }
    }

    fun importWireGuardConfigFromUri(uri: Uri, displayName: String = "", onResult: (String?) -> Unit) {
        viewModelScope.launch {
            val readResult = withContext(Dispatchers.IO) {
                runCatching {
                    val stream = getApplication<Application>().contentResolver.openInputStream(uri)
                        ?: error("Could not read selected .conf file")
                    stream.bufferedReader().use { it.readText() }
                }
            }
            readResult.onSuccess { text ->
                val error = importWireGuardConfigText(text, displayName)
                onResult(error)
            }.onFailure { err ->
                onResult(err.message ?: "Failed to read .conf file")
            }
        }
    }

    fun clearWireGuardProfile() {
        viewModelScope.launch {
            MeruWireGuardManager.disconnect(getApplication())
            repository.updatePrivacy { p ->
                val mode = p.proxyHub.mode
                val nextMode = if (mode == ProxyConnectionMode.WIREGUARD || mode == ProxyConnectionMode.TOR_OVER_VPN) {
                    ProxyConnectionMode.DIRECT
                } else {
                    mode
                }
                p.copy(
                    proxyHub = p.proxyHub.copy(
                        mode = nextMode,
                        wireGuardProfile = WireGuardProfile()
                    )
                )
            }
            geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
            _ipCheckResult.value = IpCheckResult()
            postStatus("WireGuard profile removed")
        }
    }

    fun requestConnectWireGuard(chainedWithTor: Boolean) {
        val app = getApplication<Application>()
        val profile = repository.preferences.value.privacy.proxyHub.wireGuardProfile
        if (!profile.isConfigured) {
            postStatus("Import or paste a valid WireGuard .conf profile first")
            return
        }
        val targetMode = if (chainedWithTor) ProxyConnectionMode.TOR_OVER_VPN else ProxyConnectionMode.WIREGUARD
        val consentIntent = MeruWireGuardManager.prepareVpnIntent(app)
        if (consentIntent != null) {
            _pendingVpnConsentMode.value = targetMode
            return
        }
        connectWireGuardInternal(chainedWithTor)
    }

    fun onVpnPermissionResult(granted: Boolean) {
        val targetMode = _pendingVpnConsentMode.value ?: return
        _pendingVpnConsentMode.value = null
        if (!granted) {
            repository.updatePrivacy { p ->
                p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.DIRECT))
            }
            geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
            postStatus("VPN permission denied — staying on Direct connection")
            return
        }
        connectWireGuardInternal(chainedWithTor = targetMode == ProxyConnectionMode.TOR_OVER_VPN)
    }

    private fun connectWireGuardInternal(chainedWithTor: Boolean) {
        val app = getApplication<Application>()
        val profile = repository.preferences.value.privacy.proxyHub.wireGuardProfile
        val targetMode = if (chainedWithTor) ProxyConnectionMode.TOR_OVER_VPN else ProxyConnectionMode.WIREGUARD
        proxyModeSwitchJob?.cancel()
        proxyModeSwitchJob = viewModelScope.launch {
            repository.updatePrivacy { p ->
                p.copy(proxyHub = p.proxyHub.copy(mode = targetMode))
            }
            geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
            val result = runCatching { MeruWireGuardManager.connect(app, profile, chainedWithTor) }
                .getOrElse { Result.failure(it) }
            result.onSuccess {
                _ipCheckResult.value = IpCheckResult()
                if (chainedWithTor) {
                    checkTorDaemonStatus()
                    applyPrivacyEngineAndNotify(
                        statusMessage = "Tor over VPN connected (${profile.name} → Tor)",
                        suggestReload = true
                    )
                } else {
                    applyPrivacyEngineAndNotify(
                        statusMessage = "WireGuard VPN connected (${profile.name})",
                        suggestReload = true
                    )
                }
            }.onFailure { err ->
                repository.updatePrivacy { p ->
                    p.copy(proxyHub = p.proxyHub.copy(mode = ProxyConnectionMode.DIRECT))
                }
                geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                postStatus(err.message ?: "WireGuard connection failed — reverted to Direct")
            }
        }
    }

    fun testProxyConnection() {
        val proxyHub = repository.preferences.value.privacy.proxyHub
        val wgState = MeruWireGuardManager.state.value
        ipTestJob?.cancel()
        _ipCheckResult.value = IpCheckResult(isTesting = true)
        ipTestJob = viewModelScope.launch {
            val result = ProxyConnectionTester.testConnection(proxyHub, wgState)
            _ipCheckResult.value = result
        }
    }

    fun clearSiteDataForActiveHost() {
        val tab = activeTab()
        val host = UrlResolver.hostFromUrl(tab.url)
        if (host.isBlank()) {
            postStatus("Open a website to clear its site data")
            return
        }
        geckoManager.clearSiteDataForHost(host)
        if (!tab.isStartPage) {
            geckoManager.reload(tab.id)
        }
        postStatus("Cleared cookies & site data for $host")
    }

    fun toggleDesktopModeForActiveTab() {
        val tab = activeTab()
        val next = !tab.isDesktopMode
        _tabs.update { list ->
            list.map { if (it.id == tab.id) it.copy(isDesktopMode = next) else it }
        }
        geckoManager.setDesktopMode(tab.id, next)
        if (!tab.isStartPage) {
            geckoManager.reload(tab.id)
        }
        postStatus(if (next) "Desktop site enabled" else "Mobile site restored")
    }

    fun toggleReaderModeForActiveTab(isDark: Boolean) {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open an article or webpage to use Reader Mode")
            return
        }
        val next = !tab.isReaderMode
        val sent = geckoManager.setReaderMode(tab.id, next, isDark)
        if (sent) {
            _tabs.update { list ->
                list.map { if (it.id == tab.id) it.copy(isReaderMode = next) else it }
            }
            postStatus(if (next) "Reader Mode enabled" else "Reader Mode exited")
        } else {
            postStatus("Page extension is still connecting — try again in a moment")
        }
    }

    fun saveActiveTabAsPdfToUri(uri: Uri, fileName: String) {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to save as PDF")
            return
        }
        geckoManager.saveTabAsPdf(
            tabId = tab.id,
            onStreamReady = { pdfStream ->
                viewModelScope.launch {
                    val result = withContext(Dispatchers.IO) {
                        runCatching {
                            pdfStream.use { input ->
                                val out = getApplication<Application>().contentResolver.openOutputStream(uri)
                                    ?: error("Could not open destination file")
                                out.use { output -> input.copyTo(output) }
                            }
                        }
                    }
                    result.onSuccess { bytesWritten ->
                        repository.recordDownload(
                            fileName = fileName,
                            url = tab.url,
                            mimeType = "application/pdf",
                            contentLength = bytesWritten,
                            status = "Saved"
                        )
                        postStatus("Saved PDF: $fileName")
                    }.onFailure { err ->
                        postStatus(err.message ?: "Failed to write PDF file")
                    }
                }
            },
            onError = { errMsg ->
                postStatus(errMsg)
            }
        )
    }

    // Core Power Tools
    fun injectCustomCss(css: String) {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to inject CSS")
            return
        }
        _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(lastCustomCss = css) else it } }
        val ok = geckoManager.injectCustomCss(tab.id, css)
        postStatus(if (ok) "Applied live CSS to page" else "Page extension bridge is still connecting")
    }

    fun resetCustomCss() {
        val tab = activeTab()
        _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(lastCustomCss = "") else it } }
        geckoManager.resetCustomCss(tab.id)
        postStatus("Reset custom page CSS")
    }

    fun evaluateJavaScript(code: String) {
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to run JavaScript")
            return
        }
        val ok = geckoManager.evaluateJavaScript(tab.id, code)
        if (!ok) postStatus("Page extension bridge is still connecting")
    }

    fun clearConsoleLogs() {
        val tab = activeTab()
        _tabs.update { list -> list.map { if (it.id == tab.id) it.copy(consoleLogs = emptyList()) else it } }
    }

    fun rescanActiveTabMedia() {
        val tab = activeTab()
        if (!tab.isStartPage) {
            geckoManager.rescanMedia(tab.id)
            postStatus("Rescanned page media streams")
        }
    }

    // Find in Page
    fun openFindInPage() {
        _showMenuSheet.value = false
        val tab = activeTab()
        if (tab.isStartPage) {
            postStatus("Open a webpage to find text")
            return
        }
        _findState.value = FindInPageState(visible = true)
    }

    fun updateFindQuery(query: String) {
        val tab = activeTab()
        _findState.update { it.copy(query = query, activeMatchIndex = 0, totalMatches = 0) }
        geckoManager.findInPage(tab.id, query, backwards = false)
    }

    fun findNext(forward: Boolean) {
        val tab = activeTab()
        val q = _findState.value.query
        if (q.isNotBlank()) {
            geckoManager.findInPage(tab.id, q, backwards = !forward)
        }
    }

    fun closeFind() {
        val tab = activeTab()
        geckoManager.clearFind(tab.id)
        _findState.value = FindInPageState(visible = false)
    }

    fun clearBrowsingData() {
        clearBrowsingData(
            clearCache = true,
            clearCookiesAndSiteData = true,
            clearHistory = true
        )
    }

    fun clearBrowsingData(
        clearCache: Boolean,
        clearCookiesAndSiteData: Boolean,
        clearHistory: Boolean
    ) {
        if (!clearCache && !clearCookiesAndSiteData && !clearHistory) return
        if (clearHistory) {
            repository.clearHistory()
        }
        if (clearCache || clearCookiesAndSiteData) {
            geckoManager.clearBrowsingData(
                clearCache = clearCache,
                clearCookiesAndSiteData = clearCookiesAndSiteData
            )
        }
        val clearedLabels = buildList {
            if (clearCache) add("cache")
            if (clearCookiesAndSiteData) add("cookies & site data")
            if (clearHistory) add("history")
        }
        val summary = when (clearedLabels.size) {
            1 -> clearedLabels.first()
            2 -> "${clearedLabels[0]} and ${clearedLabels[1]}"
            else -> "${clearedLabels[0]}, ${clearedLabels[1]}, and ${clearedLabels[2]}"
        }
        postStatus("Cleared $summary")
    }

    // Open-Source AES-256-GCM Encrypted Sync
    fun exportEncryptedVaultToUri(uri: Uri, passphrase: String) {
        viewModelScope.launch {
            _syncInProgress.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val openUrls = _tabs.value.filter { !it.isPrivate && !it.isStartPage }.map { it.url }
                    val snapshot = repository.buildSyncSnapshot(openUrls)
                    val encrypted = MeruCryptoSyncEngine.encryptSnapshot(snapshot, passphrase)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(encrypted.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open output file")
                }
            }
            _syncInProgress.value = false
            result.onSuccess {
                repository.updateSyncConfig { it.copy(lastSyncedAt = System.currentTimeMillis()) }
                postStatus("Encrypted Meru vault exported (AES-256-GCM)")
            }.onFailure { err ->
                postStatus(err.message ?: "Export failed")
            }
        }
    }

    fun importEncryptedVaultFromUri(uri: Uri, passphrase: String, replaceExisting: Boolean) {
        viewModelScope.launch {
            _syncInProgress.value = true
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val payload = getApplication<Application>().contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    } ?: error("Could not read vault file")
                    MeruCryptoSyncEngine.decryptSnapshot(payload, passphrase)
                }
            }
            _syncInProgress.value = false
            result.onSuccess { snapshot ->
                repository.applySyncSnapshot(snapshot, replaceExisting)
                geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                postStatus("Restored ${snapshot.bookmarks.size} bookmarks & settings")
            }.onFailure { err ->
                postStatus(err.message ?: "Import failed")
            }
        }
    }

    fun updateRemoteSyncConfig(
        provider: RemoteSyncProvider,
        webDavUrl: String,
        webDavUsername: String,
        gistId: String
    ) {
        repository.updateSyncConfig {
            it.copy(
                provider = provider,
                webDavUrl = webDavUrl.trim(),
                webDavUsername = webDavUsername.trim(),
                gistId = gistId.trim()
            )
        }
    }

    fun pushEncryptedRemoteSync(
        provider: RemoteSyncProvider,
        passphrase: String,
        webDavUrl: String,
        webDavUsername: String,
        webDavPassword: String,
        githubToken: String,
        gistId: String
    ) {
        viewModelScope.launch {
            _syncInProgress.value = true
            updateRemoteSyncConfig(provider, webDavUrl, webDavUsername, gistId)
            val result = runCatching {
                val openUrls = _tabs.value.filter { !it.isPrivate && !it.isStartPage }.map { it.url }
                val encrypted = withContext(Dispatchers.Default) {
                    MeruCryptoSyncEngine.encryptSnapshot(
                        repository.buildSyncSnapshot(openUrls),
                        passphrase
                    )
                }
                when (provider) {
                    RemoteSyncProvider.WEBDAV -> {
                        MeruCryptoSyncEngine.pushWebDav(webDavUrl, webDavUsername, webDavPassword, encrypted)
                            .getOrThrow()
                        "Pushed encrypted vault to WebDAV"
                    }
                    RemoteSyncProvider.GITHUB_GIST -> {
                        val savedGistId = MeruCryptoSyncEngine.pushGitHubGist(githubToken, gistId, encrypted)
                            .getOrThrow()
                        repository.updateSyncConfig { it.copy(gistId = savedGistId) }
                        "Pushed encrypted vault to Gist ($savedGistId)"
                    }
                }
            }
            _syncInProgress.value = false
            result.onSuccess { msg ->
                repository.updateSyncConfig { it.copy(lastSyncedAt = System.currentTimeMillis()) }
                postStatus(msg)
            }.onFailure { err ->
                postStatus(err.message ?: "Remote sync push failed")
            }
        }
    }

    fun pullEncryptedRemoteSync(
        provider: RemoteSyncProvider,
        passphrase: String,
        webDavUrl: String,
        webDavUsername: String,
        webDavPassword: String,
        githubToken: String,
        gistId: String,
        replaceExisting: Boolean
    ) {
        viewModelScope.launch {
            _syncInProgress.value = true
            updateRemoteSyncConfig(provider, webDavUrl, webDavUsername, gistId)
            val result = runCatching {
                val rawCipher = when (provider) {
                    RemoteSyncProvider.WEBDAV ->
                        MeruCryptoSyncEngine.pullWebDav(webDavUrl, webDavUsername, webDavPassword).getOrThrow()
                    RemoteSyncProvider.GITHUB_GIST ->
                        MeruCryptoSyncEngine.pullGitHubGist(githubToken, gistId).getOrThrow()
                }
                withContext(Dispatchers.Default) {
                    MeruCryptoSyncEngine.decryptSnapshot(rawCipher, passphrase)
                }
            }
            _syncInProgress.value = false
            result.onSuccess { snapshot ->
                repository.applySyncSnapshot(snapshot, replaceExisting)
                geckoManager.applyRuntimePrivacySettings(repository.preferences.value.privacy)
                postStatus("Synced ${snapshot.bookmarks.size} bookmarks & preferences")
            }.onFailure { err ->
                postStatus(err.message ?: "Remote sync pull failed")
            }
        }
    }

    // Built-in Password Manager & Autofill
    fun confirmPendingLoginSave(
        prompt: PendingLoginPrompt.SaveOrUpdate,
        username: String,
        password: String
    ) {
        if (_pendingLoginPrompt.value?.id == prompt.id) {
            _pendingLoginPrompt.value = null
        }
        prompt.onConfirm(username.trim(), password)
        postStatus(
            if (prompt.isUpdate) "Password updated for ${prompt.host}"
            else "Password saved for ${prompt.host}"
        )
    }

    fun selectPendingAutofillLogin(
        prompt: PendingLoginPrompt.SelectAutofill,
        candidate: AutofillLoginCandidate
    ) {
        if (_pendingLoginPrompt.value?.id == prompt.id) {
            _pendingLoginPrompt.value = null
        }
        prompt.onSelect(candidate)
    }

    fun dismissPendingLoginPrompt() {
        val current = _pendingLoginPrompt.value ?: return
        _pendingLoginPrompt.value = null
        current.onDismiss()
    }

    fun setOfferToSavePasswords(enabled: Boolean) {
        repository.updatePasswordManager { it.copy(offerToSavePasswords = enabled) }
        geckoManager.applyPasswordManagerSettings(repository.preferences.value.passwordManager)
    }

    fun setAutoFillLogins(enabled: Boolean) {
        repository.updatePasswordManager { it.copy(autoFillLogins = enabled) }
        geckoManager.applyPasswordManagerSettings(repository.preferences.value.passwordManager)
    }

    fun setAuthenticateBeforeAutofill(enabled: Boolean) {
        repository.updatePasswordManager { it.copy(authenticateBeforeAutofill = enabled) }
    }

    fun addOrUpdateSavedLogin(
        id: String?,
        origin: String,
        title: String,
        username: String,
        password: String
    ): Boolean {
        val saved = passwordVault.addOrUpdateLogin(
            id = id,
            rawOrigin = origin,
            username = username,
            password = password,
            title = title
        )
        if (saved != null) {
            postStatus(if (id == null) "Saved login for ${saved.title}" else "Updated login for ${saved.title}")
            return true
        }
        postStatus("Enter a valid website and password")
        return false
    }

    fun deleteSavedLogin(id: String) {
        passwordVault.deleteLogin(id)
        postStatus("Deleted saved login")
    }

    fun exportPasswordsCsvToUri(uri: Uri) {
        viewModelScope.launch {
            val snapshot = passwordVault.logins.value
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val csv = PasswordCsvCodec.exportToCsv(snapshot)
                    getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open export destination")
                    snapshot.size
                }
            }
            result.onSuccess { count ->
                postStatus("Exported $count saved login${if (count == 1) "" else "s"} to CSV")
            }.onFailure { err ->
                postStatus(err.message ?: "Password export failed")
            }
        }
    }

    fun importPasswordsCsvFromUri(uri: Uri) {
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val raw = getApplication<Application>().contentResolver.openInputStream(uri)?.use { input ->
                        val bytes = input.readBytes()
                        require(bytes.size <= 5 * 1024 * 1024) { "CSV file is larger than 5 MB" }
                        String(bytes, Charsets.UTF_8)
                    } ?: error("Could not read selected CSV file")
                    val parsed = PasswordCsvCodec.parseCsv(raw)
                    require(parsed.isNotEmpty()) { "No valid logins found in CSV file" }
                    passwordVault.importLogins(parsed)
                }
            }
            result.onSuccess { (added, updated) ->
                val summary = when {
                    added > 0 && updated > 0 -> "Imported $added new and updated $updated logins"
                    added > 0 -> "Imported $added login${if (added == 1) "" else "s"}"
                    updated > 0 -> "Updated $updated existing login${if (updated == 1) "" else "s"}"
                    else -> "All logins in CSV are already up to date"
                }
                postStatus(summary)
            }.onFailure { err ->
                postStatus(err.message ?: "CSV import failed")
            }
        }
    }

    // Web Apps & PWAs Hub + Standalone Mode
    companion object {
        private const val WEB_APP_SESSION_PREFIX = "webapp_"
    }

    private fun webAppSessionId(appId: String): String = "$WEB_APP_SESSION_PREFIX$appId"

    fun getSessionForWebApp(app: InstalledWebApp): GeckoSession {
        return geckoManager.getOrCreateSession(
            tabId = webAppSessionId(app.id),
            isPrivate = false,
            contextId = app.contextId
        )
    }

    fun isActiveWebAppScrolledToTop(): Boolean {
        val appId = _webAppSessionState.value.appId ?: return true
        return geckoManager.isTabScrolledToTop(webAppSessionId(appId))
    }

    fun installWebApp(
        name: String,
        rawUrl: String,
        isolatedContainer: Boolean = false,
        cloneLabel: String = "",
        themeColorHex: Long? = null
    ): InstalledWebApp? {
        val installed = repository.installWebApp(
            name = name,
            rawUrl = rawUrl,
            isolatedContainer = isolatedContainer,
            isClone = isolatedContainer && cloneLabel.isNotBlank(),
            cloneLabel = cloneLabel,
            themeColorHex = themeColorHex
        )
        if (installed != null) {
            val containerNote = if (installed.isIsolatedContainer) " (isolated container)" else ""
            postSnackbarWithAction(
                message = "Installed ${installed.name}$containerNote",
                actionLabel = "Launch",
                onAction = { launchWebApp(installed.id) }
            )
        } else {
            postStatus("Enter a valid HTTP/HTTPS website address")
        }
        return installed
    }

    fun installCurrentTabAsWebApp(
        customName: String = "",
        isolatedContainer: Boolean = false,
        cloneLabel: String = ""
    ): InstalledWebApp? {
        val tab = activeTab()
        if (tab.isStartPage || !UrlResolver.isSafeHttpUrl(tab.url)) {
            postStatus("Open a webpage to install it as a Web App")
            return null
        }
        val pwaMeta = tab.pwaMetadata
        val targetUrl = pwaMeta?.startUrl?.takeIf { UrlResolver.isSafeHttpUrl(it) } ?: tab.url
        val resolvedName = customName.trim()
            .ifBlank { pwaMeta?.appName.orEmpty() }
            .ifBlank { tab.title }
        return installWebApp(
            name = resolvedName,
            rawUrl = targetUrl,
            isolatedContainer = isolatedContainer,
            cloneLabel = cloneLabel,
            themeColorHex = pwaMeta?.themeColorHex
        )
    }

    fun installDiscoverWebApp(
        item: DiscoverWebApp,
        isolatedContainer: Boolean = false,
        cloneLabel: String = ""
    ): InstalledWebApp? {
        val installed = repository.installWebApp(
            name = if (cloneLabel.isNotBlank()) "${item.name} ($cloneLabel)" else item.name,
            rawUrl = item.url,
            isolatedContainer = isolatedContainer,
            isClone = isolatedContainer && cloneLabel.isNotBlank(),
            cloneLabel = cloneLabel,
            accentHex = item.accentHex
        )
        if (installed != null) {
            postSnackbarWithAction(
                message = "Installed ${installed.name}",
                actionLabel = "Open",
                onAction = { launchWebApp(installed.id) }
            )
        }
        return installed
    }

    fun cloneInstalledWebApp(
        baseApp: InstalledWebApp,
        customName: String = "",
        cloneLabel: String = ""
    ): InstalledWebApp? {
        val cloned = repository.cloneWebApp(
            baseApp = baseApp,
            customName = customName,
            cloneLabel = cloneLabel
        )
        if (cloned != null) {
            postSnackbarWithAction(
                message = "Created isolated clone: ${cloned.name}",
                actionLabel = "Launch",
                onAction = { launchWebApp(cloned.id) }
            )
        } else {
            postStatus("Could not clone Web App")
        }
        return cloned
    }

    fun launchWebApp(appId: String, returnTo: AppScreen = _currentScreen.value) {
        val app = repository.findWebAppById(appId)
        if (app == null) {
            postStatus("Web App is no longer installed")
            return
        }
        webAppReturnScreen = when (returnTo) {
            is AppScreen.StandaloneWebApp -> webAppReturnScreen
            else -> returnTo
        }
        repository.recordWebAppLaunch(app.id)
        val sessionId = webAppSessionId(app.id)
        val alreadyOpen = geckoManager.hasSession(sessionId)
        _webAppSessionState.value = StandaloneWebAppSessionState(
            appId = app.id,
            url = if (alreadyOpen && _webAppSessionState.value.appId == app.id) {
                _webAppSessionState.value.url.ifBlank { app.startUrl }
            } else {
                app.startUrl
            },
            title = app.name,
            isLoading = !alreadyOpen,
            progress = if (alreadyOpen) 100 else 12,
            canGoBack = if (alreadyOpen && _webAppSessionState.value.appId == app.id) {
                _webAppSessionState.value.canGoBack
            } else {
                false
            },
            isSecure = app.startUrl.startsWith("https://", ignoreCase = true),
            loadError = null
        )
        openScreen(AppScreen.StandaloneWebApp(app.id))
        if (!alreadyOpen) {
            geckoManager.loadUrl(
                tabId = sessionId,
                isPrivate = false,
                url = app.startUrl,
                contextId = app.contextId
            )
        }
    }

    fun closeStandaloneWebApp() {
        val target = when (webAppReturnScreen) {
            is AppScreen.StandaloneWebApp -> AppScreen.Browser
            else -> webAppReturnScreen
        }
        openScreen(target)
    }

    fun reloadStandaloneWebApp() {
        val appId = _webAppSessionState.value.appId ?: return
        val app = repository.findWebAppById(appId) ?: return
        val sessionId = webAppSessionId(appId)
        _webAppSessionState.update { it.copy(loadError = null, isLoading = true, progress = 12) }
        val currentUrl = _webAppSessionState.value.url.ifBlank { app.startUrl }
        if (!geckoManager.hasSession(sessionId)) {
            geckoManager.loadUrl(sessionId, isPrivate = false, url = currentUrl, contextId = app.contextId)
        } else {
            geckoManager.reload(sessionId)
        }
    }

    fun goBackStandaloneWebApp(): Boolean {
        val state = _webAppSessionState.value
        val appId = state.appId ?: return false
        return if (state.canGoBack) {
            geckoManager.goBack(webAppSessionId(appId))
            true
        } else {
            closeStandaloneWebApp()
            true
        }
    }

    fun openStandaloneWebAppInBrowser() {
        val state = _webAppSessionState.value
        val app = state.appId?.let { repository.findWebAppById(it) }
        val targetUrl = state.url.takeIf { UrlResolver.isSafeHttpUrl(it) }
            ?: app?.startUrl?.takeIf { UrlResolver.isSafeHttpUrl(it) }
            ?: return
        openNewTab(isPrivate = false, initialUrl = targetUrl)
    }

    fun pinWebAppToHomeScreen(appId: String) {
        val app = repository.findWebAppById(appId) ?: return
        when (WebAppShortcutHelper.pinWebAppShortcut(getApplication(), app)) {
            WebAppShortcutHelper.PinOutcome.REQUESTED ->
                postStatus("Requested home-screen shortcut for ${app.name}")
            WebAppShortcutHelper.PinOutcome.UNSUPPORTED_LAUNCHER ->
                postStatus("Your current launcher does not support pinned shortcuts")
            WebAppShortcutHelper.PinOutcome.FAILED ->
                postStatus("Could not pin shortcut for ${app.name}")
        }
    }

    fun clearWebAppData(appId: String) {
        val app = repository.findWebAppById(appId) ?: return
        val sessionId = webAppSessionId(app.id)
        val wasCurrent = (_currentScreen.value as? AppScreen.StandaloneWebApp)?.appId == app.id
        geckoManager.closeTabSession(sessionId)
        geckoManager.clearWebAppData(app.host, app.contextId)
        if (wasCurrent) {
            _webAppSessionState.update {
                it.copy(
                    url = app.startUrl,
                    isLoading = true,
                    progress = 12,
                    canGoBack = false,
                    loadError = null
                )
            }
            geckoManager.loadUrl(sessionId, isPrivate = false, url = app.startUrl, contextId = app.contextId)
        }
        val scopeLabel = if (app.isIsolatedContainer) "isolated container data" else "site data"
        postStatus("Cleared $scopeLabel for ${app.name}")
    }

    fun uninstallWebApp(appId: String) {
        val removed = repository.removeWebApp(appId) ?: return
        val sessionId = webAppSessionId(removed.id)
        geckoManager.closeTabSession(sessionId)
        if (removed.isIsolatedContainer) {
            geckoManager.clearWebAppData(removed.host, removed.contextId)
        }
        if ((_currentScreen.value as? AppScreen.StandaloneWebApp)?.appId == removed.id) {
            _webAppSessionState.value = StandaloneWebAppSessionState()
            openScreen(AppScreen.WebApps)
        }
        postStatus("Uninstalled ${removed.name}")
    }

    override fun onCleared() {
        super.onCleared()
        persistRegularTabs()
        liveSuggestJob?.cancel()
        updateCheckJob?.cancel()
        tabSwitcherExitJob?.cancel()
        torProbeJob?.cancel()
        ipTestJob?.cancel()
        proxyModeSwitchJob?.cancel()
        MeruWireGuardManager.onExternalDisconnect = null
        _pendingSitePermission.value?.onDecision?.invoke(false)
        _pendingSitePermission.value = null
        _pendingAndroidPermissions.value?.onResult?.invoke(false)
        _pendingAndroidPermissions.value = null
        _pendingWebPrompt.value?.onDismiss?.invoke()
        _pendingWebPrompt.value = null
        _pendingLoginPrompt.value?.onDismiss?.invoke()
        _pendingLoginPrompt.value = null
        _pendingLinkContext.value = null
        MeruMediaBridge.commandHandler = null
        MeruMediaBridge.syncService(getApplication(), ActiveMediaState())
        _tabThumbnails.value = emptyMap()
        lastClosedTabUndo = null
        extensionController.cleanup()
        geckoManager.closeAllSessions()
    }
}
