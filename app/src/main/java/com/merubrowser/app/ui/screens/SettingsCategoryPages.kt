package com.merubrowser.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.HighQuality
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lan
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.OpenInBrowser
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.PictureInPictureAlt
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Router
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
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
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.model.MeruAccentPalette
import com.merubrowser.app.model.MeruAppIconStyle
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.model.ProxyConnectionMode
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.model.TorDaemonStatus
import com.merubrowser.app.model.WireGuardRuntimeState
import com.merubrowser.app.privacy.GeckoPrivacyConfigWriter
import com.merubrowser.app.privacy.UserAgentPool
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.util.SystemSettingsHelper
import com.merubrowser.app.util.UrlResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
internal fun PersonalizationSettingsPage(
    preferences: BrowserPreferences,
    onSelectAppearance: (AppearanceMode) -> Unit,
    onSelectAccentPalette: (MeruAccentPalette) -> Unit,
    onSetHomeAmbientGradientEnabled: (Boolean) -> Unit,
    onSetForceDarkWebsites: (Boolean) -> Unit,
    onSelectAppIconStyle: (MeruAppIconStyle) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    var activeIconStyle by remember(preferences.appIconStyle) {
        mutableStateOf(
            runCatching {
                SystemSettingsHelper.getActiveAppIconStyle(context, preferences.appIconStyle)
            }.getOrDefault(preferences.appIconStyle)
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Theme Mode & Accent Colors
        SettingsSectionCard(title = "Theme & Accent") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Theme Mode",
                    style = MaterialTheme.typography.labelMedium,
                    color = meruColors.muted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    AppearanceMode.entries.forEach { mode ->
                        val selected = preferences.appearance == mode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgElevated,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) meruColors.accent else meruColors.stroke
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectAppearance(mode) }
                                .testTag("appearance_option_${mode.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = mode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = meruColors.stroke)

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Accent Color",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted
                    )
                    Text(
                        text = preferences.accentPalette.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = meruColors.accent,
                        modifier = Modifier.testTag("accent_palette_active_label")
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MeruAccentPalette.entries.forEach { palette ->
                        val selected = preferences.accentPalette == palette
                        val swatchColor = Color(
                            if (meruColors.isDark) palette.darkPrimaryHex else palette.lightPrimaryHex
                        )
                        val checkTint = meruColors.onAccent

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable { onSelectAccentPalette(palette) }
                                .testTag("accent_swatch_${palette.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(if (selected) 38.dp else 32.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (selected) 2.5.dp else 1.dp,
                                        color = if (selected) MaterialTheme.colorScheme.onSurface else meruColors.stroke,
                                        shape = CircleShape
                                    )
                                    .padding(3.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                            ) {
                                if (selected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = palette.label,
                                        tint = checkTint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Atmosphere & Webpage Dark Mode
        SettingsSectionCard(title = "Atmosphere & Web Content") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Home Screen Ambient Gradient",
                    subtitle = "Subtle dark-slate / silver-mist ambient glow softly blending into the top of the Home canvas",
                    checked = preferences.homeAmbientGradientEnabled,
                    onCheckedChange = onSetHomeAmbientGradientEnabled,
                    tag = "settings_home_ambient_gradient_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Force Dark Mode on Websites",
                    subtitle = "Instructs GeckoView to render light-only sites like Google Search and Wikipedia in dark mode",
                    checked = preferences.forceDarkWebsites,
                    onCheckedChange = onSetForceDarkWebsites,
                    tag = "settings_force_dark_websites_switch"
                )
            }
        }

        // Change App Icon Picker
        SettingsSectionCard(title = "Change App Icon") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Choose how Meru appears on your Android home screen and app drawer.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MeruAppIconStyle.entries.forEach { style ->
                        val selected = activeIconStyle == style
                        val bgColor = when (style) {
                            MeruAppIconStyle.DEFAULT -> Color(0xFF090D0E)
                            MeruAppIconStyle.IRIS -> Color(0xFF100A22)
                            MeruAppIconStyle.GLACIER -> Color(0xFFF3F6FA)
                            MeruAppIconStyle.MONO -> Color(0xFF0A0B0D)
                        }
                        val fgDrawable = when (style) {
                            MeruAppIconStyle.DEFAULT -> R.drawable.meru_launcher_art
                            MeruAppIconStyle.IRIS -> R.drawable.ic_launcher_iris_fg
                            MeruAppIconStyle.GLACIER -> R.drawable.ic_launcher_glacier_fg
                            MeruAppIconStyle.MONO -> R.drawable.ic_launcher_mono_fg
                        }
                        val isRasterArtwork = style == MeruAppIconStyle.DEFAULT

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) meruColors.accent.copy(alpha = 0.14f) else meruColors.bgElevated,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) meruColors.accent else meruColors.stroke
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    activeIconStyle = style
                                    onSelectAppIconStyle(style)
                                }
                                .testTag("app_icon_option_${style.name.lowercase()}")
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(13.dp))
                                        .background(bgColor)
                                        .border(
                                            width = 1.dp,
                                            color = meruColors.stroke,
                                            shape = RoundedCornerShape(13.dp)
                                        )
                                ) {
                                    Image(
                                        painter = painterResource(id = fgDrawable),
                                        contentDescription = style.label,
                                        contentScale = if (isRasterArtwork) ContentScale.Crop else ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                val s = if (isRasterArtwork) 1.0f else 1.32f
                                                scaleX = s
                                                scaleY = s
                                            }
                                    )
                                }
                                Text(
                                    text = style.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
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
internal fun BrowsingSettingsPage(
    preferences: BrowserPreferences,
    onSelectToolbarLayout: (ToolbarLayout) -> Unit,
    onSetShowBackButton: (Boolean) -> Unit,
    onSetOpenTabsInBackground: (Boolean) -> Unit,
    onSelectAutoCloseTabs: (AutoCloseTabsOption) -> Unit,
    onSetConfirmBeforeExit: (Boolean) -> Unit,
    onSelectAppLanguage: (String) -> Unit,
    onOpenPinnedUrl: (String) -> Unit,
    installedWebAppsCount: Int,
    onOpenWebApps: () -> Unit,
    installedExtensionsCount: Int,
    onOpenExtensions: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var isDefaultBrowser by remember {
        mutableStateOf(SystemSettingsHelper.isDefaultBrowser(context))
    }
    var currentLanguageTag by remember(preferences.appLanguageTag) {
        mutableStateOf(SystemSettingsHelper.getCurrentAppLanguageTag(context, preferences.appLanguageTag))
    }
    var showLanguageDialog by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isDefaultBrowser = SystemSettingsHelper.isDefaultBrowser(context)
                currentLanguageTag = SystemSettingsHelper.getCurrentAppLanguageTag(
                    context,
                    preferences.appLanguageTag
                )
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val defaultBrowserLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        isDefaultBrowser = SystemSettingsHelper.isDefaultBrowser(context)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Toolbar Layout & Accessibility Controls
        SettingsSectionCard(title = "Toolbar & Accessibility") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = "Toolbar Layout",
                    style = MaterialTheme.typography.labelMedium,
                    color = meruColors.muted
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ToolbarLayout.entries.forEach { layoutMode ->
                        val selected = preferences.toolbarLayout == layoutMode
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgElevated,
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) meruColors.accent else meruColors.stroke
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSelectToolbarLayout(layoutMode) }
                                .testTag("toolbar_layout_${layoutMode.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp)
                            ) {
                                Text(
                                    text = layoutMode.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
                Text(
                    text = preferences.toolbarLayout.subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )

                HorizontalDivider(color = meruColors.stroke)

                SettingSwitchRow(
                    title = "Accessibility: Show Back Button",
                    subtitle = "Off by default — rely on Android system back gesture, or enable to show a Back button in the toolbar",
                    checked = preferences.showBackButton,
                    onCheckedChange = onSetShowBackButton,
                    tag = "settings_show_back_button_switch"
                )
            }
        }

        // Tabs & Exit Behavior
        SettingsSectionCard(title = "Tabs & Exit") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingSwitchRow(
                    title = "Open Tabs in Background",
                    subtitle = "Long-pressed and new-window links open silently in a background tab without leaving your current page",
                    checked = preferences.openTabsInBackground,
                    onCheckedChange = onSetOpenTabsInBackground,
                    tag = "settings_open_tabs_background_switch"
                )

                HorizontalDivider(color = meruColors.stroke)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Auto-Close Tabs",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = preferences.autoCloseTabs.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = meruColors.accent
                        )
                    }
                    Text(
                        text = "Automatically cleans up stale inactive tabs on app launch.",
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        AutoCloseTabsOption.entries.chunked(2).forEach { rowOptions ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowOptions.forEach { option ->
                                    val selected = preferences.autoCloseTabs == option
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgElevated,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) meruColors.accent else meruColors.stroke
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSelectAutoCloseTabs(option) }
                                            .testTag("auto_close_${option.name.lowercase()}")
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(vertical = 11.dp, horizontal = 8.dp)
                                        ) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = meruColors.stroke)

                SettingSwitchRow(
                    title = "Confirm Before Exit",
                    subtitle = "Require a second back press from the Home screen before closing Meru",
                    checked = preferences.confirmBeforeExit,
                    onCheckedChange = onSetConfirmBeforeExit,
                    tag = "settings_confirm_before_exit_switch"
                )
            }
        }

        // System Integration & Web Apps
        SettingsSectionCard(title = "System & Web Apps") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // Set Meru as Default Browser
                SettingsActionItemRow(
                    icon = Icons.Outlined.OpenInBrowser,
                    title = "Set Meru as Default Browser",
                    subtitle = if (isDefaultBrowser) {
                        "Meru is your default Android browser"
                    } else {
                        "Open web links from other apps directly in Meru"
                    },
                    badgeText = if (isDefaultBrowser) "Default" else null,
                    badgeAccent = isDefaultBrowser,
                    tag = "settings_default_browser_row",
                    onClick = {
                        runCatching {
                            defaultBrowserLauncher.launch(
                                SystemSettingsHelper.createDefaultBrowserPickerIntent(context)
                            )
                        }
                    }
                )

                HorizontalDivider(color = meruColors.stroke)

                // App Language
                val languageLabel = remember(currentLanguageTag) {
                    SystemSettingsHelper.languageLabelForTag(currentLanguageTag)
                }
                SettingsActionItemRow(
                    icon = Icons.Outlined.Language,
                    title = "App Language",
                    subtitle = languageLabel,
                    badgeText = null,
                    tag = "settings_app_language_row",
                    onClick = { showLanguageDialog = true }
                )

                HorizontalDivider(color = meruColors.stroke)

                // Web Apps & PWAs Hub Entry
                SettingsActionItemRow(
                    icon = Icons.Outlined.Apps,
                    title = "Web Apps & PWAs",
                    subtitle = if (installedWebAppsCount > 0) {
                        "$installedWebAppsCount installed app${if (installedWebAppsCount == 1) "" else "s"} · Standalone PWAs & isolated clones"
                    } else {
                        "Install standalone PWAs, clone dual accounts, and discover web apps"
                    },
                    badgeText = installedWebAppsCount.takeIf { it > 0 }?.toString(),
                    badgeAccent = installedWebAppsCount > 0,
                    tag = "settings_web_apps_row",
                    onClick = onOpenWebApps
                )

                HorizontalDivider(color = meruColors.stroke)

                // Extensions Manager Entry
                SettingsActionItemRow(
                    icon = Icons.Outlined.Extension,
                    title = "Extensions",
                    subtitle = if (installedExtensionsCount > 0) {
                        "$installedExtensionsCount installed add-on${if (installedExtensionsCount == 1) "" else "s"} · AMO & local .xpi"
                    } else {
                        "Install uBlock Origin, Dark Reader, AMO add-ons, or .xpi files"
                    },
                    badgeText = installedExtensionsCount.takeIf { it > 0 }?.toString(),
                    badgeAccent = installedExtensionsCount > 0,
                    tag = "settings_browsing_extensions_row",
                    onClick = onOpenExtensions
                )
            }
        }
    }

    if (showLanguageDialog) {
        AppLanguagePickerDialog(
            currentTag = currentLanguageTag,
            onSelectLanguage = { tag ->
                currentLanguageTag = tag
                showLanguageDialog = false
                onSelectAppLanguage(tag)
            },
            onOpenAndroidLanguageSettings = {
                showLanguageDialog = false
                SystemSettingsHelper.openSystemAppLanguageSettings(context)
            },
            onDismiss = { showLanguageDialog = false }
        )
    }
}

@Composable
private fun SettingsActionItemRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badgeText: String?,
    badgeAccent: Boolean = false,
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
            .padding(vertical = 10.dp, horizontal = 4.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(meruColors.accent.copy(alpha = 0.12f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = meruColors.accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = meruColors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(8.dp))
        if (badgeText != null) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (badgeAccent) meruColors.accent.copy(alpha = 0.16f) else meruColors.bgElevated,
                border = BorderStroke(
                    1.dp,
                    if (badgeAccent) meruColors.accent.copy(alpha = 0.45f) else meruColors.stroke
                )
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = if (badgeAccent) meruColors.accent else meruColors.muted,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        } else {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = meruColors.muted,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun AppLanguagePickerDialog(
    currentTag: String,
    onSelectLanguage: (String) -> Unit,
    onOpenAndroidLanguageSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgPanel,
        title = {
            Text(text = "App Language", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                SystemSettingsHelper.supportedLanguages.forEach { option ->
                    val selected = currentTag.equals(option.tag, ignoreCase = true) ||
                        (option.tag.isNotBlank() && currentTag.startsWith("${option.tag}-", ignoreCase = true))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) meruColors.accent.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onSelectLanguage(option.tag) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("language_option_${option.tag.ifBlank { "system" }}")
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.displayName,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = option.nativeLabel,
                                style = MaterialTheme.typography.bodySmall,
                                color = meruColors.muted
                            )
                        }
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectLanguage(option.tag) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = meruColors.accent,
                                unselectedColor = meruColors.muted
                            )
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                TextButton(
                    onClick = onOpenAndroidLanguageSettings,
                    modifier = Modifier.testTag("language_open_android_settings")
                ) {
                    Text("Android Settings")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
internal fun PrivacySecuritySettingsPage(
    preferences: BrowserPreferences,
    highlightVault: Boolean,
    savedLoginsCount: Int,
    onOpenPasswords: () -> Unit,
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
    onRemoveSiteOverride: (String) -> Unit,
    onClearGranularBrowsingData: (clearCache: Boolean, clearCookiesAndSiteData: Boolean, clearHistory: Boolean) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var notificationsEnabled by remember {
        mutableStateOf(NotificationManagerCompat.from(context).areNotificationsEnabled())
    }
    var showClearDataDialog by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notificationsEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val osEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        notificationsEnabled = granted && osEnabled
        if (!notificationsEnabled) {
            openAppNotificationSettings(context)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Built-in Password Manager & Autofill (Keystore AES-256-GCM + Biometric Lock)
        SettingsSectionCard(title = "Passwords & Autofill") {
            val pm = preferences.passwordManager
            SettingsActionItemRow(
                icon = Icons.Outlined.Key,
                title = "Passwords",
                subtitle = buildString {
                    if (savedLoginsCount > 0) {
                        append("$savedLoginsCount encrypted login${if (savedLoginsCount == 1) "" else "s"}")
                    } else {
                        append("Keystore AES-256-GCM vault & password generator")
                    }
                    append(" · ")
                    append(if (pm.autoFillLogins) "Autofill On" else "Autofill Off")
                },
                badgeText = savedLoginsCount.takeIf { it > 0 }?.toString(),
                badgeAccent = savedLoginsCount > 0,
                tag = "settings_privacy_passwords_row",
                onClick = onOpenPasswords
            )
        }

        // App Notifications (links cleanly to Android notification permissions / settings)
        SettingsSectionCard(title = "Permissions & Notifications") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "App Notifications",
                    subtitle = if (notificationsEnabled) {
                        "Allowed — active for media playback controls, downloads, and site alerts"
                    } else {
                        "Off — enable to allow media controls, download status, and site alerts"
                    },
                    checked = notificationsEnabled,
                    onCheckedChange = { wantEnabled ->
                        if (wantEnabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            openAppNotificationSettings(context)
                        }
                    },
                    tag = "settings_app_notifications_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { openAppNotificationSettings(context) }
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("settings_open_android_notifications")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Notifications,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Manage in Android Notification Settings",
                        style = MaterialTheme.typography.labelLarge,
                        color = meruColors.accent,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Outlined.OpenInNew,
                        contentDescription = null,
                        tint = meruColors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }

        // Meru Shields & Safe Vault
        SettingsSectionCard(
            title = "Meru Shields & Safe Vault",
            highlighted = highlightVault
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Enhanced Tracking Protection",
                    subtitle = "Blocks third-party trackers & isolates cookies via Gecko",
                    checked = preferences.privacy.etpEnabled,
                    onCheckedChange = onSetEtpEnabled,
                    tag = "settings_etp_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Strict Blocking",
                    subtitle = "Blocks fingerprinters, cryptominers & consent banners",
                    checked = preferences.privacy.strictBlocking,
                    enabled = preferences.privacy.etpEnabled,
                    onCheckedChange = onSetStrictBlocking,
                    tag = "settings_strict_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "HTTPS-Only Mode",
                    subtitle = "Always upgrade connections to encrypted HTTPS",
                    checked = preferences.privacy.httpsOnly,
                    onCheckedChange = onSetHttpsOnly,
                    tag = "settings_https_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "AI Summary Blocker",
                    subtitle = "Hide AI-generated search summaries & overview cards",
                    checked = preferences.privacy.blockAiSummaries,
                    onCheckedChange = onSetBlockAiSummaries,
                    tag = "settings_ai_blocker_switch"
                )

                if (preferences.privacy.siteOverrides.isNotEmpty()) {
                    HorizontalDivider(color = meruColors.stroke)
                    Text(
                        text = "Per-Site Overrides",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted
                    )
                    preferences.privacy.siteOverrides.forEach { rule ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(rule.host, style = MaterialTheme.typography.bodyMedium)
                                val tags = buildList {
                                    if (!rule.shieldsUp) add("Shields down")
                                    if (rule.spoofChromeUa) add("Chrome UA")
                                }.joinToString(" · ")
                                Text(tags, style = MaterialTheme.typography.labelSmall, color = meruColors.muted)
                            }
                            IconButton(onClick = { onRemoveSiteOverride(rule.host) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Remove override for ${rule.host}",
                                    tint = meruColors.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Fingerprint Protection (GeckoView FPP + WebGL + Canvas + Timing + Timezone)
        SettingsSectionCard(title = "Fingerprint Protection") {
            val privacy = preferences.privacy
            val fpMaster = privacy.fingerprintProtectionEnabled
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Fingerprint Protection",
                    subtitle = "Master shield against browser & hardware fingerprinting in GeckoView",
                    checked = fpMaster,
                    onCheckedChange = onSetFingerprintProtectionEnabled,
                    tag = "settings_fingerprint_master_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(start = 8.dp)
                ) {
                    SettingSwitchRow(
                        title = "Disable WebGL",
                        subtitle = "Prevents GPU & WebGL renderer hardware fingerprinting",
                        checked = privacy.disableWebGl,
                        enabled = fpMaster,
                        onCheckedChange = onSetDisableWebGl,
                        tag = "settings_fp_disable_webgl_switch"
                    )
                    HorizontalDivider(color = meruColors.stroke)
                    SettingSwitchRow(
                        title = "Canvas Protection",
                        subtitle = "Randomizes HTML5 Canvas readbacks to defeat canvas hashes",
                        checked = privacy.canvasProtection,
                        enabled = fpMaster,
                        onCheckedChange = onSetCanvasProtection,
                        tag = "settings_fp_canvas_protection_switch"
                    )
                    HorizontalDivider(color = meruColors.stroke)
                    SettingSwitchRow(
                        title = "Timing API Protection",
                        subtitle = "Reduces high-resolution timer precision to block timing attacks",
                        checked = privacy.timingApiProtection,
                        enabled = fpMaster,
                        onCheckedChange = onSetTimingApiProtection,
                        tag = "settings_fp_timing_api_switch"
                    )
                    HorizontalDivider(color = meruColors.stroke)
                    SettingSwitchRow(
                        title = "Hide Timezone",
                        subtitle = "Spoofs browser timezone and Date offsets to UTC",
                        checked = privacy.hideTimezone,
                        enabled = fpMaster,
                        onCheckedChange = onSetHideTimezone,
                        tag = "settings_fp_hide_timezone_switch"
                    )
                }
            }
        }

        // Daily Randomized User-Agent
        SettingsSectionCard(title = "User-Agent Privacy") {
            val privacy = preferences.privacy
            val activeUaProfile = remember(privacy.activeRandomUaId) {
                UserAgentPool.activeProfile(privacy)
            }
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Randomize User-Agent",
                    subtitle = if (privacy.randomizeUserAgent) {
                        "Active today: ${activeUaProfile.label}"
                    } else {
                        "Rotates daily across common mobile browser User-Agents without breaking active logins"
                    },
                    checked = privacy.randomizeUserAgent,
                    onCheckedChange = onSetRandomizeUserAgent,
                    tag = "settings_randomize_ua_switch"
                )

                if (privacy.randomizeUserAgent) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeUaProfile.label,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = meruColors.accent,
                                        modifier = Modifier.testTag("active_random_ua_label")
                                    )
                                    val dateHint = privacy.randomUaRotatedDate.ifBlank { UserAgentPool.todayDateKey() }
                                    Text(
                                        text = "Pinned for $dateHint · Rotates automatically each day",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = meruColors.muted
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onRotateUserAgentNow,
                                    border = BorderStroke(1.dp, meruColors.accent.copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("settings_rotate_ua_now_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        tint = meruColors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Rotate Now",
                                        color = meruColors.accent,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                            Text(
                                text = "Per-site Chrome UA and Desktop Site overrides from Shields always take priority.",
                                style = MaterialTheme.typography.bodySmall,
                                color = meruColors.muted
                            )
                        }
                    }
                }
            }
        }

        // Network Hardening (Block QUIC & Disable WebRTC)
        SettingsSectionCard(title = "Network Hardening") {
            val privacy = preferences.privacy
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Block QUIC",
                    subtitle = "Disables HTTP/3 & QUIC at the GeckoView network stack so traffic falls back cleanly to TCP/TLS",
                    checked = privacy.blockQuic,
                    onCheckedChange = onSetBlockQuic,
                    tag = "settings_block_quic_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Disable WebRTC",
                    subtitle = "Blocks WebRTC peer connections at the GeckoView level to prevent local or real IP leaks behind proxies & VPNs",
                    checked = privacy.disableWebRtc,
                    onCheckedChange = onSetDisableWebRtc,
                    tag = "settings_disable_webrtc_switch"
                )
            }
        }

        // Granular Clear Cache & Site Data
        SettingsSectionCard(title = "Browsing Data") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Choose specific categories to erase from GeckoView and local history. Bookmarks, pinned sites, and downloads remain intact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
                Button(
                    onClick = { showClearDataDialog = true },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.danger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_clear_data_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Clear Cache & Site Data", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }

    if (showClearDataDialog) {
        GranularClearDataDialog(
            onConfirm = { clearCache, clearCookies, clearHistory ->
                showClearDataDialog = false
                onClearGranularBrowsingData(clearCache, clearCookies, clearHistory)
            },
            onDismiss = { showClearDataDialog = false }
        )
    }
}

@Composable
internal fun ProxyHubSettingsPage(
    preferences: BrowserPreferences,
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
    onSetDohEnabled: (Boolean) -> Unit,
    onSetDohProvider: (DohProviderPreset) -> Unit,
    onSaveDohCustomUrl: (String) -> Boolean,
    onSetDohProtectionMode: (DohProtectionMode) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val privacy = preferences.privacy
    val effectiveDohUrl = remember(privacy.dohProvider, privacy.dohCustomUrl) {
        GeckoPrivacyConfigWriter.resolveEffectiveDohUrl(privacy)
    }
    val isDohActive = privacy.dohEnabled && effectiveDohUrl.isNotBlank()

    var customUrlInput by rememberSaveable(privacy.dohCustomUrl) {
        mutableStateOf(privacy.dohCustomUrl)
    }
    var customUrlError by rememberSaveable { mutableStateOf<String?>(null) }

    val trySaveCustomUrl = {
        val trimmed = customUrlInput.trim()
        if (GeckoPrivacyConfigWriter.isValidDohUrl(trimmed)) {
            val saved = onSaveDohCustomUrl(trimmed)
            customUrlError = if (saved) null else "Enter a valid https:// DoH endpoint URL"
        } else {
            customUrlError = "Must be a valid https:// URL (e.g., https://dns.example.com/dns-query)"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ProxyHubConnectionsSection(
            proxyHub = privacy.proxyHub,
            torDaemonStatus = torDaemonStatus,
            wireGuardState = wireGuardState,
            ipCheckResult = ipCheckResult,
            pendingVpnConsentMode = pendingVpnConsentMode,
            onSelectMode = onSelectProxyMode,
            onSaveCustomProxy = onSaveCustomProxy,
            onSaveTorBridge = onSaveTorBridge,
            onCheckTorDaemon = onCheckTorDaemon,
            onImportWireGuardText = onImportWireGuardText,
            onImportWireGuardUri = onImportWireGuardUri,
            onClearWireGuardProfile = onClearWireGuardProfile,
            onRequestConnectWireGuard = onRequestConnectWireGuard,
            onVpnPermissionResult = onVpnPermissionResult,
            onTestConnection = onTestProxyConnection
        )

        SettingsSectionCard(title = "Encrypted DNS (DNS-over-HTTPS)") {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                SettingSwitchRow(
                    title = "Enable Encrypted DNS (DoH)",
                    subtitle = when {
                        isDohActive -> "Routing DNS via ${privacy.dohProvider.label} (${privacy.dohProtectionMode.label}) using GeckoView TRR"
                        privacy.dohEnabled && privacy.dohProvider == DohProviderPreset.CUSTOM ->
                            "Enter and save a valid Custom HTTPS DoH URL below to activate"
                        else -> "Encrypt DNS lookups over HTTPS directly inside GeckoView without a system VPN"
                    },
                    checked = privacy.dohEnabled,
                    onCheckedChange = onSetDohEnabled,
                    tag = "settings_doh_master_switch"
                )

                HorizontalDivider(color = meruColors.stroke)

                val dohSectionAlpha by animateFloatAsState(
                    targetValue = if (privacy.dohEnabled) 1f else 0.55f,
                    animationSpec = MeruMotion.standardTween(),
                    label = "doh_section_alpha"
                )

                // Protection Mode: Automatic vs. Strict
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.graphicsLayer { alpha = dohSectionAlpha }
                ) {
                    Text(
                        text = "Protection Mode",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        DohProtectionMode.entries.forEach { mode ->
                            val selected = privacy.dohProtectionMode == mode
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = if (selected) {
                                    meruColors.accent.copy(alpha = 0.14f)
                                } else {
                                    meruColors.bgElevated
                                },
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) meruColors.accent else meruColors.stroke
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable(enabled = privacy.dohEnabled) {
                                        onSetDohProtectionMode(mode)
                                    }
                                    .testTag("doh_mode_${mode.name.lowercase()}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = mode.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = "${mode.label} selected",
                                                tint = meruColors.accent,
                                                modifier = Modifier.size(17.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = mode.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = meruColors.muted
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = meruColors.stroke)

                // Provider Presets + Custom DoH URL
                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.graphicsLayer { alpha = dohSectionAlpha }
                ) {
                    Text(
                        text = "DNS Provider",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    DohProviderPreset.entries.forEach { preset ->
                        val selected = privacy.dohProvider == preset
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                meruColors.accent.copy(alpha = 0.10f)
                            } else {
                                Color.Transparent
                            },
                            border = if (selected) {
                                BorderStroke(1.dp, meruColors.accent.copy(alpha = 0.55f))
                            } else {
                                null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = privacy.dohEnabled) {
                                    customUrlError = null
                                    onSetDohProvider(preset)
                                }
                                .testTag("doh_provider_${preset.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 8.dp)
                            ) {
                                RadioButton(
                                    selected = selected,
                                    enabled = privacy.dohEnabled,
                                    onClick = {
                                        customUrlError = null
                                        onSetDohProvider(preset)
                                    },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = meruColors.accent,
                                        unselectedColor = meruColors.muted,
                                        disabledSelectedColor = meruColors.accent.copy(alpha = 0.4f),
                                        disabledUnselectedColor = meruColors.muted.copy(alpha = 0.4f)
                                    )
                                )
                                Spacer(Modifier.width(6.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = meruColors.muted
                                    )
                                    if (preset.endpointUrl.isNotBlank()) {
                                        Text(
                                            text = preset.endpointUrl,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = meruColors.muted.copy(alpha = 0.85f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    } else if (privacy.dohCustomUrl.isNotBlank()) {
                                        Text(
                                            text = privacy.dohCustomUrl,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = meruColors.accent,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (privacy.dohProvider == DohProviderPreset.CUSTOM) {
                        Spacer(Modifier.height(4.dp))
                        val liveInputTrimmed = customUrlInput.trim()
                        val showInlineInvalid = customUrlError != null ||
                            (liveInputTrimmed.isNotEmpty() && !GeckoPrivacyConfigWriter.isValidDohUrl(liveInputTrimmed))
                        val helperOrErrorText = when {
                            customUrlError != null -> customUrlError
                            liveInputTrimmed.isNotEmpty() && !GeckoPrivacyConfigWriter.isValidDohUrl(liveInputTrimmed) ->
                                "Enter a valid https:// resolver URL with a host (no spaces)"
                            else -> null
                        }
                        OutlinedTextField(
                            value = customUrlInput,
                            onValueChange = { value ->
                                customUrlInput = value
                                if (customUrlError != null && GeckoPrivacyConfigWriter.isValidDohUrl(value)) {
                                    customUrlError = null
                                }
                            },
                            enabled = privacy.dohEnabled,
                            singleLine = true,
                            label = { Text("Custom DoH HTTPS URL") },
                            placeholder = { Text("https://dns.example.com/dns-query") },
                            isError = showInlineInvalid,
                            supportingText = {
                                if (helperOrErrorText != null) {
                                    Text(
                                        text = helperOrErrorText,
                                        color = meruColors.danger,
                                        modifier = Modifier.testTag("doh_custom_url_error")
                                    )
                                } else {
                                    Text(
                                        text = "Supports RFC 8484 HTTPS resolvers (e.g., NextDNS profile URL or self-hosted DoH)",
                                        color = meruColors.muted
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Uri,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(
                                onDone = { trySaveCustomUrl() }
                            ),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = meruColors.accent,
                                unfocusedBorderColor = meruColors.stroke,
                                errorBorderColor = meruColors.danger,
                                focusedLabelColor = meruColors.accent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("doh_custom_url_input")
                        )
                        Spacer(Modifier.height(4.dp))
                        val canSave = privacy.dohEnabled &&
                            GeckoPrivacyConfigWriter.isValidDohUrl(liveInputTrimmed) &&
                            liveInputTrimmed != privacy.dohCustomUrl.trim()
                        Button(
                            onClick = trySaveCustomUrl,
                            enabled = privacy.dohEnabled && liveInputTrimmed.isNotEmpty(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (canSave) meruColors.accent else meruColors.bgElevated,
                                contentColor = if (canSave) {
                                    meruColors.onAccent
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("doh_custom_url_save_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (liveInputTrimmed.isNotEmpty() && liveInputTrimmed == privacy.dohCustomUrl.trim()) {
                                    "Custom DoH URL Saved"
                                } else {
                                    "Save Custom DoH URL"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }

        SettingsSectionCard(title = "Current Network Routing") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusInfoRow(
                    icon = Icons.Outlined.Dns,
                    title = "Encrypted DNS (DoH)",
                    subtitle = if (isDohActive) {
                        "${privacy.dohProvider.label} · ${privacy.dohProtectionMode.label} (${effectiveDohUrl})"
                    } else {
                        "System DNS (enable Encrypted DNS above to route via GeckoView TRR)"
                    },
                    badge = if (isDohActive) privacy.dohProtectionMode.label else "System"
                )
                HorizontalDivider(color = meruColors.stroke)
                StatusInfoRow(
                    icon = Icons.Outlined.Security,
                    title = "HTTPS-Only Transport",
                    subtitle = if (privacy.httpsOnly) {
                        "Active — requests upgrade automatically to HTTPS"
                    } else {
                        "Off — configurable under Privacy & Security"
                    },
                    badge = if (privacy.httpsOnly) "Active" else "Off"
                )
                HorizontalDivider(color = meruColors.stroke)
                val activeRouteSummary = when (privacy.proxyHub.mode) {
                    ProxyConnectionMode.DIRECT -> "Direct system network (no custom proxy or VPN active)"
                    ProxyConnectionMode.CUSTOM_PROXY -> {
                        val cp = privacy.proxyHub.customProxy
                        if (cp.isValid) "${cp.scheme.label} · ${cp.host}:${cp.port}" else "Custom proxy awaiting host & port"
                    }
                    ProxyConnectionMode.TOR -> {
                        val tor = privacy.proxyHub.torBridge
                        "Tor SOCKS5 · ${tor.host}:${tor.port}"
                    }
                    ProxyConnectionMode.WIREGUARD -> {
                        if (wireGuardState.isRunning) {
                            "WireGuard tunnel · ${wireGuardState.activeEndpoint}"
                        } else {
                            "WireGuard profile ready · disconnected"
                        }
                    }
                    ProxyConnectionMode.TOR_OVER_VPN -> {
                        val wgPart = if (wireGuardState.isRunning) "WireGuard Up" else "WireGuard Off"
                        val torPart = if (torDaemonStatus.isReachable) "Tor Ready" else "Tor Waiting"
                        "Two-hop chain · $wgPart → $torPart"
                    }
                }
                StatusInfoRow(
                    icon = Icons.Outlined.Router,
                    title = "Active Connection Route",
                    subtitle = activeRouteSummary,
                    badge = privacy.proxyHub.mode.badgeLabel
                )
            }
        }

        SettingsSectionCard(title = "Upcoming Proxy Enhancements") {
            PlaceholderCapabilityRow(
                icon = Icons.Outlined.Tune,
                title = "Per-Domain Bypass Rules",
                subtitle = "Exclude local network hosts and trusted domains from proxy routing"
            )
        }
    }
}

@Composable
internal fun MediaSettingsPage(
    media: MediaSettings,
    onSetBackgroundAudioPlayback: (Boolean) -> Unit,
    onSetAutoPictureInPicture: (Boolean) -> Unit,
    onSetAutoplayPolicy: (AutoplayPolicy) -> Unit,
    onSetFullscreenBrightnessGesture: (Boolean) -> Unit,
    onSetFullscreenVolumeGesture: (Boolean) -> Unit,
    onSetFullscreenSeekGesture: (Boolean) -> Unit,
    onSetDefaultPlaybackSpeed: (Float) -> Unit,
    onSetProtectedMediaDrmEnabled: (Boolean) -> Unit,
    onSetMediaGrabberAutoDetect: (Boolean) -> Unit,
    onSetMediaGrabberDirectory: (MediaDownloadDirectory) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val speedOptions = remember { listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 2.0f) }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Background Playback & Picture-in-Picture
        SettingsSectionCard(title = "Playback & Background") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Background Audio Playback",
                    subtitle = "Allow web videos and audio streams (such as YouTube) to keep playing when switching apps or locking your screen",
                    checked = media.backgroundAudioPlayback,
                    onCheckedChange = onSetBackgroundAudioPlayback,
                    tag = "settings_media_background_audio_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Automatic Picture-in-Picture",
                    subtitle = "Automatically shrink active fullscreen videos into a floating PiP window when navigating home",
                    checked = media.autoPictureInPicture,
                    onCheckedChange = onSetAutoPictureInPicture,
                    tag = "settings_media_auto_pip_switch"
                )
            }
        }

        // 2. Autoplay Policy & Protected Media (DRM / EME)
        SettingsSectionCard(title = "Autoplay & Protected Media") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Autoplay Policy",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = media.autoplayPolicy.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = meruColors.accent,
                        modifier = Modifier.testTag("settings_media_autoplay_active_label")
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AutoplayPolicy.entries.forEach { policy ->
                        val selected = media.autoplayPolicy == policy
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (selected) {
                                meruColors.accent.copy(alpha = if (meruColors.isDark) 0.14f else 0.10f)
                            } else {
                                meruColors.bgElevated
                            },
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) meruColors.accent else meruColors.stroke
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onSetAutoplayPolicy(policy) }
                                .testTag("settings_media_autoplay_${policy.name.lowercase()}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = policy.label,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (policy == AutoplayPolicy.ALLOW_MUTED) {
                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = meruColors.bgPanel,
                                                border = BorderStroke(1.dp, meruColors.stroke)
                                            ) {
                                                Text(
                                                    text = "Default",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = meruColors.muted,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = policy.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = meruColors.muted
                                    )
                                }
                                RadioButton(
                                    selected = selected,
                                    onClick = { onSetAutoplayPolicy(policy) },
                                    colors = RadioButtonDefaults.colors(
                                        selectedColor = meruColors.accent,
                                        unselectedColor = meruColors.muted
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = meruColors.stroke)

                SettingSwitchRow(
                    title = "Protected Media (DRM / EME)",
                    subtitle = "Allow Encrypted Media Extensions required by subscription streaming services",
                    checked = media.protectedMediaDrmEnabled,
                    onCheckedChange = onSetProtectedMediaDrmEnabled,
                    tag = "settings_media_drm_switch"
                )
            }
        }

        // 3. Fullscreen Player Gestures & Default Playback Speed
        SettingsSectionCard(title = "Fullscreen Player Gestures & Speed") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Brightness Swipe (Left Edge)",
                    subtitle = "Swipe vertically on the left side of fullscreen video to adjust screen brightness",
                    checked = media.fullscreenBrightnessGesture,
                    onCheckedChange = onSetFullscreenBrightnessGesture,
                    tag = "settings_media_gesture_brightness_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Volume Swipe (Right Edge)",
                    subtitle = "Swipe vertically on the right side of fullscreen video to adjust media volume",
                    checked = media.fullscreenVolumeGesture,
                    onCheckedChange = onSetFullscreenVolumeGesture,
                    tag = "settings_media_gesture_volume_switch"
                )
                HorizontalDivider(color = meruColors.stroke)
                SettingSwitchRow(
                    title = "Horizontal Seek Swipe",
                    subtitle = "Swipe left or right across fullscreen video to scrub backward or forward smoothly",
                    checked = media.fullscreenSeekGesture,
                    onCheckedChange = onSetFullscreenSeekGesture,
                    tag = "settings_media_gesture_seek_switch"
                )

                HorizontalDivider(color = meruColors.stroke)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Default Playback Speed",
                            style = MaterialTheme.typography.titleMedium
                        )
                        val activeSpeedLabel = if (media.defaultPlaybackSpeed % 1f == 0f) {
                            "${media.defaultPlaybackSpeed.toInt()}×"
                        } else {
                            "${media.defaultPlaybackSpeed}×"
                        }
                        Text(
                            text = activeSpeedLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = meruColors.accent,
                            modifier = Modifier.testTag("settings_media_speed_active_label")
                        )
                    }
                    Text(
                        text = "Applied automatically to HTML5 video and audio players. You can also adjust speed live in fullscreen.",
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        speedOptions.forEach { speed ->
                            val selected = kotlin.math.abs(media.defaultPlaybackSpeed - speed) < 0.01f
                            val label = if (speed % 1f == 0f) "${speed.toInt()}×" else "${speed}×"
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) meruColors.accent else meruColors.bgElevated,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 1.dp,
                                    color = if (selected) meruColors.accent else meruColors.stroke
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onSetDefaultPlaybackSpeed(speed) }
                                    .testTag("settings_media_speed_${(speed * 100).toInt()}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(vertical = 10.dp, horizontal = 2.dp)
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) meruColors.onAccent else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. Media Grabber Defaults
        SettingsSectionCard(title = "Media Grabber Defaults") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Auto-Detect Streams",
                    subtitle = "Automatically sniff MP4, WebM, HLS (.m3u8), and DASH (.mpd) streams as pages load",
                    checked = media.mediaGrabberAutoDetect,
                    onCheckedChange = onSetMediaGrabberAutoDetect,
                    tag = "settings_media_grabber_autodetect_switch"
                )

                HorizontalDivider(color = meruColors.stroke)

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Default Download Directory",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = media.mediaGrabberDirectory.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = meruColors.accent,
                            modifier = Modifier.testTag("settings_media_directory_active_label")
                        )
                    }
                    Text(
                        text = "Destination folder used when downloading captured media from Power Tools → Media Grabber.",
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MediaDownloadDirectory.entries.chunked(2).forEach { rowDirs ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowDirs.forEach { dir ->
                                    val selected = media.mediaGrabberDirectory == dir
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) {
                                            meruColors.accent.copy(alpha = if (meruColors.isDark) 0.16f else 0.11f)
                                        } else {
                                            meruColors.bgElevated
                                        },
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) meruColors.accent else meruColors.stroke
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable { onSetMediaGrabberDirectory(dir) }
                                            .testTag("settings_media_dir_${dir.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                                        ) {
                                            Text(
                                                text = dir.label,
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                                color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                text = dir.subtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = meruColors.muted,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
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
    }
}

@Composable
internal fun SyncEcosystemSettingsPage(
    preferences: BrowserPreferences,
    onOpenSync: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val syncConfig = preferences.syncConfig
    val lastSyncedLabel = remember(syncConfig.lastSyncedAt) {
        if (syncConfig.lastSyncedAt > 0L) {
            SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(syncConfig.lastSyncedAt))
        } else {
            "Not synced yet"
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSectionCard(title = "Encrypted Sync Vault") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                StatusInfoRow(
                    icon = Icons.Outlined.Lock,
                    title = "AES-256-GCM Zero-Knowledge Vault",
                    subtitle = "Provider: ${syncConfig.provider.label} · Last synced: $lastSyncedLabel",
                    badge = "Ready"
                )
                OutlinedButton(
                    onClick = onOpenSync,
                    border = BorderStroke(1.dp, meruColors.accent.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("settings_open_sync_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Lock,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(17.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Open Encrypted Sync Vault",
                        color = meruColors.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        SettingsSectionCard(title = "Ecosystem & Local Sync") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                PlaceholderCapabilityRow(
                    icon = Icons.Outlined.Lan,
                    title = "Local LAN Device Sync",
                    subtitle = "Peer-to-peer encrypted tab and bookmark sync over local Wi-Fi without cloud relays"
                )
                HorizontalDivider(color = meruColors.stroke)
                PlaceholderCapabilityRow(
                    icon = Icons.Outlined.Hub,
                    title = "Send Tab to Device",
                    subtitle = "Instant local handoff between Meru instances on desktop and mobile"
                )
            }
        }
    }
}

@Composable
internal fun SearchEngineSettingsPage(
    preferences: BrowserPreferences,
    onSelectSearchEngine: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val activeEngine = remember(preferences.searchEngineId) {
        UrlResolver.getEngine(preferences.searchEngineId)
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        SettingsSectionCard(title = "Active Default Engine") {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color(activeEngine.accentHex))
                ) {
                    Text(
                        text = activeEngine.badgeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = activeEngine.name,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = UrlResolver.hostFromUrl(activeEngine.queryUrl),
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.accent.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "Default",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = meruColors.accent,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        SettingsSectionCard(title = "Choose Search Engine") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                UrlResolver.searchEngines.forEach { engine ->
                    val selected = engine.id == preferences.searchEngineId
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) meruColors.accent.copy(alpha = 0.08f) else Color.Transparent)
                            .clickable { onSelectSearchEngine(engine.id) }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("settings_engine_${engine.id}")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(engine.accentHex))
                        ) {
                            Text(
                                text = engine.badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = engine.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                            Text(
                                text = UrlResolver.hostFromUrl(engine.queryUrl),
                                style = MaterialTheme.typography.labelSmall,
                                color = meruColors.muted
                            )
                        }
                        RadioButton(
                            selected = selected,
                            onClick = { onSelectSearchEngine(engine.id) },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = meruColors.accent,
                                unselectedColor = meruColors.muted
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AboutSettingsPage(
    appUpdateState: AppUpdateState,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdateApk: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // Brand Hero Card with App Icon & Version/Build info
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = meruColors.bgPanel,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(18.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier.size(58.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Image(
                            painter = painterResource(
                                id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                            ),
                            contentDescription = stringResource(R.string.cd_meru_logo),
                            modifier = Modifier.size(38.dp)
                        )
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.brand_full_name),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) · ${BuildConfig.BUILD_TYPE}",
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.accent,
                        modifier = Modifier.testTag("about_version_text")
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = "Open-source privacy browser for Android",
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted
                    )
                }
            }
        }

        // Live App Updater Card
        SettingsSectionCard(title = "App Updates") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val statusText = when {
                    appUpdateState.isChecking -> "Checking ${appUpdateState.repoSlug} for releases..."
                    appUpdateState.updateAvailable -> "Update available: v${appUpdateState.latestVersion ?: "latest"}"
                    appUpdateState.errorMessage != null -> appUpdateState.errorMessage
                    appUpdateState.lastCheckedAt > 0L -> "Meru v${BuildConfig.VERSION_NAME} is up to date"
                    else -> "Check GitHub Releases (${appUpdateState.repoSlug}) for the latest APK"
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (appUpdateState.isChecking) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            color = meruColors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = if (appUpdateState.updateAvailable) {
                                Icons.Outlined.SystemUpdate
                            } else {
                                Icons.Rounded.CheckCircle
                            },
                            contentDescription = null,
                            tint = if (appUpdateState.errorMessage != null) meruColors.danger else meruColors.accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (appUpdateState.errorMessage != null) meruColors.danger else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (appUpdateState.updateAvailable && !appUpdateState.releaseNotes.isNullOrBlank()) {
                    Text(
                        text = appUpdateState.releaseNotes.trim(),
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted,
                        maxLines = 4,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onCheckForUpdates,
                        enabled = !appUpdateState.isChecking,
                        border = BorderStroke(1.dp, meruColors.accent.copy(alpha = 0.55f)),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("about_check_updates_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (appUpdateState.isChecking) "Checking…" else "Check for Updates",
                            color = meruColors.accent,
                            maxLines = 1
                        )
                    }

                    if (appUpdateState.updateAvailable && !appUpdateState.apkDownloadUrl.isNullOrBlank()) {
                        Button(
                            onClick = onDownloadUpdateApk,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = meruColors.accent,
                                contentColor = meruColors.onAccent
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .testTag("about_download_apk_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Download APK", maxLines = 1)
                        }
                    }
                }
            }
        }

        // Technical Details & Open-Source Attribution
        SettingsSectionCard(title = "Build & Open-Source Attribution") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                AboutFactRow("Version", "${BuildConfig.VERSION_NAME} (Code ${BuildConfig.VERSION_CODE})")
                AboutFactRow("Application ID", BuildConfig.APPLICATION_ID)
                AboutFactRow("Rendering Engine", "Mozilla GeckoView (org.mozilla.geckoview)")
                AboutFactRow(
                    "Built-in Power Tools",
                    "WebExtension suite: Live CSS/JS Editor, JS Console, Media Grabber, AI Summary Blocker, Reader Mode, QR Scanner"
                )
                AboutFactRow(
                    "Encrypted Sync",
                    "PBKDF2-SHA256 + AES-256-GCM via Android SAF, WebDAV, or private GitHub Gist"
                )
                AboutFactRow("Source Repository", "github.com/Thefloatin-Cloud/meru-browser-")
                AboutFactRow("License & Maintainer", "GNU GPLv3 · Apoorv Mane (apoorvmane001@gmail.com)")
                HorizontalDivider(color = meruColors.stroke)
                AboutFactRow(
                    "Open-Source Attribution",
                    "Inspired by and carrying open-source attribution to REBEL-ROOT/omni-browser and OpenChatGit/OmniBrowser (MIT). Licensed under GNU GPLv3; see LICENSE and THIRD_PARTY_NOTICES.md."
                )
            }
        }
    }
}

@Composable
private fun GranularClearDataDialog(
    onConfirm: (clearCache: Boolean, clearCookiesAndSiteData: Boolean, clearHistory: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var clearCache by rememberSaveable { mutableStateOf(true) }
    var clearCookiesAndSiteData by rememberSaveable { mutableStateOf(true) }
    var clearHistory by rememberSaveable { mutableStateOf(false) }
    val anySelected = clearCache || clearCookiesAndSiteData || clearHistory

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgPanel,
        title = {
            Text(
                text = "Clear Cache & Site Data",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Select the browsing data you want to remove. Bookmarks, pinned sites, and downloads are kept.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
                Spacer(Modifier.height(8.dp))
                ClearDataCheckboxRow(
                    title = "Cache",
                    subtitle = "Cached images, scripts, and temporary Gecko files",
                    checked = clearCache,
                    onToggle = { clearCache = !clearCache },
                    tag = "clear_checkbox_cache"
                )
                ClearDataCheckboxRow(
                    title = "Cookies & Site Data",
                    subtitle = "Signs you out of most sites and clears local storage",
                    checked = clearCookiesAndSiteData,
                    onToggle = { clearCookiesAndSiteData = !clearCookiesAndSiteData },
                    tag = "clear_checkbox_cookies"
                )
                ClearDataCheckboxRow(
                    title = "History",
                    subtitle = "Visited pages and address bar history entries",
                    checked = clearHistory,
                    onToggle = { clearHistory = !clearHistory },
                    tag = "clear_checkbox_history"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(clearCache, clearCookiesAndSiteData, clearHistory) },
                enabled = anySelected,
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.danger,
                    contentColor = Color.White
                ),
                modifier = Modifier.testTag("clear_data_confirm_button")
            ) {
                Text("Clear Selected")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun ClearDataCheckboxRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onToggle: () -> Unit,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onToggle)
            .padding(vertical = 4.dp)
            .testTag(tag)
    ) {
        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = CheckboxDefaults.colors(
                checkedColor = meruColors.accent,
                checkmarkColor = meruColors.onAccent,
                uncheckedColor = meruColors.muted
            )
        )
        Spacer(Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = meruColors.muted)
        }
    }
}

@Composable
private fun StatusInfoRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    badge: String
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(meruColors.accent.copy(alpha = 0.12f))
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = meruColors.accent,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = meruColors.muted)
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = meruColors.bgElevated,
            border = BorderStroke(1.dp, meruColors.stroke)
        ) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = meruColors.accent,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun PlaceholderCapabilityRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(meruColors.bgElevated)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = meruColors.muted,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = meruColors.muted)
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = meruColors.bgElevated
        ) {
            Text(
                text = "Planned",
                style = MaterialTheme.typography.labelSmall,
                color = meruColors.muted,
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun AboutFactRow(label: String, value: String) {
    val meruColors = LocalMeruColors.current
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = meruColors.muted)
        Text(text = value, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}

private fun openAppNotificationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching {
        context.startActivity(intent)
    }.onFailure {
        val fallback = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(fallback) }
    }
}
