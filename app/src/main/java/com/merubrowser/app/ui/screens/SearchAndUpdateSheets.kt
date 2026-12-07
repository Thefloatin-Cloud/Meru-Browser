package com.merubrowser.app.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.NorthWest
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merubrowser.app.R
import com.merubrowser.app.model.AppUpdateState
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.model.SearchSuggestion
import com.merubrowser.app.model.SuggestionKind
import com.merubrowser.app.ui.theme.JetBrainsMonoFontFamily
import com.merubrowser.app.ui.theme.LocalMeruColors

@Composable
fun SearchSuggestionsOverlay(
    query: String,
    suggestions: List<SearchSuggestion>,
    isPrivate: Boolean,
    reverseStack: Boolean,
    onSelectSuggestion: (SearchSuggestion) -> Unit,
    onFillSuggestionText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .testTag("search_suggestions_overlay")
    ) {
        if (suggestions.isEmpty()) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 32.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = meruColors.muted.copy(alpha = 0.55f),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = if (isPrivate) {
                        "Private search — live suggestions are disabled"
                    } else if (query.isBlank()) {
                        "Search the web, bookmarks, or history"
                    } else {
                        "Press Go to search \"$query\""
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
            }
        } else {
            LazyColumn(
                reverseLayout = reverseStack,
                contentPadding = PaddingValues(vertical = 8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(
                    items = suggestions,
                    key = { it.id },
                    contentType = { "search_suggestion" }
                ) { item ->
                    SearchSuggestionRow(
                        suggestion = item,
                        onSelect = { onSelectSuggestion(item) },
                        onFill = { onFillSuggestionText(item.title) }
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchSuggestionRow(
    suggestion: SearchSuggestion,
    onSelect: () -> Unit,
    onFill: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val (icon, tint) = when (suggestion.kind) {
        SuggestionKind.DIRECT_URL -> Icons.Rounded.Public to meruColors.accent
        SuggestionKind.WEB_QUERY -> Icons.Outlined.Search to meruColors.muted
        SuggestionKind.PINNED_SITE -> Icons.Outlined.PushPin to meruColors.accent
        SuggestionKind.BOOKMARK -> Icons.Outlined.BookmarkBorder to meruColors.accent
        SuggestionKind.HISTORY -> Icons.Outlined.History to meruColors.muted
    }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onSelect)
            .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
            .testTag("suggestion_row_${suggestion.id}")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(meruColors.bgElevated)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(17.dp)
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = suggestion.title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (suggestion.subtitle.isNotBlank()) {
                Text(
                    text = suggestion.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (suggestion.kind == SuggestionKind.WEB_QUERY) {
            IconButton(
                onClick = onFill,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.NorthWest,
                    contentDescription = "Insert suggestion",
                    tint = meruColors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
fun AppUpdateSheetContent(
    state: AppUpdateState,
    onSaveRepoAndCheck: (String) -> Unit,
    onCheckAgain: () -> Unit,
    onDownloadApk: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    var repoInput by remember(state.repoSlug) { mutableStateOf(state.repoSlug) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 10.dp)
            .testTag("app_update_sheet")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(meruColors.accent.copy(alpha = 0.14f))
            ) {
                Image(
                    painter = painterResource(
                        id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Meru App Updates", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Installed v${state.currentVersion}",
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = meruColors.muted
                )
            }
            if (state.isChecking) {
                CircularProgressIndicator(
                    color = meruColors.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            } else {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (state.updateAvailable) meruColors.accent.copy(alpha = 0.18f) else meruColors.bgElevated,
                    border = BorderStroke(
                        1.dp,
                        if (state.updateAvailable) meruColors.accent else meruColors.stroke
                    )
                ) {
                    Text(
                        text = when {
                            state.updateAvailable -> "Update Available"
                            state.latestVersion != null -> "Up to Date"
                            else -> "GitHub Releases"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (state.updateAvailable) meruColors.accent else meruColors.muted,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        // Editable GitHub repository field
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = repoInput,
                onValueChange = { repoInput = it },
                singleLine = true,
                label = { Text("GitHub Repo (owner/repo)") },
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                modifier = Modifier
                    .weight(1f)
                    .testTag("update_repo_input")
            )
            OutlinedButton(
                onClick = { onSaveRepoAndCheck(repoInput) },
                enabled = !state.isChecking && repoInput.isNotBlank(),
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.testTag("update_check_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Check")
            }
        }

        // Status / Release Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = meruColors.bgElevated,
            border = BorderStroke(
                1.dp,
                if (state.updateAvailable) meruColors.accent.copy(alpha = 0.5f) else meruColors.stroke
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                when {
                    state.isChecking -> {
                        Text(
                            text = "Checking GitHub Releases for ${state.repoSlug}…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted
                        )
                    }
                    state.errorMessage != null -> {
                        Text(
                            text = state.errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted
                        )
                    }
                    state.latestVersion != null -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = state.releaseTitle ?: state.latestVersion,
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = state.latestVersion,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 12.sp,
                                color = meruColors.accent,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        val notes = state.releaseNotes?.take(420)
                        if (!notes.isNullOrBlank()) {
                            Text(
                                text = notes,
                                style = MaterialTheme.typography.bodyMedium,
                                color = meruColors.muted
                            )
                        } else {
                            Text(
                                text = if (state.updateAvailable) {
                                    "A newer release is available for download."
                                } else {
                                    "You are running the latest published version."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = meruColors.muted
                            )
                        }
                    }
                    else -> {
                        Text(
                            text = "Tap Check to query the latest APK release from GitHub.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted
                        )
                    }
                }
            }
        }

        // Action Buttons
        if (state.apkDownloadUrl != null) {
            Button(
                onClick = onDownloadApk,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("download_update_apk_button")
            ) {
                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (state.updateAvailable) {
                        "Download Update APK (${state.latestVersion ?: "Latest"})"
                    } else {
                        "Re-download APK (${state.latestVersion ?: "Latest"})"
                    }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = onCheckAgain,
                enabled = !state.isChecking,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.SystemUpdate, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Check Again")
            }

            val releaseUrl = state.releasePageUrl ?: "https://github.com/${state.repoSlug}/releases"
            OutlinedButton(
                onClick = {
                    runCatching {
                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseUrl)))
                    }
                },
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier
                    .weight(1f)
                    .testTag("open_github_releases_button")
            ) {
                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("GitHub")
            }
        }

        Spacer(Modifier.height(6.dp))
    }
}

@Composable
fun PinnedSiteEditorDialog(
    existing: PinnedSite?,
    onSave: (title: String, url: String) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var url by rememberSaveable(existing?.id) { mutableStateOf(existing?.url.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(
                text = if (existing == null) "Add Pinned Site" else "Edit Pinned Site",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    singleLine = true,
                    label = { Text("Short label") },
                    placeholder = { Text("e.g. Wikipedia") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_title_input")
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    singleLine = true,
                    label = { Text("Website URL") },
                    placeholder = { Text("https://example.org") },
                    textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("pin_dialog_url_input")
                )
                if (onDelete != null) {
                    HorizontalDivider(color = meruColors.stroke, modifier = Modifier.padding(top = 4.dp))
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("pin_dialog_unpin_button")
                    ) {
                        Text("Unpin from Home", color = meruColors.danger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, url) },
                enabled = url.isNotBlank(),
                modifier = Modifier.testTag("pin_dialog_save_button")
            ) {
                Text(if (existing == null) "Pin" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
