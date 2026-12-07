package com.merubrowser.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.DiscoverWebApp
import com.merubrowser.app.model.DiscoverWebAppsCatalog
import com.merubrowser.app.model.InstalledWebApp
import com.merubrowser.app.model.WebAppDiscoverCategory
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.meruSwitchColors
import com.merubrowser.app.util.UrlResolver

private enum class WebAppsHubTab(val label: String) {
    INSTALLED("Installed"),
    INSTALL_CLONE("Install / Clone"),
    DISCOVER("Discover")
}

@Composable
fun WebAppsHubScreen(
    installedApps: List<InstalledWebApp>,
    activeTab: BrowserTab,
    onLaunchApp: (String) -> Unit,
    onInstallWebApp: (name: String, url: String, isolatedContainer: Boolean, cloneLabel: String) -> InstalledWebApp?,
    onInstallDiscoverApp: (DiscoverWebApp, Boolean, String) -> InstalledWebApp?,
    onCloneApp: (InstalledWebApp, customName: String, cloneLabel: String) -> InstalledWebApp?,
    onPinShortcut: (String) -> Unit,
    onClearAppData: (String) -> Unit,
    onUninstallApp: (String) -> Unit,
    onBack: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var selectedTabName by rememberSaveable { mutableStateOf(WebAppsHubTab.INSTALLED.name) }
    val selectedTab = remember(selectedTabName) {
        WebAppsHubTab.entries.firstOrNull { it.name == selectedTabName } ?: WebAppsHubTab.INSTALLED
    }
    var appPendingClone by remember { mutableStateOf<InstalledWebApp?>(null) }
    var appPendingClearData by remember { mutableStateOf<InstalledWebApp?>(null) }
    var appPendingUninstall by remember { mutableStateOf<InstalledWebApp?>(null) }

    BackHandler(onBack = onBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
        SimpleTopBar(
            title = stringResource(R.string.web_apps_title),
            onBack = onBack
        )

        // 3-tab Monochrome Pill Bar
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = meruColors.bgPanel,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.padding(4.dp)
                ) {
                    WebAppsHubTab.entries.forEach { tab ->
                        val selected = selectedTab == tab
                        val tabTitle = if (tab == WebAppsHubTab.INSTALLED && installedApps.isNotEmpty()) {
                            "${tab.label} (${installedApps.size})"
                        } else {
                            tab.label
                        }
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) meruColors.accent else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedTabName = tab.name }
                                .testTag("webapps_tab_${tab.name.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 6.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tabTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) meruColors.onAccent else meruColors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when (selectedTab) {
                WebAppsHubTab.INSTALLED -> {
                    InstalledWebAppsTab(
                        installedApps = installedApps,
                        onLaunch = onLaunchApp,
                        onClone = { appPendingClone = it },
                        onPinShortcut = onPinShortcut,
                        onClearData = { appPendingClearData = it },
                        onUninstall = { appPendingUninstall = it },
                        onGoToDiscover = { selectedTabName = WebAppsHubTab.DISCOVER.name },
                        onGoToInstall = { selectedTabName = WebAppsHubTab.INSTALL_CLONE.name }
                    )
                }

                WebAppsHubTab.INSTALL_CLONE -> {
                    InstallAndCloneTab(
                        activeTab = activeTab,
                        installedApps = installedApps,
                        onInstallWebApp = { name, url, isolated, label ->
                            val created = onInstallWebApp(name, url, isolated, label)
                            if (created != null) {
                                selectedTabName = WebAppsHubTab.INSTALLED.name
                            }
                            created != null
                        },
                        onCloneExisting = { appPendingClone = it }
                    )
                }

                WebAppsHubTab.DISCOVER -> {
                    DiscoverWebAppsTab(
                        installedApps = installedApps,
                        onInstallDiscover = { item ->
                            onInstallDiscoverApp(item, false, "")
                        },
                        onCloneDiscover = { item ->
                            val count = installedApps.count { it.host.equals(item.host, ignoreCase = true) }
                            onInstallDiscoverApp(item, true, "Profile ${count + 1}")
                        },
                        onLaunch = onLaunchApp
                    )
                }
            }
        }
    }

    appPendingClone?.let { baseApp ->
        CloneWebAppDialog(
            baseApp = baseApp,
            existingSameHostCount = installedApps.count { it.host.equals(baseApp.host, ignoreCase = true) },
            onDismiss = { appPendingClone = null },
            onConfirmClone = { customName, cloneLabel ->
                onCloneApp(baseApp, customName, cloneLabel)
                appPendingClone = null
            }
        )
    }

    appPendingClearData?.let { target ->
        AlertDialog(
            onDismissRequest = { appPendingClearData = null },
            containerColor = meruColors.bgPanel,
            title = { Text("Clear App Data?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (target.isIsolatedContainer) {
                        "This wipes cookies, logins, and cached site storage inside ${target.name}'s isolated container without affecting your other accounts or browser tabs."
                    } else {
                        "This clears cookies, cached files, and site storage for ${target.host}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAppData(target.id)
                        appPendingClearData = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    modifier = Modifier.testTag("confirm_clear_webapp_data_button")
                ) {
                    Text("Clear Data")
                }
            },
            dismissButton = {
                TextButton(onClick = { appPendingClearData = null }) {
                    Text("Cancel", color = meruColors.muted)
                }
            }
        )
    }

    appPendingUninstall?.let { target ->
        AlertDialog(
            onDismissRequest = { appPendingUninstall = null },
            containerColor = meruColors.bgPanel,
            title = { Text("Uninstall ${target.name}?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (target.isIsolatedContainer) {
                        "Removes this Web App from Meru and permanently clears its isolated container cookies and storage."
                    } else {
                        "Removes ${target.name} from your installed Web Apps list."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUninstallApp(target.id)
                        appPendingUninstall = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.danger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_uninstall_webapp_button")
                ) {
                    Text("Uninstall")
                }
            },
            dismissButton = {
                TextButton(onClick = { appPendingUninstall = null }) {
                    Text("Cancel", color = meruColors.muted)
                }
            }
        )
    }
}

@Composable
private fun InstalledWebAppsTab(
    installedApps: List<InstalledWebApp>,
    onLaunch: (String) -> Unit,
    onClone: (InstalledWebApp) -> Unit,
    onPinShortcut: (String) -> Unit,
    onClearData: (InstalledWebApp) -> Unit,
    onUninstall: (InstalledWebApp) -> Unit,
    onGoToDiscover: () -> Unit,
    onGoToInstall: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    if (installedApps.isEmpty()) {
        Column(
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .navigationBarsPadding()
                .padding(24.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = meruColors.bgPanel,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(24.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier.size(56.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = meruColors.accent,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(
                        text = "No Web Apps Installed",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Install sites as distraction-free standalone PWAs, pin them to your home screen, or clone apps into isolated containers for dual accounts.",
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                    Spacer(Modifier.height(20.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = onGoToDiscover,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = meruColors.accent,
                                contentColor = meruColors.onAccent
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("webapps_empty_discover_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Explore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Discover")
                        }
                        OutlinedButton(
                            onClick = onGoToInstall,
                            border = BorderStroke(1.dp, meruColors.stroke),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("webapps_empty_install_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.InstallMobile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Install Site", color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .navigationBarsPadding()
            .testTag("installed_webapps_list")
    ) {
        items(
            items = installedApps,
            key = { it.id },
            contentType = { "installed_web_app" }
        ) { app ->
            InstalledWebAppCard(
                app = app,
                onLaunch = { onLaunch(app.id) },
                onClone = { onClone(app) },
                onPinShortcut = { onPinShortcut(app.id) },
                onClearData = { onClearData(app) },
                onUninstall = { onUninstall(app) }
            )
        }
    }
}

@Composable
private fun InstalledWebAppCard(
    app: InstalledWebApp,
    onLaunch: () -> Unit,
    onClone: () -> Unit,
    onPinShortcut: () -> Unit,
    onClearData: () -> Unit,
    onUninstall: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("installed_webapp_card_${app.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                WebAppMonogramAvatar(
                    name = app.name,
                    accentHex = app.themeColorHex ?: app.accentHex,
                    isIsolated = app.isIsolatedContainer,
                    badgeChar = app.cloneLabel.firstOrNull()?.uppercaseChar()?.toString()
                )
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = app.host,
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(6.dp))
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = if (app.isIsolatedContainer) Icons.Outlined.Layers else Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = if (app.isIsolatedContainer) meruColors.accent else meruColors.muted,
                                modifier = Modifier.size(12.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = when {
                                    app.isClone && app.cloneLabel.isNotBlank() -> "Isolated Clone · ${app.cloneLabel}"
                                    app.isIsolatedContainer -> "Isolated Container"
                                    else -> "Standalone PWA"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (app.isIsolatedContainer) MaterialTheme.colorScheme.onSurface else meruColors.muted
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onLaunch,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("launch_webapp_${app.id}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Open", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                }
            }

            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = meruColors.stroke)
            Spacer(Modifier.height(6.dp))

            Row(
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                WebAppActionChip(
                    icon = Icons.Outlined.ContentCopy,
                    label = "Clone",
                    contentDesc = stringResource(R.string.cd_clone_webapp),
                    tag = "clone_webapp_${app.id}",
                    onClick = onClone
                )
                WebAppActionChip(
                    icon = Icons.Outlined.AddToHomeScreen,
                    label = "Pin",
                    contentDesc = stringResource(R.string.cd_pin_webapp_shortcut),
                    tag = "pin_webapp_${app.id}",
                    onClick = onPinShortcut
                )
                WebAppActionChip(
                    icon = Icons.Outlined.CleaningServices,
                    label = "Clear Data",
                    contentDesc = stringResource(R.string.cd_clear_webapp_data),
                    tag = "clear_webapp_${app.id}",
                    onClick = onClearData
                )
                IconButton(
                    onClick = onUninstall,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("uninstall_webapp_${app.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_uninstall_webapp),
                        tint = meruColors.danger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun WebAppActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    contentDesc: String,
    tag: String,
    onClick: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDesc,
            tint = meruColors.muted,
            modifier = Modifier.size(16.dp)
        )
        Spacer(Modifier.width(5.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun InstallAndCloneTab(
    activeTab: BrowserTab,
    installedApps: List<InstalledWebApp>,
    onInstallWebApp: (name: String, url: String, isolatedContainer: Boolean, cloneLabel: String) -> Boolean,
    onCloneExisting: (InstalledWebApp) -> Unit
) {
    val meruColors = LocalMeruColors.current
    var siteUrl by rememberSaveable { mutableStateOf("") }
    var appName by rememberSaveable { mutableStateOf("") }
    var isolatedContainer by rememberSaveable { mutableStateOf(false) }
    var cloneLabel by rememberSaveable { mutableStateOf("") }

    val canUseActiveTab = !activeTab.isStartPage && UrlResolver.isSafeHttpUrl(activeTab.url)

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = meruColors.accent,
        unfocusedBorderColor = meruColors.stroke,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface,
        cursorColor = meruColors.accent,
        focusedLabelColor = meruColors.accent,
        unfocusedLabelColor = meruColors.muted
    )

    Column(
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 28.dp)
    ) {
        // Card 1: Convert any website to standalone Web App
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = meruColors.bgPanel,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.InstallMobile,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Install Website as Web App",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Launch any website in a distraction-free standalone window with pull-to-refresh and home-screen shortcut support.",
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )

                if (canUseActiveTab) {
                    Spacer(Modifier.height(12.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                val meta = activeTab.pwaMetadata
                                siteUrl = meta?.startUrl?.takeIf { UrlResolver.isSafeHttpUrl(it) } ?: activeTab.url
                                appName = meta?.appName?.ifBlank { null } ?: activeTab.title
                            }
                            .testTag("fill_from_active_tab_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = meruColors.accent,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Use Current Tab",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = UrlResolver.hostFromUrl(activeTab.url).ifBlank { activeTab.url },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (activeTab.pwaMetadata?.isPwaCompatible == true) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = meruColors.accent
                                ) {
                                    Text(
                                        text = "PWA",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = meruColors.onAccent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = siteUrl,
                    onValueChange = { siteUrl = it },
                    label = { Text("Website URL") },
                    placeholder = { Text("https://web.whatsapp.com", color = meruColors.muted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webapp_install_url_input")
                )

                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = appName,
                    onValueChange = { appName = it },
                    label = { Text("App Name (optional)") },
                    placeholder = { Text("e.g. WhatsApp Work", color = meruColors.muted) },
                    singleLine = true,
                    colors = fieldColors,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("webapp_install_name_input")
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Isolated Container",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Separate cookies, storage, and logins from regular browsing",
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = isolatedContainer,
                        onCheckedChange = { isolatedContainer = it },
                        colors = meruSwitchColors(),
                        modifier = Modifier.testTag("webapp_isolated_container_switch")
                    )
                }

                if (isolatedContainer) {
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = cloneLabel,
                        onValueChange = { cloneLabel = it },
                        label = { Text("Container Label (optional)") },
                        placeholder = { Text("Work, Personal, Alt…", color = meruColors.muted) },
                        singleLine = true,
                        colors = fieldColors,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("webapp_container_label_input")
                    )
                }

                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = {
                        if (onInstallWebApp(appName, siteUrl, isolatedContainer, cloneLabel)) {
                            siteUrl = ""
                            appName = ""
                            cloneLabel = ""
                            isolatedContainer = false
                        }
                    },
                    enabled = siteUrl.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("webapp_install_submit_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = if (isolatedContainer) "Install in Isolated Container" else "Install Web App",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Card 2: Clone Web App (Dual Accounts)
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = meruColors.bgPanel,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "Clone Web App (Multi-Account)",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Run two independent accounts side-by-side (such as dual WhatsApp Web, X, or work & personal dashboards) with completely isolated cookies and local storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )

                if (installedApps.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "CLONE AN INSTALLED APP",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = meruColors.muted
                    )
                    Spacer(Modifier.height(8.dp))
                    installedApps.take(6).forEachIndexed { index, app ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { onCloneExisting(app) }
                                .minimumInteractiveComponentSize()
                                .padding(vertical = 8.dp, horizontal = 4.dp)
                                .testTag("quick_clone_existing_${app.id}")
                        ) {
                            WebAppMonogramAvatar(
                                name = app.name,
                                accentHex = app.themeColorHex ?: app.accentHex,
                                isIsolated = app.isIsolatedContainer,
                                sizeDp = 38
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.host,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = meruColors.bgElevated,
                                border = BorderStroke(1.dp, meruColors.stroke)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = null,
                                        tint = meruColors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        text = "Clone",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        if (index < installedApps.take(6).lastIndex) {
                            HorizontalDivider(color = meruColors.stroke)
                        }
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text(
                    text = "QUICK DUAL-ACCOUNT TEMPLATES",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = meruColors.muted
                )
                Spacer(Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                ) {
                    val dualTemplates = remember {
                        listOf(
                            Triple("WhatsApp Work", "https://web.whatsapp.com", "Work"),
                            Triple("X (Alt)", "https://x.com", "Alt"),
                            Triple("Proton Work", "https://mail.proton.me", "Work"),
                            Triple("GitHub Work", "https://github.com", "Work")
                        )
                    }
                    dualTemplates.forEach { (tplName, tplUrl, tplLabel) ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = meruColors.bgElevated,
                            border = BorderStroke(1.dp, meruColors.stroke),
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    appName = tplName
                                    siteUrl = tplUrl
                                    isolatedContainer = true
                                    cloneLabel = tplLabel
                                }
                                .testTag("dual_template_${tplName.lowercase().replace(" ", "_")}")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Layers,
                                    contentDescription = null,
                                    tint = meruColors.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = tplName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface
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
private fun DiscoverWebAppsTab(
    installedApps: List<InstalledWebApp>,
    onInstallDiscover: (DiscoverWebApp) -> Unit,
    onCloneDiscover: (DiscoverWebApp) -> Unit,
    onLaunch: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    var selectedCategoryName by rememberSaveable { mutableStateOf(WebAppDiscoverCategory.ALL.name) }
    val selectedCategory = remember(selectedCategoryName) {
        WebAppDiscoverCategory.entries.firstOrNull { it.name == selectedCategoryName } ?: WebAppDiscoverCategory.ALL
    }
    val filtered = remember(selectedCategory) {
        if (selectedCategory == WebAppDiscoverCategory.ALL) {
            DiscoverWebAppsCatalog.items
        } else {
            DiscoverWebAppsCatalog.items.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            WebAppDiscoverCategory.entries.forEach { cat ->
                val active = selectedCategory == cat
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) meruColors.accent else meruColors.bgPanel,
                    border = BorderStroke(1.dp, if (active) meruColors.accent else meruColors.stroke),
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { selectedCategoryName = cat.name }
                        .testTag("discover_cat_${cat.name.lowercase()}")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = cat.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (active) meruColors.onAccent else meruColors.muted
                        )
                    }
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("discover_webapps_list")
        ) {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "discover_web_app" }
            ) { item ->
                val matchingInstalled = installedApps.firstOrNull {
                    it.host.equals(item.host, ignoreCase = true)
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = meruColors.bgPanel,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(14.dp)
                    ) {
                        WebAppMonogramAvatar(
                            name = item.name,
                            accentHex = item.accentHex,
                            isIsolated = false
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(Modifier.width(6.dp))
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = meruColors.bgElevated,
                                    border = BorderStroke(1.dp, meruColors.stroke)
                                ) {
                                    Text(
                                        text = item.category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = meruColors.muted,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = item.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = meruColors.muted,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        if (matchingInstalled == null) {
                            Button(
                                onClick = { onInstallDiscover(item) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = meruColors.accent,
                                    contentColor = meruColors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("discover_install_${item.id}")
                            ) {
                                Text("Install", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold)
                            }
                        } else {
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { onLaunch(matchingInstalled.id) },
                                    border = BorderStroke(1.dp, meruColors.stroke),
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("discover_open_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = meruColors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Open", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface)
                                }
                                if (item.supportsDualCloneHint) {
                                    Text(
                                        text = "+ Clone",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = meruColors.accent,
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .clickable { onCloneDiscover(item) }
                                            .padding(horizontal = 6.dp, vertical = 4.dp)
                                            .testTag("discover_clone_${item.id}")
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
private fun CloneWebAppDialog(
    baseApp: InstalledWebApp,
    existingSameHostCount: Int,
    onDismiss: () -> Unit,
    onConfirmClone: (customName: String, cloneLabel: String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    var cloneLabel by remember(baseApp.id) {
        mutableStateOf(if (existingSameHostCount <= 1) "Work" else "Profile ${existingSameHostCount + 1}")
    }
    var customName by remember(baseApp.id) {
        mutableStateOf("${baseApp.name} ($cloneLabel)")
    }
    var nameEditedManually by remember(baseApp.id) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgPanel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Layers,
                    contentDescription = null,
                    tint = meruColors.accent,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text("Clone ${baseApp.name}", fontWeight = FontWeight.SemiBold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Creates an isolated container for ${baseApp.host} with separate cookies, logins, and site storage.",
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )
                OutlinedTextField(
                    value = cloneLabel,
                    onValueChange = { next ->
                        cloneLabel = next
                        if (!nameEditedManually) {
                            customName = if (next.isBlank()) baseApp.name else "${baseApp.name} ($next)"
                        }
                    },
                    label = { Text("Account / Container Label") },
                    placeholder = { Text("Work, Personal, Alt…", color = meruColors.muted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clone_dialog_label_input")
                )
                OutlinedTextField(
                    value = customName,
                    onValueChange = {
                        nameEditedManually = true
                        customName = it
                    },
                    label = { Text("Cloned App Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("clone_dialog_name_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmClone(customName, cloneLabel) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("confirm_clone_webapp_button")
            ) {
                Text("Create Clone")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = meruColors.muted)
            }
        }
    )
}

@Composable
internal fun WebAppMonogramAvatar(
    name: String,
    accentHex: Long,
    isIsolated: Boolean,
    badgeChar: String? = null,
    sizeDp: Int = 46
) {
    val meruColors = LocalMeruColors.current
    val tintColor = remember(accentHex, meruColors.isDark) {
        val raw = Color(accentHex)
        when {
            meruColors.isDark && raw.luminance() < 0.25f ->
                lerp(raw, Color(0xFFE4E7EC), 0.55f)
            !meruColors.isDark && raw.luminance() > 0.72f ->
                lerp(raw, Color(0xFF181B20), 0.45f)
            else -> raw
        }
    }
    val letter = remember(name) {
        name.trim().firstOrNull { it.isLetterOrDigit() }?.uppercaseChar()?.toString() ?: "W"
    }
    Box(modifier = Modifier.size(sizeDp.dp)) {
        Surface(
            shape = RoundedCornerShape((sizeDp * 0.28f).dp),
            color = tintColor.copy(alpha = if (meruColors.isDark) 0.18f else 0.14f),
            border = BorderStroke(1.dp, tintColor.copy(alpha = 0.45f)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = letter,
                    style = if (sizeDp >= 44) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
        if (isIsolated) {
            Surface(
                shape = CircleShape,
                color = meruColors.accent,
                border = BorderStroke(1.5.dp, meruColors.bgPanel),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(18.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = badgeChar ?: "C",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = meruColors.onAccent
                    )
                }
            }
        }
    }
}
