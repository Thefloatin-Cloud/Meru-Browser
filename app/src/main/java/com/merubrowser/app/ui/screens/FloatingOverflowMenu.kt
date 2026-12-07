package com.merubrowser.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DesktopWindows
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.theme.meruSwitchColors

@Composable
fun FloatingOverflowMenuOverlay(
    visible: Boolean,
    anchorTopRight: Boolean,
    isStartPage: Boolean,
    isLoading: Boolean,
    isDesktopMode: Boolean,
    isReaderMode: Boolean,
    isBookmarked: Boolean,
    onDismiss: () -> Unit,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPinToHome: () -> Unit,
    onPowerTools: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    extensionCount: Int,
    onOpenExtensions: () -> Unit,
    showInstallAppOption: Boolean = false,
    onInstallWebApp: () -> Unit = {},
    onToggleDesktopSite: () -> Unit,
    onFindInPage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInfo: () -> Unit,
    onClearBrowsingData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val scrimColor = if (meruColors.isDark) {
        Color.Black.copy(alpha = 0.46f)
    } else {
        Color(0xFF0F172A).copy(alpha = 0.22f)
    }
    val origin = remember(anchorTopRight) {
        if (anchorTopRight) TransformOrigin(0.96f, 0.04f) else TransformOrigin(0.96f, 0.96f)
    }

    Box(modifier = modifier.fillMaxSize()) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(MeruMotion.enterTween(MeruMotion.DurationInstant)),
            exit = fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(scrimColor)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = onDismiss
                    )
                    .testTag("overflow_menu_scrim")
            )
        }

        val anchorAlignment = if (anchorTopRight) Alignment.TopEnd else Alignment.BottomEnd
        val anchorModifier = if (anchorTopRight) {
            Modifier
                .align(anchorAlignment)
                .statusBarsPadding()
                .padding(top = 56.dp, end = 10.dp, bottom = 16.dp)
        } else {
            Modifier
                .align(anchorAlignment)
                .navigationBarsPadding()
                .padding(top = 16.dp, end = 10.dp, bottom = 62.dp)
        }

        AnimatedVisibility(
            visible = visible,
            enter = scaleIn(
                initialScale = 0.82f,
                transformOrigin = origin,
                animationSpec = MeruMotion.PopoverSpringFloat
            ) + fadeIn(MeruMotion.enterTween(MeruMotion.DurationInstant)),
            exit = scaleOut(
                targetScale = 0.88f,
                transformOrigin = origin,
                animationSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
            ) + fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)),
            modifier = anchorModifier
        ) {
            FloatingOverflowCard(
                isStartPage = isStartPage,
                isLoading = isLoading,
                isDesktopMode = isDesktopMode,
                isReaderMode = isReaderMode,
                isBookmarked = isBookmarked,
                anchorTopRight = anchorTopRight,
                onReloadOrStop = onReloadOrStop,
                onToggleBookmark = onToggleBookmark,
                onPinToHome = onPinToHome,
                onPowerTools = onPowerTools,
                onShare = onShare,
                onNewTab = onNewTab,
                onNewPrivateTab = onNewPrivateTab,
                onOpenBookmarks = onOpenBookmarks,
                onOpenHistory = onOpenHistory,
                onOpenDownloads = onOpenDownloads,
                extensionCount = extensionCount,
                onOpenExtensions = onOpenExtensions,
                showInstallAppOption = showInstallAppOption,
                onInstallWebApp = onInstallWebApp,
                onToggleDesktopSite = onToggleDesktopSite,
                onFindInPage = onFindInPage,
                onOpenSettings = onOpenSettings,
                onOpenInfo = onOpenInfo,
                onClearBrowsingData = onClearBrowsingData
            )
        }
    }
}

@Composable
private fun FloatingOverflowCard(
    isStartPage: Boolean,
    isLoading: Boolean,
    isDesktopMode: Boolean,
    isReaderMode: Boolean,
    isBookmarked: Boolean,
    anchorTopRight: Boolean,
    onReloadOrStop: () -> Unit,
    onToggleBookmark: () -> Unit,
    onPinToHome: () -> Unit,
    onPowerTools: () -> Unit,
    onShare: () -> Unit,
    onNewTab: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenBookmarks: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenDownloads: () -> Unit,
    extensionCount: Int,
    onOpenExtensions: () -> Unit,
    showInstallAppOption: Boolean,
    onInstallWebApp: () -> Unit,
    onToggleDesktopSite: () -> Unit,
    onFindInPage: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenInfo: () -> Unit,
    onClearBrowsingData: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val hasActivePage = !isStartPage

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        shadowElevation = if (meruColors.isDark) 16.dp else 10.dp,
        tonalElevation = if (meruColors.isDark) 2.dp else 1.dp,
        modifier = Modifier
            .width(276.dp)
            .heightIn(max = 560.dp)
            .testTag(if (anchorTopRight) "floating_overflow_menu_top" else "floating_overflow_menu_bottom")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(vertical = 8.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            ) {
                PopoverQuickAction(
                    icon = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                    label = if (isLoading) "Stop" else "Reload",
                    contentDesc = if (isLoading) "Stop loading" else "Reload page",
                    enabled = hasActivePage,
                    onClick = onReloadOrStop,
                    tag = "menu_quick_reload"
                )
                PopoverQuickAction(
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                    label = if (isBookmarked) "Saved" else "Bookmark",
                    contentDesc = if (isBookmarked) "Remove bookmark" else "Bookmark page",
                    enabled = hasActivePage,
                    highlighted = isBookmarked,
                    onClick = onToggleBookmark,
                    tag = "menu_quick_bookmark"
                )
                PopoverQuickAction(
                    icon = Icons.Outlined.PushPin,
                    label = "Pin",
                    contentDesc = "Pin to Home",
                    enabled = hasActivePage,
                    onClick = onPinToHome,
                    tag = "menu_quick_pin"
                )
                PopoverQuickAction(
                    icon = Icons.Outlined.Build,
                    label = "Tools",
                    contentDesc = "Power Tools",
                    enabled = true,
                    highlighted = hasActivePage || isReaderMode,
                    onClick = onPowerTools,
                    tag = "menu_quick_power_tools"
                )
            }

            HorizontalDivider(
                color = meruColors.stroke,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            if (showInstallAppOption && hasActivePage) {
                PopoverMenuItem(
                    icon = Icons.Outlined.InstallMobile,
                    label = "Install App",
                    badgeText = "PWA",
                    tint = meruColors.accent,
                    tag = "menu_install_webapp",
                    onClick = onInstallWebApp
                )
            }
            PopoverMenuItem(
                icon = Icons.Outlined.Share,
                label = "Share",
                enabled = hasActivePage,
                tag = "menu_share",
                onClick = onShare
            )
            PopoverMenuItem(
                icon = Icons.Rounded.Add,
                label = "New Tab",
                tag = "menu_new_tab",
                onClick = onNewTab
            )
            PopoverMenuItem(
                icon = Icons.Rounded.VisibilityOff,
                label = "New Private Tab",
                tint = meruColors.privateAccent,
                tag = "menu_new_private_tab",
                onClick = onNewPrivateTab
            )

            HorizontalDivider(
                color = meruColors.stroke,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            PopoverMenuItem(
                icon = Icons.Outlined.Bookmarks,
                label = "Bookmarks",
                tag = "menu_bookmarks",
                onClick = onOpenBookmarks
            )
            PopoverMenuItem(
                icon = Icons.Outlined.History,
                label = "History",
                tag = "menu_history",
                onClick = onOpenHistory
            )
            PopoverMenuItem(
                icon = Icons.Outlined.Download,
                label = "Downloads",
                tag = "menu_downloads",
                onClick = onOpenDownloads
            )
            PopoverMenuItem(
                icon = Icons.Outlined.Extension,
                label = "Extensions",
                badgeText = extensionCount.takeIf { it > 0 }?.toString(),
                tag = "menu_extensions",
                onClick = onOpenExtensions
            )

            HorizontalDivider(
                color = meruColors.stroke,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            PopoverToggleRow(
                icon = Icons.Outlined.DesktopWindows,
                label = "Desktop Site",
                checked = isDesktopMode,
                tag = "menu_desktop_site",
                onToggle = onToggleDesktopSite
            )
            PopoverMenuItem(
                icon = Icons.Outlined.Search,
                label = "Find in Page",
                enabled = hasActivePage,
                tag = "menu_find_in_page",
                onClick = onFindInPage
            )

            HorizontalDivider(
                color = meruColors.stroke,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            PopoverMenuItem(
                icon = Icons.Outlined.Settings,
                label = "Settings",
                tag = "menu_settings",
                onClick = onOpenSettings
            )
            PopoverMenuItem(
                icon = Icons.Outlined.Info,
                label = "About Meru",
                tag = "menu_info",
                onClick = onOpenInfo
            )
            PopoverMenuItem(
                icon = Icons.Outlined.DeleteOutline,
                label = "Delete browsing data",
                tint = meruColors.danger,
                tag = "menu_clear_data",
                onClick = onClearBrowsingData
            )
        }
    }
}

@Composable
private fun PopoverQuickAction(
    icon: ImageVector,
    label: String,
    contentDesc: String,
    enabled: Boolean,
    highlighted: Boolean = false,
    onClick: () -> Unit,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    val iconColor = when {
        !enabled -> meruColors.muted.copy(alpha = 0.42f)
        highlighted -> meruColors.accent
        else -> MaterialTheme.colorScheme.onSurface
    }
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(
                    if (highlighted && enabled) meruColors.accent.copy(alpha = 0.14f)
                    else meruColors.bgElevated
                )
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDesc,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else meruColors.muted.copy(alpha = 0.48f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PopoverMenuItem(
    icon: ImageVector,
    label: String,
    tag: String,
    badgeText: String? = null,
    tint: Color? = null,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val resolvedIconTint = when {
        !enabled -> meruColors.muted.copy(alpha = 0.4f)
        tint != null -> tint
        else -> MaterialTheme.colorScheme.onSurface
    }
    val resolvedTextColor = when {
        !enabled -> meruColors.muted.copy(alpha = 0.45f)
        tint != null -> tint
        else -> MaterialTheme.colorScheme.onSurface
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = resolvedIconTint,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (tint != null) FontWeight.SemiBold else FontWeight.Medium,
            color = resolvedTextColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (!badgeText.isNullOrBlank()) {
            Spacer(Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = meruColors.bgElevated,
                border = BorderStroke(1.dp, meruColors.stroke)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun PopoverToggleRow(
    icon: ImageVector,
    label: String,
    checked: Boolean,
    tag: String,
    onToggle: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .padding(horizontal = 6.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onToggle)
            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (checked) meruColors.accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(19.dp)
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            color = if (checked) meruColors.accent else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = meruSwitchColors(),
            modifier = Modifier.graphicsLayer {
                scaleX = 0.82f
                scaleY = 0.82f
            }
        )
    }
}
