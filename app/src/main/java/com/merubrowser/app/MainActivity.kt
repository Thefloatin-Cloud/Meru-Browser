package com.merubrowser.app

import android.Manifest
import android.app.Activity
import android.app.PendingIntent
import android.app.PictureInPictureParams
import android.app.RemoteAction
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.drawable.Icon
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Rational
import android.view.Display
import android.view.WindowManager
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.merubrowser.app.model.ActiveMediaState
import com.merubrowser.app.model.AppScreen
import com.merubrowser.app.model.AppearanceMode
import com.merubrowser.app.model.FullscreenState
import com.merubrowser.app.ui.screens.BookmarksScreen
import com.merubrowser.app.ui.screens.BrowserScreen
import com.merubrowser.app.ui.screens.DownloadsScreen
import com.merubrowser.app.ui.screens.EncryptedSyncScreen
import com.merubrowser.app.ui.screens.ExtensionPopupSheet
import com.merubrowser.app.ui.screens.ExtensionPromptHost
import com.merubrowser.app.ui.screens.ExtensionsScreen
import com.merubrowser.app.ui.screens.HistoryScreen
import com.merubrowser.app.ui.screens.InfoScreen
import com.merubrowser.app.ui.screens.PasswordsScreen
import com.merubrowser.app.ui.screens.SettingsScreen
import com.merubrowser.app.ui.screens.StandaloneWebAppScreen
import com.merubrowser.app.ui.screens.TabSwitcherScreen
import com.merubrowser.app.ui.screens.WebAppsHubScreen
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruBrowserTheme
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.viewmodel.BrowserViewModel
import com.merubrowser.app.util.SystemSettingsHelper

class MainActivity : FragmentActivity() {

    companion object {
        private const val ACTION_PIP_MEDIA_CONTROL = "com.merubrowser.app.pip.MEDIA_CONTROL"
        private const val EXTRA_PIP_COMMAND = "pip_command"
        private const val PIP_CMD_REWIND = "rewind"
        private const val PIP_CMD_TOGGLE = "toggle"
        private const val PIP_CMD_FORWARD = "forward"
    }

    private val browserViewModel: BrowserViewModel by viewModels()
    private var isInPipModeState by mutableStateOf(false)
    private var pipReceiverRegistered = false
    private var displayListenerRegistered = false

    private val displayListener = object : DisplayManager.DisplayListener {
        override fun onDisplayAdded(displayId: Int) = Unit
        override fun onDisplayRemoved(displayId: Int) = Unit
        override fun onDisplayChanged(displayId: Int) {
            applyPreferredHighRefreshRate()
        }
    }

    private val pipControlReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != ACTION_PIP_MEDIA_CONTROL) return
            when (intent.getStringExtra(EXTRA_PIP_COMMAND)) {
                PIP_CMD_REWIND -> browserViewModel.mediaSeekBackward()
                PIP_CMD_TOGGLE -> browserViewModel.mediaPlayPause()
                PIP_CMD_FORWARD -> browserViewModel.mediaSeekForward()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        applyPreferredHighRefreshRate()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            runCatching {
                val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                dm?.registerDisplayListener(displayListener, Handler(Looper.getMainLooper()))
                displayListenerRegistered = dm != null
            }
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val savedLang = browserViewModel.preferences.value.appLanguageTag
            if (savedLang.isNotBlank()) {
                SystemSettingsHelper.applyAppLanguage(this, savedLang)
            }
        }
        browserViewModel.handleIncomingExternalIntent(intent)

        ContextCompat.registerReceiver(
            this,
            pipControlReceiver,
            IntentFilter(ACTION_PIP_MEDIA_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        pipReceiverRegistered = true

        setContent {
            MeruBrowserRoot(
                viewModel = browserViewModel,
                isInPipMode = isInPipModeState,
                onThemeUpdated = { isDark ->
                    val style = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(
                            android.graphics.Color.TRANSPARENT,
                            android.graphics.Color.TRANSPARENT
                        )
                    }
                    enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
                    WindowCompat.getInsetsController(window, window.decorView).apply {
                        isAppearanceLightStatusBars = !isDark
                        isAppearanceLightNavigationBars = !isDark
                    }
                },
                onFullscreenChanged = { fullscreen, inPip ->
                    applyFullscreenWindowState(fullscreen, inPip)
                },
                onKeepScreenOnChanged = { keepOn ->
                    if (keepOn) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                },
                onSecureScreenChanged = { secure ->
                    if (secure) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                },
                onSyncPipParams = { mediaState, fullscreen, canAutoEnter ->
                    syncPictureInPictureParams(mediaState, fullscreen, canAutoEnter)
                },
                onEnterPipRequested = {
                    enterPipMode()
                }
            )
        }
    }

    override fun onStart() {
        super.onStart()
        applyPreferredHighRefreshRate()
        browserViewModel.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations) {
            browserViewModel.onAppBackgrounded(inPictureInPicture = isInPictureInPictureMode)
        }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        applyPreferredHighRefreshRate()
        browserViewModel.onConfigurationChanged()
    }

    override fun onDestroy() {
        if (displayListenerRegistered) {
            runCatching {
                val dm = getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                dm?.unregisterDisplayListener(displayListener)
            }
            displayListenerRegistered = false
        }
        if (pipReceiverRegistered) {
            runCatching { unregisterReceiver(pipControlReceiver) }
            pipReceiverRegistered = false
        }
        super.onDestroy()
    }

    /**
     * Requests the highest refresh-rate Display.Mode (e.g. 90 Hz / 120 Hz / 144 Hz) at the
     * active display's native physical resolution. Modern Android VRR / LTPO panels still step
     * down automatically when the UI is static, avoiding idle battery drain.
     */
    @Suppress("DEPRECATION")
    private fun applyPreferredHighRefreshRate() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) return
        runCatching {
            val activeDisplay: Display = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                display ?: return
            } else {
                windowManager.defaultDisplay ?: return
            }
            val currentMode = activeDisplay.mode ?: return
            val bestMode = activeDisplay.supportedModes
                .filter { mode ->
                    mode.physicalWidth == currentMode.physicalWidth &&
                        mode.physicalHeight == currentMode.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: currentMode

            val lp = window.attributes
            if (lp.preferredDisplayModeId != bestMode.modeId ||
                lp.preferredRefreshRate != bestMode.refreshRate
            ) {
                lp.preferredDisplayModeId = bestMode.modeId
                lp.preferredRefreshRate = bestMode.refreshRate
                window.attributes = lp
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        browserViewModel.handleIncomingExternalIntent(intent)
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (Build.VERSION.SDK_INT in Build.VERSION_CODES.O until Build.VERSION_CODES.S) {
            if (!isInPictureInPictureMode && canAutoEnterPipNow()) {
                enterPipMode()
            }
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPipModeState = isInPictureInPictureMode
        applyFullscreenWindowState(browserViewModel.fullscreenState.value, isInPictureInPictureMode)
        browserViewModel.onPictureInPictureModeChanged(isInPictureInPictureMode)
    }

    private fun supportsPip(): Boolean {
        return Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)
    }

    private fun canAutoEnterPipNow(): Boolean {
        if (!browserViewModel.preferences.value.media.autoPictureInPicture) {
            return false
        }
        val activeTab = browserViewModel.activeTab()
        if (activeTab.isStartPage || browserViewModel.currentScreen.value != AppScreen.Browser) {
            return false
        }
        val fs = browserViewModel.fullscreenState.value
        val media = browserViewModel.activeMediaState.value
        return fs.isFullscreen || (media.isPlaying && media.hasVideo)
    }

    private fun enterPipMode() {
        if (!supportsPip() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val media = browserViewModel.activeMediaState.value
        val fs = browserViewModel.fullscreenState.value
        runCatching {
            enterPictureInPictureMode(buildPipParams(media, fs, canAutoEnter = canAutoEnterPipNow()))
        }
    }

    private fun syncPictureInPictureParams(
        mediaState: ActiveMediaState,
        fullscreenState: FullscreenState,
        canAutoEnter: Boolean
    ) {
        if (!supportsPip() || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        runCatching {
            setPictureInPictureParams(buildPipParams(mediaState, fullscreenState, canAutoEnter))
        }
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipParams(
        mediaState: ActiveMediaState,
        fullscreenState: FullscreenState,
        canAutoEnter: Boolean
    ): PictureInPictureParams {
        val rawWidth = fullscreenState.videoWidth.takeIf { it > 0 } ?: mediaState.videoWidth
        val rawHeight = fullscreenState.videoHeight.takeIf { it > 0 } ?: mediaState.videoHeight
        val aspectRatio = if (rawWidth > 0 && rawHeight > 0) {
            val ratio = (rawWidth.toFloat() / rawHeight.toFloat()).coerceIn(0.42f, 2.38f)
            Rational((ratio * 1000).toInt(), 1000)
        } else {
            Rational(16, 9)
        }

        val actions = listOf(
            buildPipAction(
                iconRes = android.R.drawable.ic_media_rew,
                title = getString(R.string.pip_action_rewind),
                command = PIP_CMD_REWIND,
                requestCode = 301
            ),
            buildPipAction(
                iconRes = if (mediaState.isPlaying) {
                    android.R.drawable.ic_media_pause
                } else {
                    android.R.drawable.ic_media_play
                },
                title = getString(
                    if (mediaState.isPlaying) R.string.pip_action_pause else R.string.pip_action_play
                ),
                command = PIP_CMD_TOGGLE,
                requestCode = 302
            ),
            buildPipAction(
                iconRes = android.R.drawable.ic_media_ff,
                title = getString(R.string.pip_action_forward),
                command = PIP_CMD_FORWARD,
                requestCode = 303
            )
        )

        val builder = PictureInPictureParams.Builder()
            .setAspectRatio(aspectRatio)
            .setActions(actions)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            builder
                .setAutoEnterEnabled(canAutoEnter)
                .setSeamlessResizeEnabled(true)
        }
        return builder.build()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun buildPipAction(
        iconRes: Int,
        title: String,
        command: String,
        requestCode: Int
    ): RemoteAction {
        val intent = Intent(ACTION_PIP_MEDIA_CONTROL).apply {
            setPackage(packageName)
            putExtra(EXTRA_PIP_COMMAND, command)
        }
        val pi = PendingIntent.getBroadcast(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return RemoteAction(Icon.createWithResource(this, iconRes), title, title, pi)
    }

    private fun applyFullscreenWindowState(fullscreen: FullscreenState, inPip: Boolean) {
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (fullscreen.isFullscreen && !inPip) {
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            controller.hide(WindowInsetsCompat.Type.systemBars())

            val isPortraitVideo = fullscreen.videoWidth > 0 &&
                fullscreen.videoHeight > 0 &&
                fullscreen.videoHeight > fullscreen.videoWidth
            requestedOrientation = if (isPortraitVideo) {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
        } else {
            controller.show(WindowInsetsCompat.Type.systemBars())
            if (!inPip) {
                requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
    }
}

@Composable
private fun MeruBrowserRoot(
    viewModel: BrowserViewModel,
    isInPipMode: Boolean,
    onThemeUpdated: (Boolean) -> Unit,
    onFullscreenChanged: (FullscreenState, Boolean) -> Unit,
    onKeepScreenOnChanged: (Boolean) -> Unit,
    onSecureScreenChanged: (Boolean) -> Unit,
    onSyncPipParams: (ActiveMediaState, FullscreenState, Boolean) -> Unit,
    onEnterPipRequested: () -> Unit
) {
    val context = LocalContext.current
    val tabs by viewModel.tabs.collectAsStateWithLifecycle()
    val tabGroups by viewModel.tabGroups.collectAsStateWithLifecycle()
    val activeTabId by viewModel.activeTabId.collectAsStateWithLifecycle()
    val currentScreen by viewModel.currentScreen.collectAsStateWithLifecycle()
    val settingsFocusSection by viewModel.settingsFocusSection.collectAsStateWithLifecycle()
    val preferences by viewModel.preferences.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val history by viewModel.history.collectAsStateWithLifecycle()
    val downloads by viewModel.downloads.collectAsStateWithLifecycle()
    val findState by viewModel.findState.collectAsStateWithLifecycle()
    val isSearchFocused by viewModel.isSearchFocused.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val searchSuggestions by viewModel.searchSuggestions.collectAsStateWithLifecycle()
    val appUpdateState by viewModel.appUpdateState.collectAsStateWithLifecycle()
    val snackbarNotice by viewModel.snackbarNotice.collectAsStateWithLifecycle()
    val tabThumbnails by viewModel.tabThumbnails.collectAsStateWithLifecycle()
    val showShieldsSheet by viewModel.showShieldsSheet.collectAsStateWithLifecycle()
    val showPowerToolsSheet by viewModel.showPowerToolsSheet.collectAsStateWithLifecycle()
    val showTabSwitcher by viewModel.showTabSwitcher.collectAsStateWithLifecycle()
    val showMenuSheet by viewModel.showMenuSheet.collectAsStateWithLifecycle()
    val showUpdatesSheet by viewModel.showUpdatesSheet.collectAsStateWithLifecycle()
    val pendingExternalIntent by viewModel.pendingExternalIntent.collectAsStateWithLifecycle()
    val fullscreenState by viewModel.fullscreenState.collectAsStateWithLifecycle()
    val activeMediaState by viewModel.activeMediaState.collectAsStateWithLifecycle()
    val pendingSitePermission by viewModel.pendingSitePermission.collectAsStateWithLifecycle()
    val pendingAndroidPermissions by viewModel.pendingAndroidPermissions.collectAsStateWithLifecycle()
    val pendingWebPrompt by viewModel.pendingWebPrompt.collectAsStateWithLifecycle()
    val syncInProgress by viewModel.syncInProgress.collectAsStateWithLifecycle()
    val torDaemonStatus by viewModel.torDaemonStatus.collectAsStateWithLifecycle()
    val wireGuardState by viewModel.wireGuardState.collectAsStateWithLifecycle()
    val ipCheckResult by viewModel.ipCheckResult.collectAsStateWithLifecycle()
    val pendingVpnConsentMode by viewModel.pendingVpnConsentMode.collectAsStateWithLifecycle()
    val installedExtensions by viewModel.installedExtensions.collectAsStateWithLifecycle()
    val extensionsLoading by viewModel.extensionsLoading.collectAsStateWithLifecycle()
    val installingExtensionKeys by viewModel.installingExtensionKeys.collectAsStateWithLifecycle()
    val pendingExtensionPrompt by viewModel.pendingExtensionPrompt.collectAsStateWithLifecycle()
    val activeExtensionPopup by viewModel.activeExtensionPopup.collectAsStateWithLifecycle()
    val savedLogins by viewModel.savedLogins.collectAsStateWithLifecycle()
    val pendingLoginPrompt by viewModel.pendingLoginPrompt.collectAsStateWithLifecycle()
    val installedWebApps by viewModel.installedWebApps.collectAsStateWithLifecycle()
    val webAppSessionState by viewModel.webAppSessionState.collectAsStateWithLifecycle()

    val activeTab = remember(tabs, activeTabId) {
        tabs.firstOrNull { it.id == activeTabId } ?: tabs.first()
    }

    val systemDark = isSystemInDarkTheme()
    val isDark = when {
        activeTab.isPrivate -> true
        preferences.appearance == AppearanceMode.DARK -> true
        preferences.appearance == AppearanceMode.LIGHT -> false
        else -> systemDark
    }

    // Runtime Android permissions requested directly by GeckoView
    val geckoAndroidPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val allGranted = results.isNotEmpty() && results.values.all { it }
        viewModel.resolveAndroidPermissions(allGranted)
    }

    LaunchedEffect(pendingAndroidPermissions) {
        val req = pendingAndroidPermissions ?: return@LaunchedEffect
        if (req.permissions.isEmpty()) {
            viewModel.resolveAndroidPermissions(true)
        } else {
            geckoAndroidPermLauncher.launch(req.permissions.toTypedArray())
        }
    }

    // Runtime Android permissions needed after user approves a site permission prompt
    var allowPartialSiteGrant by remember { mutableStateOf(false) }
    val siteMediaPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = if (allowPartialSiteGrant) {
            results.values.any { it }
        } else {
            results.isNotEmpty() && results.values.all { it }
        }
        allowPartialSiteGrant = false
        viewModel.resolveSitePermission(granted)
    }

    // Soft one-time POST_NOTIFICATIONS request on Android 13+ when media starts playing
    var askedNotificationPermission by remember { mutableStateOf(false) }
    val notificationPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(activeMediaState.isPlaying) {
        if (activeMediaState.isPlaying &&
            !askedNotificationPermission &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        ) {
            askedNotificationPermission = true
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(isDark) {
        onThemeUpdated(isDark)
    }

    LaunchedEffect(
        fullscreenState.isFullscreen,
        fullscreenState.videoWidth,
        fullscreenState.videoHeight,
        isInPipMode
    ) {
        onFullscreenChanged(fullscreenState, isInPipMode)
    }

    LaunchedEffect(fullscreenState.isFullscreen, activeMediaState.isPlaying, activeMediaState.hasVideo) {
        onKeepScreenOnChanged(
            fullscreenState.isFullscreen || (activeMediaState.isPlaying && activeMediaState.hasVideo)
        )
    }

    LaunchedEffect(currentScreen) {
        onSecureScreenChanged(currentScreen == AppScreen.Passwords)
    }

    val canAutoEnterPip = preferences.media.autoPictureInPicture &&
        currentScreen == AppScreen.Browser &&
        !activeTab.isStartPage &&
        (fullscreenState.isFullscreen || (activeMediaState.isPlaying && activeMediaState.hasVideo))

    LaunchedEffect(
        activeMediaState.isPlaying,
        activeMediaState.videoWidth,
        activeMediaState.videoHeight,
        fullscreenState.isFullscreen,
        fullscreenState.videoWidth,
        fullscreenState.videoHeight,
        canAutoEnterPip
    ) {
        onSyncPipParams(activeMediaState, fullscreenState, canAutoEnterPip)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackbarNotice?.id) {
        val notice = snackbarNotice ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = notice.message,
            actionLabel = notice.actionLabel,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            notice.onAction?.invoke()
        }
        viewModel.consumeSnackbarNotice()
    }

    var lastExitBackPressMs by remember { mutableLongStateOf(0L) }

    BackHandler(
        enabled = currentScreen == AppScreen.Browser &&
            (fullscreenState.isFullscreen || pendingLoginPrompt != null || showMenuSheet || showTabSwitcher || isSearchFocused || findState.visible || !activeTab.isStartPage || preferences.confirmBeforeExit)
    ) {
        when {
            fullscreenState.isFullscreen -> viewModel.exitFullscreen()
            pendingLoginPrompt != null -> viewModel.dismissPendingLoginPrompt()
            showMenuSheet -> viewModel.setMenuSheetVisible(false)
            showTabSwitcher -> viewModel.setTabSwitcherVisible(false)
            isSearchFocused -> viewModel.dismissSearch()
            findState.visible -> viewModel.closeFind()
            !activeTab.isStartPage -> viewModel.goBack()
            preferences.confirmBeforeExit -> {
                val now = System.currentTimeMillis()
                if (now - lastExitBackPressMs < 2_200L) {
                    (context as? Activity)?.finish()
                } else {
                    lastExitBackPressMs = now
                    viewModel.postStatus("Press back again to exit Meru")
                }
            }
        }
    }

    MeruBrowserTheme(
        appearanceMode = preferences.appearance,
        isPrivateMode = activeTab.isPrivate,
        accentPalette = preferences.accentPalette
    ) {
        val meruColors = LocalMeruColors.current
        Box(modifier = Modifier.fillMaxSize()) {
            when (val screen = currentScreen) {
                AppScreen.Browser -> {
                    BrowserScreen(
                        viewModel = viewModel,
                        tabs = tabs,
                        activeTab = activeTab,
                        preferences = preferences,
                        bookmarks = bookmarks,
                        findState = findState,
                        isSearchFocused = isSearchFocused,
                        searchQuery = searchQuery,
                        searchSuggestions = searchSuggestions,
                        appUpdateState = appUpdateState,
                        showShieldsSheet = showShieldsSheet,
                        showPowerToolsSheet = showPowerToolsSheet,
                        showMenuSheet = showMenuSheet,
                        showUpdatesSheet = showUpdatesSheet,
                        pendingExternalIntent = pendingExternalIntent,
                        fullscreenState = fullscreenState,
                        activeMediaState = activeMediaState,
                        isInPipMode = isInPipMode,
                        pendingSitePermission = pendingSitePermission,
                        pendingWebPrompt = pendingWebPrompt,
                        onEnterPipMode = onEnterPipRequested,
                        onApproveSitePermission = { perm ->
                            val alreadyGrantedCount = perm.requiredAndroidPermissions.count { androidPerm ->
                                ContextCompat.checkSelfPermission(
                                    context,
                                    androidPerm
                                ) == PackageManager.PERMISSION_GRANTED
                            }
                            val missing = perm.requiredAndroidPermissions.filter { androidPerm ->
                                ContextCompat.checkSelfPermission(
                                    context,
                                    androidPerm
                                ) != PackageManager.PERMISSION_GRANTED
                            }
                            if (missing.isEmpty() || (perm.allowPartialAndroidGrant && alreadyGrantedCount > 0)) {
                                viewModel.resolveSitePermission(true)
                            } else {
                                allowPartialSiteGrant = perm.allowPartialAndroidGrant
                                siteMediaPermLauncher.launch(missing.toTypedArray())
                            }
                        },
                        onDenySitePermission = { viewModel.resolveSitePermission(false) }
                    )
                }

                AppScreen.Bookmarks -> {
                    BookmarksScreen(
                        bookmarks = bookmarks,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onRemoveBookmark = { viewModel.repository.removeBookmark(it) },
                        onClearAll = {
                            viewModel.repository.clearBookmarks()
                            viewModel.postStatus("All bookmarks deleted")
                        },
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.History -> {
                    HistoryScreen(
                        history = history,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onDeleteSelected = { ids -> viewModel.repository.deleteHistoryItems(ids) },
                        onClearBrowsingData = viewModel::clearBrowsingData,
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.Downloads -> {
                    DownloadsScreen(
                        downloads = downloads,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onRemoveDownload = { viewModel.repository.removeDownload(it) },
                        onClearAll = {
                            viewModel.repository.clearDownloads()
                            viewModel.postStatus("Downloads list cleared")
                        },
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.Extensions -> {
                    ExtensionsScreen(
                        installedExtensions = installedExtensions,
                        isLoading = extensionsLoading,
                        installingKeys = installingExtensionKeys,
                        onRefresh = viewModel::refreshExtensions,
                        onSetEnabled = viewModel::setExtensionEnabled,
                        onSetAllowedInPrivate = viewModel::setExtensionAllowedInPrivate,
                        onOpenOptions = viewModel::openExtensionOptions,
                        onTriggerAction = viewModel::triggerExtensionAction,
                        onUpdateExtension = viewModel::updateExtension,
                        onUninstallExtension = viewModel::uninstallExtension,
                        onInstallCurated = viewModel::installCuratedExtension,
                        onInstallLocalXpi = viewModel::installLocalXpi,
                        onBrowseAmo = viewModel::browseMozillaAddons,
                        onOpenUrl = viewModel::openUrlInActiveTab,
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.Passwords -> {
                    PasswordsScreen(
                        logins = savedLogins,
                        settings = preferences.passwordManager,
                        onSetOfferToSave = viewModel::setOfferToSavePasswords,
                        onSetAutoFill = viewModel::setAutoFillLogins,
                        onSetAuthenticateBeforeAutofill = viewModel::setAuthenticateBeforeAutofill,
                        onSaveLogin = viewModel::addOrUpdateSavedLogin,
                        onDeleteLogin = viewModel::deleteSavedLogin,
                        onExportCsvToUri = viewModel::exportPasswordsCsvToUri,
                        onImportCsvFromUri = viewModel::importPasswordsCsvFromUri,
                        onStatusMessage = viewModel::postStatus,
                        onBack = { viewModel.openScreen(AppScreen.Settings) }
                    )
                }

                AppScreen.WebApps -> {
                    WebAppsHubScreen(
                        installedApps = installedWebApps,
                        activeTab = activeTab,
                        onLaunchApp = { appId -> viewModel.launchWebApp(appId, returnTo = AppScreen.WebApps) },
                        onInstallWebApp = { name, url, isolated, label ->
                            viewModel.installWebApp(name, url, isolated, label)
                        },
                        onInstallDiscoverApp = { item, isolated, label ->
                            viewModel.installDiscoverWebApp(item, isolated, label)
                        },
                        onCloneApp = { app, customName, cloneLabel ->
                            viewModel.cloneInstalledWebApp(app, customName, cloneLabel)
                        },
                        onPinShortcut = viewModel::pinWebAppToHomeScreen,
                        onClearAppData = viewModel::clearWebAppData,
                        onUninstallApp = viewModel::uninstallWebApp,
                        onBack = { viewModel.openScreen(AppScreen.Settings) }
                    )
                }

                is AppScreen.StandaloneWebApp -> {
                    val targetApp = installedWebApps.firstOrNull { it.id == screen.appId }
                    if (targetApp != null) {
                        StandaloneWebAppScreen(
                            app = targetApp,
                            sessionState = webAppSessionState,
                            viewModel = viewModel,
                            onReload = viewModel::reloadStandaloneWebApp,
                            onGoBack = viewModel::goBackStandaloneWebApp,
                            onOpenInBrowser = viewModel::openStandaloneWebAppInBrowser,
                            onPinShortcut = { viewModel.pinWebAppToHomeScreen(targetApp.id) },
                            onClearAppData = { viewModel.clearWebAppData(targetApp.id) },
                            onClose = viewModel::closeStandaloneWebApp
                        )
                    } else {
                        LaunchedEffect(screen.appId) {
                            viewModel.closeStandaloneWebApp()
                        }
                    }
                }

                AppScreen.Settings -> {
                    SettingsScreen(
                        preferences = preferences,
                        appUpdateState = appUpdateState,
                        focusSection = settingsFocusSection,
                        onConsumeFocusSection = viewModel::consumeSettingsFocusSection,
                        onSelectAppearance = viewModel::setAppearance,
                        onSelectAccentPalette = viewModel::setAccentPalette,
                        onSelectToolbarLayout = viewModel::setToolbarLayout,
                        onSetShowBackButton = viewModel::setShowBackButton,
                        onSetHomeAmbientGradientEnabled = viewModel::setHomeAmbientGradientEnabled,
                        onSetForceDarkWebsites = viewModel::setForceDarkWebsites,
                        onSelectAppIconStyle = viewModel::setAppIconStyle,
                        onSetOpenTabsInBackground = viewModel::setOpenTabsInBackground,
                        onSelectAutoCloseTabs = viewModel::setAutoCloseTabs,
                        onSetConfirmBeforeExit = viewModel::setConfirmBeforeExit,
                        onSelectAppLanguage = viewModel::setAppLanguageTag,
                        onOpenPinnedUrl = viewModel::openUrlInActiveTab,
                        onSelectSearchEngine = viewModel::setSearchEngine,
                        onSetEtpEnabled = viewModel::setEtpEnabled,
                        onSetStrictBlocking = viewModel::setStrictBlocking,
                        onSetHttpsOnly = viewModel::setHttpsOnly,
                        onSetBlockAiSummaries = viewModel::setBlockAiSummaries,
                        onSetFingerprintProtectionEnabled = viewModel::setFingerprintProtectionEnabled,
                        onSetDisableWebGl = viewModel::setDisableWebGl,
                        onSetCanvasProtection = viewModel::setCanvasProtection,
                        onSetTimingApiProtection = viewModel::setTimingApiProtection,
                        onSetHideTimezone = viewModel::setHideTimezone,
                        onSetRandomizeUserAgent = viewModel::setRandomizeUserAgent,
                        onRotateUserAgentNow = viewModel::rotateUserAgentNow,
                        onSetBlockQuic = viewModel::setBlockQuic,
                        onSetDisableWebRtc = viewModel::setDisableWebRtc,
                        onSetDohEnabled = viewModel::setDohEnabled,
                        onSetDohProvider = viewModel::setDohProvider,
                        onSaveDohCustomUrl = viewModel::setDohCustomUrl,
                        onSetDohProtectionMode = viewModel::setDohProtectionMode,
                        torDaemonStatus = torDaemonStatus,
                        wireGuardState = wireGuardState,
                        ipCheckResult = ipCheckResult,
                        pendingVpnConsentMode = pendingVpnConsentMode,
                        onSelectProxyMode = viewModel::selectProxyConnectionMode,
                        onSaveCustomProxy = viewModel::saveCustomProxyConfig,
                        onSaveTorBridge = viewModel::saveTorBridgeConfig,
                        onCheckTorDaemon = viewModel::checkTorDaemonStatus,
                        onImportWireGuardText = viewModel::importWireGuardConfigText,
                        onImportWireGuardUri = viewModel::importWireGuardConfigFromUri,
                        onClearWireGuardProfile = viewModel::clearWireGuardProfile,
                        onRequestConnectWireGuard = viewModel::requestConnectWireGuard,
                        onVpnPermissionResult = viewModel::onVpnPermissionResult,
                        onTestProxyConnection = viewModel::testProxyConnection,
                        onRemoveSiteOverride = viewModel::removeSiteOverride,
                        onOpenSync = { viewModel.openScreen(AppScreen.EncryptedSync) },
                        installedExtensionsCount = installedExtensions.size,
                        onOpenExtensions = { viewModel.openScreen(AppScreen.Extensions) },
                        installedWebAppsCount = installedWebApps.size,
                        onOpenWebApps = { viewModel.openScreen(AppScreen.WebApps) },
                        savedLoginsCount = savedLogins.size,
                        onOpenPasswords = { viewModel.openScreen(AppScreen.Passwords) },
                        onSetBackgroundAudioPlayback = viewModel::setBackgroundAudioPlayback,
                        onSetAutoPictureInPicture = viewModel::setAutoPictureInPicture,
                        onSetAutoplayPolicy = viewModel::setAutoplayPolicy,
                        onSetFullscreenBrightnessGesture = viewModel::setFullscreenBrightnessGesture,
                        onSetFullscreenVolumeGesture = viewModel::setFullscreenVolumeGesture,
                        onSetFullscreenSeekGesture = viewModel::setFullscreenSeekGesture,
                        onSetDefaultPlaybackSpeed = viewModel::setDefaultPlaybackSpeed,
                        onSetProtectedMediaDrmEnabled = viewModel::setProtectedMediaDrmEnabled,
                        onSetMediaGrabberAutoDetect = viewModel::setMediaGrabberAutoDetect,
                        onSetMediaGrabberDirectory = viewModel::setMediaGrabberDirectory,
                        onClearGranularBrowsingData = { clearCache, clearCookies, clearHistory ->
                            viewModel.clearBrowsingData(
                                clearCache = clearCache,
                                clearCookiesAndSiteData = clearCookies,
                                clearHistory = clearHistory
                            )
                        },
                        onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                        onDownloadUpdateApk = viewModel::downloadUpdateApk,
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.EncryptedSync -> {
                    EncryptedSyncScreen(
                        preferences = preferences,
                        syncInProgress = syncInProgress,
                        onExportToUri = viewModel::exportEncryptedVaultToUri,
                        onImportFromUri = viewModel::importEncryptedVaultFromUri,
                        onPushRemote = viewModel::pushEncryptedRemoteSync,
                        onPullRemote = viewModel::pullEncryptedRemoteSync,
                        onMessage = viewModel::postStatus,
                        onBack = viewModel::returnToBrowser
                    )
                }

                AppScreen.Info -> {
                    InfoScreen(
                        appUpdateState = appUpdateState,
                        onCheckForUpdates = { viewModel.checkForAppUpdates(silent = false) },
                        onDownloadUpdateApk = viewModel::downloadUpdateApk,
                        onBack = viewModel::returnToBrowser
                    )
                }
            }

            // Full-Screen Tab Switcher with fluid GPU morph/scale enter & reverse zoom-into-page exit
            AnimatedVisibility(
                visible = currentScreen == AppScreen.Browser && showTabSwitcher && !isInPipMode,
                enter = scaleIn(
                    initialScale = 0.93f,
                    transformOrigin = TransformOrigin.Center,
                    animationSpec = MeruMotion.SpatialSpringFloat
                ) + slideInVertically(
                    animationSpec = MeruMotion.SpatialSpringIntOffset
                ) { it / 16 } + fadeIn(
                    animationSpec = MeruMotion.enterTween(MeruMotion.DurationQuick)
                ),
                exit = scaleOut(
                    targetScale = 1.055f,
                    transformOrigin = TransformOrigin.Center,
                    animationSpec = MeruMotion.enterTween(MeruMotion.DurationMedium)
                ) + slideOutVertically(
                    animationSpec = MeruMotion.enterTween(MeruMotion.DurationMedium)
                ) { -it / 24 } + fadeOut(
                    animationSpec = MeruMotion.enterTween(MeruMotion.DurationMedium - 20)
                )
            ) {
                TabSwitcherScreen(
                    tabs = tabs,
                    tabGroups = tabGroups,
                    activeTabId = activeTab.id,
                    tabThumbnails = tabThumbnails,
                    initialPrivateMode = activeTab.isPrivate,
                    onSelectTab = viewModel::switchTab,
                    onCloseTab = { tabId -> viewModel.closeTab(tabId, allowUndo = true) },
                    onCloseAllInMode = viewModel::closeAllTabsInMode,
                    onNewTab = { isPrivate -> viewModel.openNewTab(isPrivate = isPrivate) },
                    onCreateGroup = { ids, title, color -> viewModel.createTabGroup(ids, title, color) },
                    onAddTabToGroup = viewModel::addTabToGroup,
                    onMergeTabsIntoGroup = viewModel::mergeTabsIntoGroup,
                    onRemoveTabFromGroup = viewModel::removeTabFromGroup,
                    onRenameAndRecolorGroup = viewModel::renameAndRecolorGroup,
                    onNewTabInGroup = { groupId -> viewModel.openNewTabInGroup(groupId) },
                    onUngroupAllInGroup = viewModel::ungroupAllTabsInGroup,
                    onCloseTabGroup = viewModel::closeTabGroup,
                    onDone = { viewModel.setTabSwitcherVisible(false) }
                )
            }

            // Live WebExtension Action Popup Sheet (e.g. uBlock Origin, Dark Reader)
            val popup = activeExtensionPopup
            if (popup != null && !isInPipMode) {
                val popupHasOptions = remember(installedExtensions, popup.extensionId) {
                    installedExtensions.firstOrNull { it.id == popup.extensionId }?.hasOptionsPage == true
                }
                ExtensionPopupSheet(
                    popup = popup,
                    hasOptionsPage = popupHasOptions,
                    onOpenOptions = { viewModel.openExtensionOptions(popup.extensionId) },
                    onDismiss = viewModel::dismissExtensionPopup
                )
            }

            // Global Themed WebExtension Install / Update / Optional Permission Prompt
            val extPrompt = pendingExtensionPrompt
            if (extPrompt != null && !isInPipMode) {
                ExtensionPromptHost(prompt = extPrompt)
            }

            if (!isInPipMode) {
                SnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 76.dp, start = 16.dp, end = 16.dp)
                ) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = if (meruColors.isDark) meruColors.bgElevated else Color(0xFF181B20),
                        contentColor = if (meruColors.isDark) MaterialTheme.colorScheme.onSurface else Color(0xFFF3F4F6),
                        actionColor = when {
                            activeTab.isPrivate -> meruColors.privateAccent
                            meruColors.isDark -> meruColors.accent
                            else -> Color(0xFFE4E7EC)
                        }
                    )
                }
            }
        }
    }
}
