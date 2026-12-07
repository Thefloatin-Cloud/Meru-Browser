package com.merubrowser.app.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Password
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.R
import com.merubrowser.app.model.PasswordManagerSettings
import com.merubrowser.app.model.SavedLogin
import com.merubrowser.app.passwords.BiometricAuthHelper
import com.merubrowser.app.passwords.MeruPasswordVault
import com.merubrowser.app.passwords.PasswordGenerator
import com.merubrowser.app.passwords.PasswordGeneratorOptions
import com.merubrowser.app.passwords.PasswordStrengthTier
import com.merubrowser.app.ui.theme.JetBrainsMonoFontFamily
import com.merubrowser.app.ui.theme.LocalMeruColors

@Composable
fun PasswordsScreen(
    logins: List<SavedLogin>,
    settings: PasswordManagerSettings,
    onSetOfferToSave: (Boolean) -> Unit,
    onSetAutoFill: (Boolean) -> Unit,
    onSetAuthenticateBeforeAutofill: (Boolean) -> Unit,
    onSaveLogin: (id: String?, origin: String, title: String, username: String, password: String) -> Boolean,
    onDeleteLogin: (String) -> Unit,
    onExportCsvToUri: (Uri) -> Unit,
    onImportCsvFromUri: (Uri) -> Unit,
    onStatusMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var revealedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var editingLogin by remember { mutableStateOf<SavedLogin?>(null) }
    var deletingLogin by remember { mutableStateOf<SavedLogin?>(null) }
    var showGeneratorDialog by rememberSaveable { mutableStateOf(false) }
    var showExportWarningDialog by rememberSaveable { mutableStateOf(false) }
    var noLockDialogReason by rememberSaveable { mutableStateOf<String?>(null) }

    val filteredLogins = remember(logins, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) logins
        else logins.filter { item ->
            item.title.lowercase().contains(q) ||
                item.origin.lowercase().contains(q) ||
                item.username.lowercase().contains(q)
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            onExportCsvToUri(uri)
        }
    }

    val importCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportCsvFromUri(uri)
        }
    }

    fun requireAuth(
        title: String,
        subtitle: String,
        unavailableReason: String,
        onAuthenticated: () -> Unit
    ) {
        BiometricAuthHelper.authenticate(
            context = context,
            title = title,
            subtitle = subtitle,
            onSuccess = onAuthenticated,
            onError = { msg -> onStatusMessage(msg) },
            onUnavailable = { noLockDialogReason = unavailableReason }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
        SimpleTopBar(
            title = stringResource(R.string.passwords_title),
            onBack = onBack,
            trailingAction = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showGeneratorDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("passwords_topbar_generator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Password,
                            contentDescription = stringResource(R.string.cd_password_generator),
                            tint = meruColors.accent
                        )
                    }
                    IconButton(
                        onClick = { showAddDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("passwords_topbar_add_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = stringResource(R.string.cd_add_login),
                            tint = meruColors.accent
                        )
                    }
                }
            }
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .navigationBarsPadding()
            ) {
                // Instant search input
                item(key = "search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search by site or username") },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = null,
                                tint = meruColors.muted
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Clear search",
                                        tint = meruColors.muted
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("passwords_search_input")
                    )
                }

                // Quick tools & CSV Import/Export bar
                item(key = "quick_actions") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PasswordActionChip(
                            icon = Icons.Outlined.Add,
                            label = "Add Login",
                            tag = "passwords_add_chip",
                            onClick = { showAddDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                        PasswordActionChip(
                            icon = Icons.Outlined.Password,
                            label = "Generator",
                            tag = "passwords_generator_chip",
                            onClick = { showGeneratorDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                item(key = "csv_actions") {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        PasswordActionChip(
                            icon = Icons.Outlined.FileUpload,
                            label = "Import CSV",
                            tag = "passwords_import_csv_button",
                            onClick = {
                                importCsvLauncher.launch(
                                    arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*")
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        PasswordActionChip(
                            icon = Icons.Outlined.FileDownload,
                            label = "Export CSV",
                            tag = "passwords_export_csv_button",
                            enabled = logins.isNotEmpty(),
                            onClick = { showExportWarningDialog = true },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Autofill & Biometric Protection Toggles
                item(key = "autofill_settings") {
                    SettingsSectionCard(title = "Autofill & Vault Security") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SettingSwitchRow(
                                title = "Offer to Save Passwords",
                                subtitle = "Prompt to store or update logins when signing in (always off in Private Mode)",
                                checked = settings.offerToSavePasswords,
                                onCheckedChange = onSetOfferToSave,
                                tag = "passwords_offer_save_switch"
                            )
                            HorizontalDivider(color = meruColors.stroke)
                            SettingSwitchRow(
                                title = "Auto-fill Logins",
                                subtitle = "Show saved accounts when focusing login forms on matching websites",
                                checked = settings.autoFillLogins,
                                onCheckedChange = onSetAutoFill,
                                tag = "passwords_autofill_switch"
                            )
                            HorizontalDivider(color = meruColors.stroke)
                            SettingSwitchRow(
                                title = "Authenticate Before Autofill",
                                subtitle = "Require fingerprint, face, or device PIN before filling saved passwords",
                                checked = settings.authenticateBeforeAutofill,
                                enabled = settings.autoFillLogins,
                                onCheckedChange = onSetAuthenticateBeforeAutofill,
                                tag = "passwords_auth_before_autofill_switch"
                            )
                            HorizontalDivider(color = meruColors.stroke)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = meruColors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Encrypted locally with Android Keystore AES-256-GCM. Biometric or PIN verification is required to view, copy, edit, or export passwords.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                }

                // Saved logins section header
                item(key = "logins_header") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 2.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "Saved Logins (${logins.size})"
                            } else {
                                "Matching Logins (${filteredLogins.size})"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = meruColors.muted
                        )
                        if (revealedIds.isNotEmpty()) {
                            TextButton(onClick = { revealedIds = emptySet() }) {
                                Text("Hide all", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }

                if (filteredLogins.isEmpty()) {
                    item(key = "empty_state") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = meruColors.bgPanel,
                            border = BorderStroke(1.dp, meruColors.stroke),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 24.dp, vertical = 32.dp)
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .size(52.dp)
                                        .clip(CircleShape)
                                        .background(meruColors.accent.copy(alpha = 0.12f))
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Key,
                                        contentDescription = null,
                                        tint = meruColors.accent,
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                                Text(
                                    text = if (searchQuery.isBlank()) "No saved logins yet" else "No matching logins",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (searchQuery.isBlank()) {
                                        "Logins you save while browsing, add manually, or import from CSV are encrypted locally on this device."
                                    } else {
                                        "Try searching by another domain or username."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = meruColors.muted
                                )
                            }
                        }
                    }
                } else {
                    items(
                        items = filteredLogins,
                        key = { it.id },
                        contentType = { "saved_login" }
                    ) { item ->
                        val isRevealed = item.id in revealedIds
                        SavedLoginCard(
                            login = item,
                            isRevealed = isRevealed,
                            onCopyUsername = {
                                if (item.username.isBlank()) {
                                    onStatusMessage("This login has no username")
                                } else {
                                    BiometricAuthHelper.copyToClipboard(
                                        context = context,
                                        label = "Username",
                                        value = item.username,
                                        isSecret = false
                                    )
                                    onStatusMessage("Username copied")
                                }
                            },
                            onToggleReveal = {
                                if (isRevealed) {
                                    revealedIds = revealedIds - item.id
                                } else {
                                    requireAuth(
                                        title = "Reveal password",
                                        subtitle = "Verify your identity to view password for ${item.title.ifBlank { MeruPasswordVault.extractNormalizedHost(item.origin) }}",
                                        unavailableReason = "Set up a device screen lock (PIN, pattern, password, or biometrics) to reveal saved passwords."
                                    ) {
                                        revealedIds = revealedIds + item.id
                                    }
                                }
                            },
                            onCopyPassword = {
                                requireAuth(
                                    title = "Copy password",
                                    subtitle = "Verify your identity to copy password for ${item.title.ifBlank { MeruPasswordVault.extractNormalizedHost(item.origin) }}",
                                    unavailableReason = "Set up a device screen lock (PIN, pattern, password, or biometrics) to copy saved passwords."
                                ) {
                                    val copied = BiometricAuthHelper.copyToClipboard(
                                        context = context,
                                        label = "Password",
                                        value = item.password,
                                        isSecret = true
                                    )
                                    onStatusMessage(if (copied) "Password copied" else "Failed to copy password")
                                }
                            },
                            onEdit = {
                                requireAuth(
                                    title = "Edit saved login",
                                    subtitle = "Verify your identity to edit ${item.title.ifBlank { MeruPasswordVault.extractNormalizedHost(item.origin) }}",
                                    unavailableReason = "Set up a device screen lock (PIN, pattern, password, or biometrics) to edit saved logins."
                                ) {
                                    editingLogin = item
                                }
                            },
                            onDelete = { deletingLogin = item }
                        )
                    }
                }

                item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
            }
        }
    }

    if (showAddDialog) {
        AddOrEditLoginDialog(
            initial = null,
            onSave = { origin, title, username, password ->
                val ok = onSaveLogin(null, origin, title, username, password)
                if (ok) showAddDialog = false
                ok
            },
            onDismiss = { showAddDialog = false }
        )
    }

    val editTarget = editingLogin
    if (editTarget != null) {
        AddOrEditLoginDialog(
            initial = editTarget,
            onSave = { origin, title, username, password ->
                val ok = onSaveLogin(editTarget.id, origin, title, username, password)
                if (ok) {
                    revealedIds = revealedIds - editTarget.id
                    editingLogin = null
                }
                ok
            },
            onDismiss = { editingLogin = null }
        )
    }

    val deleteTarget = deletingLogin
    if (deleteTarget != null) {
        ConfirmDangerDialog(
            title = "Delete saved login?",
            message = "Remove the saved credentials for ${deleteTarget.title.ifBlank { MeruPasswordVault.extractNormalizedHost(deleteTarget.origin) }} (${deleteTarget.username.ifBlank { "no username" }})?",
            confirmText = "Delete",
            onConfirm = {
                val targetId = deleteTarget.id
                deletingLogin = null
                revealedIds = revealedIds - targetId
                onDeleteLogin(targetId)
            },
            onDismiss = { deletingLogin = null }
        )
    }

    if (showGeneratorDialog) {
        PasswordGeneratorDialog(
            onCopyPassword = { generated ->
                BiometricAuthHelper.copyToClipboard(
                    context = context,
                    label = "Generated password",
                    value = generated,
                    isSecret = true
                )
                onStatusMessage("Generated password copied")
            },
            onUsePassword = null,
            onDismiss = { showGeneratorDialog = false }
        )
    }

    if (showExportWarningDialog) {
        AlertDialog(
            onDismissRequest = { showExportWarningDialog = false },
            containerColor = meruColors.bgElevated,
            icon = {
                Icon(
                    imageVector = Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = meruColors.warning
                )
            },
            title = { Text("Export unencrypted CSV?") },
            text = {
                Text(
                    text = "Your ${logins.size} saved login${if (logins.size == 1) "" else "s"} will be exported in plain, unencrypted CSV format (name, url, username, password). Anyone with access to the exported file can read your passwords. Delete the file once you finish transferring it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showExportWarningDialog = false
                        requireAuth(
                            title = "Export passwords",
                            subtitle = "Verify your identity to export saved logins as CSV",
                            unavailableReason = "Set up a device screen lock (PIN, pattern, password, or biometrics) to export saved passwords."
                        ) {
                            exportCsvLauncher.launch("meru-passwords-export.csv")
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.danger,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("passwords_export_confirm_button")
                ) {
                    Text("Authenticate & Export", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showExportWarningDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    val lockReason = noLockDialogReason
    if (lockReason != null) {
        DeviceLockRequiredDialog(
            reason = lockReason,
            onOpenSecuritySettings = {
                noLockDialogReason = null
                BiometricAuthHelper.openDeviceSecuritySettings(context)
            },
            onDismiss = { noLockDialogReason = null }
        )
    }
}

@Composable
private fun PasswordActionChip(
    icon: ImageVector,
    label: String,
    tag: String,
    enabled: Boolean = true,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) meruColors.accent else meruColors.muted.copy(alpha = 0.5f),
                modifier = Modifier.size(17.dp)
            )
            Spacer(Modifier.width(7.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = if (enabled) MaterialTheme.colorScheme.onSurface else meruColors.muted.copy(alpha = 0.5f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SavedLoginCard(
    login: SavedLogin,
    isRevealed: Boolean,
    onCopyUsername: () -> Unit,
    onToggleReveal: () -> Unit,
    onCopyPassword: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val host = remember(login.origin) { MeruPasswordVault.extractNormalizedHost(login.origin) }
    val displayTitle = login.title.ifBlank { host.ifBlank { login.origin } }

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("saved_login_card_${login.id}")
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(11.dp))
                        .background(meruColors.accent.copy(alpha = 0.13f))
                ) {
                    Text(
                        text = displayTitle.trim().take(1).uppercase().ifBlank { "L" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = meruColors.accent
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = displayTitle.ifBlank { "Saved Login" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = host.ifBlank { login.origin }.ifBlank { "Local entry" },
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_edit_${login.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_login),
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_delete_${login.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteOutline,
                        contentDescription = stringResource(R.string.cd_delete_login),
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = meruColors.stroke)

            // Username row + one-tap copy
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Username",
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted
                    )
                    Text(
                        text = login.username.ifBlank { "—" },
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onCopyUsername,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_copy_user_${login.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_username),
                        tint = meruColors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Password row + biometric-gated reveal & copy
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Password",
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.muted
                    )
                    Text(
                        text = if (isRevealed) login.password else "••••••••••••",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onToggleReveal,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_reveal_${login.id}")
                ) {
                    Icon(
                        imageVector = if (isRevealed) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = stringResource(
                            if (isRevealed) R.string.cd_hide_password else R.string.cd_reveal_password
                        ),
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onCopyPassword,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("login_copy_pass_${login.id}")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_password),
                        tint = meruColors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AddOrEditLoginDialog(
    initial: SavedLogin?,
    onSave: (origin: String, title: String, username: String, password: String) -> Boolean,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var siteInput by rememberSaveable(initial?.id) { mutableStateOf(initial?.origin.orEmpty()) }
    var titleInput by rememberSaveable(initial?.id) { mutableStateOf(initial?.title.orEmpty()) }
    var usernameInput by rememberSaveable(initial?.id) { mutableStateOf(initial?.username.orEmpty()) }
    var passwordInput by rememberSaveable(initial?.id) { mutableStateOf(initial?.password.orEmpty()) }
    var showPassword by rememberSaveable(initial?.id) { mutableStateOf(false) }
    var errorMessage by rememberSaveable { mutableStateOf<String?>(null) }
    var showInlineGenerator by rememberSaveable { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(text = if (initial == null) "Add Saved Login" else "Edit Saved Login")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = siteInput,
                    onValueChange = {
                        siteInput = it
                        errorMessage = null
                    },
                    label = { Text("Website (e.g. github.com)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_dialog_site_input")
                )
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Site label (optional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_dialog_title_input")
                )
                OutlinedTextField(
                    value = usernameInput,
                    onValueChange = { usernameInput = it },
                    label = { Text("Username or email") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_dialog_username_input")
                )
                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMessage = null
                    },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (showPassword) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) {
                                    Icons.Outlined.VisibilityOff
                                } else {
                                    Icons.Outlined.Visibility
                                },
                                contentDescription = if (showPassword) "Hide password" else "Show password"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("login_dialog_password_input")
                )

                OutlinedButton(
                    onClick = { showInlineGenerator = true },
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("login_dialog_generate_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Password,
                        contentDescription = null,
                        tint = meruColors.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Generate Strong Password", color = meruColors.accent)
                }

                if (errorMessage != null) {
                    Text(
                        text = errorMessage.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = meruColors.danger
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val norm = MeruPasswordVault.normalizeOrigin(siteInput)
                    when {
                        norm.isBlank() -> errorMessage = "Enter a valid website address (e.g. https://example.com)"
                        passwordInput.isEmpty() -> errorMessage = "Password cannot be empty"
                        else -> {
                            val ok = onSave(norm, titleInput.trim(), usernameInput.trim(), passwordInput)
                            if (!ok) errorMessage = "Unable to save credentials"
                        }
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("login_dialog_save_button")
            ) {
                Text(if (initial == null) "Save Login" else "Save Changes")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )

    if (showInlineGenerator) {
        PasswordGeneratorDialog(
            onCopyPassword = null,
            onUsePassword = { generated ->
                passwordInput = generated
                showPassword = true
                errorMessage = null
                showInlineGenerator = false
            },
            onDismiss = { showInlineGenerator = false }
        )
    }
}

@Composable
private fun PasswordGeneratorDialog(
    onCopyPassword: ((String) -> Unit)?,
    onUsePassword: ((String) -> Unit)?,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var options by remember { mutableStateOf(PasswordGeneratorOptions()) }
    var generated by remember { mutableStateOf(PasswordGenerator.generate(options)) }
    val strength = remember(generated) { PasswordGenerator.evaluateStrength(generated) }

    fun regenerate(next: PasswordGeneratorOptions) {
        val safeNext = if (
            !next.includeUppercase &&
            !next.includeLowercase &&
            !next.includeNumbers &&
            !next.includeSymbols
        ) {
            next.copy(includeLowercase = true)
        } else {
            next
        }
        options = safeNext
        generated = PasswordGenerator.generate(safeNext)
    }

    val strengthColor = when (strength.tier) {
        PasswordStrengthTier.WEAK -> meruColors.danger
        PasswordStrengthTier.FAIR -> meruColors.warning
        PasswordStrengthTier.STRONG -> meruColors.accent
        PasswordStrengthTier.VERY_STRONG -> meruColors.accent
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Password,
                    contentDescription = null,
                    tint = meruColors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Text("Strong Password Generator")
            }
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = meruColors.bgPanel,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = generated,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Medium
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("generated_password_preview")
                        )
                        IconButton(
                            onClick = { generated = PasswordGenerator.generate(options) },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("generator_regenerate_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Regenerate password",
                                tint = meruColors.accent
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Strength: ${strength.tier.label}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = strengthColor
                        )
                        Text(
                            text = "${strength.entropyBits} bits",
                            style = MaterialTheme.typography.labelSmall,
                            color = meruColors.muted
                        )
                    }
                    LinearProgressIndicator(
                        progress = { strength.progress },
                        color = strengthColor,
                        trackColor = meruColors.stroke,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(999.dp))
                    )
                }

                Column {
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Length",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            text = "${options.length} characters",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = meruColors.accent
                        )
                    }
                    Slider(
                        value = options.length.toFloat(),
                        onValueChange = { value ->
                            regenerate(options.copy(length = value.toInt().coerceIn(8, 64)))
                        },
                        valueRange = 8f..64f,
                        colors = SliderDefaults.colors(
                            thumbColor = meruColors.accent,
                            activeTrackColor = meruColors.accent,
                            inactiveTrackColor = meruColors.stroke
                        ),
                        modifier = Modifier.testTag("generator_length_slider")
                    )
                }

                SettingSwitchRow(
                    title = "Uppercase (A–Z)",
                    subtitle = "Include capital letters",
                    checked = options.includeUppercase,
                    onCheckedChange = { regenerate(options.copy(includeUppercase = it)) },
                    tag = "generator_uppercase_switch"
                )
                SettingSwitchRow(
                    title = "Lowercase (a–z)",
                    subtitle = "Include lowercase letters",
                    checked = options.includeLowercase,
                    onCheckedChange = { regenerate(options.copy(includeLowercase = it)) },
                    tag = "generator_lowercase_switch"
                )
                SettingSwitchRow(
                    title = "Numbers (0–9)",
                    subtitle = "Include numeric digits",
                    checked = options.includeNumbers,
                    onCheckedChange = { regenerate(options.copy(includeNumbers = it)) },
                    tag = "generator_numbers_switch"
                )
                SettingSwitchRow(
                    title = "Symbols (!@#\$%)",
                    subtitle = "Include punctuation and special symbols",
                    checked = options.includeSymbols,
                    onCheckedChange = { regenerate(options.copy(includeSymbols = it)) },
                    tag = "generator_symbols_switch"
                )
                SettingSwitchRow(
                    title = "Exclude Ambiguous",
                    subtitle = "Avoid 0, O, 1, l, I characters",
                    checked = options.excludeAmbiguous,
                    onCheckedChange = { regenerate(options.copy(excludeAmbiguous = it)) },
                    tag = "generator_ambiguous_switch"
                )
            }
        },
        confirmButton = {
            if (onUsePassword != null) {
                Button(
                    onClick = { onUsePassword(generated) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    modifier = Modifier.testTag("generator_use_password_button")
                ) {
                    Text("Use Password", fontWeight = FontWeight.SemiBold)
                }
            } else if (onCopyPassword != null) {
                Button(
                    onClick = {
                        onCopyPassword(generated)
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    ),
                    modifier = Modifier.testTag("generator_copy_password_button")
                ) {
                    Text("Copy Password", fontWeight = FontWeight.SemiBold)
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
