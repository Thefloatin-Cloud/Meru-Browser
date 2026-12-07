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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserPreferences
import com.merubrowser.app.model.RemoteSyncProvider
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.meruSwitchColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun EncryptedSyncScreen(
    preferences: BrowserPreferences,
    syncInProgress: Boolean,
    onExportToUri: (Uri, String) -> Unit,
    onImportFromUri: (Uri, String, Boolean) -> Unit,
    onPushRemote: (
        provider: RemoteSyncProvider,
        passphrase: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
        githubToken: String,
        gistId: String
    ) -> Unit,
    onPullRemote: (
        provider: RemoteSyncProvider,
        passphrase: String,
        webDavUrl: String,
        webDavUser: String,
        webDavPass: String,
        githubToken: String,
        gistId: String,
        replaceExisting: Boolean
    ) -> Unit,
    onMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val meruColors = LocalMeruColors.current

    var passphrase by remember { mutableStateOf("") }
    var replaceExisting by remember { mutableStateOf(false) }

    var provider by remember(preferences.syncConfig.provider) {
        mutableStateOf(preferences.syncConfig.provider)
    }
    var webDavUrl by remember(preferences.syncConfig.webDavUrl) {
        mutableStateOf(preferences.syncConfig.webDavUrl)
    }
    var webDavUser by remember(preferences.syncConfig.webDavUsername) {
        mutableStateOf(preferences.syncConfig.webDavUsername)
    }
    var webDavPass by remember { mutableStateOf("") }
    var githubToken by remember { mutableStateOf("") }
    var gistId by remember(preferences.syncConfig.gistId) {
        mutableStateOf(preferences.syncConfig.gistId)
    }

    val createDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            onExportToUri(uri, passphrase)
        }
    }

    val openDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onImportFromUri(uri, passphrase, replaceExisting)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
        SimpleTopBar(
            title = stringResource(R.string.sync_title),
            onBack = onBack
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
                // Zero-Knowledge Passphrase Card
                SettingsSectionCard(title = "Zero-Knowledge Vault Key") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Outlined.Lock,
                                contentDescription = null,
                                tint = meruColors.accent,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Bookmarks, settings, site overrides, and open tabs are encrypted locally with PBKDF2-SHA256 + AES-256-GCM before leaving your device.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = meruColors.muted
                            )
                        }

                        OutlinedTextField(
                            value = passphrase,
                            onValueChange = { passphrase = it },
                            label = { Text("Vault passphrase (min 6 chars)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sync_passphrase_input")
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Replace existing bookmarks on import", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Off merges restored bookmarks with current ones",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.muted
                                )
                            }
                            Switch(
                                checked = replaceExisting,
                                onCheckedChange = { replaceExisting = it },
                                colors = meruSwitchColors()
                            )
                        }

                        if (preferences.syncConfig.lastSyncedAt > 0L) {
                            val dateStr = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
                                .format(Date(preferences.syncConfig.lastSyncedAt))
                            Text(
                                text = "Last vault sync: $dateStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = meruColors.accent
                            )
                        }
                    }
                }

                // Local Encrypted File Export / Import (Android SAF — zero storage permissions)
                SettingsSectionCard(title = "Encrypted File Vault (Offline / SAF)") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Export or restore an encrypted .meru.json snapshot using Android's system file picker (compatible with Syncthing, Nextcloud, or local storage).",
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (passphrase.length < 6) {
                                        onMessage("Enter a passphrase of at least 6 characters first")
                                    } else {
                                        createDocLauncher.launch("meru-sync-vault.meru.json")
                                    }
                                },
                                enabled = !syncInProgress,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_export_file_button")
                            ) {
                                Icon(Icons.Outlined.FileUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Export")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (passphrase.isEmpty()) {
                                        onMessage("Enter your vault passphrase first")
                                    } else {
                                        openDocLauncher.launch(arrayOf("application/json", "*/*"))
                                    }
                                },
                                enabled = !syncInProgress,
                                border = BorderStroke(1.dp, meruColors.stroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_import_file_button")
                            ) {
                                Icon(Icons.Outlined.FileDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Import")
                            }
                        }
                    }
                }

                // Open-Source Remote Sync (WebDAV or Private GitHub Gist)
                SettingsSectionCard(title = "Self-Hosted Remote Sync") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            RemoteSyncProvider.entries.forEach { option ->
                                val selected = provider == option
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
                                        .clickable { provider = option }
                                        .testTag("sync_provider_${option.name.lowercase()}")
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.padding(vertical = 10.dp)
                                    ) {
                                        Text(
                                            text = option.label,
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) meruColors.accent else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }
                        }

                        if (provider == RemoteSyncProvider.WEBDAV) {
                            OutlinedTextField(
                                value = webDavUrl,
                                onValueChange = { webDavUrl = it },
                                label = { Text("WebDAV file URL (e.g. https://cloud.example/meru.json)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = webDavUser,
                                onValueChange = { webDavUser = it },
                                label = { Text("Username (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = webDavPass,
                                onValueChange = { webDavPass = it },
                                label = { Text("Password / App token (not persisted)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else {
                            OutlinedTextField(
                                value = githubToken,
                                onValueChange = { githubToken = it },
                                label = { Text("GitHub Personal Access Token (gist scope)") },
                                singleLine = true,
                                visualTransformation = PasswordVisualTransformation(),
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = gistId,
                                onValueChange = { gistId = it },
                                label = { Text("Gist ID (leave blank on first push)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        if (syncInProgress) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 6.dp)
                            ) {
                                CircularProgressIndicator(
                                    color = meruColors.accent,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text("Syncing encrypted vault...", style = MaterialTheme.typography.bodyMedium)
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    if (passphrase.length < 6) {
                                        onMessage("Enter a passphrase of at least 6 characters")
                                    } else {
                                        onPushRemote(provider, passphrase, webDavUrl, webDavUser, webDavPass, githubToken, gistId)
                                    }
                                },
                                enabled = !syncInProgress,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_remote_push_button")
                            ) {
                                Icon(Icons.Outlined.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Push")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (passphrase.isEmpty()) {
                                        onMessage("Enter your vault passphrase")
                                    } else {
                                        onPullRemote(provider, passphrase, webDavUrl, webDavUser, webDavPass, githubToken, gistId, replaceExisting)
                                    }
                                },
                                enabled = !syncInProgress,
                                border = BorderStroke(1.dp, meruColors.stroke),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sync_remote_pull_button")
                            ) {
                                Icon(Icons.Outlined.CloudDownload, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Pull")
                            }
                        }
                    }
                }
            }
        }
    }
}
