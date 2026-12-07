package com.merubrowser.app.ui.screens

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.net.Uri
import android.provider.Settings
import android.view.ViewGroup
import android.view.WindowManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Devices
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Tab
import androidx.compose.material.icons.rounded.BrightnessMedium
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.merubrowser.app.R
import com.merubrowser.app.model.ActiveMediaState
import com.merubrowser.app.model.AppScreen
import com.merubrowser.app.model.AppUpdateState
import com.merubrowser.app.model.BookmarkItem
import com.merubrowser.app.model.BrowserPreferences
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.FindInPageState
import com.merubrowser.app.model.FullscreenState
import com.merubrowser.app.model.PendingExternalIntent
import com.merubrowser.app.model.PendingSitePermission
import com.merubrowser.app.model.PendingWebPrompt
import com.merubrowser.app.model.SearchSuggestion
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.theme.meruSwitchColors
import com.merubrowser.app.ui.viewmodel.BrowserViewModel
import com.merubrowser.app.util.UrlResolver
import kotlinx.coroutines.delay
import java.text.NumberFormat

import kotlin.math.roundToInt

private sealed interface FullscreenGestureHudState {
    data class Brightness(val fraction: Float) : FullscreenGestureHudState
    data class Volume(val fraction: Float, val isMuted: Boolean) : FullscreenGestureHudState
    data class Seek(val deltaSeconds: Int) : FullscreenGestureHudState
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    viewModel: BrowserViewModel,
    tabs: List<BrowserTab>,
    activeTab: BrowserTab,
    preferences: BrowserPreferences,
    bookmarks: List<BookmarkItem>,
    findState: FindInPageState,
    isSearchFocused: Boolean,
    searchQuery: String,
    searchSuggestions: List<SearchSuggestion>,
    appUpdateState: AppUpdateState,
    showShieldsSheet: Boolean,
    showPowerToolsSheet: Boolean,
    showMenuSheet: Boolean,
    showUpdatesSheet: Boolean,
    pendingExternalIntent: PendingExternalIntent?,
    fullscreenState: FullscreenState,
    activeMediaState: ActiveMediaState,
    isInPipMode: Boolean,
    pendingSitePermission: PendingSitePermission?,
    pendingWebPrompt: PendingWebPrompt?,
    onEnterPipMode: () -> Unit,
    onApproveSitePermission: (PendingSitePermission) -> Unit,
    onDenySitePermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    var showClearDataConfirm by remember { mutableStateOf(false) }
    var showInstallWebAppDialog by remember { mutableStateOf(false) }
    val pendingLinkContext by viewModel.pendingLinkContext.collectAsStateWithLifecycle()
    val pendingLoginPrompt by viewModel.pendingLoginPrompt.collectAsStateWithLifecycle()
    val installedExtensions by viewModel.installedExtensions.collectAsStateWithLifecycle()
    val showExtensionsActionSheet by viewModel.showExtensionsActionSheet.collectAsStateWithLifecycle()
    val tabGroups by viewModel.tabGroups.collectAsStateWithLifecycle()
    val enabledExtensionsCount = remember(installedExtensions, activeTab.isPrivate) {
        installedExtensions.count { ext ->
            ext.enabled && (!activeTab.isPrivate || ext.allowedInPrivateBrowsing)
        }
    }
    val activeTabGroup = remember(activeTab.groupId, activeTab.isPrivate, tabGroups) {
        if (activeTab.isPrivate || activeTab.groupId == null) null
        else tabGroups.firstOrNull { it.id == activeTab.groupId }
    }
    val activeGroupSiblings = remember(tabs, activeTabGroup) {
        activeTabGroup?.let { grp ->
            tabs.filter { !it.isPrivate && it.groupId == grp.id }
        }.orEmpty()
    }

    val isImmersiveVideo = fullscreenState.isFullscreen || isInPipMode
    val layout = preferences.toolbarLayout
    val isBottomMode = layout == ToolbarLayout.BOTTOM
    val isTopMode = layout == ToolbarLayout.TOP
    val defaultMenuAnchorTopRight = layout == ToolbarLayout.TOP ||
        (layout == ToolbarLayout.SPLIT && activeTab.isStartPage)
    var menuAnchorTopRight by remember(layout, activeTab.isStartPage) {
        mutableStateOf(defaultMenuAnchorTopRight)
    }

    val isBookmarked = remember(bookmarks, activeTab.url) {
        !activeTab.isStartPage && bookmarks.any { UrlResolver.urlsMatch(it.url, activeTab.url) }
    }
    val siteShieldsUp = remember(activeTab.url, preferences.privacy) {
        viewModel.isSiteShieldsUp(activeTab.url, preferences.privacy)
    }
    val chromeUaActive = remember(activeTab.url, preferences.privacy) {
        viewModel.isChromeUaSpoofed(activeTab.url, preferences.privacy)
    }

    fun shareActivePage() {
        val url = activeTab.url
        if (activeTab.isStartPage || url.isBlank()) {
            viewModel.postStatus("Open a webpage to share it")
            return
        }
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                putExtra(Intent.EXTRA_TEXT, url)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share page"))
        }.onFailure {
            viewModel.postStatus("Unable to open share sheet")
        }
    }

    fun openActiveUrlInExternalBrowser() {
        val url = activeTab.url
        if (!UrlResolver.isSafeHttpUrl(url)) {
            viewModel.postStatus("Open an HTTP/HTTPS page to hand off")
            return
        }
        runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
            context.startActivity(Intent.createChooser(intent, "Open in external browser"))
        }.onFailure {
            viewModel.postStatus("No external browser available")
        }
    }

    val activeModeTabCount = remember(tabs, activeTab.isPrivate) {
        tabs.count { it.isPrivate == activeTab.isPrivate }
    }
    val isRestingHome = activeTab.isStartPage && !isSearchFocused && !isImmersiveVideo

    Box(
        modifier = modifier
            .fillMaxSize()
            .then(
                when {
                    isImmersiveVideo -> Modifier.background(Color.Black)
                    isRestingHome -> Modifier.homeAmbientCanvas(
                        meruColors = meruColors,
                        isPrivate = activeTab.isPrivate,
                        ambientGradientEnabled = preferences.homeAmbientGradientEnabled
                    )
                    else -> Modifier.background(meruColors.bgDeep)
                }
            )
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Chrome (Top & Split modes — hidden in Bottom mode and during fullscreen/PiP)
            if (!isImmersiveVideo) {
                TopBrowserChrome(
                    layout = layout,
                    activeTab = activeTab,
                    tabCount = activeModeTabCount,
                    showBackButton = preferences.showBackButton,
                    siteShieldsUp = siteShieldsUp,
                    updateAvailable = appUpdateState.updateAvailable,
                    isSearchFocused = isSearchFocused,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSearchSubmit = viewModel::submitSearch,
                    onSearchDismiss = viewModel::dismissSearch,
                    onAddressPillClick = { viewModel.beginSearch() },
                    onBackClick = { viewModel.goBack() },
                    onHomeClick = viewModel::navigateToStartPage,
                    onShieldsClick = { viewModel.setShieldsSheetVisible(true) },
                    onReloadOrStopClick = viewModel::reloadOrStop,
                    onUpdatesClick = { viewModel.setUpdatesSheetVisible(true) },
                    onTabSwitcherClick = { viewModel.setTabSwitcherVisible(true) },
                    onMenuClick = {
                        menuAnchorTopRight = true
                        viewModel.setMenuSheetVisible(true)
                    }
                )
            }

            // Collapsible Find in Page Bar (GPU slide + fade)
            AnimatedVisibility(
                visible = !isImmersiveVideo && findState.visible && !isSearchFocused,
                enter = slideInVertically(MeruMotion.SpatialSpringIntOffset) { -it } +
                    fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)),
                exit = slideOutVertically(MeruMotion.exitTween(MeruMotion.DurationInstant)) { -it } +
                    fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
            ) {
                FindInPageBar(
                    state = findState,
                    addStatusBarPadding = isBottomMode,
                    onQueryChange = viewModel::updateFindQuery,
                    onPrevious = { viewModel.findNext(forward = false) },
                    onNext = { viewModel.findNext(forward = true) },
                    onClose = viewModel::closeFind
                )
            }

            // Main Viewport: Direct unclipped GeckoView host during browsing (zero offscreen layer conflict)
            val hasQuickGroupStrip = !isImmersiveVideo &&
                !isSearchFocused &&
                activeTabGroup != null &&
                activeGroupSiblings.isNotEmpty()
            val hasActiveLoginPrompt = !isImmersiveVideo &&
                !isSearchFocused &&
                pendingLoginPrompt?.tabId == activeTab.id
            val viewportInsetModifier = if (isImmersiveVideo) {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
            } else {
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .then(if (isBottomMode && !findState.visible) Modifier.statusBarsPadding() else Modifier)
                    .then(
                        if (isTopMode) {
                            if (isSearchFocused) Modifier.navigationBarsPadding().imePadding()
                            else if (hasQuickGroupStrip || hasActiveLoginPrompt) Modifier
                            else Modifier.navigationBarsPadding()
                        } else if (layout == ToolbarLayout.SPLIT && isSearchFocused) {
                            Modifier.navigationBarsPadding().imePadding()
                        } else {
                            Modifier
                        }
                    )
            }

            Box(modifier = viewportInsetModifier) {
                if (!activeTab.isStartPage) {
                    val coverColor = meruColors.bgDeep.toArgb()
                    val shouldKeepScreenOn = fullscreenState.isFullscreen ||
                        (activeMediaState.isPlaying && activeMediaState.hasVideo)
                    val pullProgressState = remember(activeTab.id) { mutableFloatStateOf(0f) }
                    val pullEnabled = !isImmersiveVideo && !isSearchFocused && activeTab.loadError == null
                    val fullscreenGesturesActive = fullscreenState.isFullscreen && !isInPipMode
                    val mediaPrefs = preferences.media
                    val audioManager = remember(context) {
                        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                    }
                    var gestureHud by remember { mutableStateOf<FullscreenGestureHudState?>(null) }
                    var gestureHudGeneration by remember { mutableIntStateOf(0) }
                    var gestureHudActiveDrag by remember { mutableStateOf(false) }
                    var brightnessAccumulator by remember { mutableFloatStateOf(-1f) }
                    var volumeAccumulator by remember { mutableFloatStateOf(-1f) }

                    // Restore automatic system brightness whenever leaving fullscreen
                    DisposableEffect(fullscreenGesturesActive) {
                        onDispose {
                            if (fullscreenGesturesActive) {
                                val activity = context as? Activity
                                if (activity != null) {
                                    val lp = activity.window.attributes
                                    if (lp.screenBrightness >= 0f) {
                                        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                                        activity.window.attributes = lp
                                    }
                                }
                                brightnessAccumulator = -1f
                                volumeAccumulator = -1f
                                gestureHud = null
                                gestureHudActiveDrag = false
                            }
                        }
                    }

                    LaunchedEffect(gestureHudGeneration, gestureHudActiveDrag) {
                        if (gestureHud != null && !gestureHudActiveDrag) {
                            delay(750L)
                            gestureHud = null
                        }
                    }

                    val handleBrightnessGesture: (Float, Boolean) -> Unit = { deltaFraction, isFinished ->
                        if (isFinished) {
                            gestureHudActiveDrag = false
                            gestureHudGeneration++
                        } else {
                            val activity = context as? Activity
                            if (activity != null) {
                                if (brightnessAccumulator < 0f) {
                                    val existing = activity.window.attributes.screenBrightness
                                    brightnessAccumulator = if (existing >= 0f) {
                                        existing
                                    } else {
                                        runCatching {
                                            Settings.System.getInt(
                                                context.contentResolver,
                                                Settings.System.SCREEN_BRIGHTNESS
                                            ) / 255f
                                        }.getOrDefault(0.5f)
                                    }.coerceIn(0.05f, 1.0f)
                                }
                                brightnessAccumulator = (brightnessAccumulator + deltaFraction).coerceIn(0.05f, 1.0f)
                                val lp = activity.window.attributes
                                lp.screenBrightness = brightnessAccumulator
                                activity.window.attributes = lp
                                gestureHudActiveDrag = true
                                gestureHud = FullscreenGestureHudState.Brightness(brightnessAccumulator)
                                gestureHudGeneration++
                            }
                        }
                    }

                    val handleVolumeGesture: (Float, Boolean) -> Unit = { deltaFraction, isFinished ->
                        if (isFinished) {
                            volumeAccumulator = -1f
                            gestureHudActiveDrag = false
                            gestureHudGeneration++
                        } else if (audioManager != null) {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
                            if (volumeAccumulator < 0f) {
                                volumeAccumulator = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol
                            }
                            volumeAccumulator = (volumeAccumulator + deltaFraction).coerceIn(0f, 1f)
                            val targetIndex = (volumeAccumulator * maxVol).roundToInt().coerceIn(0, maxVol)
                            runCatching {
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetIndex, 0)
                            }
                            gestureHudActiveDrag = true
                            gestureHud = FullscreenGestureHudState.Volume(
                                fraction = volumeAccumulator,
                                isMuted = targetIndex == 0
                            )
                            gestureHudGeneration++
                        }
                    }

                    val handleSeekGesture: (Int, Boolean, Boolean) -> Unit = { deltaSeconds, isCommit, isCancelled ->
                        when {
                            isCancelled -> {
                                gestureHudActiveDrag = false
                                gestureHud = null
                            }
                            isCommit -> {
                                gestureHudActiveDrag = false
                                if (deltaSeconds != 0) {
                                    viewModel.seekActiveMediaByDelta(deltaSeconds)
                                    gestureHud = FullscreenGestureHudState.Seek(deltaSeconds)
                                    gestureHudGeneration++
                                } else {
                                    gestureHud = null
                                }
                            }
                            else -> {
                                gestureHudActiveDrag = true
                                gestureHud = FullscreenGestureHudState.Seek(deltaSeconds)
                                gestureHudGeneration++
                            }
                        }
                    }

                    AndroidView(
                        factory = { ctx ->
                            MeruPullToRefreshContainer(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                applyThemeBackground(coverColor)
                                isPullEnabled = pullEnabled
                                isAtTopProvider = { viewModel.isActiveTabScrolledToTop() }
                                onPullProgressChanged = { pullProgressState.floatValue = it }
                                onRefreshTriggered = { viewModel.refreshActiveTab() }
                                isFullscreenGestureMode = fullscreenGesturesActive
                                brightnessGestureEnabled = mediaPrefs.fullscreenBrightnessGesture
                                volumeGestureEnabled = mediaPrefs.fullscreenVolumeGesture
                                seekGestureEnabled = mediaPrefs.fullscreenSeekGesture
                                onBrightnessGesture = handleBrightnessGesture
                                onVolumeGesture = handleVolumeGesture
                                onSeekGesture = handleSeekGesture
                                val desiredSession = viewModel.getSessionForTab(activeTab)
                                viewModel.geckoManager.attachSessionToView(geckoView, desiredSession, coverColor)
                            }
                        },
                        update = { container ->
                            container.applyThemeBackground(coverColor)
                            container.isPullEnabled = pullEnabled
                            container.isAtTopProvider = { viewModel.isActiveTabScrolledToTop() }
                            container.onPullProgressChanged = { pullProgressState.floatValue = it }
                            container.onRefreshTriggered = { viewModel.refreshActiveTab() }
                            container.isFullscreenGestureMode = fullscreenGesturesActive
                            container.brightnessGestureEnabled = mediaPrefs.fullscreenBrightnessGesture
                            container.volumeGestureEnabled = mediaPrefs.fullscreenVolumeGesture
                            container.seekGestureEnabled = mediaPrefs.fullscreenSeekGesture
                            container.onBrightnessGesture = handleBrightnessGesture
                            container.onVolumeGesture = handleVolumeGesture
                            container.onSeekGesture = handleSeekGesture
                            val geckoView = container.geckoView
                            val desiredSession = viewModel.getSessionForTab(activeTab)
                            if (geckoView.session !== desiredSession || !desiredSession.isOpen) {
                                viewModel.geckoManager.attachSessionToView(geckoView, desiredSession, coverColor)
                            } else {
                                viewModel.geckoManager.syncCompositorClearColor(desiredSession, coverColor)
                            }
                            if (geckoView.keepScreenOn != shouldKeepScreenOn) {
                                geckoView.keepScreenOn = shouldKeepScreenOn
                            }
                        },
                        onRelease = { container ->
                            container.resetGestureState()
                            container.geckoView.keepScreenOn = false
                            viewModel.geckoManager.detachView(container.geckoView)
                        },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("meru_geckoview_container")
                    )

                    // Floating Pull-to-Refresh indicator isolated in its own recomposition scope
                    PullToRefreshIndicatorOverlay(
                        pullProgressProvider = { pullProgressState.floatValue },
                        pullEnabled = pullEnabled,
                        isPrivate = activeTab.isPrivate,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )

                    // Clean native error page with Retry UI when a site fails to load
                    val activeLoadError = activeTab.loadError
                    if (activeLoadError != null && !isSearchFocused && !isImmersiveVideo) {
                        BrowserErrorPage(
                            error = activeLoadError,
                            canGoBack = activeTab.canGoBack,
                            isPrivate = activeTab.isPrivate,
                            onRetry = viewModel::refreshActiveTab,
                            onGoBack = { viewModel.goBack() },
                            onGoHome = viewModel::navigateToStartPage
                        )
                    }

                    // Only compose SearchSuggestionsOverlay on top of GeckoView when actively searching
                    androidx.compose.animation.AnimatedVisibility(
                        visible = isSearchFocused && !isImmersiveVideo,
                        enter = slideInVertically(MeruMotion.SpatialSpringIntOffset) {
                            if (isBottomMode) it / 10 else -it / 10
                        } + fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)),
                        exit = slideOutVertically(MeruMotion.exitTween(MeruMotion.DurationInstant)) {
                            if (isBottomMode) it / 12 else -it / 12
                        } + fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)),
                        label = "webpage_search_overlay"
                    ) {
                        SearchSuggestionsOverlay(
                            query = searchQuery,
                            suggestions = searchSuggestions,
                            isPrivate = activeTab.isPrivate,
                            reverseStack = isBottomMode,
                            onSelectSuggestion = { suggestion ->
                                viewModel.submitSearch(suggestion.targetValue)
                            },
                            onFillSuggestionText = viewModel::updateSearchQuery
                        )
                    }

                    // Centered Monochrome Fullscreen Gesture HUD (Brightness / Volume / Seek)
                    val activeHud = gestureHud
                    androidx.compose.animation.AnimatedVisibility(
                        visible = fullscreenGesturesActive && activeHud != null,
                        enter = scaleIn(
                            initialScale = 0.92f,
                            animationSpec = MeruMotion.TactileSpringFloat
                        ) + fadeIn(MeruMotion.enterTween(MeruMotion.DurationInstant)),
                        exit = scaleOut(
                            targetScale = 0.94f,
                            animationSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
                        ) + fadeOut(MeruMotion.exitTween(MeruMotion.DurationQuick)),
                        modifier = Modifier.align(Alignment.Center)
                    ) {
                        if (activeHud != null) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = Color(0xCC0D0F12),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.testTag("fullscreen_gesture_hud")
                            ) {
                                when (activeHud) {
                                    is FullscreenGestureHudState.Brightness -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.BrightnessMedium,
                                                    contentDescription = "Brightness",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = "${(activeHud.fraction * 100).roundToInt()}%",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { activeHud.fraction.coerceIn(0f, 1f) },
                                                color = Color.White,
                                                trackColor = Color.White.copy(alpha = 0.22f),
                                                modifier = Modifier
                                                    .width(124.dp)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                            )
                                        }
                                    }

                                    is FullscreenGestureHudState.Volume -> {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = if (activeHud.isMuted) {
                                                        Icons.Rounded.VolumeOff
                                                    } else {
                                                        Icons.Rounded.VolumeUp
                                                    },
                                                    contentDescription = "Volume",
                                                    tint = Color.White,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                                Text(
                                                    text = if (activeHud.isMuted) {
                                                        "Muted"
                                                    } else {
                                                        "${(activeHud.fraction * 100).roundToInt()}%"
                                                    },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color.White
                                                )
                                            }
                                            LinearProgressIndicator(
                                                progress = { activeHud.fraction.coerceIn(0f, 1f) },
                                                color = Color.White,
                                                trackColor = Color.White.copy(alpha = 0.22f),
                                                modifier = Modifier
                                                    .width(124.dp)
                                                    .height(4.dp)
                                                    .clip(RoundedCornerShape(999.dp))
                                            )
                                        }
                                    }

                                    is FullscreenGestureHudState.Seek -> {
                                        val forward = activeHud.deltaSeconds >= 0
                                        val sign = if (forward) "+" else ""
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (forward) {
                                                    Icons.Rounded.FastForward
                                                } else {
                                                    Icons.Rounded.FastRewind
                                                },
                                                contentDescription = "Seek",
                                                tint = Color.White,
                                                modifier = Modifier.size(22.dp)
                                            )
                                            Text(
                                                text = "$sign${activeHud.deltaSeconds}s",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Auto-fading quick fullscreen Speed + PiP + Exit pill (leaves composition after 4s)
                    if (fullscreenState.isFullscreen && !isInPipMode) {
                        val fullscreenSpeedSteps = remember { listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }
                        var liveSpeed by remember(fullscreenState.tabId, mediaPrefs.defaultPlaybackSpeed) {
                            mutableFloatStateOf(mediaPrefs.defaultPlaybackSpeed)
                        }
                        var pillInteractionNonce by remember(fullscreenState.tabId) { mutableIntStateOf(0) }
                        var showFullscreenPill by remember(fullscreenState.tabId) { mutableStateOf(true) }
                        LaunchedEffect(fullscreenState.tabId, pillInteractionNonce) {
                            showFullscreenPill = true
                            delay(4_000L)
                            showFullscreenPill = false
                        }
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showFullscreenPill,
                            enter = scaleIn(
                                initialScale = 0.92f,
                                animationSpec = MeruMotion.TactileSpringFloat
                            ) + fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)),
                            exit = fadeOut(MeruMotion.exitTween(MeruMotion.DurationMedium)),
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 16.dp, end = 16.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color(0xB80B0D0F),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier.testTag("fullscreen_controls_pill")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    val speedLabel = if (liveSpeed % 1f == 0f) {
                                        "${liveSpeed.toInt()}×"
                                    } else {
                                        "${liveSpeed}×"
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = Color.White.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(999.dp))
                                            .clickable {
                                                val currentIdx = fullscreenSpeedSteps.indexOfFirst {
                                                    kotlin.math.abs(it - liveSpeed) < 0.05f
                                                }
                                                val nextSpeed = fullscreenSpeedSteps[(currentIdx + 1) % fullscreenSpeedSteps.size]
                                                liveSpeed = nextSpeed
                                                pillInteractionNonce++
                                                viewModel.setActivePlaybackSpeed(nextSpeed)
                                            }
                                            .testTag("fullscreen_speed_button")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        ) {
                                            Text(
                                                text = speedLabel,
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = Color.White
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = onEnterPipMode,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("fullscreen_pip_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PictureInPictureAlt,
                                            contentDescription = stringResource(R.string.cd_enter_pip),
                                            tint = Color.White,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = viewModel::exitFullscreen,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("fullscreen_exit_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.FullscreenExit,
                                            contentDescription = stringResource(R.string.cd_exit_fullscreen),
                                            tint = Color.White,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    // StartPage mode (GeckoView is not mounted) — GPU-only directional search glide
                    AnimatedContent(
                        targetState = isSearchFocused,
                        transitionSpec = {
                            val glideSign = if (isBottomMode) 1 else -1
                            when {
                                !initialState && targetState -> {
                                    (slideInVertically(
                                        animationSpec = MeruMotion.SpatialSpringIntOffset
                                    ) { glideSign * (it / 10) } +
                                        fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick))) togetherWith
                                        (scaleOut(
                                            targetScale = 0.975f,
                                            animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                                        ) + slideOutVertically(
                                            animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                                        ) { glideSign * (it / 16) } +
                                            fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)))
                                }

                                else -> {
                                    (scaleIn(
                                        initialScale = 0.975f,
                                        animationSpec = MeruMotion.SpatialSpringFloat
                                    ) + slideInVertically(
                                        animationSpec = MeruMotion.SpatialSpringIntOffset
                                    ) { glideSign * (it / 16) } +
                                        fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick))) togetherWith
                                        (slideOutVertically(
                                            animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                                        ) { glideSign * (it / 10) } +
                                            fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)))
                                }
                            }.using(SizeTransform(clip = false))
                        },
                        label = "startpage_search_transition"
                    ) { focused ->
                        if (focused) {
                            SearchSuggestionsOverlay(
                                query = searchQuery,
                                suggestions = searchSuggestions,
                                isPrivate = activeTab.isPrivate,
                                reverseStack = isBottomMode,
                                onSelectSuggestion = { suggestion ->
                                    viewModel.submitSearch(suggestion.targetValue)
                                },
                                onFillSuggestionText = viewModel::updateSearchQuery
                            )
                        } else {
                            StartPage(
                                isPrivate = activeTab.isPrivate,
                                pinnedSites = preferences.pinnedSites,
                                onSearchPillClick = { viewModel.beginSearch("") },
                                onNewPrivateTab = viewModel::openOrSwitchToPrivateHomeTab,
                                onOpenDownloads = { viewModel.openScreen(AppScreen.Downloads) },
                                onOpenPinnedSite = viewModel::openUrlInActiveTab,
                                onSavePinnedSite = viewModel::savePinnedSite,
                                onRemovePinnedSite = viewModel::removePinnedSite
                            )
                        }
                    }
                }
            }

            // Sleek In-Browser Save/Update Password & Biometric Autofill Bar
            val activeLoginPrompt = if (!isImmersiveVideo && !isSearchFocused && pendingLoginPrompt?.tabId == activeTab.id) {
                pendingLoginPrompt
            } else {
                null
            }
            PasswordBrowserPromptBar(
                prompt = activeLoginPrompt,
                addBottomNavPadding = isTopMode && !hasQuickGroupStrip,
                onConfirmSave = viewModel::confirmPendingLoginSave,
                onSelectAutofill = viewModel::selectPendingAutofillLogin,
                onDismiss = viewModel::dismissPendingLoginPrompt,
                onStatusMessage = viewModel::postStatus
            )

            // Minimal Quick Group Switcher Strip while browsing a grouped Regular tab
            if (hasQuickGroupStrip && activeTabGroup != null) {
                QuickGroupTabStrip(
                    group = activeTabGroup,
                    siblingTabs = activeGroupSiblings,
                    activeTabId = activeTab.id,
                    addBottomNavPadding = isTopMode,
                    onSelectTab = viewModel::switchTab,
                    onNewTabInGroup = { viewModel.openNewTabInGroup(activeTabGroup.id) },
                    onOpenTabSwitcher = { viewModel.setTabSwitcherVisible(true) }
                )
            }

            // Bottom Chrome (Bottom & Split modes — hidden in Top mode and during fullscreen/PiP)
            if (!isImmersiveVideo) {
                BottomBrowserChrome(
                    layout = layout,
                    activeTab = activeTab,
                    tabCount = activeModeTabCount,
                    showBackButton = preferences.showBackButton,
                    siteShieldsUp = siteShieldsUp,
                    updateAvailable = appUpdateState.updateAvailable,
                    isSearchFocused = isSearchFocused,
                    searchQuery = searchQuery,
                    onSearchQueryChange = viewModel::updateSearchQuery,
                    onSearchSubmit = viewModel::submitSearch,
                    onSearchDismiss = viewModel::dismissSearch,
                    onAddressPillClick = { viewModel.beginSearch() },
                    onBackClick = { viewModel.goBack() },
                    onHomeClick = viewModel::navigateToStartPage,
                    onNewTabClick = { viewModel.openNewTab(isPrivate = activeTab.isPrivate) },
                    onBookmarksClick = { viewModel.openScreen(AppScreen.Bookmarks) },
                    onShieldsClick = { viewModel.setShieldsSheetVisible(true) },
                    onReloadOrStopClick = viewModel::reloadOrStop,
                    onUpdatesClick = { viewModel.setUpdatesSheetVisible(true) },
                    onTabSwitcherClick = { viewModel.setTabSwitcherVisible(true) },
                    onMenuClick = {
                        menuAnchorTopRight = false
                        viewModel.setMenuSheetVisible(true)
                    }
                )
            }
        }

        // Origin-Anchored Floating Overflow Menu (expands directly out of the ⋮ corner)
        FloatingOverflowMenuOverlay(
            visible = showMenuSheet && !isImmersiveVideo,
            anchorTopRight = menuAnchorTopRight,
            isStartPage = activeTab.isStartPage,
            isLoading = activeTab.isLoading,
            isDesktopMode = activeTab.isDesktopMode,
            isReaderMode = activeTab.isReaderMode,
            isBookmarked = isBookmarked,
            onDismiss = { viewModel.setMenuSheetVisible(false) },
            onReloadOrStop = {
                viewModel.setMenuSheetVisible(false)
                viewModel.reloadOrStop()
            },
            onToggleBookmark = {
                viewModel.setMenuSheetVisible(false)
                viewModel.toggleBookmarkForActiveTab()
            },
            onPinToHome = {
                viewModel.setMenuSheetVisible(false)
                viewModel.pinActiveTabToHome()
            },
            onPowerTools = {
                viewModel.setMenuSheetVisible(false)
                viewModel.setPowerToolsSheetVisible(true)
            },
            onShare = {
                viewModel.setMenuSheetVisible(false)
                shareActivePage()
            },
            onNewTab = {
                viewModel.setMenuSheetVisible(false)
                viewModel.openNewTab(isPrivate = false)
            },
            onNewPrivateTab = {
                viewModel.setMenuSheetVisible(false)
                viewModel.openNewTab(isPrivate = true)
            },
            onOpenBookmarks = { viewModel.openScreen(AppScreen.Bookmarks) },
            onOpenHistory = { viewModel.openScreen(AppScreen.History) },
            onOpenDownloads = { viewModel.openScreen(AppScreen.Downloads) },
            extensionCount = enabledExtensionsCount,
            onOpenExtensions = { viewModel.openExtensionsEntryPoint() },
            showInstallAppOption = !activeTab.isStartPage && activeTab.pwaMetadata?.isPwaCompatible == true,
            onInstallWebApp = {
                viewModel.setMenuSheetVisible(false)
                showInstallWebAppDialog = true
            },
            onToggleDesktopSite = {
                viewModel.setMenuSheetVisible(false)
                viewModel.toggleDesktopModeForActiveTab()
            },
            onFindInPage = viewModel::openFindInPage,
            onOpenSettings = { viewModel.openScreen(AppScreen.Settings) },
            onOpenInfo = { viewModel.openScreen(AppScreen.Info) },
            onClearBrowsingData = {
                viewModel.setMenuSheetVisible(false)
                showClearDataConfirm = true
            }
        )
    }

    if (showInstallWebAppDialog && !activeTab.isStartPage) {
        val pwaMeta = activeTab.pwaMetadata
        val suggestedUrl = pwaMeta?.startUrl?.takeIf { UrlResolver.isSafeHttpUrl(it) } ?: activeTab.url
        val suggestedName = pwaMeta?.appName?.ifBlank { null } ?: activeTab.title
        InstallPageAsWebAppDialog(
            suggestedName = suggestedName,
            startUrl = suggestedUrl,
            isDetectedPwa = pwaMeta?.isPwaCompatible == true,
            onDismiss = { showInstallWebAppDialog = false },
            onConfirmInstall = { customName, isolatedContainer, cloneLabel ->
                showInstallWebAppDialog = false
                viewModel.installCurrentTabAsWebApp(
                    customName = customName,
                    isolatedContainer = isolatedContainer,
                    cloneLabel = cloneLabel
                )
            }
        )
    }

    // Shields & WebCompat Stats Bottom Sheet
    if (showShieldsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setShieldsSheetVisible(false) },
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ShieldsSheetContent(
                activeTab = activeTab,
                preferences = preferences,
                siteShieldsUp = siteShieldsUp,
                chromeUaActive = chromeUaActive,
                onToggleSiteShields = viewModel::setSiteShieldsForActiveHost,
                onToggleChromeUa = viewModel::setChromeUaSpoofForActiveHost,
                onToggleGlobalEtp = viewModel::setEtpEnabled,
                onToggleStrict = viewModel::setStrictBlocking,
                onToggleHttpsOnly = viewModel::setHttpsOnly,
                onToggleAiBlocker = viewModel::setBlockAiSummaries,
                onClearSiteData = {
                    viewModel.setShieldsSheetVisible(false)
                    viewModel.clearSiteDataForActiveHost()
                },
                onOpenExternalBrowser = {
                    viewModel.setShieldsSheetVisible(false)
                    openActiveUrlInExternalBrowser()
                }
            )
        }
    }

    // Power Tools Hub Sheet
    if (showPowerToolsSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setPowerToolsSheetVisible(false) },
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            PowerToolsSheetContent(
                activeTab = activeTab,
                mediaSettings = preferences.media,
                onInjectCss = viewModel::injectCustomCss,
                onResetCss = viewModel::resetCustomCss,
                onEvalJs = viewModel::evaluateJavaScript,
                onClearConsole = viewModel::clearConsoleLogs,
                onRescanMedia = viewModel::rescanActiveTabMedia,
                onDownloadMedia = viewModel::downloadGrabbedMedia,
                onToggleReaderMode = viewModel::toggleReaderModeForActiveTab,
                onSavePdfToUri = viewModel::saveActiveTabAsPdfToUri,
                onOpenSafeVault = viewModel::openSafeVault,
                enabledExtensionsCount = enabledExtensionsCount,
                onOpenExtensions = { viewModel.openExtensionsEntryPoint() },
                onOpenScannedInput = viewModel::navigateActiveTab,
                onCopyFeedback = viewModel::postStatus,
                onDismissSheet = { viewModel.setPowerToolsSheetVisible(false) }
            )
        }
    }

    // Extensions Action Sheet (Active Browser/Page Actions & Quick Popup Triggers)
    if (showExtensionsActionSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setExtensionsActionSheetVisible(false) },
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ExtensionsActionSheetContent(
                installedExtensions = installedExtensions,
                activeHost = if (activeTab.isStartPage) "" else UrlResolver.hostFromUrl(activeTab.url),
                isPrivateTab = activeTab.isPrivate,
                onTriggerAction = viewModel::triggerExtensionAction,
                onOpenOptions = viewModel::openExtensionOptions,
                onManageExtensions = {
                    viewModel.setExtensionsActionSheetVisible(false)
                    viewModel.openScreen(AppScreen.Extensions)
                }
            )
        }
    }

    // App Update Sheet (GitHub Releases)
    if (showUpdatesSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { viewModel.setUpdatesSheetVisible(false) },
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            AppUpdateSheetContent(
                state = appUpdateState,
                onSaveRepoAndCheck = viewModel::updateRepoSlugAndCheck,
                onCheckAgain = { viewModel.checkForAppUpdates(silent = false) },
                onDownloadApk = viewModel::downloadUpdateApk
            )
        }
    }

    if (showClearDataConfirm) {
        ConfirmDangerDialog(
            title = "Delete browsing data?",
            message = "Clears visit history, cookies, and Gecko caches. Bookmarks, pinned sites, and downloads will be kept.",
            confirmText = "Delete",
            onConfirm = {
                showClearDataConfirm = false
                viewModel.clearBrowsingData()
            },
            onDismiss = { showClearDataConfirm = false }
        )
    }

    // Safe External App / Deep Link Confirmation Dialog
    if (pendingExternalIntent != null && !isInPipMode) {
        val targetLabel = pendingExternalIntent.appLabel?.takeIf { it.isNotBlank() }
        val fallbackUrl = pendingExternalIntent.fallbackUrl
        AlertDialog(
            onDismissRequest = viewModel::dismissExternalIntentPrompt,
            containerColor = meruColors.bgElevated,
            icon = {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = null,
                    tint = meruColors.accent
                )
            },
            title = {
                Text(
                    text = if (targetLabel != null) "Open in $targetLabel?" else "Open external app?"
                )
            },
            text = {
                Text(
                    text = if (targetLabel != null) {
                        "This link wants to leave Meru and open in $targetLabel.\n\n${pendingExternalIntent.uri}"
                    } else {
                        "This link uses an external app scheme (${pendingExternalIntent.scheme}:).\n\n${pendingExternalIntent.uri}"
                    },
                    color = meruColors.muted,
                    maxLines = 6,
                    overflow = TextOverflow.Ellipsis
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val intentToLaunch = pendingExternalIntent.launchIntent
                            ?: Intent(Intent.ACTION_VIEW, Uri.parse(pendingExternalIntent.uri)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                        val fallback = pendingExternalIntent.fallbackUrl
                        val scheme = pendingExternalIntent.scheme
                        viewModel.dismissExternalIntentPrompt()
                        runCatching {
                            context.startActivity(intentToLaunch)
                        }.onFailure {
                            if (!fallback.isNullOrBlank()) {
                                viewModel.openUrlInActiveTab(fallback)
                            } else {
                                viewModel.postStatus("No app found to handle $scheme:")
                            }
                        }
                    },
                    modifier = Modifier.testTag("external_intent_open_button")
                ) {
                    Text(if (targetLabel != null) "Open" else "Continue")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        viewModel.dismissExternalIntentPrompt()
                        if (!fallbackUrl.isNullOrBlank()) {
                            viewModel.openUrlInActiveTab(fallbackUrl)
                        }
                    },
                    modifier = Modifier.testTag("external_intent_cancel_button")
                ) {
                    Text(if (!fallbackUrl.isNullOrBlank()) "Stay in Meru" else "Cancel")
                }
            }
        )
    }

    // Themed Site Permission Dialog (Location, Camera, Microphone, Notifications)
    if (pendingSitePermission != null && !isInPipMode) {
        SitePermissionDialog(
            permission = pendingSitePermission,
            isPrivate = activeTab.isPrivate,
            onApprove = { onApproveSitePermission(pendingSitePermission) },
            onDeny = onDenySitePermission
        )
    }

    // Native Web Prompts (JS Alert/Confirm/Prompt, <select>, Date/Time, File Upload, HTTP Auth, Popups)
    WebPromptHost(
        prompt = if (!isInPipMode) pendingWebPrompt else null,
        onClearPrompt = viewModel::clearWebPrompt
    )

    // Long-press Link Context Sheet (supports Open in Background Tab, New Tab, Private Tab, Copy)
    val linkContext = pendingLinkContext
    if (linkContext != null && !isInPipMode) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = viewModel::dismissLinkContext,
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 10.dp)
                    .testTag("link_context_sheet")
            ) {
                Text(
                    text = linkContext.title?.takeIf { it.isNotBlank() } ?: UrlResolver.titleFromUrl(linkContext.url),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = linkContext.url,
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = meruColors.stroke)
                Spacer(Modifier.height(6.dp))

                LinkContextActionRow(
                    icon = Icons.Outlined.Tab,
                    label = "Open in background tab",
                    highlighted = preferences.openTabsInBackground,
                    tag = "link_context_open_background",
                    onClick = {
                        viewModel.dismissLinkContext()
                        viewModel.openUrlInBackgroundTab(linkContext.url, isPrivate = activeTab.isPrivate)
                    }
                )
                LinkContextActionRow(
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    label = "Open in new tab",
                    highlighted = !preferences.openTabsInBackground,
                    tag = "link_context_open_new_tab",
                    onClick = {
                        viewModel.dismissLinkContext()
                        viewModel.openNewTab(isPrivate = activeTab.isPrivate, initialUrl = linkContext.url)
                    }
                )
                LinkContextActionRow(
                    icon = Icons.Outlined.PrivacyTip,
                    label = "Open in private tab",
                    highlighted = false,
                    tag = "link_context_open_private_tab",
                    onClick = {
                        viewModel.dismissLinkContext()
                        viewModel.openNewTab(isPrivate = true, initialUrl = linkContext.url)
                    }
                )
                LinkContextActionRow(
                    icon = Icons.Outlined.ContentCopy,
                    label = "Copy link address",
                    highlighted = false,
                    tag = "link_context_copy_link",
                    onClick = {
                        viewModel.dismissLinkContext()
                        runCatching {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("Link", linkContext.url))
                        }
                        viewModel.postStatus("Link address copied")
                    }
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun LinkContextActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    highlighted: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 12.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (highlighted) meruColors.accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(14.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            color = if (highlighted) meruColors.accent else MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FindInPageBar(
    state: FindInPageState,
    addStatusBarPadding: Boolean,
    onQueryChange: (String) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onClose: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Surface(color = meruColors.bgElevated, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = if (addStatusBarPadding) Modifier.statusBarsPadding() else Modifier) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = meruColors.muted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(8.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (state.query.isEmpty()) {
                        Text(
                            text = stringResource(R.string.find_in_page),
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted
                        )
                    }
                    BasicTextField(
                        value = state.query,
                        onValueChange = onQueryChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(meruColors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("find_in_page_input")
                    )
                }
                if (state.query.isNotEmpty()) {
                    Text(
                        text = "${state.activeMatchIndex}/${state.totalMatches}",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
                IconButton(onClick = onPrevious, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.cd_previous_match),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onNext, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_next_match),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                IconButton(onClick = onClose, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            HorizontalDivider(color = meruColors.stroke)
        }
    }
}

@Composable
private fun ShieldsSheetContent(
    activeTab: BrowserTab,
    preferences: BrowserPreferences,
    siteShieldsUp: Boolean,
    chromeUaActive: Boolean,
    onToggleSiteShields: (Boolean) -> Unit,
    onToggleChromeUa: (Boolean) -> Unit,
    onToggleGlobalEtp: (Boolean) -> Unit,
    onToggleStrict: (Boolean) -> Unit,
    onToggleHttpsOnly: (Boolean) -> Unit,
    onToggleAiBlocker: (Boolean) -> Unit,
    onClearSiteData: () -> Unit,
    onOpenExternalBrowser: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val host = remember(activeTab.url) { UrlResolver.hostFromUrl(activeTab.url) }
    val totalFormatted = remember(preferences.privacy.blockedTotal) {
        NumberFormat.getIntegerInstance().format(preferences.privacy.blockedTotal)
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("shields_stats_sheet")
    ) {
        val shieldStatusTint = if (siteShieldsUp) meruColors.accent else meruColors.warning
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(
                        if (siteShieldsUp) meruColors.bgElevated
                        else meruColors.warning.copy(alpha = 0.14f)
                    )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Shield,
                    contentDescription = null,
                    tint = shieldStatusTint
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (host.isNotEmpty()) host else "Meru Shields",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (siteShieldsUp) "Shields UP · Blocking trackers & ads" else "Shields DOWN for this site",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (siteShieldsUp) meruColors.muted else meruColors.warning
                )
            }
            if (host.isNotEmpty() && preferences.privacy.etpEnabled) {
                Switch(
                    checked = siteShieldsUp,
                    onCheckedChange = onToggleSiteShields,
                    colors = meruSwitchColors(),
                    modifier = Modifier.testTag("site_shields_switch")
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgDeep,
                border = BorderStroke(
                    1.dp,
                    if (siteShieldsUp) meruColors.stroke else meruColors.warning.copy(alpha = 0.42f)
                ),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = activeTab.blockedCount.toString(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (siteShieldsUp) MaterialTheme.colorScheme.onSurface else meruColors.warning
                    )
                    Text(
                        text = "Trackers & ads blocked",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgDeep,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = totalFormatted,
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Total blocked",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted
                    )
                }
            }
        }

        if (host.isNotEmpty()) {
            Spacer(Modifier.height(12.dp))
            // Prominent 1-tap Site Compatibility card right below stats
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgDeep,
                border = BorderStroke(
                    1.dp,
                    if (chromeUaActive) meruColors.accent.copy(alpha = 0.5f) else meruColors.stroke
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("site_compat_card")
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Devices,
                            contentDescription = null,
                            tint = if (chromeUaActive) meruColors.accent else meruColors.muted,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Chrome User-Agent",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (chromeUaActive) {
                                    "Active for $host · Spoofing Chrome Mobile"
                                } else {
                                    "Fix sites that block GeckoView or look broken"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (chromeUaActive) meruColors.accent else meruColors.muted
                            )
                        }
                        Switch(
                            checked = chromeUaActive,
                            onCheckedChange = onToggleChromeUa,
                            colors = meruSwitchColors(),
                            modifier = Modifier.testTag("spoof_chrome_ua_switch")
                        )
                    }
                }
            }

            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onClearSiteData,
                    border = BorderStroke(1.dp, meruColors.danger.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("clear_site_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        tint = meruColors.danger,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Clear Data",
                        color = meruColors.danger,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenExternalBrowser,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("open_external_browser_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Open External",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = meruColors.stroke)
        Spacer(Modifier.height(8.dp))

        ShieldToggleRow(
            title = "Enhanced Tracking Protection",
            subtitle = "Gecko native tracker & cookie isolation",
            checked = preferences.privacy.etpEnabled,
            onCheckedChange = onToggleGlobalEtp,
            tag = "global_etp_switch"
        )
        ShieldToggleRow(
            title = "Strict blocking",
            subtitle = "Fingerprinters, cryptominers & consent banners",
            checked = preferences.privacy.strictBlocking,
            enabled = preferences.privacy.etpEnabled,
            onCheckedChange = onToggleStrict,
            tag = "strict_etp_switch"
        )
        ShieldToggleRow(
            title = "HTTPS-Only mode",
            subtitle = "Upgrade insecure connections automatically",
            checked = preferences.privacy.httpsOnly,
            onCheckedChange = onToggleHttpsOnly,
            tag = "https_only_switch"
        )
        ShieldToggleRow(
            title = "AI Summary Blocker",
            subtitle = "Hide AI overviews on search result pages",
            checked = preferences.privacy.blockAiSummaries,
            onCheckedChange = onToggleAiBlocker,
            tag = "ai_summary_blocker_switch"
        )

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ShieldToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = meruColors.muted)
        }
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = meruSwitchColors(),
            modifier = Modifier.testTag(tag)
        )
    }
}

@Composable
private fun PullToRefreshIndicatorOverlay(
    pullProgressProvider: () -> Float,
    pullEnabled: Boolean,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    if (!pullEnabled) return
    val pullProgress = pullProgressProvider()
    if (pullProgress <= 0.04f) return

    val meruColors = LocalMeruColors.current
    val indicatorAccent = if (isPrivate) meruColors.privateAccent else meruColors.accent
    val ready = pullProgress >= 1f
    Surface(
        shape = CircleShape,
        color = meruColors.bgElevated,
        border = BorderStroke(
            width = if (ready) 1.5.dp else 1.dp,
            color = if (ready) indicatorAccent else meruColors.stroke
        ),
        shadowElevation = 6.dp,
        modifier = modifier
            .graphicsLayer {
                translationY = (12f + pullProgress.coerceAtMost(1.15f) * 34f) * density
            }
            .size(40.dp)
            .testTag("pull_to_refresh_indicator")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Refresh,
                contentDescription = stringResource(R.string.cd_reload),
                tint = if (ready) indicatorAccent else meruColors.muted,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = pullProgress * 270f }
            )
        }
    }
}
