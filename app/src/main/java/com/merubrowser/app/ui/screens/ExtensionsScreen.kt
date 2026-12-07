package com.merubrowser.app.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SystemUpdateAlt
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.R
import com.merubrowser.app.model.CuratedExtensionItem
import com.merubrowser.app.model.CuratedExtensionsCatalog
import com.merubrowser.app.model.ExtensionPermissionFormatter
import com.merubrowser.app.model.InstalledExtensionInfo
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.meruSwitchColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionsScreen(
    installedExtensions: List<InstalledExtensionInfo>,
    isLoading: Boolean,
    installingKeys: Set<String>,
    onRefresh: () -> Unit,
    onSetEnabled: (extensionId: String, enabled: Boolean) -> Unit,
    onSetAllowedInPrivate: (extensionId: String, allowed: Boolean) -> Unit,
    onOpenOptions: (extensionId: String) -> Unit,
    onTriggerAction: (extensionId: String) -> Unit,
    onUpdateExtension: (extensionId: String) -> Unit,
    onUninstallExtension: (extensionId: String) -> Unit,
    onInstallCurated: (CuratedExtensionItem) -> Unit,
    onInstallLocalXpi: (uri: Uri, displayName: String?) -> Unit,
    onBrowseAmo: () -> Unit,
    onOpenUrl: (String) -> Unit,
    onBack: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current

    var selectedExtensionId by remember { mutableStateOf<String?>(null) }
    var pendingUninstall by remember { mutableStateOf<InstalledExtensionInfo?>(null) }

    val selectedExtension = remember(installedExtensions, selectedExtensionId) {
        selectedExtensionId?.let { id -> installedExtensions.firstOrNull { it.id == id } }
    }

    LaunchedEffect(Unit) {
        onRefresh()
    }

    val xpiPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                    ?.use { cursor ->
                        if (cursor.moveToFirst()) cursor.getString(0) else null
                    }
            }.getOrNull()
            onInstallLocalXpi(uri, displayName)
        }
    }

    BackHandler {
        when {
            pendingUninstall != null -> pendingUninstall = null
            selectedExtension != null -> selectedExtensionId = null
            else -> onBack()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .testTag("extensions_screen")
    ) {
        SimpleTopBar(
            title = stringResource(R.string.extensions_title),
            onBack = onBack,
            trailingAction = {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("extensions_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh_extensions),
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                // Installed Add-ons Section
                SettingsSectionCard(title = "Installed Add-ons (${installedExtensions.size})") {
                    if (isLoading && installedExtensions.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                strokeWidth = 2.dp,
                                color = meruColors.accent,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Loading installed WebExtensions…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = meruColors.muted
                            )
                        }
                    } else if (installedExtensions.isEmpty()) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("extensions_empty_state")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(meruColors.bgElevated)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Extension,
                                        contentDescription = null,
                                        tint = meruColors.muted,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = "No extensions installed yet",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Install privacy tools below, browse Mozilla Add-ons, or sideload a signed .xpi package.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = meruColors.muted
                                    )
                                }
                            }
                        }
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            installedExtensions.forEachIndexed { idx, ext ->
                                InstalledExtensionRow(
                                    extension = ext,
                                    onClickDetails = { selectedExtensionId = ext.id },
                                    onToggleEnabled = { enabled -> onSetEnabled(ext.id, enabled) }
                                )
                                if (idx < installedExtensions.lastIndex) {
                                    HorizontalDivider(color = meruColors.stroke)
                                }
                            }
                        }
                    }
                }

                // Install Sources Card (Browse AMO + Local .xpi)
                val installingLocal = "local_xpi" in installingKeys
                SettingsSectionCard(title = "Install Sources") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Browse Mozilla Add-ons directly in Meru — tapping \"Add to Firefox\" installs automatically — or import a local .xpi file.",
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onBrowseAmo,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = meruColors.accent,
                                    contentColor = meruColors.onAccent
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("extensions_browse_amo_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Public,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Browse AMO",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    xpiPickerLauncher.launch(
                                        arrayOf(
                                            "application/x-xpinstall",
                                            "application/zip",
                                            "application/octet-stream",
                                            "*/*"
                                        )
                                    )
                                },
                                enabled = !installingLocal,
                                border = BorderStroke(1.dp, meruColors.stroke),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .testTag("extensions_install_xpi_button")
                            ) {
                                if (installingLocal) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        color = meruColors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Outlined.FileOpen,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (installingLocal) "Installing…" else "Install .xpi",
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Curated Quick-Install Add-ons from Mozilla Add-ons (AMO)
                SettingsSectionCard(title = "Recommended from Mozilla Add-ons") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CuratedExtensionsCatalog.items.forEachIndexed { idx, item ->
                            val matchedInstalled = installedExtensions.firstOrNull { ext ->
                                ext.id in item.expectedIds ||
                                    ext.name.equals(item.name, ignoreCase = true)
                            }
                            val isInstalling = item.slug in installingKeys || item.downloadUrl in installingKeys

                            CuratedExtensionRow(
                                item = item,
                                isInstalled = matchedInstalled != null,
                                isInstalling = isInstalling,
                                onInstall = { onInstallCurated(item) },
                                onOpenDetails = {
                                    if (matchedInstalled != null) {
                                        selectedExtensionId = matchedInstalled.id
                                    } else {
                                        onOpenUrl(item.amoPageUrl)
                                    }
                                }
                            )
                            if (idx < CuratedExtensionsCatalog.items.lastIndex) {
                                HorizontalDivider(color = meruColors.stroke)
                            }
                        }
                    }
                }

                Spacer(Modifier.height(12.dp))
            }
        }
    }

    // Extension Details & Controls Bottom Sheet
    if (selectedExtension != null) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { selectedExtensionId = null },
            sheetState = sheetState,
            containerColor = meruColors.bgPanel,
            contentColor = MaterialTheme.colorScheme.onSurface
        ) {
            ExtensionDetailSheetContent(
                extension = selectedExtension,
                onSetEnabled = { enabled -> onSetEnabled(selectedExtension.id, enabled) },
                onSetAllowedInPrivate = { allowed -> onSetAllowedInPrivate(selectedExtension.id, allowed) },
                onOpenOptions = {
                    selectedExtensionId = null
                    onOpenOptions(selectedExtension.id)
                },
                onTriggerAction = {
                    selectedExtensionId = null
                    onTriggerAction(selectedExtension.id)
                },
                onCheckUpdate = { onUpdateExtension(selectedExtension.id) },
                onOpenExternalLink = { url ->
                    selectedExtensionId = null
                    onOpenUrl(url)
                },
                onRequestUninstall = {
                    pendingUninstall = selectedExtension
                },
                onClose = { selectedExtensionId = null }
            )
        }
    }

    // Uninstall Confirmation Dialog
    pendingUninstall?.let { target ->
        ConfirmDangerDialog(
            title = "Uninstall ${target.name}?",
            message = "This add-on and its extension data will be removed from Meru Browser.",
            confirmText = "Uninstall",
            onConfirm = {
                val id = target.id
                pendingUninstall = null
                if (selectedExtensionId == id) {
                    selectedExtensionId = null
                }
                onUninstallExtension(id)
            },
            onDismiss = { pendingUninstall = null }
        )
    }
}

@Composable
private fun InstalledExtensionRow(
    extension: InstalledExtensionInfo,
    onClickDetails: () -> Unit,
    onToggleEnabled: (Boolean) -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClickDetails)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("installed_extension_${extension.id}")
    ) {
        ExtensionIconBox(
            bitmap = extension.iconBitmap,
            enabled = extension.enabled,
            sizeDp = 42
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = extension.name.ifBlank { extension.id.ifBlank { "Extension" } },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (extension.enabled) MaterialTheme.colorScheme.onSurface else meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (extension.version.isNotBlank()) {
                    Text(
                        text = "v${extension.version}",
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted,
                        maxLines = 1
                    )
                }
            }
            val metaSubtitle = buildString {
                if (extension.description.isNotBlank()) {
                    append(extension.description)
                } else if (extension.creatorName.isNotBlank()) {
                    append("By ${extension.creatorName}")
                } else {
                    append("Tap for details, permissions & private browsing")
                }
            }
            Text(
                text = metaSubtitle,
                style = MaterialTheme.typography.bodySmall,
                color = meruColors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (extension.allowedInPrivateBrowsing || extension.hasOptionsPage) {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (extension.allowedInPrivateBrowsing) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = meruColors.privateAccent.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Private allowed",
                                style = MaterialTheme.typography.labelSmall,
                                color = meruColors.privateAccent,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (extension.hasOptionsPage) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = meruColors.bgElevated
                        ) {
                            Text(
                                text = "Options",
                                style = MaterialTheme.typography.labelSmall,
                                color = meruColors.muted,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Switch(
            checked = extension.enabled,
            onCheckedChange = onToggleEnabled,
            colors = meruSwitchColors(),
            modifier = Modifier.testTag("extension_toggle_${extension.id}")
        )
    }
}

@Composable
private fun CuratedExtensionRow(
    item: CuratedExtensionItem,
    isInstalled: Boolean,
    isInstalling: Boolean,
    onInstall: () -> Unit,
    onOpenDetails: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onOpenDetails)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("curated_extension_${item.slug}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(meruColors.bgElevated)
        ) {
            Icon(
                imageVector = Icons.Outlined.Extension,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.bgElevated
                ) {
                    Text(
                        text = item.category,
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text = item.summary,
                style = MaterialTheme.typography.bodySmall,
                color = meruColors.muted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        when {
            isInstalled -> {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(1.dp, meruColors.stroke)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Installed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            isInstalling -> {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(44.dp)
                ) {
                    CircularProgressIndicator(
                        strokeWidth = 2.dp,
                        color = meruColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            else -> {
                Button(
                    onClick = onInstall,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("curated_install_${item.slug}")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Install",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}

@Composable
private fun ExtensionDetailSheetContent(
    extension: InstalledExtensionInfo,
    onSetEnabled: (Boolean) -> Unit,
    onSetAllowedInPrivate: (Boolean) -> Unit,
    onOpenOptions: () -> Unit,
    onTriggerAction: () -> Unit,
    onCheckUpdate: () -> Unit,
    onOpenExternalLink: (String) -> Unit,
    onRequestUninstall: () -> Unit,
    onClose: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val formattedPermissions = remember(extension.requiredPermissions, extension.requiredOrigins) {
        ExtensionPermissionFormatter.formatPermissions(
            extension.requiredPermissions,
            extension.requiredOrigins
        )
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = 18.dp, vertical = 8.dp)
            .testTag("extension_detail_sheet")
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            ExtensionIconBox(bitmap = extension.iconBitmap, enabled = extension.enabled, sizeDp = 48)
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = extension.name.ifBlank { extension.id.ifBlank { "Extension" } },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                val byline = buildString {
                    if (extension.version.isNotBlank()) append("v${extension.version}")
                    if (extension.creatorName.isNotBlank()) {
                        if (isNotEmpty()) append(" · ")
                        append(extension.creatorName)
                    }
                }
                if (byline.isNotBlank()) {
                    Text(
                        text = byline,
                        style = MaterialTheme.typography.labelMedium,
                        color = meruColors.muted
                    )
                }
            }
            IconButton(
                onClick = onClose,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = stringResource(R.string.cd_close),
                    tint = meruColors.muted
                )
            }
        }

        val summaryText = extension.fullDescription.ifBlank { extension.description }
        if (summaryText.isNotBlank()) {
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = meruColors.muted
            )
        }

        // Toggle Controls Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = meruColors.bgElevated,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Enabled",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (extension.enabled) "Active across regular tabs" else "Paused and inactive",
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                    }
                    Switch(
                        checked = extension.enabled,
                        onCheckedChange = onSetEnabled,
                        colors = meruSwitchColors(),
                        modifier = Modifier.testTag("extension_detail_enable_switch")
                    )
                }

                HorizontalDivider(color = meruColors.stroke, modifier = Modifier.padding(vertical = 8.dp))

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = null,
                        tint = if (extension.allowedInPrivateBrowsing) meruColors.privateAccent else meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Allow in Private Browsing",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (extension.supportsPrivateBrowsing) {
                                "Permit this add-on to run inside Private Tabs"
                            } else {
                                "This add-on declares itself incompatible with Private Browsing"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = meruColors.muted
                        )
                    }
                    Switch(
                        checked = extension.allowedInPrivateBrowsing,
                        onCheckedChange = onSetAllowedInPrivate,
                        enabled = extension.supportsPrivateBrowsing,
                        colors = meruSwitchColors(),
                        modifier = Modifier.testTag("extension_detail_private_switch")
                    )
                }
            }
        }

        // Quick Actions (Options, Popup, Update, Homepage/AMO)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (extension.hasOptionsPage) {
                OutlinedButton(
                    onClick = onOpenOptions,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("extension_detail_options_button")
                ) {
                    Icon(Icons.Outlined.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Extension Settings & Options")
                }
            }

            if (extension.enabled && extension.hasAction) {
                OutlinedButton(
                    onClick = onTriggerAction,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("extension_detail_popup_button")
                ) {
                    Icon(Icons.Outlined.TouchApp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Open Extension Popup")
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onCheckUpdate,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("extension_detail_update_button")
                ) {
                    Icon(Icons.Outlined.SystemUpdateAlt, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Update", maxLines = 1)
                }

                val externalUrl = extension.amoListingUrl.ifBlank { extension.homepageUrl }
                if (externalUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onOpenExternalLink(externalUrl) },
                        border = BorderStroke(1.dp, meruColors.stroke),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .testTag("extension_detail_listing_button")
                    ) {
                        Icon(
                            if (extension.amoListingUrl.isNotBlank()) Icons.AutoMirrored.Rounded.OpenInNew
                            else Icons.Outlined.Language,
                            contentDescription = null,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(if (extension.amoListingUrl.isNotBlank()) "AMO Page" else "Homepage", maxLines = 1)
                    }
                }
            }
        }

        // Permissions List
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = meruColors.bgElevated,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Security,
                        contentDescription = null,
                        tint = meruColors.muted,
                        modifier = Modifier.size(17.dp)
                    )
                    Text(
                        text = "Permissions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (formattedPermissions.isEmpty()) {
                    Text(
                        text = "No elevated site or browser permissions requested.",
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                } else {
                    formattedPermissions.forEach { line ->
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 6.dp)
                                    .size(5.dp)
                                    .clip(CircleShape)
                                    .background(meruColors.muted)
                            )
                            Text(
                                text = line,
                                style = MaterialTheme.typography.bodySmall,
                                color = meruColors.muted
                            )
                        }
                    }
                }
            }
        }

        // Uninstall Danger Button
        OutlinedButton(
            onClick = onRequestUninstall,
            border = BorderStroke(1.dp, meruColors.danger.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = meruColors.danger),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .testTag("extension_detail_uninstall_button")
        ) {
            Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Uninstall Add-on")
        }

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
internal fun ExtensionIconBox(
    bitmap: android.graphics.Bitmap?,
    enabled: Boolean,
    sizeDp: Int
) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier.size(sizeDp.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (bitmap != null && !bitmap.isRecycled) {
                val imageBitmap = remember(bitmap) { bitmap.asImageBitmap() }
                Image(
                    bitmap = imageBitmap,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    alpha = if (enabled) 1f else 0.45f,
                    modifier = Modifier
                        .size((sizeDp - 10).dp)
                        .clip(RoundedCornerShape(6.dp))
                )
            } else {
                Icon(
                    imageVector = Icons.Outlined.Extension,
                    contentDescription = null,
                    tint = if (enabled) MaterialTheme.colorScheme.onSurface else meruColors.muted.copy(alpha = 0.6f),
                    modifier = Modifier.size((sizeDp / 2).dp)
                )
            }
        }
    }
}
