package com.merubrowser.app.engine

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Handler
import android.os.Looper
import com.merubrowser.app.model.ActiveExtensionPopup
import com.merubrowser.app.model.ExtensionPromptRequest
import com.merubrowser.app.model.InstalledExtensionInfo
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.mozilla.geckoview.AllowOrDeny
import org.mozilla.geckoview.GeckoResult
import org.mozilla.geckoview.GeckoRuntime
import org.mozilla.geckoview.GeckoSession
import org.mozilla.geckoview.GeckoSessionSettings
import org.mozilla.geckoview.WebExtension
import org.mozilla.geckoview.WebExtensionController
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class MeruExtensionController(
    private val scope: CoroutineScope,
    private val runtimeProvider: () -> GeckoRuntime,
    private val activeSessionProvider: () -> Pair<String, GeckoSession>?,
    private val allSessionsProvider: () -> Map<String, GeckoSession>,
    private val onOpenExtensionTab: (url: String, isPrivate: Boolean, active: Boolean, loadImmediately: Boolean) -> Pair<String, GeckoSession>,
    private val onCloseExtensionTab: (tabId: String) -> Unit,
    private val onSelectExtensionTab: (tabId: String) -> Unit,
    private val onStatusMessage: (String) -> Unit
) {
    companion object {
        const val BUILT_IN_EXTENSION_ID = "meru-tools@merubrowser.app"
        private const val ICON_SIZE_PX = 96
    }

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var attachedRuntime: GeckoRuntime? = null

    private var lastActiveTabSession: GeckoSession? = null

    private val loadedExtensions = ConcurrentHashMap<String, WebExtension>()
    private val extensionIcons = ConcurrentHashMap<String, Bitmap>()
    private val defaultBrowserActions = ConcurrentHashMap<String, WebExtension.Action>()
    private val defaultPageActions = ConcurrentHashMap<String, WebExtension.Action>()
    private val sessionBrowserActions = ConcurrentHashMap<GeckoSession, ConcurrentHashMap<String, WebExtension.Action>>()
    private val sessionPageActions = ConcurrentHashMap<GeckoSession, ConcurrentHashMap<String, WebExtension.Action>>()
    private val actionIcons = ConcurrentHashMap<String, Bitmap>()

    private val _installedExtensions = MutableStateFlow<List<InstalledExtensionInfo>>(emptyList())
    val installedExtensions: StateFlow<List<InstalledExtensionInfo>> = _installedExtensions.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private val _installingKeys = MutableStateFlow<Set<String>>(emptySet())
    val installingKeys: StateFlow<Set<String>> = _installingKeys.asStateFlow()

    private val _pendingPrompt = MutableStateFlow<ExtensionPromptRequest?>(null)
    val pendingPrompt: StateFlow<ExtensionPromptRequest?> = _pendingPrompt.asStateFlow()

    private val _activePopup = MutableStateFlow<ActiveExtensionPopup?>(null)
    val activePopup: StateFlow<ActiveExtensionPopup?> = _activePopup.asStateFlow()

    fun attachRuntime(runtime: GeckoRuntime) {
        if (attachedRuntime === runtime) return
        synchronized(this) {
            if (attachedRuntime === runtime) return
            attachedRuntime = runtime
            runOnMain {
                val controller = runtime.webExtensionController
                controller.setPromptDelegate(createPromptDelegate())
                controller.setAddonManagerDelegate(createAddonManagerDelegate())
                refreshExtensions()
            }
        }
    }

    fun ensureAttachedAndRefresh() {
        runOnMain {
            val rt = runtimeProvider()
            attachRuntime(rt)
            refreshExtensions()
        }
    }

    fun refreshExtensions() {
        runOnMain {
            val rt = attachedRuntime ?: runtimeProvider().also { attachRuntime(it) }
            _isLoading.value = true
            rt.webExtensionController.list().accept(
                { extensions ->
                    runOnMain {
                        val userExtensions = extensions
                            ?.filterNot { isInternalExtension(it) }
                            .orEmpty()

                        val validIds = userExtensions.map { it.id }.toSet()
                        loadedExtensions.keys.retainAll(validIds)
                        defaultBrowserActions.keys.retainAll(validIds)
                        defaultPageActions.keys.retainAll(validIds)

                        userExtensions.forEach { ext ->
                            registerExtensionDelegates(ext)
                            loadExtensionIconIfNeeded(ext)
                        }
                        _isLoading.value = false
                        publishExtensionsSnapshot()
                    }
                },
                { _ ->
                    runOnMain {
                        _isLoading.value = false
                    }
                }
            )
        }
    }

    fun onSessionCreated(tabId: String, session: GeckoSession) {
        runOnMain {
            loadedExtensions.values.forEach { ext ->
                bindSessionDelegates(ext, tabId, session)
            }
        }
    }

    fun onSessionClosed(tabId: String, session: GeckoSession) {
        runOnMain {
            sessionBrowserActions.remove(session)
            sessionPageActions.remove(session)
            if (lastActiveTabSession === session) {
                if (session.isOpen) {
                    runCatching { attachedRuntime?.webExtensionController?.setTabActive(session, false) }
                }
                lastActiveTabSession = null
            }
            publishExtensionsSnapshot()
        }
    }

    fun syncActiveTab(tabId: String?, session: GeckoSession?) {
        runOnMain {
            val controller = attachedRuntime?.webExtensionController
            val previous = lastActiveTabSession
            if (previous != null && previous !== session) {
                runCatching { controller?.setTabActive(previous, false) }
            }
            if (session != null && session.isOpen) {
                runCatching { controller?.setTabActive(session, true) }
                lastActiveTabSession = session
            } else {
                lastActiveTabSession = null
            }
            publishExtensionsSnapshot()
        }
    }

    fun installFromUrl(url: String, trackingKey: String = url) {
        val cleanUrl = url.trim()
        if (cleanUrl.isEmpty()) {
            onStatusMessage("Invalid add-on URL")
            return
        }
        runOnMain {
            if (trackingKey in _installingKeys.value) return@runOnMain
            _installingKeys.update { it + trackingKey }
            val rt = attachedRuntime ?: runtimeProvider().also { attachRuntime(it) }
            rt.webExtensionController.install(cleanUrl).accept(
                { installed ->
                    runOnMain {
                        _installingKeys.update { it - trackingKey }
                        if (installed != null && !isInternalExtension(installed)) {
                            registerExtensionDelegates(installed)
                            loadExtensionIconIfNeeded(installed)
                            publishExtensionsSnapshot()
                            val label = installed.metaData.name.orEmpty().ifBlank { installed.id }
                            onStatusMessage("Installed $label")
                        } else {
                            refreshExtensions()
                        }
                    }
                },
                { err ->
                    runOnMain {
                        _installingKeys.update { it - trackingKey }
                        val message = formatInstallError(err)
                        if (message != null) {
                            onStatusMessage(message)
                        }
                    }
                }
            )
        }
    }

    fun installFromLocalXpiUri(context: Context, uri: Uri, displayName: String? = null) {
        val trackingKey = "local_xpi"
        if (trackingKey in _installingKeys.value) return
        _installingKeys.update { it + trackingKey }

        scope.launch {
            val copyResult = withContext(Dispatchers.IO) {
                runCatching {
                    val dir = File(context.cacheDir, "xpi_imports").apply { mkdirs() }
                    // Prune stale temp XPI files older than 10 minutes
                    val cutoff = System.currentTimeMillis() - 10 * 60 * 1000L
                    dir.listFiles()?.filter { it.lastModified() < cutoff }?.forEach { it.delete() }

                    val safeName = (displayName ?: "extension.xpi")
                        .replace(Regex("[^A-Za-z0-9._-]"), "_")
                        .let { if (it.endsWith(".xpi", ignoreCase = true)) it else "$it.xpi" }
                    val outFile = File(dir, "${System.currentTimeMillis()}_$safeName")

                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output ->
                            input.copyTo(output)
                        }
                    } ?: error("Could not open selected .xpi file")

                    if (!outFile.exists() || outFile.length() < 4L) {
                        outFile.delete()
                        error("Selected file is empty or unreadable")
                    }
                    // Verify ZIP magic header ('P','K') expected for .xpi archives
                    val header = ByteArray(2)
                    outFile.inputStream().use { it.read(header) }
                    if (header[0] != 0x50.toByte() || header[1] != 0x4B.toByte()) {
                        outFile.delete()
                        error("Selected file is not a valid .xpi extension archive")
                    }
                    outFile
                }
            }

            copyResult.onFailure { err ->
                _installingKeys.update { it - trackingKey }
                onStatusMessage(err.message ?: "Failed to read .xpi file")
                return@launch
            }

            val localFile = copyResult.getOrThrow()
            runOnMain {
                val rt = attachedRuntime ?: runtimeProvider().also { attachRuntime(it) }
                rt.webExtensionController.install(Uri.fromFile(localFile).toString()).accept(
                    { installed ->
                        runOnMain {
                            _installingKeys.update { it - trackingKey }
                            runCatching { localFile.delete() }
                            if (installed != null && !isInternalExtension(installed)) {
                                registerExtensionDelegates(installed)
                                loadExtensionIconIfNeeded(installed)
                                publishExtensionsSnapshot()
                                val label = installed.metaData.name.orEmpty().ifBlank { installed.id }
                                onStatusMessage("Installed $label")
                            } else {
                                refreshExtensions()
                            }
                        }
                    },
                    { err ->
                        runOnMain {
                            _installingKeys.update { it - trackingKey }
                            runCatching { localFile.delete() }
                            val msg = formatInstallError(err)
                            if (msg != null) {
                                onStatusMessage(msg)
                            }
                        }
                    }
                )
            }
        }
    }

    fun setEnabled(extensionId: String, enabled: Boolean) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            val rt = attachedRuntime ?: runtimeProvider()
            val result = if (enabled) {
                rt.webExtensionController.enable(ext, WebExtensionController.EnableSource.USER)
            } else {
                if (_activePopup.value?.extensionId == extensionId) {
                    dismissActivePopup()
                }
                rt.webExtensionController.disable(ext, WebExtensionController.EnableSource.USER)
            }
            result.accept(
                { updated ->
                    runOnMain {
                        if (updated != null) {
                            registerExtensionDelegates(updated)
                        }
                        publishExtensionsSnapshot()
                        val label = (updated ?: ext).metaData.name.orEmpty().ifBlank { extensionId }
                        onStatusMessage(if (enabled) "$label enabled" else "$label disabled")
                    }
                },
                { err ->
                    runOnMain {
                        onStatusMessage(err?.message ?: "Could not update extension state")
                        refreshExtensions()
                    }
                }
            )
        }
    }

    fun setAllowedInPrivateBrowsing(extensionId: String, allowed: Boolean) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            val rt = attachedRuntime ?: runtimeProvider()
            rt.webExtensionController.setAllowedInPrivateBrowsing(ext, allowed).accept(
                { updated ->
                    runOnMain {
                        if (updated != null) {
                            registerExtensionDelegates(updated)
                        }
                        publishExtensionsSnapshot()
                        val label = (updated ?: ext).metaData.name.orEmpty().ifBlank { extensionId }
                        onStatusMessage(
                            if (allowed) "$label allowed in Private Browsing"
                            else "$label disabled in Private Browsing"
                        )
                    }
                },
                { err ->
                    runOnMain {
                        onStatusMessage(err?.message ?: "Could not update private browsing access")
                    }
                }
            )
        }
    }

    fun updateExtension(extensionId: String) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            val rt = attachedRuntime ?: runtimeProvider()
            val name = ext.metaData.name.orEmpty().ifBlank { extensionId }
            onStatusMessage("Checking updates for $name…")
            rt.webExtensionController.update(ext).accept(
                { updated ->
                    runOnMain {
                        if (updated != null) {
                            registerExtensionDelegates(updated)
                            publishExtensionsSnapshot()
                            onStatusMessage("Updated $name to v${updated.metaData.version}")
                        } else {
                            onStatusMessage("$name is already up to date")
                        }
                    }
                },
                { err ->
                    runOnMain {
                        val msg = formatInstallError(err) ?: "$name is up to date"
                        onStatusMessage(msg)
                    }
                }
            )
        }
    }

    fun uninstallExtension(extensionId: String) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            val rt = attachedRuntime ?: runtimeProvider()
            val label = ext.metaData.name.orEmpty().ifBlank { extensionId }
            if (_activePopup.value?.extensionId == extensionId) {
                dismissActivePopup()
            }
            rt.webExtensionController.uninstall(ext).accept(
                {
                    runOnMain {
                        removeExtensionState(extensionId)
                        publishExtensionsSnapshot()
                        onStatusMessage("Uninstalled $label")
                    }
                },
                { err ->
                    runOnMain {
                        onStatusMessage(err?.message ?: "Failed to uninstall $label")
                    }
                }
            )
        }
    }

    fun openOptionsPage(extensionId: String) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            val optionsUrl = ext.metaData.optionsPageUrl?.trim().orEmpty()
            if (optionsUrl.isEmpty()) {
                onStatusMessage("This add-on has no options page")
                return@runOnMain
            }
            dismissActivePopup()
            onOpenExtensionTab(optionsUrl, false, true, true)
        }
    }

    fun triggerExtensionAction(extensionId: String) {
        runOnMain {
            val ext = loadedExtensions[extensionId] ?: return@runOnMain
            if (!ext.metaData.enabled) {
                onStatusMessage("Enable ${ext.metaData.name.orEmpty().ifBlank { extensionId }} first")
                return@runOnMain
            }
            val activeSession = activeSessionProvider()?.second
            val resolvedAction = resolveEffectiveAction(extensionId, activeSession)
            if (resolvedAction == null) {
                // Fallback: open options page if extension doesn't register a toolbar action
                val optionsUrl = ext.metaData.optionsPageUrl?.trim().orEmpty()
                if (optionsUrl.isNotEmpty()) {
                    onOpenExtensionTab(optionsUrl, false, true, true)
                } else {
                    onStatusMessage("${ext.metaData.name.orEmpty().ifBlank { extensionId }} has no toolbar popup")
                }
                return@runOnMain
            }
            runCatching {
                resolvedAction.click()
            }.onFailure { err ->
                onStatusMessage(err.message ?: "Could not trigger extension action")
            }
        }
    }

    fun dismissActivePopup() {
        runOnMain {
            val current = _activePopup.value ?: return@runOnMain
            _activePopup.value = null
            sessionBrowserActions.remove(current.session)
            sessionPageActions.remove(current.session)
            runCatching {
                if (current.session.isOpen) {
                    current.session.setActive(false)
                    current.session.stop()
                    current.session.close()
                }
            }
            runCatching {
                current.session.contentDelegate = null
                current.session.navigationDelegate = null
            }
        }
    }

    fun cleanup() {
        runOnMain {
            when (val prompt = _pendingPrompt.value) {
                is ExtensionPromptRequest.InstallPrompt -> prompt.onDeny()
                is ExtensionPromptRequest.UpdatePrompt -> prompt.onDeny()
                is ExtensionPromptRequest.OptionalPermissionPrompt -> prompt.onDeny()
                null -> Unit
            }
            _pendingPrompt.value = null
            dismissActivePopup()
        }
    }

    private fun isInternalExtension(ext: WebExtension): Boolean {
        return ext.isBuiltIn || ext.id == BUILT_IN_EXTENSION_ID
    }

    private fun removeExtensionState(extensionId: String) {
        loadedExtensions.remove(extensionId)
        extensionIcons.remove(extensionId)
        defaultBrowserActions.remove(extensionId)
        defaultPageActions.remove(extensionId)
        sessionBrowserActions.values.forEach { it.remove(extensionId) }
        sessionPageActions.values.forEach { it.remove(extensionId) }
        actionIcons.keys.filter { it.startsWith("$extensionId|") }.forEach { actionIcons.remove(it) }
    }

    private fun registerExtensionDelegates(ext: WebExtension) {
        if (isInternalExtension(ext)) return
        loadedExtensions[ext.id] = ext

        val globalActionDelegate = createActionDelegate(sessionScope = null)
        runCatching { ext.setActionDelegate(globalActionDelegate) }
        runCatching { ext.setTabDelegate(createTabDelegate()) }

        allSessionsProvider().forEach { (tabId, session) ->
            bindSessionDelegates(ext, tabId, session)
        }
    }

    private fun bindSessionDelegates(ext: WebExtension, tabId: String, session: GeckoSession) {
        if (isInternalExtension(ext)) return
        runCatching {
            session.webExtensionController.setActionDelegate(ext, createActionDelegate(sessionScope = session))
            session.webExtensionController.setTabDelegate(ext, createSessionTabDelegate(tabId))
        }
    }

    private fun createActionDelegate(sessionScope: GeckoSession?): WebExtension.ActionDelegate {
        return object : WebExtension.ActionDelegate {
            override fun onBrowserAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    val targetSession = session ?: sessionScope
                    if (targetSession == null) {
                        defaultBrowserActions[extension.id] = action
                    } else {
                        sessionBrowserActions
                            .getOrPut(targetSession) { ConcurrentHashMap() }[extension.id] = action
                    }
                    loadActionIconIfNeeded(extension.id, action)
                    publishExtensionsSnapshot()
                }
            }

            override fun onPageAction(
                extension: WebExtension,
                session: GeckoSession?,
                action: WebExtension.Action
            ) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    val targetSession = session ?: sessionScope
                    if (targetSession == null) {
                        defaultPageActions[extension.id] = action
                    } else {
                        sessionPageActions
                            .getOrPut(targetSession) { ConcurrentHashMap() }[extension.id] = action
                    }
                    loadActionIconIfNeeded(extension.id, action)
                    publishExtensionsSnapshot()
                }
            }

            override fun onTogglePopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                return openExtensionPopupSession(extension, toggleIfOpen = true)
            }

            override fun onOpenPopup(
                extension: WebExtension,
                action: WebExtension.Action
            ): GeckoResult<GeckoSession> {
                return openExtensionPopupSession(extension, toggleIfOpen = false)
            }
        }
    }

    private fun openExtensionPopupSession(
        extension: WebExtension,
        toggleIfOpen: Boolean
    ): GeckoResult<GeckoSession> {
        val result = GeckoResult<GeckoSession>()
        runOnMain {
            val existing = _activePopup.value
            if (toggleIfOpen && existing != null && existing.extensionId == extension.id) {
                dismissActivePopup()
                result.complete(null)
                return@runOnMain
            }

            dismissActivePopup()
            val rt = attachedRuntime ?: runtimeProvider()
            val usePrivate = activeSessionProvider()?.second?.settings?.usePrivateMode == true &&
                extension.metaData.allowedInPrivateBrowsing
            val popupSettings = GeckoSessionSettings.Builder()
                .usePrivateMode(usePrivate)
                .build()

            val popupSession = GeckoSession(popupSettings).apply {
                contentDelegate = object : GeckoSession.ContentDelegate {
                    override fun onCloseRequest(session: GeckoSession) {
                        dismissActivePopup()
                    }

                    override fun onCrash(session: GeckoSession) {
                        dismissActivePopup()
                    }

                    override fun onKill(session: GeckoSession) {
                        dismissActivePopup()
                    }
                }
                navigationDelegate = object : GeckoSession.NavigationDelegate {
                    override fun onLoadRequest(
                        session: GeckoSession,
                        request: GeckoSession.NavigationDelegate.LoadRequest
                    ): GeckoResult<AllowOrDeny> {
                        val uri = request.uri.trim()
                        val scheme = runCatching { Uri.parse(uri).scheme?.lowercase().orEmpty() }.getOrDefault("")
                        return if (scheme in setOf("moz-extension", "http", "https", "about", "data", "blob")) {
                            GeckoResult.allow()
                        } else {
                            GeckoResult.deny()
                        }
                    }

                    override fun onNewSession(
                        session: GeckoSession,
                        uri: String
                    ): GeckoResult<GeckoSession> {
                        val tabResult = GeckoResult<GeckoSession>()
                        runOnMain {
                            runCatching {
                                dismissActivePopup()
                                val (_, newSession) = onOpenExtensionTab(uri, usePrivate, true, false)
                                tabResult.complete(newSession)
                            }.onFailure { err ->
                                tabResult.completeExceptionally(err)
                            }
                        }
                        return tabResult
                    }
                }
            }

            runCatching {
                popupSession.open(rt)
                popupSession.setActive(true)
                _activePopup.value = ActiveExtensionPopup(
                    extensionId = extension.id,
                    extensionName = extension.metaData.name.orEmpty().ifBlank { extension.id },
                    iconBitmap = extensionIcons[extension.id],
                    session = popupSession
                )
                result.complete(popupSession)
            }.onFailure { err ->
                runCatching { popupSession.close() }
                result.completeExceptionally(err)
            }
        }
        return result
    }

    private fun createTabDelegate(): WebExtension.TabDelegate {
        return object : WebExtension.TabDelegate {
            override fun onNewTab(
                source: WebExtension,
                createDetails: WebExtension.CreateTabDetails
            ): GeckoResult<GeckoSession> {
                val result = GeckoResult<GeckoSession>()
                runOnMain {
                    runCatching {
                        val targetUrl = createDetails.url.orEmpty()
                        val makeActive = createDetails.active != false
                        val isPrivate = createDetails.cookieStoreId == "firefox-private"
                        if (makeActive) {
                            dismissActivePopup()
                        }
                        val (_, newSession) = onOpenExtensionTab(targetUrl, isPrivate, makeActive, false)
                        result.complete(newSession)
                    }.onFailure { err ->
                        result.completeExceptionally(err)
                    }
                }
                return result
            }

            override fun onOpenOptionsPage(source: WebExtension) {
                openOptionsPage(source.id)
            }
        }
    }

    private fun createSessionTabDelegate(tabId: String): WebExtension.SessionTabDelegate {
        return object : WebExtension.SessionTabDelegate {
            override fun onCloseTab(
                source: WebExtension?,
                session: GeckoSession
            ): GeckoResult<AllowOrDeny> {
                runOnMain { onCloseExtensionTab(tabId) }
                return GeckoResult.allow()
            }

            override fun onUpdateTab(
                source: WebExtension,
                session: GeckoSession,
                details: WebExtension.UpdateTabDetails
            ): GeckoResult<AllowOrDeny> {
                runOnMain {
                    if (details.active == true) {
                        onSelectExtensionTab(tabId)
                    }
                }
                return GeckoResult.allow()
            }
        }
    }

    private fun createPromptDelegate(): WebExtensionController.PromptDelegate {
        return object : WebExtensionController.PromptDelegate {
            override fun onInstallPromptRequest(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>
            ): GeckoResult<WebExtension.PermissionPromptResponse> {
                val result = GeckoResult<WebExtension.PermissionPromptResponse>()
                val meta = extension.metaData
                val showPrompt = { iconBmp: Bitmap? ->
                    runOnMain {
                        if (iconBmp != null) {
                            extensionIcons[extension.id] = iconBmp
                        }
                        val supportsPrivate = !meta.incognito.equals("not_allowed", ignoreCase = true)
                        _pendingPrompt.value = ExtensionPromptRequest.InstallPrompt(
                            extensionId = extension.id,
                            extensionName = meta.name.orEmpty().ifBlank { extension.id },
                            version = meta.version.orEmpty(),
                            creatorName = meta.creatorName.orEmpty(),
                            iconBitmap = iconBmp ?: extensionIcons[extension.id],
                            permissions = permissions.toList(),
                            origins = origins.toList(),
                            supportsPrivateBrowsing = supportsPrivate,
                            onConfirm = { allowInPrivate ->
                                _pendingPrompt.value = null
                                result.complete(
                                    WebExtension.PermissionPromptResponse(
                                        true,
                                        supportsPrivate && allowInPrivate
                                    )
                                )
                            },
                            onDeny = {
                                _pendingPrompt.value = null
                                result.complete(
                                    WebExtension.PermissionPromptResponse(false, false)
                                )
                            }
                        )
                    }
                }
                runCatching {
                    meta.icon.getBitmap(ICON_SIZE_PX).accept(
                        { bmp -> showPrompt(bmp) },
                        { _ -> showPrompt(null) }
                    )
                }.onFailure {
                    showPrompt(null)
                }
                return result
            }

            override fun onUpdatePrompt(
                currentlyInstalled: WebExtension,
                updatedExtension: WebExtension,
                newPermissions: Array<out String>,
                newOrigins: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                val meta = updatedExtension.metaData
                runOnMain {
                    _pendingPrompt.value = ExtensionPromptRequest.UpdatePrompt(
                        extensionId = updatedExtension.id,
                        extensionName = meta.name.orEmpty().ifBlank { currentlyInstalled.metaData.name.orEmpty().ifBlank { updatedExtension.id } },
                        currentVersion = currentlyInstalled.metaData.version.orEmpty(),
                        newVersion = meta.version.orEmpty(),
                        iconBitmap = extensionIcons[updatedExtension.id],
                        newPermissions = newPermissions.toList(),
                        newOrigins = newOrigins.toList(),
                        onApprove = {
                            _pendingPrompt.value = null
                            result.complete(AllowOrDeny.ALLOW)
                        },
                        onDeny = {
                            _pendingPrompt.value = null
                            result.complete(AllowOrDeny.DENY)
                        }
                    )
                }
                return result
            }

            override fun onOptionalPrompt(
                extension: WebExtension,
                permissions: Array<out String>,
                origins: Array<out String>
            ): GeckoResult<AllowOrDeny> {
                val result = GeckoResult<AllowOrDeny>()
                runOnMain {
                    _pendingPrompt.value = ExtensionPromptRequest.OptionalPermissionPrompt(
                        extensionId = extension.id,
                        extensionName = extension.metaData.name.orEmpty().ifBlank { extension.id },
                        iconBitmap = extensionIcons[extension.id],
                        permissions = permissions.toList(),
                        origins = origins.toList(),
                        onApprove = {
                            _pendingPrompt.value = null
                            result.complete(AllowOrDeny.ALLOW)
                        },
                        onDeny = {
                            _pendingPrompt.value = null
                            result.complete(AllowOrDeny.DENY)
                        }
                    )
                }
                return result
            }
        }
    }

    private fun createAddonManagerDelegate(): WebExtensionController.AddonManagerDelegate {
        return object : WebExtensionController.AddonManagerDelegate {
            override fun onInstalled(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    registerExtensionDelegates(extension)
                    loadExtensionIconIfNeeded(extension)
                    publishExtensionsSnapshot()
                }
            }

            override fun onReady(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    registerExtensionDelegates(extension)
                    loadExtensionIconIfNeeded(extension)
                    publishExtensionsSnapshot()
                }
            }

            override fun onUninstalled(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    removeExtensionState(extension.id)
                    publishExtensionsSnapshot()
                }
            }

            override fun onEnabled(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    registerExtensionDelegates(extension)
                    publishExtensionsSnapshot()
                }
            }

            override fun onDisabled(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    loadedExtensions[extension.id] = extension
                    publishExtensionsSnapshot()
                }
            }

            override fun onOptionalPermissionsChanged(extension: WebExtension) {
                if (isInternalExtension(extension)) return
                runOnMain {
                    loadedExtensions[extension.id] = extension
                    publishExtensionsSnapshot()
                }
            }
        }
    }

    private fun loadExtensionIconIfNeeded(ext: WebExtension) {
        if (extensionIcons.containsKey(ext.id)) return
        runCatching {
            ext.metaData.icon.getBitmap(ICON_SIZE_PX).accept(
                { bmp ->
                    if (bmp != null && !bmp.isRecycled) {
                        extensionIcons[ext.id] = bmp
                        runOnMain { publishExtensionsSnapshot() }
                    }
                },
                { _ -> }
            )
        }
    }

    private fun loadActionIconIfNeeded(extensionId: String, action: WebExtension.Action) {
        val icon = action.icon ?: return
        val cacheKey = "$extensionId|${System.identityHashCode(icon)}"
        if (actionIcons.containsKey(cacheKey)) return
        runCatching {
            icon.getBitmap(ICON_SIZE_PX).accept(
                { bmp ->
                    if (bmp != null && !bmp.isRecycled) {
                        actionIcons[cacheKey] = bmp
                        runOnMain { publishExtensionsSnapshot() }
                    }
                },
                { _ -> }
            )
        }
    }

    private fun resolveEffectiveAction(
        extensionId: String,
        activeSession: GeckoSession?
    ): WebExtension.Action? {
        val defaultBrowser = defaultBrowserActions[extensionId]
        val tabBrowser = activeSession?.let { sessionBrowserActions[it]?.get(extensionId) }
        val resolvedBrowser = when {
            tabBrowser != null && defaultBrowser != null -> tabBrowser.withDefault(defaultBrowser)
            tabBrowser != null -> tabBrowser
            else -> defaultBrowser
        }
        if (resolvedBrowser != null) return resolvedBrowser

        val defaultPage = defaultPageActions[extensionId]
        val tabPage = activeSession?.let { sessionPageActions[it]?.get(extensionId) }
        return when {
            tabPage != null && defaultPage != null -> tabPage.withDefault(defaultPage)
            tabPage != null -> tabPage
            else -> defaultPage
        }
    }

    private fun publishExtensionsSnapshot() {
        val activeSession = activeSessionProvider()?.second
        val list = loadedExtensions.values
            .map { ext ->
                val meta = ext.metaData
                val action = resolveEffectiveAction(ext.id, activeSession)
                val actionIconKey = action?.icon?.let { "${ext.id}|${System.identityHashCode(it)}" }
                InstalledExtensionInfo(
                    id = ext.id,
                    name = meta.name.orEmpty().ifBlank { ext.id },
                    description = meta.description.orEmpty(),
                    fullDescription = meta.fullDescription.orEmpty(),
                    version = meta.version.orEmpty(),
                    creatorName = meta.creatorName.orEmpty(),
                    creatorUrl = meta.creatorUrl.orEmpty(),
                    homepageUrl = meta.homepageUrl.orEmpty(),
                    amoListingUrl = meta.amoListingUrl.orEmpty(),
                    optionsPageUrl = meta.optionsPageUrl.orEmpty(),
                    openOptionsPageInTab = meta.openOptionsPageInTab,
                    enabled = meta.enabled,
                    allowedInPrivateBrowsing = meta.allowedInPrivateBrowsing,
                    incognitoMode = meta.incognito.orEmpty().ifBlank { "spanning" },
                    requiredPermissions = meta.requiredPermissions?.toList().orEmpty(),
                    requiredOrigins = meta.requiredOrigins?.toList().orEmpty(),
                    iconBitmap = extensionIcons[ext.id],
                    hasAction = action != null,
                    actionTitle = action?.title.orEmpty(),
                    actionBadgeText = action?.badgeText.orEmpty(),
                    actionBadgeBgColor = action?.badgeBackgroundColor,
                    actionBadgeTextColor = action?.badgeTextColor,
                    actionEnabled = action?.enabled != false,
                    actionIconBitmap = actionIconKey?.let { actionIcons[it] } ?: extensionIcons[ext.id]
                )
            }
            .sortedWith(
                compareByDescending<InstalledExtensionInfo> { it.enabled }
                    .thenBy { it.name.lowercase() }
            )
        _installedExtensions.value = list
    }

    private fun formatInstallError(err: Throwable?): String? {
        val installErr = err as? WebExtension.InstallException
        if (installErr != null) {
            return when (installErr.code) {
                WebExtension.InstallException.ErrorCodes.ERROR_USER_CANCELED -> null
                WebExtension.InstallException.ErrorCodes.ERROR_NETWORK_FAILURE ->
                    "Network error while downloading add-on"
                WebExtension.InstallException.ErrorCodes.ERROR_CORRUPT_FILE ->
                    "Add-on package is corrupted or invalid"
                WebExtension.InstallException.ErrorCodes.ERROR_SIGNEDSTATE_REQUIRED ->
                    "Unsigned .xpi add-on blocked by GeckoView signature policy"
                WebExtension.InstallException.ErrorCodes.ERROR_INCOMPATIBLE ->
                    "This add-on is not compatible with Meru's Gecko engine"
                WebExtension.InstallException.ErrorCodes.ERROR_BLOCKLISTED ->
                    "This add-on is blocked for security reasons"
                WebExtension.InstallException.ErrorCodes.ERROR_ADMIN_INSTALL_ONLY ->
                    "Add-on installation is restricted"
                else -> "Failed to install add-on (code ${installErr.code})"
            }
        }
        return err?.message?.takeIf { it.isNotBlank() } ?: "Add-on installation failed"
    }

    private fun runOnMain(block: () -> Unit) {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            block()
        } else {
            mainHandler.post(block)
        }
    }
}
