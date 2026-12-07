package com.merubrowser.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Sync
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.merubrowser.app.BuildConfig
import com.merubrowser.app.R
import com.merubrowser.app.model.AppUpdateState
import com.merubrowser.app.model.AppearanceMode
import com.merubrowser.app.model.AutoCloseTabsOption
import com.merubrowser.app.model.AutoplayPolicy
import com.merubrowser.app.model.BrowserPreferences
import com.merubrowser.app.model.CustomProxyConfig
import com.merubrowser.app.model.DohProtectionMode
import com.merubrowser.app.model.DohProviderPreset
import com.merubrowser.app.model.IpCheckResult
import com.merubrowser.app.model.MediaDownloadDirectory
import com.merubrowser.app.model.MeruAccentPalette
import com.merubrowser.app.model.MeruAppIconStyle
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.SettingsCategory
import com.merubrowser.app.model.SettingsFocusSection
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.model.TorDaemonStatus
import com.merubrowser.app.model.WireGuardRuntimeState
import com.merubrowser.app.privacy.GeckoPrivacyConfigWriter
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.theme.meruSwitchColors
import com.merubrowser.app.util.UrlResolver

@Composable
fun SettingsScreen(
    preferences: BrowserPreferences,
    appUpdateState: AppUpdateState,
    focusSection: SettingsFocusSection,
    onConsumeFocusSection: () -> Unit,
    onSelectAppearance: (AppearanceMode) -> Unit,
    onSelectAccentPalette: (MeruAccentPalette) -> Unit,
    onSelectToolbarLayout: (ToolbarLayout) -> Unit,
    onSetShowBackButton: (Boolean) -> Unit,
    onSetHomeAmbientGradientEnabled: (Boolean) -> Unit,
    onSetForceDarkWebsites: (Boolean) -> Unit,
    onSelectAppIconStyle: (MeruAppIconStyle) -> Unit,
    onSetOpenTabsInBackground: (Boolean) -> Unit,
    onSelectAutoCloseTabs: (AutoCloseTabsOption) -> Unit,
    onSetConfirmBeforeExit: (Boolean) -> Unit,
    onSelectAppLanguage: (String) -> Unit,
    onOpenPinnedUrl: (String) -> Unit,
    onSelectSearchEngine: (String) -> Unit,
    onSetEtpEnabled: (Boolean) -> Unit,
    onSetStrictBlocking: (Boolean) -> Unit,
    onSetHttpsOnly: (Boolean) -> Unit,
    onSetBlockAiSummaries: (Boolean) -> Unit,
    onSetFingerprintProtectionEnabled: (Boolean) -> Unit,
    onSetDisableWebGl: (Boolean) -> Unit,
    onSetCanvasProtection: (Boolean) -> Unit,
    onSetTimingApiProtection: (Boolean) -> Unit,
    onSetHideTimezone: (Boolean) -> Unit,
    onSetRandomizeUserAgent: (Boolean) -> Unit,
    onRotateUserAgentNow: () -> Unit,
    onSetBlockQuic: (Boolean) -> Unit,
    onSetDisableWebRtc: (Boolean) -> Unit,
    onSetDohEnabled: (Boolean) -> Unit,
    onSetDohProvider: (DohProviderPreset) -> Unit,
    onSaveDohCustomUrl: (String) -> Boolean,
    onSetDohProtectionMode: (DohProtectionMode) -> Unit,
    torDaemonStatus: TorDaemonStatus,
    wireGuardState: WireGuardRuntimeState,
    ipCheckResult: IpCheckResult,
    pendingVpnConsentMode: ProxyConnectionMode?,
    onSelectProxyMode: (ProxyConnectionMode) -> Unit,
    onSaveCustomProxy: (CustomProxyConfig, Boolean) -> Boolean,
    onSaveTorBridge: (String, Int, Boolean) -> Boolean,
    onCheckTorDaemon: () -> Unit,
    onImportWireGuardText: (String, String) -> String?,
    onImportWireGuardUri: (Uri, String, (String?) -> Unit) -> Unit,
    onClearWireGuardProfile: () -> Unit,
    onRequestConnectWireGuard: (Boolean) -> Unit,
    onVpnPermissionResult: (Boolean) -> Unit,
    onTestProxyConnection: () -> Unit,
    onRemoveSiteOverride: (String) -> Unit,
    onOpenSync: () -> Unit,
    installedExtensionsCount: Int = 0,
    onOpenExtensions: () -> Unit = {},
    installedWebAppsCount: Int = 0,
    onOpenWebApps: () -> Unit = {},
    savedLoginsCount: Int = 0,
    onOpenPasswords: () -> Unit = {},
    onSetBackgroundAudioPlayback: (Boolean) -> Unit = {},
    onSetAutoPictureInPicture: (Boolean) -> Unit = {},
    onSetAutoplayPolicy: (AutoplayPolicy) -> Unit = {},
    onSetFullscreenBrightnessGesture: (Boolean) -> Unit = {},
    onSetFullscreenVolumeGesture: (Boolean) -> Unit = {},
    onSetFullscreenSeekGesture: (Boolean) -> Unit = {},
    onSetDefaultPlaybackSpeed: (Float) -> Unit = {},
    onSetProtectedMediaDrmEnabled: (Boolean) -> Unit = {},
    onSetMediaGrabberAutoDetect: (Boolean) -> Unit = {},
    onSetMediaGrabberDirectory: (MediaDownloadDirectory) -> Unit = {},
    onClearGranularBrowsingData: (clearCache: Boolean, clearCookiesAndSiteData: Boolean, clearHistory: Boolean) -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdateApk: () -> Unit,
    onBack: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var activeCategoryName by rememberSaveable {
        mutableStateOf(
            if (focusSection == SettingsFocusSection.PRIVACY_VAULT) {
                SettingsCategory.PRIVACY_SECURITY.name
            } else {
                null
            }
        )
    }
    val activeCategory = remember(activeCategoryName) {
        SettingsCategory.entries.firstOrNull { it.name == activeCategoryName }
    }
    var highlightVaultCard by rememberSaveable {
        mutableStateOf(focusSection == SettingsFocusSection.PRIVACY_VAULT)
    }

    LaunchedEffect(focusSection) {
        if (focusSection == SettingsFocusSection.PRIVACY_VAULT) {
            activeCategoryName = SettingsCategory.PRIVACY_SECURITY.name
            highlightVaultCard = true
            onConsumeFocusSection()
        }
    }

    val handleBack = {
        if (activeCategory != null) {
            activeCategoryName = null
            highlightVaultCard = false
        } else {
            onBack()
        }
    }
    BackHandler(onBack = handleBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
        SimpleTopBar(
            title = activeCategory?.title ?: stringResource(R.string.settings_title),
            onBack = handleBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = activeCategory,
                transitionSpec = {
                    val enteringSubPage = initialState == null && targetState != null
                    if (enteringSubPage) {
                        (slideInHorizontally(
                            animationSpec = MeruMotion.SpatialSpringIntOffset
                        ) { it / 4 } + fadeIn(MeruMotion.enterTween())) togetherWith
                            (slideOutHorizontally(
                                animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                            ) { -it / 8 } + fadeOut(MeruMotion.exitTween()))
                    } else {
                        (slideInHorizontally(
                            animationSpec = MeruMotion.SpatialSpringIntOffset
                        ) { -it / 6 } + fadeIn(MeruMotion.enterTween())) togetherWith
                            (slideOutHorizontally(
                                animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                            ) { it / 4 } + fadeOut(MeruMotion.exitTween()))
                    }
                },
                label = "settings_category_navigation",
                modifier = Modifier.fillMaxSize()
            ) { selectedCategory ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp)
                        .verticalScroll(rememberScrollState())
                        .navigationBarsPadding()
                        .padding(16.dp)
                ) {
                    if (selectedCategory == null) {
                        SettingsHubList(
                            preferences = preferences,
                            appUpdateState = appUpdateState,
                            onSelectCategory = { category ->
                                highlightVaultCard = false
                                activeCategoryName = category.name
                            }
                        )
                    } else {
                        when (selectedCategory) {
                            SettingsCategory.PERSONALIZATION -> {
                                PersonalizationSettingsPage(
                                    preferences = preferences,
                                    onSelectAppearance = onSelectAppearance,
                                    onSelectAccentPalette = onSelectAccentPalette,
                                    onSetHomeAmbientGradientEnabled = onSetHomeAmbientGradientEnabled,
                                    onSetForceDarkWebsites = onSetForceDarkWebsites,
                                    onSelectAppIconStyle = onSelectAppIconStyle
                                )
                            }

                            SettingsCategory.BROWSING -> {
                                BrowsingSettingsPage(
                                    preferences = preferences,
                                    onSelectToolbarLayout = onSelectToolbarLayout,
                                    onSetShowBackButton = onSetShowBackButton,
                                    onSetOpenTabsInBackground = onSetOpenTabsInBackground,
                                    onSelectAutoCloseTabs = onSelectAutoCloseTabs,
                                    onSetConfirmBeforeExit = onSetConfirmBeforeExit,
                                    onSelectAppLanguage = onSelectAppLanguage,
                                    onOpenPinnedUrl = onOpenPinnedUrl,
                                    installedWebAppsCount = installedWebAppsCount,
                                    onOpenWebApps = onOpenWebApps,
                                    installedExtensionsCount = installedExtensionsCount,
                                    onOpenExtensions = onOpenExtensions
                                )
                            }

                            SettingsCategory.PRIVACY_SECURITY -> {
                                PrivacySecuritySettingsPage(
                                    preferences = preferences,
                                    highlightVault = highlightVaultCard,
                                    savedLoginsCount = savedLoginsCount,
                                    onOpenPasswords = onOpenPasswords,
                                    onSetEtpEnabled = onSetEtpEnabled,
                                    onSetStrictBlocking = onSetStrictBlocking,
                                    onSetHttpsOnly = onSetHttpsOnly,
                                    onSetBlockAiSummaries = onSetBlockAiSummaries,
                                    onSetFingerprintProtectionEnabled = onSetFingerprintProtectionEnabled,
                                    onSetDisableWebGl = onSetDisableWebGl,
                                    onSetCanvasProtection = onSetCanvasProtection,
                                    onSetTimingApiProtection = onSetTimingApiProtection,
                                    onSetHideTimezone = onSetHideTimezone,
                                    onSetRandomizeUserAgent = onSetRandomizeUserAgent,
                                    onRotateUserAgentNow = onRotateUserAgentNow,
                                    onSetBlockQuic = onSetBlockQuic,
                                    onSetDisableWebRtc = onSetDisableWebRtc,
                                    onRemoveSiteOverride = onRemoveSiteOverride,
                                    onClearGranularBrowsingData = onClearGranularBrowsingData
                                )
                            }

                            SettingsCategory.PROXY_HUB -> {
                                ProxyHubSettingsPage(
                                    preferences = preferences,
                                    torDaemonStatus = torDaemonStatus,
                                    wireGuardState = wireGuardState,
                                    ipCheckResult = ipCheckResult,
                                    pendingVpnConsentMode = pendingVpnConsentMode,
                                    onSelectProxyMode = onSelectProxyMode,
                                    onSaveCustomProxy = onSaveCustomProxy,
                                    onSaveTorBridge = onSaveTorBridge,
                                    onCheckTorDaemon = onCheckTorDaemon,
                                    onImportWireGuardText = onImportWireGuardText,
                                    onImportWireGuardUri = onImportWireGuardUri,
                                    onClearWireGuardProfile = onClearWireGuardProfile,
                                    onRequestConnectWireGuard = onRequestConnectWireGuard,
                                    onVpnPermissionResult = onVpnPermissionResult,
                                    onTestProxyConnection = onTestProxyConnection,
                                    onSetDohEnabled = onSetDohEnabled,
                                    onSetDohProvider = onSetDohProvider,
                                    onSaveDohCustomUrl = onSaveDohCustomUrl,
                                    onSetDohProtectionMode = onSetDohProtectionMode
                                )
                            }

                            SettingsCategory.MEDIA -> {
                                MediaSettingsPage(
                                    media = preferences.media,
                                    onSetBackgroundAudioPlayback = onSetBackgroundAudioPlayback,
                                    onSetAutoPictureInPicture = onSetAutoPictureInPicture,
                                    onSetAutoplayPolicy = onSetAutoplayPolicy,
                                    onSetFullscreenBrightnessGesture = onSetFullscreenBrightnessGesture,
                                    onSetFullscreenVolumeGesture = onSetFullscreenVolumeGesture,
                                    onSetFullscreenSeekGesture = onSetFullscreenSeekGesture,
                                    onSetDefaultPlaybackSpeed = onSetDefaultPlaybackSpeed,
                                    onSetProtectedMediaDrmEnabled = onSetProtectedMediaDrmEnabled,
                                    onSetMediaGrabberAutoDetect = onSetMediaGrabberAutoDetect,
                                    onSetMediaGrabberDirectory = onSetMediaGrabberDirectory
                                )
                            }

                            SettingsCategory.SYNC_ECOSYSTEM -> {
                                SyncEcosystemSettingsPage(
                                    preferences = preferences,
                                    onOpenSync = onOpenSync
                                )
                            }

                            SettingsCategory.SEARCH_ENGINE -> {
                                SearchEngineSettingsPage(
                                    preferences = preferences,
                                    onSelectSearchEngine = onSelectSearchEngine
                                )
                            }

                            SettingsCategory.ABOUT -> {
                                AboutSettingsPage(
                                    appUpdateState = appUpdateState,
                                    onCheckForUpdates = onCheckForUpdates,
                                    onDownloadUpdateApk = onDownloadUpdateApk
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsHubList(
    preferences: BrowserPreferences,
    appUpdateState: AppUpdateState,
    onSelectCategory: (SettingsCategory) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val activeEngineName = remember(preferences.searchEngineId) {
        UrlResolver.getEngine(preferences.searchEngineId).name
    }
    val privacySummary = remember(preferences.privacy) {
        buildList {
            if (preferences.privacy.etpEnabled) {
                add(if (preferences.privacy.strictBlocking) "Strict Shields" else "Shields On")
            } else {
                add("Shields Off")
            }
            if (preferences.privacy.fingerprintProtectionEnabled) add("Anti-Fingerprint")
            if (preferences.privacy.randomizeUserAgent) add("Daily UA")
            if (preferences.privacy.disableWebRtc) add("WebRTC Off")
            if (preferences.privacy.blockQuic) add("QUIC Off")
        }.take(3).joinToString(" · ")
    }

    val categories = listOf(
        SettingsCategoryEntry(
            category = SettingsCategory.PERSONALIZATION,
            icon = Icons.Outlined.Palette,
            tint = meruColors.accent,
            subtitle = "${preferences.appearance.label} · ${preferences.accentPalette.label} · Icon"
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.BROWSING,
            icon = Icons.Outlined.Explore,
            tint = meruColors.accent,
            subtitle = "${preferences.toolbarLayout.label} toolbar · Auto-close: ${preferences.autoCloseTabs.label}"
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.PRIVACY_SECURITY,
            icon = Icons.Outlined.Shield,
            tint = meruColors.accent,
            subtitle = "$privacySummary · Passwords & data"
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.PROXY_HUB,
            icon = Icons.Outlined.Dns,
            tint = meruColors.privateAccent,
            subtitle = buildString {
                val route = preferences.privacy.proxyHub.mode
                append(route.badgeLabel)
                if (
                    preferences.privacy.dohEnabled &&
                    GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(preferences.privacy).isNotBlank()
                ) {
                    append(" · DoH: ${preferences.privacy.dohProvider.label}")
                } else {
                    append(" · Tor, WireGuard & DoH")
                }
            }
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.MEDIA,
            icon = Icons.Outlined.PlayCircle,
            tint = meruColors.accent,
            subtitle = buildString {
                val m = preferences.media
                append(m.autoplayPolicy.label)
                append(" · ")
                append(if (m.autoPictureInPicture) "Auto PiP" else "Manual PiP")
                append(" · ")
                append(if (m.backgroundAudioPlayback) "Bg Audio On" else "Bg Audio Off")
            }
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.SYNC_ECOSYSTEM,
            icon = Icons.Outlined.Sync,
            tint = meruColors.accent,
            subtitle = "AES-256 Vault (${preferences.syncConfig.provider.label}) & LAN sync"
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.SEARCH_ENGINE,
            icon = Icons.Outlined.Search,
            tint = meruColors.accent,
            subtitle = "Default: $activeEngineName"
        ),
        SettingsCategoryEntry(
            category = SettingsCategory.ABOUT,
            icon = Icons.Outlined.Info,
            tint = meruColors.muted,
            subtitle = if (appUpdateState.updateAvailable) {
                "Update available: v${appUpdateState.latestVersion ?: "latest"}"
            } else {
                "v${BuildConfig.VERSION_NAME} · Updates & open-source notices"
            },
            showBadgeDot = appUpdateState.updateAvailable
        )
    )

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        shadowElevation = if (meruColors.isDark) 0.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_categories_card")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            categories.forEachIndexed { index, entry ->
                SettingsCategoryRow(
                    entry = entry,
                    onClick = { onSelectCategory(entry.category) }
                )
                if (index < categories.lastIndex) {
                    HorizontalDivider(
                        color = meruColors.stroke,
                        modifier = Modifier.padding(start = 66.dp, end = 16.dp)
                    )
                }
            }
        }
    }
}

private data class SettingsCategoryEntry(
    val category: SettingsCategory,
    val icon: ImageVector,
    val tint: Color,
    val subtitle: String,
    val showBadgeDot: Boolean = false
)

@Composable
private fun SettingsCategoryRow(
    entry: SettingsCategoryEntry,
    onClick: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_category_${entry.category.name.lowercase()}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(11.dp))
                .background(entry.tint.copy(alpha = if (meruColors.isDark) 0.14f else 0.11f))
        ) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = entry.tint,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = entry.category.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (entry.showBadgeDot) {
                    Spacer(Modifier.width(8.dp))
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(meruColors.accent)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = entry.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = meruColors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = meruColors.muted,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
fun InfoScreen(
    appUpdateState: AppUpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdateApk: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val meruColors = LocalMeruColors.current
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
        SimpleTopBar(
            title = stringResource(R.string.info_title),
            onBack = onBack
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    listOf("About", "Changelog").forEachIndexed { idx, label ->
                        val active = selectedTab == idx
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgPanel,
                            border = BorderStroke(
                                width = if (active) 1.5.dp else 1.dp,
                                color = if (active) meruColors.accent else meruColors.stroke
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedTab = idx }
                                .testTag("info_tab_${label.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (active) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                if (selectedTab == 0) {
                    AboutSettingsPage(
                        appUpdateState = appUpdateState,
                        onCheckForUpdates = onCheckForUpdates,
                        onDownloadUpdateApk = onDownloadUpdateApk
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        UrlResolver.releaseUpdates.forEach { entry ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = meruColors.bgPanel,
                                border = BorderStroke(1.dp, meruColors.stroke),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(16.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = entry.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = entry.date,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = meruColors.accent
                                        )
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = entry.description,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = meruColors.muted
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    val contentAlpha = if (enabled) 1f else 0.48f
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = contentAlpha)
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = meruColors.muted.copy(alpha = contentAlpha)
            )
        }
        Spacer(Modifier.width(12.dp))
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
internal fun SimpleTopBar(
    title: String,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null
) {
    val meruColors = LocalMeruColors.current
    Surface(color = meruColors.bgPanel, modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("screen_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_navigate_up)
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.weight(1f)
                )
                if (trailingAction != null) {
                    trailingAction()
                }
            }
            HorizontalDivider(color = meruColors.stroke)
        }
    }
}

@Composable
internal fun SettingsSectionCard(
    title: String,
    highlighted: Boolean = false,
    content: @Composable () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(
            width = if (highlighted) 1.5.dp else 1.dp,
            color = if (highlighted) meruColors.accent else meruColors.stroke
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = meruColors.accent
            )
            Spacer(Modifier.height(12.dp))
            content()
        }
    }
}
