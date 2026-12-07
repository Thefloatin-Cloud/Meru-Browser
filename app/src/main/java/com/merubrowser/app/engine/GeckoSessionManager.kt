package com.merubrowser.app.engine

import android.Manifest
import android.app.DownloadManager
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.webkit.URLUtil
import androidx.core.content.ContextCompat
import com.merubrowser.app.model.ActiveMediaState
import com.merubrowser.app.model.AutoplayPolicy
import com.merubrowser.app.model.AutofillLoginCandidate
import com.merubrowser.app.model.LinkContextPrompt
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.model.PageLoadError
import com.merubrowser.app.model.PagePwaMetadata
import com.merubrowser.app.model.PasswordManagerSettings
import com.merubrowser.app.model.PendingExternalIntent
import com.merubrowser.app.model.PendingLoginPrompt
import com.merubrowser.app.model.PendingSitePermission
import com.merubrowser.app.model.PendingWebPrompt
import com.merubrowser.app.model.PrivacySettings
import com.merubrowser.app.model.SavedLogin
import com.merubrowser.app.model.SitePermissionKind
import com.merubrowser.app.model.WebChoiceMode
import com.merubrowser.app.model.WebDateTimeKind
import com.merubrowser.app.model.WebPromptChoiceItem
import com.merubrowser.app.passwords.MeruPasswordVault
import com.merubrowser.app.privacy.CosmeticRulesEngine
import com.merubrowser.app.privacy.GeckoPrivacyConfigWriter
import com.merubrowser.app.privacy.UserAgentPool
import com.merubrowser.app.util.UrlResolver
import org.json.JSONObject
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.Autocomplete
import org.mozilla.geckoview.ContentBlocking
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoRuntimeSettings
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.GeckoView
import org.mozilla.geckoview.MediaSession
import org.mozilla.geckoview.StorageController
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebRequestError
import org.mozilla.geckoview.WebResponse
import java.io.InputStream
import java.lang.ref.WeakReference
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

class GeckoSessionManager(
    private val appContext: Context,
    private val cosmeticRulesEngine: CosmeticRulesEngine,
    private val privacySettingsProvider: () -> PrivacySettings,
    private val onTabStateUpdate: (
        tabId: String,
        url: String?,
        title: String?,
        isLoading: Boolean?,
        progress: Int?,
        canGoBack: Boolean?,
        canGoForward: Boolean?,
        isSecure: Boolean?,
        resetPageData: Boolean
    ) -> Unit,
    private val onTrackerBlocked: (tabId: String) -> Unit,
    private val onPageCommitted: (tabId: String, url: String, title: String, isPrivate: Boolean) -> Unit,
    private val onDownloadStarted: (fileName: String, url: String, mimeType: String, contentLength: Long, status: String) -> Unit,
    private val onFindResult: (tabId: String, activeMatch: Int, totalMatches: Int) -> Unit,
    private val onConsoleEvent: (tabId: String, level: String, message: String) -> Unit,
    private val onMediaDetected: (tabId: String, url: String, kind: String) -> Unit,
    private val onExternalSchemePrompt: (PendingExternalIntent) -> Unit,
    private val onSessionProcessEvent: (message: String) -> Unit = {},
    private val onReaderModeChanged: (tabId: String, enabled: Boolean) -> Unit = { _, _ -> },
    private val onFullScreenChanged: (tabId: String, fullScreen: Boolean, videoWidth: Int, videoHeight: Int) -> Unit = { _, _, _, _ -> },
    private val onMediaStateChanged: (ActiveMediaState) -> Unit = {},
    private val onSitePermissionPrompt: (PendingSitePermission) -> Unit = {},
    private val onAndroidPermissionsRequested: (List<String>, (Boolean) -> Unit) -> Unit = { _, cb -> cb(false) },
    private val onNewWindowRequested: (openerTabId: String, uri: String, isPrivate: Boolean, openInBackground: Boolean) -> String = { _, _, _, _ -> java.util.UUID.randomUUID().toString() },
    private val onCloseWindowRequested: (tabId: String) -> Unit = {},
    private val onWebPrompt: (PendingWebPrompt) -> Unit = {},
    private val onLoadError: (tabId: String, error: PageLoadError) -> Unit = { _, _ -> },
    private val forceDarkWebsitesProvider: () -> Boolean = { false },
    private val openTabsInBackgroundProvider: () -> Boolean = { false },
    private val onLinkContextMenu: (LinkContextPrompt) -> Unit = {},
    private val onRuntimeReady: (GeckoRuntime) -> Unit = {},
    private val onSessionCreated: (tabId: String, session: GeckoSession) -> Unit = { _, _ -> },
    private val onSessionClosed: (tabId: String, session: GeckoSession) -> Unit = { _, _ -> },
    private val onActiveSessionChanged: (tabId: String?, session: GeckoSession?) -> Unit = { _, _ -> },
    private val onXpiInstallRequested: (url: String) -> Unit = {},
    private val passwordManagerSettingsProvider: () -> PasswordManagerSettings = { PasswordManagerSettings() },
    private val onFetchLoginsForDomain: (domain: String) -> List<SavedLogin> = { emptyList() },
    private val onSaveLoginFromEngine: (
        origin: String,
        formActionOrigin: String,
        httpRealm: String,
        username: String,
        password: String
    ) -> SavedLogin? = { _, _, _, _, _ -> null },
    private val onLoginUsedFromEngine: (guid: String) -> Unit = {},
    private val onLoginPrompt: (PendingLoginPrompt) -> Unit = {},
    private val onPwaDetected: (tabId: String, metadata: PagePwaMetadata) -> Unit = { _, _ -> },
    private val mediaSettingsProvider: () -> MediaSettings = { MediaSettings() },
    private val onSessionEvictedForMemory: (tabId: String, lastUrl: String) -> Unit = { _, _ -> }
) {

    companion object {
        private const val MERU_EXTENSION_ID = "meru-tools@merubrowser.app"
        private const val MERU_EXTENSION_URI = "resource://android/assets/meru_extension/"
        private const val NATIVE_APP_NAME = "meruTools"
        private const val NATIVE_PRIVACY_APP_NAME = "meruPrivacy"
        private const val MAX_LIVE_BACKGROUND_REGULAR_SESSIONS = 8

        @Volatile
        private var sharedRuntime: GeckoRuntime? = null

        @Synchronized
        fun getOrCreateRuntime(
            context: Context,
            privacy: PrivacySettings,
            forceDarkWebsites: Boolean = false,
            passwordSettings: PasswordManagerSettings = PasswordManagerSettings(),
            mediaSettings: MediaSettings = MediaSettings()
        ): GeckoRuntime {
            sharedRuntime?.let { return it }
            val configFile = GeckoPrivacyConfigWriter.writeConfigFile(
                context = context,
                privacy = privacy,
                passwordSettings = passwordSettings,
                mediaSettings = mediaSettings
            )
            val trrMode = mapGeckoTrrMode(GeckoPrivacyConfigWriter.resolveEffectiveTrrMode(privacy))
            val dohUri = GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(privacy)
            val runtimeSettings = GeckoRuntimeSettings.Builder()
                .javaScriptEnabled(true)
                .loginAutofillEnabled(passwordSettings.autoFillLogins)
                .configFilePath(configFile.absolutePath)
                .contentBlocking(buildContentBlockingSettings(privacy))
                .preferredColorScheme(
                    if (forceDarkWebsites) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                    else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
                )
                .allowInsecureConnections(
                    if (privacy.httpsOnly) {
                        GeckoRuntimeSettings.HTTPS_ONLY
                    } else {
                        GeckoRuntimeSettings.ALLOW_ALL
                    }
                )
                .trustedRecursiveResolverMode(trrMode)
                .apply {
                    if (dohUri.isNotBlank()) {
                        trustedRecursiveResolverUri(dohUri)
                    }
                }
                .build()
            return GeckoRuntime.create(context.applicationContext, runtimeSettings).also {
                sharedRuntime = it
            }
        }

        private fun mapGeckoTrrMode(mode: Int): Int {
            return when (mode) {
                2 -> GeckoRuntimeSettings.TRR_MODE_FIRST
                3 -> GeckoRuntimeSettings.TRR_MODE_ONLY
                else -> GeckoRuntimeSettings.TRR_MODE_OFF
            }
        }

        private fun buildContentBlockingSettings(privacy: PrivacySettings): ContentBlocking.Settings {
            val antiTracking = if (privacy.strictBlocking || privacy.fingerprintProtectionEnabled) {
                ContentBlocking.AntiTracking.STRICT
            } else {
                ContentBlocking.AntiTracking.DEFAULT
            }
            val etpLevel = when {
                !privacy.etpEnabled -> ContentBlocking.EtpLevel.NONE
                privacy.strictBlocking -> ContentBlocking.EtpLevel.STRICT
                else -> ContentBlocking.EtpLevel.DEFAULT
            }
            val cookieBehavior = if (privacy.strictBlocking) {
                ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
            } else {
                ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
            }
            return ContentBlocking.Settings.Builder()
                .antiTracking(antiTracking)
                .enhancedTrackingProtectionLevel(etpLevel)
                .safeBrowsing(ContentBlocking.SafeBrowsing.DEFAULT)
                .cookieBehavior(cookieBehavior)
                .build()
        }
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val configWriteExecutor = Executors.newSingleThreadExecutor()

    private val sessions = mutableMapOf<String, GeckoSession>()
    private val attachedViewsBySession = mutableMapOf<GeckoSession, WeakReference<GeckoView>>()
    private val lastClearColorBySession = mutableMapOf<GeckoSession, Int>()
    private val portsByTab = ConcurrentHashMap<String, WebExtension.Port>()
    private val hostByTab = ConcurrentHashMap<String, String>()
    private val titleByTab = ConcurrentHashMap<String, String>()
    private val urlByTab = ConcurrentHashMap<String, String>()
    private val desktopModeByTab = ConcurrentHashMap<String, Boolean>()
    private val scrollYByTab = ConcurrentHashMap<String, Int>()
    private val recoveryTimestampsByTab = ConcurrentHashMap<String, Pair<Long, Int>>()
    private val lastUsedAtByTab = ConcurrentHashMap<String, Long>()
    private val mediaSessionsByTab = ConcurrentHashMap<String, MediaSession>()
    private val mediaStatesByTab = ConcurrentHashMap<String, ActiveMediaState>()
    private var currentMediaTabId: String? = null
    private var activeTabId: String? = null
    private var appInBackground: Boolean = false

    @Volatile
    private var builtInExtension: WebExtension? = null

    @Volatile
    private var privacyBackgroundPort: WebExtension.Port? = null

    @Volatile
    private var extensionInstallStarted = false

    private fun ensureRuntime(): GeckoRuntime {
        val rt = getOrCreateRuntime(
            context = appContext,
            privacy = privacySettingsProvider(),
            forceDarkWebsites = forceDarkWebsitesProvider(),
            passwordSettings = passwordManagerSettingsProvider(),
            mediaSettings = mediaSettingsProvider()
        )
        if (!extensionInstallStarted) {
            synchronized(this) {
                if (!extensionInstallStarted) {
                    extensionInstallStarted = true
                    rt.autocompleteStorageDelegate = createAutocompleteStorageDelegate()
                    installBuiltInMeruExtension(rt)
                    onRuntimeReady(rt)
                }
            }
        }
        return rt
    }

    private fun createAutocompleteStorageDelegate(): Autocomplete.StorageDelegate {
        return object : Autocomplete.StorageDelegate {
            override fun onLoginFetch(domain: String): GeckoResult<Array<Autocomplete.LoginEntry>> {
                val settings = passwordManagerSettingsProvider()
                if (!settings.autoFillLogins && !settings.offerToSavePasswords) {
                    return GeckoResult.fromValue(emptyArray())
                }
                val matches = onFetchLoginsForDomain(domain)
                val mapped = matches.map { saved ->
                    Autocomplete.LoginEntry.Builder()
                        .guid(saved.id)
                        .origin(saved.origin)
                        .formActionOrigin(saved.formActionOrigin.ifBlank { null })
                        .httpRealm(saved.httpRealm.ifBlank { null })
                        .username(saved.username)
                        .password(saved.password)
                        .build()
                }.toTypedArray()
                return GeckoResult.fromValue(mapped)
            }

            override fun onLoginSave(login: Autocomplete.LoginEntry) {
                val origin = login.origin.orEmpty()
                val password = login.password.orEmpty()
                if (origin.isBlank() || password.isBlank()) return
                mainHandler.post {
                    onSaveLoginFromEngine(
                        origin,
                        login.formActionOrigin.orEmpty(),
                        login.httpRealm.orEmpty(),
                        login.username.orEmpty(),
                        password
                    )
                }
            }

            override fun onLoginUsed(login: Autocomplete.LoginEntry, usedFields: Int) {
                val guid = login.guid?.takeIf { it.isNotBlank() } ?: return
                mainHandler.post { onLoginUsedFromEngine(guid) }
            }
        }
    }

    fun getRuntime(): GeckoRuntime = ensureRuntime()

    fun getActiveSessionPair(): Pair<String, GeckoSession>? {
        val id = activeTabId ?: return null
        val session = sessions[id] ?: return null
        return id to session
    }

    fun getAllSessionsSnapshot(): Map<String, GeckoSession> = sessions.toMap()

    private fun installBuiltInMeruExtension(rt: GeckoRuntime) {
        rt.webExtensionController
            .ensureBuiltIn(MERU_EXTENSION_URI, MERU_EXTENSION_ID)
            .accept(
                { extension ->
                    if (extension != null) {
                        builtInExtension = extension
                        mainHandler.post {
                            attachPrivacyBackgroundDelegate(extension)
                            sessions.forEach { (tabId, session) ->
                                attachExtensionDelegate(tabId, session, extension)
                            }
                        }
                    }
                },
                { _ ->
                    // Fallback gracefully if built-in extension fails to initialize
                }
            )
    }

    private fun attachPrivacyBackgroundDelegate(extension: WebExtension) {
        runCatching {
            extension.setMessageDelegate(
                object : WebExtension.MessageDelegate {
                    override fun onConnect(port: WebExtension.Port) {
                        privacyBackgroundPort = port
                        port.setDelegate(object : WebExtension.PortDelegate {
                            override fun onPortMessage(message: Any, port: WebExtension.Port) {
                                val json = message as? JSONObject ?: return
                                if (json.optString("type") == "privacy_bg_ready") {
                                    pushPrivacyEngineToBackground(privacySettingsProvider())
                                }
                            }

                            override fun onDisconnect(port: WebExtension.Port) {
                                if (privacyBackgroundPort === port) {
                                    privacyBackgroundPort = null
                                }
                            }
                        })
                        pushPrivacyEngineToBackground(privacySettingsProvider())
                    }
                },
                NATIVE_PRIVACY_APP_NAME
            )
        }
    }

    private fun pushPrivacyEngineToBackground(privacy: PrivacySettings) {
        val port = privacyBackgroundPort ?: return
        runCatching {
            port.postMessage(
                GeckoPrivacyConfigWriter.buildExtensionPrivacyPayload(
                    privacy = privacy,
                    type = "sync_privacy_engine"
                )
            )
        }
    }

    private fun attachExtensionDelegate(
        tabId: String,
        session: GeckoSession,
        extension: WebExtension
    ) {
        val delegate = object : WebExtension.MessageDelegate {
            override fun onConnect(port: WebExtension.Port) {
                portsByTab[tabId] = port
                port.setDelegate(object : WebExtension.PortDelegate {
                    override fun onPortMessage(message: Any, port: WebExtension.Port) {
                        val json = message as? JSONObject ?: return
                        when (json.optString("type")) {
                            "ready" -> pushCosmeticsToTab(tabId)
                            "console_event" -> {
                                val level = json.optString("level", "log")
                                val msg = json.optString("message", "")
                                if (msg.isNotEmpty()) {
                                    mainHandler.post { onConsoleEvent(tabId, level, msg) }
                                }
                            }
                            "media_detected" -> {
                                val mediaUrl = json.optString("url", "")
                                val kind = json.optString("kind", "Media")
                                if (mediaUrl.isNotEmpty()) {
                                    mainHandler.post { onMediaDetected(tabId, mediaUrl, kind) }
                                }
                            }
                            "reader_mode_changed" -> {
                                val enabled = json.optBoolean("enabled", false)
                                mainHandler.post { onReaderModeChanged(tabId, enabled) }
                            }
                            "pwa_detected" -> {
                                val isCompatible = json.optBoolean("isPwaCompatible", false)
                                if (isCompatible) {
                                    val manifestUrl = json.optString("manifestUrl", "")
                                    val appName = json.optString("appName", "")
                                    val startUrl = json.optString("startUrl", "")
                                    val themeColorHex = parseCssHexColor(json.optString("themeColor", ""))
                                    val meta = PagePwaMetadata(
                                        isPwaCompatible = true,
                                        manifestUrl = manifestUrl,
                                        appName = appName,
                                        startUrl = startUrl,
                                        themeColorHex = themeColorHex
                                    )
                                    mainHandler.post { onPwaDetected(tabId, meta) }
                                }
                            }
                        }
                    }

                    override fun onDisconnect(port: WebExtension.Port) {
                        if (portsByTab[tabId] === port) {
                            portsByTab.remove(tabId)
                        }
                    }
                })
                pushCosmeticsToTab(tabId)
            }
        }
        session.webExtensionController.setMessageDelegate(extension, delegate, NATIVE_APP_NAME)
    }

    fun applyRuntimePrivacySettings(privacy: PrivacySettings) {
        // Persist latest GeckoView YAML preferences off the main UI thread
        val passwordSnapshot = passwordManagerSettingsProvider()
        val mediaSnapshot = mediaSettingsProvider()
        configWriteExecutor.execute {
            GeckoPrivacyConfigWriter.writeConfigFile(
                context = appContext,
                privacy = privacy,
                passwordSettings = passwordSnapshot,
                mediaSettings = mediaSnapshot
            )
        }

        val activeRuntime = sharedRuntime
        if (activeRuntime != null) {
            runCatching {
                val etpLevel = when {
                    !privacy.etpEnabled -> ContentBlocking.EtpLevel.NONE
                    privacy.strictBlocking -> ContentBlocking.EtpLevel.STRICT
                    else -> ContentBlocking.EtpLevel.DEFAULT
                }
                activeRuntime.settings.contentBlocking.setEnhancedTrackingProtectionLevel(etpLevel)
                activeRuntime.settings.contentBlocking.setAntiTracking(
                    if (privacy.strictBlocking || privacy.fingerprintProtectionEnabled) {
                        ContentBlocking.AntiTracking.STRICT
                    } else {
                        ContentBlocking.AntiTracking.DEFAULT
                    }
                )
                activeRuntime.settings.contentBlocking.setCookieBehavior(
                    if (privacy.strictBlocking) {
                        ContentBlocking.CookieBehavior.ACCEPT_FIRST_PARTY_AND_ISOLATE_OTHERS
                    } else {
                        ContentBlocking.CookieBehavior.ACCEPT_NON_TRACKERS
                    }
                )
                activeRuntime.settings.setAllowInsecureConnections(
                    if (privacy.httpsOnly) GeckoRuntimeSettings.HTTPS_ONLY
                    else GeckoRuntimeSettings.ALLOW_ALL
                )
                val trrMode = mapGeckoTrrMode(GeckoPrivacyConfigWriter.resolveEffectiveTrrMode(privacy))
                val dohUri = GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(privacy)
                if (dohUri.isNotBlank()) {
                    activeRuntime.settings.setTrustedRecursiveResolverUri(dohUri)
                }
                activeRuntime.settings.setTrustedRecursiveResolverMode(trrMode)
            }
        }
        pushPrivacyEngineToBackground(privacy)
        sessions.keys.forEach { tabId ->
            syncSessionOverrides(tabId)
            pushCosmeticsToTab(tabId)
        }
    }

    fun applyPasswordManagerSettings(settings: PasswordManagerSettings) {
        val privacySnapshot = privacySettingsProvider()
        val mediaSnapshot = mediaSettingsProvider()
        configWriteExecutor.execute {
            GeckoPrivacyConfigWriter.writeConfigFile(
                context = appContext,
                privacy = privacySnapshot,
                passwordSettings = settings,
                mediaSettings = mediaSnapshot
            )
        }
        sharedRuntime?.let { rt ->
            runCatching {
                rt.settings.setLoginAutofillEnabled(settings.autoFillLogins)
            }
        }
    }

    fun applyMediaSettings(media: MediaSettings) {
        val privacySnapshot = privacySettingsProvider()
        val passwordSnapshot = passwordManagerSettingsProvider()
        configWriteExecutor.execute {
            GeckoPrivacyConfigWriter.writeConfigFile(
                context = appContext,
                privacy = privacySnapshot,
                passwordSettings = passwordSnapshot,
                mediaSettings = media
            )
        }
        sessions.values.forEach { session ->
            runCatching {
                session.settings.suspendMediaWhenInactive = !media.backgroundAudioPlayback
            }
        }
        refreshSessionActiveFlags()
        sessions.keys.forEach { tabId ->
            pushMediaSettingsToTab(tabId, media)
        }
    }

    fun hasSession(tabId: String): Boolean = sessions.containsKey(tabId)

    private fun parseCssHexColor(raw: String): Long? {
        val cleaned = raw.trim().removePrefix("#")
        return when (cleaned.length) {
            6 -> cleaned.toLongOrNull(16)?.let { 0xFF000000L or it }
            3 -> {
                val r = cleaned[0].digitToIntOrNull(16) ?: return null
                val g = cleaned[1].digitToIntOrNull(16) ?: return null
                val b = cleaned[2].digitToIntOrNull(16) ?: return null
                0xFF000000L or (((r * 17).toLong() shl 16) or ((g * 17).toLong() shl 8) or (b * 17).toLong())
            }
            8 -> cleaned.toLongOrNull(16)
            else -> null
        }
    }

    fun getOrCreateSession(
        tabId: String,
        isPrivate: Boolean,
        contextId: String? = null
    ): GeckoSession {
        sessions[tabId]?.let { existing ->
            lastUsedAtByTab[tabId] = System.currentTimeMillis()
            if (!existing.isOpen) existing.open(ensureRuntime())
            return existing
        }

        val privacy = privacySettingsProvider()
        val media = mediaSettingsProvider()
        val settingsBuilder = GeckoSessionSettings.Builder()
            .usePrivateMode(isPrivate)
            .useTrackingProtection(privacy.etpEnabled)
            .suspendMediaWhenInactive(!media.backgroundAudioPlayback)
        if (!contextId.isNullOrBlank()) {
            settingsBuilder.contextId(contextId)
        }
        val settings = settingsBuilder.build()

        val session = GeckoSession(settings).apply {
            contentDelegate = object : GeckoSession.ContentDelegate {
                override fun onTitleChange(session: GeckoSession, title: String?) {
                    val cleanTitle = title?.takeIf {
                        it.isNotBlank() && !it.equals("about:blank", ignoreCase = true)
                    }
                    if (cleanTitle != null) {
                        titleByTab[tabId] = cleanTitle
                    }
                    mainHandler.post {
                        onTabStateUpdate(tabId, null, cleanTitle, null, null, null, null, null, false)
                    }
                }

                override fun onContextMenu(
                    session: GeckoSession,
                    screenX: Int,
                    screenY: Int,
                    element: GeckoSession.ContentDelegate.ContextElement
                ) {
                    val linkUrl = element.linkUri?.trim().orEmpty()
                    if (linkUrl.isNotEmpty() && UrlResolver.isSafeHttpUrl(linkUrl)) {
                        val linkTitle = element.title?.trim()?.takeIf { it.isNotEmpty() }
                        mainHandler.post {
                            onLinkContextMenu(LinkContextPrompt(url = linkUrl, title = linkTitle))
                        }
                    }
                }

                override fun onFullScreen(session: GeckoSession, fullScreen: Boolean) {
                    val media = mediaStatesByTab[tabId]
                    mainHandler.post {
                        onFullScreenChanged(
                            tabId,
                            fullScreen,
                            media?.videoWidth ?: 0,
                            media?.videoHeight ?: 0
                        )
                    }
                }

                override fun onCloseRequest(session: GeckoSession) {
                    mainHandler.post { onCloseWindowRequested(tabId) }
                }

                override fun onExternalResponse(session: GeckoSession, response: WebResponse) {
                    handleExternalDownload(response)
                }

                override fun onCrash(session: GeckoSession) {
                    clearMediaStateForTab(tabId)
                    recoverContentProcess(tabId, session, reason = "crashed")
                }

                override fun onKill(session: GeckoSession) {
                    clearMediaStateForTab(tabId)
                    recoverContentProcess(tabId, session, reason = "was reclaimed by Android memory manager")
                }
            }

            scrollDelegate = object : GeckoSession.ScrollDelegate {
                override fun onScrollChanged(session: GeckoSession, scrollX: Int, scrollY: Int) {
                    scrollYByTab[tabId] = scrollY
                }
            }

            progressDelegate = object : GeckoSession.ProgressDelegate {
                override fun onPageStart(session: GeckoSession, url: String) {
                    val host = UrlResolver.hostFromUrl(url)
                    hostByTab[tabId] = host
                    urlByTab[tabId] = url
                    scrollYByTab[tabId] = 0
                    applyOverridesToSession(session, host, tabId)
                    mainHandler.post {
                        onTabStateUpdate(
                            tabId,
                            url,
                            UrlResolver.titleFromUrl(url),
                            true,
                            12,
                            null,
                            null,
                            url.startsWith("https://", ignoreCase = true),
                            true
                        )
                    }
                }

                override fun onPageStop(session: GeckoSession, success: Boolean) {
                    val currentUrl = urlByTab[tabId].orEmpty()
                    val currentTitle = titleByTab[tabId].orEmpty()
                        .ifBlank { UrlResolver.titleFromUrl(currentUrl) }
                    pushCosmeticsToTab(tabId)
                    mainHandler.post {
                        onTabStateUpdate(tabId, null, currentTitle, false, 100, null, null, null, false)
                        if (success && !UrlResolver.isBlankUrl(currentUrl)) {
                            onPageCommitted(tabId, currentUrl, currentTitle, isPrivate)
                        }
                    }
                }

                override fun onProgressChange(session: GeckoSession, progress: Int) {
                    mainHandler.post {
                        onTabStateUpdate(
                            tabId,
                            null,
                            null,
                            progress < 100,
                            progress.coerceIn(0, 100),
                            null,
                            null,
                            null,
                            false
                        )
                    }
                }

                override fun onSecurityChange(
                    session: GeckoSession,
                    securityInfo: GeckoSession.ProgressDelegate.SecurityInformation
                ) {
                    mainHandler.post {
                        onTabStateUpdate(
                            tabId,
                            null,
                            null,
                            null,
                            null,
                            null,
                            null,
                            securityInfo.isSecure,
                            false
                        )
                    }
                }
            }

            navigationDelegate = object : GeckoSession.NavigationDelegate {
                override fun onLocationChange(
                    session: GeckoSession,
                    url: String?,
                    perms: List<GeckoSession.PermissionDelegate.ContentPermission>,
                    hasUserGesture: Boolean
                ) {
                    val safeUrl = url.orEmpty()
                    val host = UrlResolver.hostFromUrl(safeUrl)
                    hostByTab[tabId] = host
                    urlByTab[tabId] = safeUrl
                    applyOverridesToSession(session, host, tabId)
                    mainHandler.post {
                        onTabStateUpdate(
                            tabId,
                            safeUrl,
                            null,
                            null,
                            null,
                            null,
                            null,
                            safeUrl.startsWith("https://", ignoreCase = true),
                            false
                        )
                    }
                }

                override fun onCanGoBack(session: GeckoSession, canGoBack: Boolean) {
                    mainHandler.post {
                        onTabStateUpdate(tabId, null, null, null, null, canGoBack, null, null, false)
                    }
                }

                override fun onCanGoForward(session: GeckoSession, canGoForward: Boolean) {
                    mainHandler.post {
                        onTabStateUpdate(tabId, null, null, null, null, null, canGoForward, null, false)
                    }
                }

                override fun onLoadRequest(
                    session: GeckoSession,
                    request: GeckoSession.NavigationDelegate.LoadRequest
                ): GeckoResult<AllowOrDeny> {
                    val target = request.uri.trim()
                    val scheme = runCatching { Uri.parse(target).scheme?.lowercase().orEmpty() }.getOrDefault("")
                    return when {
                        scheme in setOf("http", "https", "about", "data", "blob", "moz-extension") -> {
                            if (scheme == "http" || scheme == "https") {
                                applyOverridesToSession(session, UrlResolver.hostFromUrl(target), tabId)
                            }
                            GeckoResult.allow()
                        }
                        UrlResolver.isPromptableExternalScheme(scheme) -> {
                            val ext = UrlResolver.buildExternalIntentPrompt(appContext, target)
                            if (ext != null) {
                                if (ext.launchIntent == null && !ext.fallbackUrl.isNullOrBlank()) {
                                    // Uninstalled app with safe browser_fallback_url -> load cleanly in Meru
                                    mainHandler.post { session.loadUri(ext.fallbackUrl) }
                                } else {
                                    mainHandler.post { onExternalSchemePrompt(ext) }
                                }
                            }
                            GeckoResult.deny()
                        }
                        else -> GeckoResult.deny()
                    }
                }

                override fun onNewSession(
                    session: GeckoSession,
                    uri: String
                ): GeckoResult<GeckoSession> {
                    val result = GeckoResult<GeckoSession>()
                    val openNew = {
                        runCatching {
                            val openInBackground = openTabsInBackgroundProvider() && !UrlResolver.isBlankUrl(uri)
                            val newTabId = onNewWindowRequested(tabId, uri, isPrivate, openInBackground)
                            val newSession = getOrCreateSession(newTabId, isPrivate)
                            if (!openInBackground) {
                                setActiveTab(newTabId)
                            }
                            result.complete(newSession)
                        }.onFailure { err ->
                            result.completeExceptionally(err)
                        }
                    }
                    if (Looper.myLooper() == Looper.getMainLooper()) {
                        openNew()
                    } else {
                        mainHandler.post { openNew() }
                    }
                    return result
                }

                override fun onLoadError(
                    session: GeckoSession,
                    uri: String?,
                    error: WebRequestError
                ): GeckoResult<String>? {
                    val targetUri = uri.orEmpty().ifBlank { urlByTab[tabId].orEmpty() }
                    val mapped = mapWebRequestError(targetUri, error)
                    mainHandler.post { onLoadError(tabId, mapped) }
                    return GeckoResult.fromValue(null)
                }
            }

            contentBlockingDelegate = object : ContentBlocking.Delegate {
                override fun onContentBlocked(
                    session: GeckoSession,
                    event: ContentBlocking.BlockEvent
                ) {
                    mainHandler.post { onTrackerBlocked(tabId) }
                }
            }

            permissionDelegate = object : GeckoSession.PermissionDelegate {
                override fun onAndroidPermissionsRequest(
                    session: GeckoSession,
                    permissions: Array<out String>?,
                    callback: GeckoSession.PermissionDelegate.Callback
                ) {
                    val requested = permissions?.filter { it.isNotBlank() }.orEmpty()
                    if (requested.isEmpty()) {
                        callback.grant()
                        return
                    }
                    val missing = requested.filter { perm ->
                        ContextCompat.checkSelfPermission(appContext, perm) != PackageManager.PERMISSION_GRANTED
                    }
                    if (missing.isEmpty()) {
                        callback.grant()
                        return
                    }
                    mainHandler.post {
                        onAndroidPermissionsRequested(missing) { granted ->
                            if (granted) callback.grant() else callback.reject()
                        }
                    }
                }

                override fun onContentPermissionRequest(
                    session: GeckoSession,
                    perm: GeckoSession.PermissionDelegate.ContentPermission
                ): GeckoResult<Int> {
                    val media = mediaSettingsProvider()
                    return when (perm.permission) {
                        GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_INAUDIBLE -> {
                            val allowed = media.autoplayPolicy != AutoplayPolicy.BLOCK_ALL
                            GeckoResult.fromValue(
                                if (allowed) {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                } else {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                }
                            )
                        }

                        GeckoSession.PermissionDelegate.PERMISSION_AUTOPLAY_AUDIBLE -> {
                            val allowed = media.autoplayPolicy == AutoplayPolicy.ALLOW_ALL
                            GeckoResult.fromValue(
                                if (allowed) {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                } else {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                }
                            )
                        }

                        GeckoSession.PermissionDelegate.PERMISSION_MEDIA_KEY_SYSTEM_ACCESS -> {
                            GeckoResult.fromValue(
                                if (media.protectedMediaDrmEnabled) {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                } else {
                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                }
                            )
                        }

                        GeckoSession.PermissionDelegate.PERMISSION_STORAGE_ACCESS -> {
                            GeckoResult.fromValue(
                                GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                            )
                        }

                        else -> {
                            val result = GeckoResult<Int>()
                            val uri = perm.uri.orEmpty()
                            val host = UrlResolver.hostFromUrl(uri).ifBlank { uri.ifBlank { "This website" } }
                            val label: String
                            val kind: SitePermissionKind
                            val androidPerms: List<String>
                            val allowPartial: Boolean
                            when (perm.permission) {
                                GeckoSession.PermissionDelegate.PERMISSION_GEOLOCATION -> {
                                    label = "your location"
                                    kind = SitePermissionKind.LOCATION
                                    androidPerms = listOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                    allowPartial = true
                                }
                                GeckoSession.PermissionDelegate.PERMISSION_DESKTOP_NOTIFICATION -> {
                                    label = "notifications"
                                    kind = SitePermissionKind.NOTIFICATIONS
                                    androidPerms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        listOf(Manifest.permission.POST_NOTIFICATIONS)
                                    } else {
                                        emptyList()
                                    }
                                    allowPartial = false
                                }
                                GeckoSession.PermissionDelegate.PERMISSION_PERSISTENT_STORAGE -> {
                                    label = "persistent offline storage"
                                    kind = SitePermissionKind.STORAGE
                                    androidPerms = emptyList()
                                    allowPartial = false
                                }
                                GeckoSession.PermissionDelegate.PERMISSION_XR -> {
                                    label = "XR / VR devices"
                                    kind = SitePermissionKind.OTHER
                                    androidPerms = emptyList()
                                    allowPartial = false
                                }
                                else -> {
                                    label = "a site permission"
                                    kind = SitePermissionKind.OTHER
                                    androidPerms = emptyList()
                                    allowPartial = false
                                }
                            }
                            mainHandler.post {
                                onSitePermissionPrompt(
                                    PendingSitePermission(
                                        uri = uri,
                                        host = host,
                                        permissionLabel = label,
                                        kind = kind,
                                        requiredAndroidPermissions = androidPerms,
                                        allowPartialAndroidGrant = allowPartial,
                                        onDecision = { allowed ->
                                            result.complete(
                                                if (allowed) {
                                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_ALLOW
                                                } else {
                                                    GeckoSession.PermissionDelegate.ContentPermission.VALUE_DENY
                                                }
                                            )
                                        }
                                    )
                                )
                            }
                            result
                        }
                    }
                }

                override fun onMediaPermissionRequest(
                    session: GeckoSession,
                    uri: String,
                    video: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                    audio: Array<out GeckoSession.PermissionDelegate.MediaSource>?,
                    callback: GeckoSession.PermissionDelegate.MediaCallback
                ) {
                    val selectedVideo = video?.firstOrNull()
                    val selectedAudio = audio?.firstOrNull()
                    if (selectedVideo == null && selectedAudio == null) {
                        callback.reject()
                        return
                    }
                    val host = UrlResolver.hostFromUrl(uri).ifBlank { uri.ifBlank { "This website" } }
                    val (label, kind) = when {
                        selectedVideo != null && selectedAudio != null ->
                            "camera and microphone" to SitePermissionKind.CAMERA_AND_MIC
                        selectedVideo != null ->
                            "camera" to SitePermissionKind.CAMERA
                        else ->
                            "microphone" to SitePermissionKind.MICROPHONE
                    }
                    val androidPerms = buildList {
                        if (selectedVideo != null) add(Manifest.permission.CAMERA)
                        if (selectedAudio != null) add(Manifest.permission.RECORD_AUDIO)
                    }
                    mainHandler.post {
                        onSitePermissionPrompt(
                            PendingSitePermission(
                                uri = uri,
                                host = host,
                                permissionLabel = label,
                                kind = kind,
                                requiredAndroidPermissions = androidPerms,
                                onDecision = { allowed ->
                                    if (allowed) {
                                        callback.grant(selectedVideo, selectedAudio)
                                    } else {
                                        callback.reject()
                                    }
                                }
                            )
                        )
                    }
                }
            }

            promptDelegate = createPromptDelegate(tabId, isPrivate)

            mediaSessionDelegate = object : MediaSession.Delegate {
                override fun onActivated(session: GeckoSession, mediaSession: MediaSession) {
                    mediaSessionsByTab[tabId] = mediaSession
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = true) { prev ->
                        prev.copy(
                            tabId = tabId,
                            isActive = true,
                            isPrivate = isPrivate,
                            host = hostByTab[tabId].orEmpty(),
                            title = prev.title.ifBlank { titleByTab[tabId].orEmpty() }
                        )
                    }
                    refreshSessionActiveFlags()
                }

                override fun onDeactivated(session: GeckoSession, mediaSession: MediaSession) {
                    if (mediaSessionsByTab[tabId] === mediaSession) {
                        clearMediaStateForTab(tabId)
                    }
                }

                override fun onMetadata(
                    session: GeckoSession,
                    mediaSession: MediaSession,
                    meta: MediaSession.Metadata
                ) {
                    mediaSessionsByTab[tabId] = mediaSession
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = currentMediaTabId == null) { prev ->
                        prev.copy(
                            tabId = tabId,
                            isActive = true,
                            isPrivate = isPrivate,
                            title = meta.title?.takeIf { it.isNotBlank() }
                                ?: prev.title.ifBlank { titleByTab[tabId].orEmpty() },
                            artist = meta.artist?.takeIf { it.isNotBlank() }
                                ?: meta.album?.takeIf { it.isNotBlank() }
                                ?: hostByTab[tabId].orEmpty(),
                            host = hostByTab[tabId].orEmpty()
                        )
                    }
                    if (!isPrivate) {
                        runCatching {
                            meta.artwork?.getBitmap(256)?.accept(
                                { bmp ->
                                    if (bmp != null && !bmp.isRecycled && mediaSessionsByTab[tabId] === mediaSession) {
                                        updateMediaStateForTab(tabId, isPrivate, makeCurrent = false) { prev ->
                                            prev.copy(artwork = bmp)
                                        }
                                    }
                                },
                                { _ -> }
                            )
                        }
                    }
                }

                override fun onFeatures(
                    session: GeckoSession,
                    mediaSession: MediaSession,
                    features: Long
                ) {
                    mediaSessionsByTab[tabId] = mediaSession
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = false) { prev ->
                        prev.copy(features = features)
                    }
                }

                override fun onPlay(session: GeckoSession, mediaSession: MediaSession) {
                    mediaSessionsByTab[tabId] = mediaSession
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = true) { prev ->
                        prev.copy(
                            tabId = tabId,
                            isActive = true,
                            isPlaying = true,
                            isPrivate = isPrivate,
                            host = hostByTab[tabId].orEmpty(),
                            title = prev.title.ifBlank { titleByTab[tabId].orEmpty() }
                        )
                    }
                    refreshSessionActiveFlags()
                }

                override fun onPause(session: GeckoSession, mediaSession: MediaSession) {
                    mediaSessionsByTab[tabId] = mediaSession
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = false) { prev ->
                        prev.copy(isPlaying = false)
                    }
                }

                override fun onStop(session: GeckoSession, mediaSession: MediaSession) {
                    if (mediaSessionsByTab[tabId] === mediaSession) {
                        clearMediaStateForTab(tabId)
                    }
                }

                override fun onPositionState(
                    session: GeckoSession,
                    mediaSession: MediaSession,
                    state: MediaSession.PositionState
                ) {
                    val durationMs = if (state.duration.isFinite() && state.duration > 0.0) {
                        (state.duration * 1000.0).toLong()
                    } else {
                        -1L
                    }
                    val positionMs = if (state.position.isFinite() && state.position >= 0.0) {
                        (state.position * 1000.0).toLong()
                    } else {
                        0L
                    }
                    val rate = if (state.playbackRate.isFinite() && state.playbackRate > 0.0) {
                        state.playbackRate.toFloat()
                    } else {
                        1f
                    }
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = false) { prev ->
                        prev.copy(
                            durationMs = durationMs,
                            positionMs = positionMs,
                            playbackRate = rate
                        )
                    }
                }

                override fun onFullscreen(
                    session: GeckoSession,
                    mediaSession: MediaSession,
                    enabled: Boolean,
                    meta: MediaSession.ElementMetadata?
                ) {
                    val w = meta?.width?.toInt()?.coerceAtLeast(0) ?: 0
                    val h = meta?.height?.toInt()?.coerceAtLeast(0) ?: 0
                    val hasVideo = (meta?.videoTrackCount ?: 0) > 0 || (w > 0 && h > 0) || enabled
                    updateMediaStateForTab(tabId, isPrivate, makeCurrent = enabled) { prev ->
                        prev.copy(
                            hasVideo = hasVideo || prev.hasVideo,
                            videoWidth = if (w > 0) w else prev.videoWidth,
                            videoHeight = if (h > 0) h else prev.videoHeight
                        )
                    }
                    mainHandler.post {
                        onFullScreenChanged(tabId, enabled, w, h)
                    }
                }
            }
        }

        session.open(ensureRuntime())
        lastUsedAtByTab[tabId] = System.currentTimeMillis()
        session.setActive(tabId == activeTabId && !appInBackground)
        builtInExtension?.let { ext -> attachExtensionDelegate(tabId, session, ext) }
        sessions[tabId] = session
        onSessionCreated(tabId, session)
        if (tabId == activeTabId) {
            onActiveSessionChanged(tabId, session)
        }
        evictStaleBackgroundSessionsIfNeeded(excludeTabId = tabId)
        return session
    }

    private fun evictStaleBackgroundSessionsIfNeeded(excludeTabId: String) {
        val evictable = sessions.entries
            .filter { (id, session) ->
                id != excludeTabId &&
                    id != activeTabId &&
                    !id.startsWith("webapp_") &&
                    !session.settings.usePrivateMode &&
                    !mediaSessionsByTab.containsKey(id) &&
                    attachedViewsBySession[session]?.get() == null
            }
            .sortedBy { (id, _) -> lastUsedAtByTab[id] ?: 0L }

        val overflow = evictable.size - MAX_LIVE_BACKGROUND_REGULAR_SESSIONS
        if (overflow <= 0) return

        evictable.take(overflow).forEach { (evictId, _) ->
            val lastUrl = urlByTab[evictId].orEmpty()
            closeTabSession(evictId)
            if (lastUrl.isNotBlank() && !UrlResolver.isBlankUrl(lastUrl)) {
                mainHandler.post { onSessionEvictedForMemory(evictId, lastUrl) }
            }
        }
    }

    private fun recoverContentProcess(tabId: String, session: GeckoSession, reason: String) {
        val now = System.currentTimeMillis()
        val (lastTs, count) = recoveryTimestampsByTab[tabId] ?: (0L to 0)
        val recentCount = if (now - lastTs < 15_000L) count + 1 else 1
        recoveryTimestampsByTab[tabId] = now to recentCount

        portsByTab.remove(tabId)?.let { runCatching { it.disconnect() } }
        val lastUrl = urlByTab[tabId].orEmpty()

        if (recentCount > 2) {
            mainHandler.post {
                onTabStateUpdate(tabId, null, null, false, 0, null, null, null, false)
                onSessionProcessEvent("Tab process $reason repeatedly. Tap reload to retry.")
            }
            return
        }

        mainHandler.post {
            if (sessions[tabId] !== session) return@post
            runCatching {
                if (!session.isOpen) {
                    session.open(ensureRuntime())
                }
                applyOverridesToSession(session, hostByTab[tabId].orEmpty(), tabId)
                session.setActive(tabId == activeTabId && !appInBackground)
                builtInExtension?.let { ext -> attachExtensionDelegate(tabId, session, ext) }
                // Re-bind the attached GeckoView display cleanly if this tab is currently visible
                attachedViewsBySession[session]?.get()?.let { gv ->
                    runCatching {
                        if (gv.session === session) {
                            gv.releaseSession()
                        }
                        gv.setSession(session)
                        lastClearColorBySession[session]?.let { color ->
                            session.compositorController.setClearColor(color)
                        }
                        gv.requestLayout()
                    }
                }
                if (lastUrl.isNotBlank() && !UrlResolver.isBlankUrl(lastUrl)) {
                    session.loadUri(lastUrl)
                }
                onSessionProcessEvent("Recovered tab after content process $reason")
            }.onFailure {
                onTabStateUpdate(tabId, null, null, false, 0, null, null, null, false)
            }
        }
    }

    fun syncCompositorClearColor(session: GeckoSession, clearColor: Int) {
        if (lastClearColorBySession[session] == clearColor) return
        lastClearColorBySession[session] = clearColor
        if (session.isOpen) {
            runCatching { session.compositorController.setClearColor(clearColor) }
        }
    }

    fun attachSessionToView(geckoView: GeckoView, session: GeckoSession, clearColor: Int? = null) {
        if (!session.isOpen) {
            session.open(ensureRuntime())
        }
        val previousOwner = attachedViewsBySession[session]?.get()
        if (previousOwner != null && previousOwner !== geckoView) {
            runCatching {
                if (previousOwner.session === session) {
                    previousOwner.releaseSession()
                }
            }
        }
        if (geckoView.session !== session) {
            runCatching { geckoView.releaseSession() }
            geckoView.setSession(session)
            if (clearColor != null) {
                lastClearColorBySession[session] = clearColor
                runCatching { session.compositorController.setClearColor(clearColor) }
            }
        } else if (clearColor != null) {
            syncCompositorClearColor(session, clearColor)
        }
        attachedViewsBySession[session] = WeakReference(geckoView)
        if (!appInBackground) {
            val activeSession = activeTabId?.let { sessions[it] }
            if (activeSession === session) {
                runCatching { session.setActive(true) }
            }
        }
    }

    fun detachView(geckoView: GeckoView) {
        val currentSession = geckoView.session
        runCatching { geckoView.releaseSession() }
        if (currentSession != null && attachedViewsBySession[currentSession]?.get() === geckoView) {
            attachedViewsBySession.remove(currentSession)
        }
    }

    fun onConfigurationChanged() {
        runCatching { sharedRuntime?.orientationChanged() }
    }

    fun onAppForegrounded() {
        appInBackground = false
        runCatching { sharedRuntime?.orientationChanged() }
        refreshSessionActiveFlags()
        val id = activeTabId ?: return
        val session = sessions[id] ?: return
        runCatching {
            if (!session.isOpen) {
                session.open(ensureRuntime())
                applyOverridesToSession(session, hostByTab[id].orEmpty(), id)
                val lastUrl = urlByTab[id].orEmpty()
                if (lastUrl.isNotBlank() && !UrlResolver.isBlankUrl(lastUrl)) {
                    session.loadUri(lastUrl)
                }
            }
            session.setActive(true)
            attachedViewsBySession[session]?.get()?.let { gv ->
                if (gv.session !== session) {
                    runCatching { gv.releaseSession() }
                    gv.setSession(session)
                }
                lastClearColorBySession[session]?.let { color ->
                    runCatching { session.compositorController.setClearColor(color) }
                }
                gv.requestLayout()
            }
        }
    }

    fun onAppBackgrounded(inPictureInPicture: Boolean) {
        if (inPictureInPicture) {
            appInBackground = false
            runCatching { sharedRuntime?.orientationChanged() }
            refreshSessionActiveFlags()
            return
        }
        appInBackground = true
        refreshSessionActiveFlags()
    }

    fun captureTabThumbnail(tabId: String, maxWidthPx: Int = 360, onCaptured: (Bitmap) -> Unit) {
        val session = sessions[tabId] ?: return
        val geckoView = attachedViewsBySession[session]?.get() ?: return
        if (geckoView.width <= 0 || geckoView.height <= 0) return
        runCatching {
            geckoView.capturePixels().accept(
                { rawBitmap ->
                    if (rawBitmap == null || rawBitmap.isRecycled || rawBitmap.width <= 0 || rawBitmap.height <= 0) {
                        return@accept
                    }
                    val scaled = if (rawBitmap.width > maxWidthPx) {
                        val ratio = maxWidthPx.toFloat() / rawBitmap.width.toFloat()
                        val targetHeight = (rawBitmap.height * ratio).toInt().coerceAtLeast(1)
                        val resized = Bitmap.createScaledBitmap(rawBitmap, maxWidthPx, targetHeight, true)
                        if (resized !== rawBitmap) rawBitmap.recycle()
                        resized
                    } else {
                        rawBitmap
                    }
                    mainHandler.post { onCaptured(scaled) }
                },
                { _ ->
                    // Ignore capture failures when surface is transitioning
                }
            )
        }
    }

    fun isTabScrolledToTop(tabId: String): Boolean {
        return (scrollYByTab[tabId] ?: 0) <= 4
    }

    fun setActiveTab(tabId: String?) {
        activeTabId = tabId
        if (tabId != null) {
            lastUsedAtByTab[tabId] = System.currentTimeMillis()
        }
        refreshSessionActiveFlags()
        onActiveSessionChanged(tabId, tabId?.let { sessions[it] })
    }

    private fun refreshSessionActiveFlags() {
        val currentActive = activeTabId
        val allowBackgroundAudio = mediaSettingsProvider().backgroundAudioPlayback
        sessions.forEach { (id, session) ->
            runCatching {
                if (session.isOpen) {
                    val isForegroundActive = !appInBackground && id == currentActive
                    val keepForBackgroundMedia = allowBackgroundAudio && mediaSessionsByTab.containsKey(id)
                    session.setActive(isForegroundActive || keepForBackgroundMedia)
                }
            }
        }
    }

    private fun updateMediaStateForTab(
        tabId: String,
        isPrivate: Boolean,
        makeCurrent: Boolean,
        transform: (ActiveMediaState) -> ActiveMediaState
    ) {
        val base = mediaStatesByTab[tabId] ?: ActiveMediaState(
            tabId = tabId,
            isActive = true,
            isPrivate = isPrivate,
            host = hostByTab[tabId].orEmpty(),
            title = titleByTab[tabId].orEmpty()
        )
        val updated = transform(base)
        mediaStatesByTab[tabId] = updated
        if (makeCurrent || currentMediaTabId == null || currentMediaTabId == tabId) {
            currentMediaTabId = tabId
            mainHandler.post { onMediaStateChanged(updated) }
        }
    }

    private fun clearMediaStateForTab(tabId: String) {
        mediaSessionsByTab.remove(tabId)
        mediaStatesByTab.remove(tabId)
        if (currentMediaTabId == tabId) {
            val fallbackEntry = mediaStatesByTab.entries.firstOrNull { it.value.isPlaying }
                ?: mediaStatesByTab.entries.firstOrNull()
            currentMediaTabId = fallbackEntry?.key
            val nextState = fallbackEntry?.value ?: ActiveMediaState()
            mainHandler.post { onMediaStateChanged(nextState) }
        }
        refreshSessionActiveFlags()
    }

    fun exitFullscreen(tabId: String) {
        runCatching { sessions[tabId]?.exitFullScreen() }
    }

    fun mediaPlay(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.play() }
    }

    fun mediaPause(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.pause() }
    }

    fun mediaStop(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.stop() }
        clearMediaStateForTab(target)
    }

    fun mediaSeekTo(positionSeconds: Double, tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.seekTo(positionSeconds.coerceAtLeast(0.0), false) }
    }

    fun mediaSeekForward(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.seekForward() }
    }

    fun mediaSeekBackward(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.seekBackward() }
    }

    fun mediaNextTrack(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.nextTrack() }
    }

    fun mediaPreviousTrack(tabId: String? = currentMediaTabId) {
        val target = tabId ?: return
        runCatching { mediaSessionsByTab[target]?.previousTrack() }
    }

    fun pauseAllPlayingMedia() {
        mediaSessionsByTab.values.forEach { ms ->
            runCatching { ms.pause() }
        }
    }

    fun setPlaybackSpeed(tabId: String, speed: Float) {
        val port = portsByTab[tabId] ?: return
        runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "set_playback_speed")
                    put("speed", speed.toDouble())
                }
            )
        }
    }

    fun seekMediaByDelta(tabId: String, deltaSeconds: Double) {
        val port = portsByTab[tabId]
        if (port != null) {
            runCatching {
                port.postMessage(
                    JSONObject().apply {
                        put("type", "seek_media_delta")
                        put("deltaSeconds", deltaSeconds)
                    }
                )
            }
        } else {
            val state = mediaStatesByTab[tabId] ?: return
            val targetSec = ((state.positionMs / 1000.0) + deltaSeconds).coerceAtLeast(0.0)
            mediaSeekTo(targetSec, tabId)
        }
    }

    private fun applyOverridesToSession(session: GeckoSession, host: String, tabId: String? = null) {
        val privacy = privacySettingsProvider()
        val shieldsUp = cosmeticRulesEngine.isSiteShieldsUp(host, privacy)
        val spoofChrome = cosmeticRulesEngine.shouldSpoofChromeUa(host, privacy)
        val desktopMode = if (tabId != null) desktopModeByTab[tabId] == true else false
        session.settings.useTrackingProtection = shieldsUp
        session.settings.userAgentMode = if (desktopMode) {
            GeckoSessionSettings.USER_AGENT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.USER_AGENT_MODE_MOBILE
        }
        session.settings.viewportMode = if (desktopMode) {
            GeckoSessionSettings.VIEWPORT_MODE_DESKTOP
        } else {
            GeckoSessionSettings.VIEWPORT_MODE_MOBILE
        }
        session.settings.userAgentOverride = when {
            desktopMode -> null
            spoofChrome -> UrlResolver.CHROME_ANDROID_UA
            privacy.randomizeUserAgent -> UserAgentPool.getActiveUserAgent(privacy)
            else -> null
        }
    }

    fun setDesktopMode(tabId: String, enabled: Boolean) {
        desktopModeByTab[tabId] = enabled
        val session = sessions[tabId] ?: return
        val host = hostByTab[tabId].orEmpty()
        applyOverridesToSession(session, host, tabId)
    }

    fun syncSessionOverrides(tabId: String) {
        val session = sessions[tabId] ?: return
        val host = hostByTab[tabId].orEmpty()
        applyOverridesToSession(session, host, tabId)
    }

    fun applyForceDarkWebsites(enabled: Boolean) {
        sharedRuntime?.let { rt ->
            runCatching {
                rt.settings.setPreferredColorScheme(
                    if (enabled) GeckoRuntimeSettings.COLOR_SCHEME_DARK
                    else GeckoRuntimeSettings.COLOR_SCHEME_SYSTEM
                )
            }
        }
        sessions.keys.forEach { tabId ->
            pushForceDarkToTab(tabId, enabled)
        }
    }

    fun pushForceDarkToTab(tabId: String, enabled: Boolean = forceDarkWebsitesProvider()) {
        val port = portsByTab[tabId] ?: return
        runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "apply_force_dark")
                    put("enabled", enabled)
                }
            )
        }
    }

    fun pushPrivacyGuardsToTab(tabId: String, privacy: PrivacySettings = privacySettingsProvider()) {
        val port = portsByTab[tabId] ?: return
        runCatching {
            port.postMessage(
                GeckoPrivacyConfigWriter.buildExtensionPrivacyPayload(
                    privacy = privacy,
                    type = "apply_privacy_guards"
                )
            )
        }
    }

    fun pushMediaSettingsToTab(tabId: String, media: MediaSettings = mediaSettingsProvider()) {
        val port = portsByTab[tabId] ?: return
        runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "apply_media_settings")
                    put("autoDetectStreams", media.mediaGrabberAutoDetect)
                    put("defaultPlaybackSpeed", media.defaultPlaybackSpeed.toDouble())
                    put("backgroundAudioPlayback", media.backgroundAudioPlayback)
                }
            )
        }
    }

    fun pushCosmeticsToTab(tabId: String) {
        val port = portsByTab[tabId] ?: return
        val host = hostByTab[tabId].orEmpty()
        val privacy = privacySettingsProvider()
        val css = cosmeticRulesEngine.buildCosmeticCss(host, privacy)
        runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "apply_cosmetics")
                    put("css", css)
                }
            )
        }
        pushForceDarkToTab(tabId)
        pushPrivacyGuardsToTab(tabId, privacy)
        pushMediaSettingsToTab(tabId)
    }

    fun injectCustomCss(tabId: String, css: String): Boolean {
        val port = portsByTab[tabId] ?: return false
        return runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "inject_css")
                    put("css", css)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun resetCustomCss(tabId: String): Boolean {
        val port = portsByTab[tabId] ?: return false
        return runCatching {
            port.postMessage(JSONObject().apply { put("type", "reset_css") })
            true
        }.getOrDefault(false)
    }

    fun evaluateJavaScript(tabId: String, code: String): Boolean {
        val port = portsByTab[tabId] ?: return false
        return runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "eval_js")
                    put("code", code)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun rescanMedia(tabId: String) {
        val port = portsByTab[tabId] ?: return
        runCatching {
            port.postMessage(JSONObject().apply { put("type", "rescan_media") })
        }
    }

    fun setReaderMode(tabId: String, enabled: Boolean, isDark: Boolean): Boolean {
        val port = portsByTab[tabId] ?: return false
        return runCatching {
            port.postMessage(
                JSONObject().apply {
                    put("type", "toggle_reader_mode")
                    put("enabled", enabled)
                    put("dark", isDark)
                }
            )
            true
        }.getOrDefault(false)
    }

    fun saveTabAsPdf(
        tabId: String,
        onStreamReady: (InputStream) -> Unit,
        onError: (String) -> Unit
    ) {
        val session = sessions[tabId]
        if (session == null || !session.isOpen) {
            onError("Open a webpage to save as PDF")
            return
        }
        runCatching {
            session.saveAsPdf().accept(
                { stream ->
                    if (stream != null) {
                        onStreamReady(stream)
                    } else {
                        mainHandler.post { onError("PDF export returned empty document") }
                    }
                },
                { err ->
                    mainHandler.post { onError(err?.message ?: "Failed to generate PDF") }
                }
            )
        }.onFailure { err ->
            onError(err.message ?: "Failed to start PDF export")
        }
    }

    fun loadUrl(
        tabId: String,
        isPrivate: Boolean,
        url: String,
        contextId: String? = null
    ) {
        val session = getOrCreateSession(tabId, isPrivate, contextId)
        val host = UrlResolver.hostFromUrl(url)
        hostByTab[tabId] = host
        urlByTab[tabId] = url
        applyOverridesToSession(session, host, tabId)
        session.loadUri(url)
    }

    fun goBack(tabId: String) {
        sessions[tabId]?.goBack()
    }

    fun goForward(tabId: String) {
        sessions[tabId]?.goForward()
    }

    fun reload(tabId: String) {
        syncSessionOverrides(tabId)
        sessions[tabId]?.reload()
    }

    fun stop(tabId: String) {
        sessions[tabId]?.stop()
    }

    fun findInPage(tabId: String, query: String, backwards: Boolean = false) {
        val session = sessions[tabId] ?: return
        if (query.isBlank()) {
            session.finder.clear()
            onFindResult(tabId, 0, 0)
            return
        }
        val flags = if (backwards) GeckoSession.FINDER_FIND_BACKWARDS else 0
        session.finder.find(query, flags).accept(
            { result ->
                mainHandler.post {
                    if (result != null && result.found) {
                        onFindResult(tabId, result.current, result.total)
                    } else {
                        onFindResult(tabId, 0, 0)
                    }
                }
            },
            { _ ->
                mainHandler.post { onFindResult(tabId, 0, 0) }
            }
        )
    }

    fun clearFind(tabId: String) {
        sessions[tabId]?.finder?.clear()
    }

    fun clearSiteDataForHost(host: String) {
        if (host.isBlank()) return
        runCatching {
            ensureRuntime().storageController.clearDataFromHost(
                host,
                StorageController.ClearFlags.ALL_CACHES or
                    StorageController.ClearFlags.COOKIES or
                    StorageController.ClearFlags.DOM_STORAGES
            )
        }
    }

    fun clearWebAppData(host: String, contextId: String?) {
        runCatching {
            val storage = ensureRuntime().storageController
            if (!contextId.isNullOrBlank()) {
                storage.clearDataForSessionContext(contextId)
            } else if (host.isNotBlank()) {
                storage.clearDataFromHost(
                    host,
                    StorageController.ClearFlags.ALL_CACHES or
                        StorageController.ClearFlags.COOKIES or
                        StorageController.ClearFlags.DOM_STORAGES
                )
            }
        }
    }

    fun clearBrowsingData(clearCache: Boolean, clearCookiesAndSiteData: Boolean) {
        var flags = 0L
        if (clearCache) {
            flags = flags or StorageController.ClearFlags.ALL_CACHES
        }
        if (clearCookiesAndSiteData) {
            flags = flags or StorageController.ClearFlags.COOKIES or StorageController.ClearFlags.DOM_STORAGES
        }
        if (flags == 0L) return
        runCatching {
            ensureRuntime().storageController.clearData(flags)
        }
    }

    fun clearAllBrowsingData() {
        clearBrowsingData(clearCache = true, clearCookiesAndSiteData = true)
    }

    private fun releaseSessionResources(session: GeckoSession) {
        lastClearColorBySession.remove(session)
        attachedViewsBySession.remove(session)?.get()?.let { view ->
            runCatching {
                if (view.session === session) view.releaseSession()
            }
        }
        runCatching {
            if (session.isOpen) {
                session.setActive(false)
                session.stop()
                session.close()
            }
        }
        runCatching {
            session.contentDelegate = null
            session.progressDelegate = null
            session.navigationDelegate = null
            session.scrollDelegate = null
            session.permissionDelegate = null
            session.promptDelegate = null
            session.contentBlockingDelegate = null
            session.mediaSessionDelegate = null
            session.historyDelegate = null
        }
    }

    fun closeTabSession(tabId: String) {
        if (activeTabId == tabId) {
            activeTabId = null
        }
        clearMediaStateForTab(tabId)
        portsByTab.remove(tabId)?.let { runCatching { it.disconnect() } }
        hostByTab.remove(tabId)
        titleByTab.remove(tabId)
        urlByTab.remove(tabId)
        desktopModeByTab.remove(tabId)
        scrollYByTab.remove(tabId)
        recoveryTimestampsByTab.remove(tabId)
        lastUsedAtByTab.remove(tabId)
        sessions.remove(tabId)?.let { session ->
            onSessionClosed(tabId, session)
            releaseSessionResources(session)
        }
    }

    fun closeAllSessions() {
        activeTabId = null
        mediaSessionsByTab.clear()
        mediaStatesByTab.clear()
        currentMediaTabId = null
        mainHandler.post { onMediaStateChanged(ActiveMediaState()) }
        portsByTab.values.forEach { port -> runCatching { port.disconnect() } }
        portsByTab.clear()
        hostByTab.clear()
        titleByTab.clear()
        urlByTab.clear()
        desktopModeByTab.clear()
        scrollYByTab.clear()
        recoveryTimestampsByTab.clear()
        lastUsedAtByTab.clear()
        attachedViewsBySession.values.forEach { ref ->
            ref.get()?.let { view -> runCatching { view.releaseSession() } }
        }
        attachedViewsBySession.clear()
        lastClearColorBySession.clear()
        val snapshot = sessions.entries.toList()
        sessions.clear()
        snapshot.forEach { (tabId, session) ->
            onSessionClosed(tabId, session)
            releaseSessionResources(session)
        }
    }

    private fun createPromptDelegate(tabId: String, isPrivate: Boolean): GeckoSession.PromptDelegate {
        fun hostLabel(): String = hostByTab[tabId].orEmpty().ifBlank { "This page" }

        return object : GeckoSession.PromptDelegate {
            override fun onAlertPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AlertPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Alert(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            message = prompt.message.orEmpty(),
                            onConfirm = { result.complete(prompt.dismiss()) },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onButtonPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ButtonPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Confirm(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            message = prompt.message.orEmpty(),
                            positiveLabel = "OK",
                            negativeLabel = "Cancel",
                            onConfirm = { accepted ->
                                val btn = if (accepted) {
                                    GeckoSession.PromptDelegate.ButtonPrompt.Type.POSITIVE
                                } else {
                                    GeckoSession.PromptDelegate.ButtonPrompt.Type.NEGATIVE
                                }
                                result.complete(prompt.confirm(btn))
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onTextPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.TextPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.TextInput(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            message = prompt.message.orEmpty(),
                            defaultValue = prompt.defaultValue.orEmpty(),
                            onConfirm = { text -> result.complete(prompt.confirm(text)) },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onAuthPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AuthPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val opts = prompt.authOptions
                val onlyPassword = (opts.flags and GeckoSession.PromptDelegate.AuthPrompt.AuthOptions.Flags.ONLY_PASSWORD) != 0
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.HttpAuth(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            message = prompt.message.orEmpty(),
                            defaultUsername = opts.username.orEmpty(),
                            defaultPassword = opts.password.orEmpty(),
                            onlyPassword = onlyPassword,
                            onConfirm = { username, password ->
                                if (onlyPassword) {
                                    result.complete(prompt.confirm(password))
                                } else {
                                    result.complete(prompt.confirm(username, password))
                                }
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onChoicePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ChoicePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val mode = when (prompt.type) {
                    GeckoSession.PromptDelegate.ChoicePrompt.Type.MULTIPLE -> WebChoiceMode.MULTIPLE
                    GeckoSession.PromptDelegate.ChoicePrompt.Type.SINGLE -> WebChoiceMode.SINGLE
                    else -> WebChoiceMode.MENU
                }
                val flattened = mutableListOf<WebPromptChoiceItem>()
                fun appendChoices(choices: Array<out GeckoSession.PromptDelegate.ChoicePrompt.Choice>?, indented: Boolean) {
                    choices?.forEach { choice ->
                        val children = choice.items
                        if (!children.isNullOrEmpty()) {
                            flattened.add(
                                WebPromptChoiceItem(
                                    id = choice.id,
                                    label = choice.label,
                                    disabled = choice.disabled,
                                    isGroupHeader = true
                                )
                            )
                            appendChoices(children, indented = true)
                        } else {
                            flattened.add(
                                WebPromptChoiceItem(
                                    id = choice.id,
                                    label = choice.label,
                                    selected = choice.selected,
                                    disabled = choice.disabled,
                                    separator = choice.separator,
                                    indented = indented
                                )
                            )
                        }
                    }
                }
                appendChoices(prompt.choices, indented = false)

                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Choice(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            message = prompt.message.orEmpty(),
                            mode = mode,
                            items = flattened,
                            onConfirmSingle = { selectedId ->
                                result.complete(prompt.confirm(selectedId))
                            },
                            onConfirmMultiple = { selectedIds ->
                                result.complete(prompt.confirm(selectedIds.toTypedArray()))
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onDateTimePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.DateTimePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val kind = when (prompt.type) {
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.TIME -> WebDateTimeKind.TIME
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.MONTH -> WebDateTimeKind.MONTH
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.WEEK -> WebDateTimeKind.WEEK
                    GeckoSession.PromptDelegate.DateTimePrompt.Type.DATETIME_LOCAL -> WebDateTimeKind.DATETIME_LOCAL
                    else -> WebDateTimeKind.DATE
                }
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.DateTime(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            kind = kind,
                            defaultValue = prompt.defaultValue.orEmpty(),
                            minValue = prompt.minValue.orEmpty(),
                            maxValue = prompt.maxValue.orEmpty(),
                            onConfirm = { formatted -> result.complete(prompt.confirm(formatted)) },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onFilePrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.FilePrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val allowMultiple = prompt.type == GeckoSession.PromptDelegate.FilePrompt.Type.MULTIPLE
                val mimeTypes = prompt.mimeTypes?.filterNotNull().orEmpty()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.FileUpload(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            allowMultiple = allowMultiple,
                            mimeTypes = mimeTypes,
                            onConfirmUris = { uris ->
                                runCatching {
                                    if (uris.isEmpty()) {
                                        result.complete(prompt.dismiss())
                                    } else if (allowMultiple) {
                                        result.complete(prompt.confirm(appContext, uris.toTypedArray()))
                                    } else {
                                        result.complete(prompt.confirm(appContext, uris.first()))
                                    }
                                }.onFailure {
                                    result.complete(prompt.dismiss())
                                }
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onColorPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.ColorPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.ColorPicker(
                            host = hostLabel(),
                            title = prompt.title.orEmpty(),
                            defaultHex = prompt.defaultValue.orEmpty(),
                            onConfirm = { hex -> result.complete(prompt.confirm(hex)) },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onBeforeUnloadPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.BeforeUnloadPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Confirm(
                            host = hostLabel(),
                            title = "Leave this page?",
                            message = "Changes you made on ${hostLabel()} may not be saved.",
                            positiveLabel = "Leave",
                            negativeLabel = "Stay",
                            onConfirm = { leave ->
                                result.complete(
                                    prompt.confirm(if (leave) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                                )
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onRepostConfirmPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.RepostConfirmPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Confirm(
                            host = hostLabel(),
                            title = "Resend form data?",
                            message = "Reloading this page will repeat the previous form submission.",
                            positiveLabel = "Resend",
                            negativeLabel = "Cancel",
                            onConfirm = { resend ->
                                result.complete(
                                    prompt.confirm(if (resend) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                                )
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onPopupPrompt(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.PopupPrompt
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                mainHandler.post {
                    onWebPrompt(
                        PendingWebPrompt.Popup(
                            host = hostLabel(),
                            targetUri = prompt.targetUri.orEmpty(),
                            onConfirm = { allow ->
                                result.complete(
                                    prompt.confirm(if (allow) AllowOrDeny.ALLOW else AllowOrDeny.DENY)
                                )
                            },
                            onDismiss = { result.complete(prompt.dismiss()) }
                        )
                    )
                }
                return result
            }

            override fun onLoginSave(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AutocompleteRequest<Autocomplete.LoginSaveOption>
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                // Strictly never prompt to save credentials in Private Mode or when saving is disabled
                if (isPrivate || !passwordManagerSettingsProvider().offerToSavePasswords) {
                    return GeckoResult.fromValue(prompt.dismiss())
                }
                val candidateOption = prompt.options.firstOrNull()
                    ?: return GeckoResult.fromValue(prompt.dismiss())
                val entry = candidateOption.value
                val rawOrigin = entry.origin.ifBlank { urlByTab[tabId].orEmpty() }
                val normalizedOrigin = MeruPasswordVault.normalizeOrigin(rawOrigin)
                val password = entry.password.orEmpty()
                val username = entry.username.orEmpty()
                if (normalizedOrigin.isBlank() || password.isBlank()) {
                    return GeckoResult.fromValue(prompt.dismiss())
                }

                val existingMatches = onFetchLoginsForDomain(normalizedOrigin)
                val existingSameUser = existingMatches.firstOrNull {
                    MeruPasswordVault.extractNormalizedHost(it.origin) ==
                        MeruPasswordVault.extractNormalizedHost(normalizedOrigin) &&
                        it.username.trim().equals(username.trim(), ignoreCase = true)
                }
                if (existingSameUser != null && existingSameUser.password == password) {
                    return GeckoResult.fromValue(prompt.dismiss())
                }

                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()
                val displayHost = MeruPasswordVault.extractNormalizedHost(normalizedOrigin)
                    .ifBlank { hostLabel() }

                mainHandler.post {
                    onLoginPrompt(
                        PendingLoginPrompt.SaveOrUpdate(
                            tabId = tabId,
                            host = displayHost,
                            origin = normalizedOrigin,
                            isUpdate = existingSameUser != null,
                            existingLoginId = existingSameUser?.id,
                            username = username,
                            password = password,
                            onConfirm = { finalUsername, finalPassword ->
                                val saved = onSaveLoginFromEngine(
                                    normalizedOrigin,
                                    entry.formActionOrigin.orEmpty(),
                                    entry.httpRealm.orEmpty(),
                                    finalUsername,
                                    finalPassword
                                )
                                val updatedEntry = Autocomplete.LoginEntry.Builder()
                                    .guid(saved?.id ?: entry.guid)
                                    .origin(normalizedOrigin)
                                    .formActionOrigin(entry.formActionOrigin)
                                    .httpRealm(entry.httpRealm)
                                    .username(finalUsername)
                                    .password(finalPassword)
                                    .build()
                                result.complete(prompt.confirm(Autocomplete.LoginSaveOption(updatedEntry)))
                            },
                            onDismiss = {
                                result.complete(prompt.dismiss())
                            }
                        )
                    )
                }
                return result
            }

            override fun onLoginSelect(
                session: GeckoSession,
                prompt: GeckoSession.PromptDelegate.AutocompleteRequest<Autocomplete.LoginSelectOption>
            ): GeckoResult<GeckoSession.PromptDelegate.PromptResponse> {
                val settings = passwordManagerSettingsProvider()
                if (!settings.autoFillLogins || prompt.options.isEmpty()) {
                    return GeckoResult.fromValue(prompt.dismiss())
                }

                val optionPairs = prompt.options.mapIndexed { idx, opt ->
                    val v = opt.value
                    val origin = v.origin.ifBlank { urlByTab[tabId].orEmpty() }
                    val candidate = AutofillLoginCandidate(
                        id = v.guid?.takeIf { it.isNotBlank() } ?: "opt_$idx",
                        origin = origin,
                        username = v.username.orEmpty(),
                        password = v.password.orEmpty(),
                        title = MeruPasswordVault.extractNormalizedHost(origin).ifBlank { hostLabel() }
                    )
                    candidate to opt
                }

                val primaryOrigin = optionPairs.firstOrNull()?.first?.origin.orEmpty()
                val displayHost = MeruPasswordVault.extractNormalizedHost(primaryOrigin)
                    .ifBlank { hostLabel() }
                val result = GeckoResult<GeckoSession.PromptDelegate.PromptResponse>()

                mainHandler.post {
                    onLoginPrompt(
                        PendingLoginPrompt.SelectAutofill(
                            tabId = tabId,
                            host = displayHost,
                            origin = primaryOrigin,
                            candidates = optionPairs.map { it.first },
                            requireBiometric = settings.authenticateBeforeAutofill,
                            onSelect = { selectedCandidate ->
                                val matched = optionPairs.firstOrNull { it.first.id == selectedCandidate.id }?.second
                                if (matched != null) {
                                    matched.value.guid?.takeIf { it.isNotBlank() }?.let(onLoginUsedFromEngine)
                                    result.complete(prompt.confirm(matched))
                                } else {
                                    result.complete(prompt.dismiss())
                                }
                            },
                            onDismiss = {
                                result.complete(prompt.dismiss())
                            }
                        )
                    )
                }
                return result
            }
        }
    }

    private fun mapWebRequestError(uri: String, error: WebRequestError): PageLoadError {
        return when (error.code) {
            WebRequestError.ERROR_OFFLINE -> PageLoadError(
                uri = uri,
                title = "No internet connection",
                message = "Check your Wi-Fi or mobile data connection and try loading the page again.",
                errorCodeLabel = "ERR_OFFLINE",
                isOffline = true
            )
            WebRequestError.ERROR_UNKNOWN_HOST -> PageLoadError(
                uri = uri,
                title = "Site can't be reached",
                message = "The server address could not be found. Check the URL spelling or your network DNS.",
                errorCodeLabel = "ERR_UNKNOWN_HOST",
                isOffline = true
            )
            WebRequestError.ERROR_CONNECTION_REFUSED -> PageLoadError(
                uri = uri,
                title = "Connection refused",
                message = "The remote server refused the connection. The site may be down or temporarily unavailable.",
                errorCodeLabel = "ERR_CONNECTION_REFUSED"
            )
            WebRequestError.ERROR_NET_TIMEOUT -> PageLoadError(
                uri = uri,
                title = "Connection timed out",
                message = "The website took too long to respond. Try again in a moment.",
                errorCodeLabel = "ERR_NET_TIMEOUT"
            )
            WebRequestError.ERROR_NET_RESET,
            WebRequestError.ERROR_NET_INTERRUPT -> PageLoadError(
                uri = uri,
                title = "Connection interrupted",
                message = "The network connection dropped while loading this page.",
                errorCodeLabel = "ERR_CONNECTION_RESET"
            )
            WebRequestError.ERROR_REDIRECT_LOOP -> PageLoadError(
                uri = uri,
                title = "Too many redirects",
                message = "This website redirected too many times. Clearing cookies for this site in Shields may fix it.",
                errorCodeLabel = "ERR_REDIRECT_LOOP"
            )
            WebRequestError.ERROR_HTTPS_ONLY -> PageLoadError(
                uri = uri,
                title = "Secure HTTPS unavailable",
                message = "HTTPS-Only mode prevented loading an unencrypted HTTP version of this site. You can toggle HTTPS-Only in Shields.",
                errorCodeLabel = "ERR_HTTPS_ONLY",
                isSecurityError = true
            )
            WebRequestError.ERROR_SECURITY_SSL,
            WebRequestError.ERROR_SECURITY_BAD_CERT -> PageLoadError(
                uri = uri,
                title = "Connection is not secure",
                message = "Meru blocked this page because its security certificate is invalid or untrusted.",
                errorCodeLabel = "ERR_CERT_INVALID",
                isSecurityError = true
            )
            WebRequestError.ERROR_SAFEBROWSING_PHISHING_URI,
            WebRequestError.ERROR_SAFEBROWSING_MALWARE_URI,
            WebRequestError.ERROR_SAFEBROWSING_UNWANTED_URI,
            WebRequestError.ERROR_SAFEBROWSING_HARMFUL_URI -> PageLoadError(
                uri = uri,
                title = "Deceptive or unsafe site blocked",
                message = "Safe Browsing flagged this page as potentially harmful or phishing.",
                errorCodeLabel = "ERR_SAFEBROWSING_BLOCKED",
                isSecurityError = true
            )
            else -> {
                val isSec = error.category == WebRequestError.ERROR_CATEGORY_SECURITY ||
                    error.category == WebRequestError.ERROR_CATEGORY_SAFEBROWSING
                PageLoadError(
                    uri = uri,
                    title = if (isSec) "Secure connection failed" else "This page didn't load",
                    message = if (isSec) {
                        "A secure connection to this website could not be established."
                    } else {
                        "Something went wrong while loading this page. Check your connection and try again."
                    },
                    errorCodeLabel = "ERR_WEB_${error.category}_${error.code}",
                    isSecurityError = isSec
                )
            }
        }
    }

    private fun handleExternalDownload(response: WebResponse) {
        val url = response.uri
        val contentDisposition = response.headers["content-disposition"]
            ?: response.headers["Content-Disposition"]
        val mimeType = response.headers["content-type"]
            ?: response.headers["Content-Type"]
            ?: ""
        val contentLength = (response.headers["content-length"]
            ?: response.headers["Content-Length"])?.toLongOrNull() ?: -1L
        val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType).ifBlank { "download" }

        // Intercept Firefox / AMO WebExtension (.xpi) downloads and install directly via GeckoView
        val uriPath = runCatching { Uri.parse(url).path.orEmpty() }.getOrDefault("")
        val isXpiMime = mimeType.contains("application/x-xpinstall", ignoreCase = true)
        val isXpiFile = uriPath.endsWith(".xpi", ignoreCase = true) ||
            fileName.endsWith(".xpi", ignoreCase = true)
        if ((isXpiMime || isXpiFile) && UrlResolver.isSafeHttpUrl(url)) {
            mainHandler.post { onXpiInstallRequested(url) }
            return
        }

        var status = "Recorded"
        if (UrlResolver.isSafeHttpUrl(url)) {
            runCatching {
                val request = DownloadManager.Request(Uri.parse(url)).apply {
                    if (mimeType.isNotBlank()) setMimeType(mimeType.substringBefore(";"))
                    setTitle(fileName)
                    setDescription("Downloading via Meru Browser")
                    setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                }
                val dm = appContext.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                if (dm != null) {
                    dm.enqueue(request)
                    status = "Downloading"
                }
            }
        }
        mainHandler.post {
            onDownloadStarted(fileName, url, mimeType, contentLength, status)
        }
    }
}
