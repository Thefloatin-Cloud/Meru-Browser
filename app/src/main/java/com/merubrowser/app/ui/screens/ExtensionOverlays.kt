package com.merubrowser.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.merubrowser.app.R
import com.merubrowser.app.model.ActiveExtensionPopup
import com.merubrowser.app.model.ExtensionPermissionFormatter
import com.merubrowser.app.model.ExtensionPromptRequest
import com.merubrowser.app.model.InstalledExtensionInfo
import com.merubrowser.app.ui.theme.LocalMeruColors
import org.mozilla.geckoview.GeckoView

@Composable
fun ExtensionsActionSheetContent(
    installedExtensions: List<InstalledExtensionInfo>,
    activeHost: String,
    isPrivateTab: Boolean,
    onTriggerAction: (String) -> Unit,
    onOpenOptions: (String) -> Unit,
    onManageExtensions: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val activeList = remember(installedExtensions, isPrivateTab) {
        installedExtensions
            .filter { it.enabled && (!isPrivateTab || it.allowedInPrivateBrowsing) }
            .sortedWith(
                compareByDescending<InstalledExtensionInfo> { it.hasAction }
                    .thenBy { it.name.lowercase() }
            )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("extensions_action_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.extensions_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = when {
                        isPrivateTab -> "Private-allowed extensions · ${activeHost.ifBlank { "Private Tab" }}"
                        activeHost.isNotBlank() -> activeHost
                        else -> "Manage & run installed add-ons"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            OutlinedButton(
                onClick = onManageExtensions,
                border = BorderStroke(1.dp, meruColors.stroke),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("extensions_sheet_manage_button")
            ) {
                Text("Manage")
            }
        }

        Spacer(Modifier.height(14.dp))

        if (activeList.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = meruColors.bgElevated,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Extension,
                            contentDescription = null,
                            tint = meruColors.muted,
                            modifier = Modifier.size(22.dp)
                        )
                        Text(
                            text = if (isPrivateTab && installedExtensions.any { it.enabled }) {
                                "No extensions enabled for Private Browsing"
                            } else {
                                "No active extensions"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Text(
                        text = if (isPrivateTab && installedExtensions.any { it.enabled }) {
                            "Enable \"Allow in Private Browsing\" inside Manage Extensions for any add-on you want to use here."
                        } else {
                            "Install uBlock Origin, Dark Reader, or any Firefox Android add-on from the Extensions Manager."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.muted
                    )
                    Button(
                        onClick = onManageExtensions,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.accent,
                            contentColor = meruColors.onAccent
                        ),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("extensions_sheet_install_cta")
                    ) {
                        Text("Open Extensions Manager")
                    }
                }
            }
        } else {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
            ) {
                activeList.forEach { ext ->
                    ExtensionActionRow(
                        extension = ext,
                        onTriggerAction = { onTriggerAction(ext.id) },
                        onOpenOptions = { onOpenOptions(ext.id) }
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun ExtensionActionRow(
    extension: InstalledExtensionInfo,
    onTriggerAction: () -> Unit,
    onOpenOptions: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val clickable = extension.hasAction || extension.hasOptionsPage
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = clickable) {
                if (extension.hasAction) onTriggerAction() else onOpenOptions()
            }
            .testTag("extension_action_row_${extension.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            ExtensionIconBox(
                bitmap = extension.actionIconBitmap ?: extension.iconBitmap,
                enabled = extension.actionEnabled,
                sizeDp = 38
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = extension.name.ifBlank { extension.id.ifBlank { "Extension" } },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val subtitle = when {
                    extension.actionTitle.isNotBlank() && !extension.actionTitle.equals(extension.name, ignoreCase = true) ->
                        extension.actionTitle
                    extension.hasAction -> "Tap to open extension controls"
                    extension.hasOptionsPage -> "Tap to open extension settings"
                    else -> "Running in background"
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (extension.actionBadgeText.isNotBlank()) {
                val badgeBg = extension.actionBadgeBgColor?.let { Color(it) } ?: meruColors.accent
                val badgeFg = extension.actionBadgeTextColor?.let { Color(it) } ?: meruColors.onAccent
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = extension.actionBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            if (extension.hasOptionsPage) {
                IconButton(
                    onClick = onOpenOptions,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("extension_action_options_${extension.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Extension settings",
                        tint = meruColors.muted,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExtensionPopupSheet(
    popup: ActiveExtensionPopup,
    hasOptionsPage: Boolean,
    onOpenOptions: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = meruColors.bgPanel,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = null
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("extension_popup_sheet")
        ) {
            val popupHeight = (maxHeight * 0.72f).coerceIn(360.dp, 580.dp)
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    ExtensionIconBox(bitmap = popup.iconBitmap, enabled = true, sizeDp = 30)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = popup.extensionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (hasOptionsPage) {
                        IconButton(
                            onClick = onOpenOptions,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("extension_popup_options_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = "Extension settings",
                                tint = meruColors.muted
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("extension_popup_close_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                HorizontalDivider(color = meruColors.stroke)

                // Live Extension Popup GeckoView
                var hostedView by remember(popup.session) { mutableStateOf<GeckoView?>(null) }
                DisposableEffect(popup.session) {
                    onDispose {
                        hostedView?.let { gv ->
                            runCatching {
                                if (gv.session === popup.session) {
                                    gv.releaseSession()
                                }
                            }
                        }
                        hostedView = null
                    }
                }

                val popupClearColor = if (meruColors.isDark) {
                    android.graphics.Color.parseColor("#0B0C0F")
                } else {
                    android.graphics.Color.WHITE
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(popupHeight)
                        .background(meruColors.bgDeep)
                ) {
                    AndroidView(
                        factory = { ctx ->
                            GeckoView(ctx).apply {
                                runCatching { setViewBackend(GeckoView.BACKEND_TEXTURE_VIEW) }
                                setBackgroundColor(popupClearColor)
                                if (popup.session.isOpen) {
                                    setSession(popup.session)
                                    runCatching { popup.session.compositorController.setClearColor(popupClearColor) }
                                }
                                hostedView = this
                            }
                        },
                        update = { view ->
                            view.setBackgroundColor(popupClearColor)
                            if (popup.session.isOpen) {
                                if (view.session !== popup.session) {
                                    runCatching { view.releaseSession() }
                                    view.setSession(popup.session)
                                }
                                runCatching { popup.session.compositorController.setClearColor(popupClearColor) }
                            }
                            hostedView = view
                        },
                        onRelease = { view ->
                            runCatching { view.releaseSession() }
                            if (hostedView === view) {
                                hostedView = null
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}

@Composable
fun ExtensionPromptHost(
    prompt: ExtensionPromptRequest
) {
    val meruColors = LocalMeruColors.current
    when (prompt) {
        is ExtensionPromptRequest.InstallPrompt -> {
            var allowPrivate by remember(prompt.extensionId) { mutableStateOf(false) }
            val permissionsList = remember(prompt.permissions, prompt.origins) {
                ExtensionPermissionFormatter.formatPermissions(prompt.permissions, prompt.origins)
            }

            AlertDialog(
                onDismissRequest = prompt.onDeny,
                containerColor = meruColors.bgElevated,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExtensionIconBox(bitmap = prompt.iconBitmap, enabled = true, sizeDp = 40)
                        Column {
                            Text(
                                text = "Add ${prompt.extensionName}?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            val meta = buildString {
                                if (prompt.version.isNotBlank()) append("v${prompt.version}")
                                if (prompt.creatorName.isNotBlank()) {
                                    if (isNotEmpty()) append(" · ")
                                    append(prompt.creatorName)
                                }
                            }
                            if (meta.isNotBlank()) {
                                Text(
                                    text = meta,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .heightIn(max = 320.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = if (permissionsList.isEmpty()) {
                                "This extension does not require special permissions."
                            } else {
                                "This extension requests permission to:"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        permissionsList.forEach { perm ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(meruColors.accent)
                                )
                                Text(
                                    text = perm,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = meruColors.muted
                                )
                            }
                        }

                        if (prompt.supportsPrivateBrowsing) {
                            HorizontalDivider(color = meruColors.stroke)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { allowPrivate = !allowPrivate }
                                    .padding(vertical = 2.dp)
                                    .testTag("extension_prompt_private_checkbox")
                            ) {
                                Checkbox(
                                    checked = allowPrivate,
                                    onCheckedChange = { allowPrivate = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = meruColors.accent,
                                        checkmarkColor = meruColors.onAccent
                                    )
                                )
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = "Allow in Private Browsing",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = { prompt.onConfirm(allowPrivate) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.accent,
                            contentColor = meruColors.onAccent
                        ),
                        modifier = Modifier.testTag("extension_prompt_install_confirm")
                    ) {
                        Text("Add")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = prompt.onDeny,
                        modifier = Modifier.testTag("extension_prompt_install_cancel")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        is ExtensionPromptRequest.UpdatePrompt -> {
            val permissionsList = remember(prompt.newPermissions, prompt.newOrigins) {
                ExtensionPermissionFormatter.formatPermissions(prompt.newPermissions, prompt.newOrigins)
            }
            AlertDialog(
                onDismissRequest = prompt.onDeny,
                containerColor = meruColors.bgElevated,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExtensionIconBox(bitmap = prompt.iconBitmap, enabled = true, sizeDp = 40)
                        Column {
                            Text(
                                text = "Update ${prompt.extensionName}?",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (prompt.newVersion.isNotBlank()) {
                                Text(
                                    text = if (prompt.currentVersion.isNotBlank()) {
                                        "v${prompt.currentVersion} → v${prompt.newVersion}"
                                    } else {
                                        "v${prompt.newVersion}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "This update requests additional permissions:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        permissionsList.forEach { perm ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(meruColors.accent)
                                )
                                Text(
                                    text = perm,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = prompt.onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.accent,
                            contentColor = meruColors.onAccent
                        ),
                        modifier = Modifier.testTag("extension_prompt_update_confirm")
                    ) {
                        Text("Update")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = prompt.onDeny,
                        modifier = Modifier.testTag("extension_prompt_update_cancel")
                    ) {
                        Text("Cancel")
                    }
                }
            )
        }

        is ExtensionPromptRequest.OptionalPermissionPrompt -> {
            val permissionsList = remember(prompt.permissions, prompt.origins) {
                ExtensionPermissionFormatter.formatPermissions(prompt.permissions, prompt.origins)
            }
            AlertDialog(
                onDismissRequest = prompt.onDeny,
                containerColor = meruColors.bgElevated,
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ExtensionIconBox(bitmap = prompt.iconBitmap, enabled = true, sizeDp = 40)
                        Text(
                            text = "Allow additional permissions?",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                },
                text = {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .heightIn(max = 280.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text(
                            text = "${prompt.extensionName} requests additional access:",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        permissionsList.forEach { perm ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 6.dp)
                                        .size(5.dp)
                                        .clip(CircleShape)
                                        .background(meruColors.accent)
                                )
                                Text(
                                    text = perm,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = prompt.onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = meruColors.accent,
                            contentColor = meruColors.onAccent
                        ),
                        modifier = Modifier.testTag("extension_prompt_optional_confirm")
                    ) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = prompt.onDeny,
                        modifier = Modifier.testTag("extension_prompt_optional_cancel")
                    ) {
                        Text("Deny")
                    }
                }
            )
        }
    }
}
