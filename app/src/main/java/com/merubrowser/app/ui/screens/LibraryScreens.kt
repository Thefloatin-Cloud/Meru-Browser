package com.merubrowser.app.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.merubrowser.app.R
import com.merubrowser.app.model.BookmarkItem
import com.merubrowser.app.model.DownloadItem
import com.merubrowser.app.model.HistoryItem
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.util.UrlResolver
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun BookmarksScreen(
    bookmarks: List<BookmarkItem>,
    onOpenUrl: (String) -> Unit,
    onRemoveBookmark: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    var showConfirmClear by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(bookmarks, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) bookmarks
        else bookmarks.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }

    LibraryScaffold(
        title = stringResource(R.string.bookmarks_title),
        searchPlaceholder = "Search bookmarks",
        query = query,
        onQueryChange = { query = it },
        onBack = onBack,
        trailingAction = if (bookmarks.isNotEmpty()) {
            {
                TextButton(
                    onClick = { showConfirmClear = true },
                    modifier = Modifier.testTag("clear_all_bookmarks_button")
                ) {
                    Text("Clear all", color = LocalMeruColors.current.danger)
                }
            }
        } else null
    ) {
        if (filtered.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.Outlined.Bookmarks,
                title = if (query.isBlank()) "No bookmarks yet" else "No matching bookmarks",
                subtitle = if (query.isBlank()) "Tap the bookmark icon while browsing to save pages." else "Try a different search term."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "bookmark_item" }
                ) { item ->
                    val host = UrlResolver.hostFromUrl(item.url).ifBlank { item.url.ifBlank { "Direct link" } }
                    val displayTitle = item.title.trim().ifBlank { host }
                    LibraryItemCard(
                        title = displayTitle,
                        subtitle = host,
                        meta = formatShortDate(item.createdAt),
                        icon = Icons.Rounded.Public,
                        monogram = domainMonogram(host, displayTitle),
                        tag = "bookmark_item_${item.id}",
                        onClick = { onOpenUrl(item.url) },
                        onDelete = { onRemoveBookmark(item.id) }
                    )
                }
            }
        }
    }

    if (showConfirmClear) {
        ConfirmDangerDialog(
            title = "Delete all bookmarks?",
            message = "This permanently removes all saved bookmarks on this device.",
            confirmText = "Delete all",
            onConfirm = {
                showConfirmClear = false
                onClearAll()
            },
            onDismiss = { showConfirmClear = false }
        )
    }
}

@Composable
fun HistoryScreen(
    history: List<HistoryItem>,
    onOpenUrl: (String) -> Unit,
    onDeleteSelected: (Set<String>) -> Unit,
    onClearBrowsingData: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    var selectedIds by remember { mutableStateOf(setOf<String>()) }
    var showConfirmClear by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(history, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) history
        else history.filter { it.title.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }

    LibraryScaffold(
        title = stringResource(R.string.history_title),
        searchPlaceholder = "Search history",
        query = query,
        onQueryChange = { query = it },
        onBack = onBack,
        trailingAction = {
            if (selectedIds.isNotEmpty()) {
                TextButton(
                    onClick = {
                        onDeleteSelected(selectedIds)
                        selectedIds = emptySet()
                    },
                    modifier = Modifier.testTag("delete_selected_history_button")
                ) {
                    Text("Remove (${selectedIds.size})", color = LocalMeruColors.current.danger)
                }
            } else if (history.isNotEmpty()) {
                TextButton(
                    onClick = { showConfirmClear = true },
                    modifier = Modifier.testTag("clear_browsing_data_button")
                ) {
                    Text("Clear data", color = LocalMeruColors.current.danger)
                }
            }
        }
    ) {
        if (filtered.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.Outlined.History,
                title = if (query.isBlank()) "No history yet" else "No matching history",
                subtitle = if (query.isBlank()) "Visited pages from standard tabs appear here." else "Try a different search term."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "history_item" }
                ) { item ->
                    val isChecked = item.id in selectedIds
                    HistoryItemCard(
                        item = item,
                        checked = isChecked,
                        onCheckedChange = { checked ->
                            selectedIds = if (checked) selectedIds + item.id else selectedIds - item.id
                        },
                        onClick = { onOpenUrl(item.url) },
                        onDelete = {
                            onDeleteSelected(setOf(item.id))
                            selectedIds = selectedIds - item.id
                        }
                    )
                }
            }
        }
    }

    if (showConfirmClear) {
        ConfirmDangerDialog(
            title = "Delete browsing data?",
            message = "Clears visit history, cookies, and Gecko caches. Bookmarks and downloads are kept.",
            confirmText = "Delete",
            onConfirm = {
                showConfirmClear = false
                selectedIds = emptySet()
                onClearBrowsingData()
            },
            onDismiss = { showConfirmClear = false }
        )
    }
}

@Composable
fun DownloadsScreen(
    downloads: List<DownloadItem>,
    onOpenUrl: (String) -> Unit,
    onRemoveDownload: (String) -> Unit,
    onClearAll: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    var query by rememberSaveable { mutableStateOf("") }
    var showConfirmClear by rememberSaveable { mutableStateOf(false) }

    val filtered = remember(downloads, query) {
        val q = query.trim().lowercase()
        if (q.isEmpty()) downloads
        else downloads.filter { it.fileName.lowercase().contains(q) || it.url.lowercase().contains(q) }
    }

    LibraryScaffold(
        title = stringResource(R.string.downloads_title),
        searchPlaceholder = "Search downloads",
        query = query,
        onQueryChange = { query = it },
        onBack = onBack,
        trailingAction = if (downloads.isNotEmpty()) {
            {
                TextButton(
                    onClick = { showConfirmClear = true },
                    modifier = Modifier.testTag("clear_all_downloads_button")
                ) {
                    Text("Clear", color = LocalMeruColors.current.danger)
                }
            }
        } else null
    ) {
        if (filtered.isEmpty()) {
            EmptyLibraryState(
                icon = Icons.Outlined.Download,
                title = if (query.isBlank()) "No downloads yet" else "No matching downloads",
                subtitle = if (query.isBlank()) "Files downloaded via Meru appear here." else "Try a different search term."
            )
        } else {
            LazyColumn(
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .navigationBarsPadding()
            ) {
                items(
                    items = filtered,
                    key = { it.id },
                    contentType = { "download_item" }
                ) { item ->
                    val host = UrlResolver.hostFromUrl(item.url).ifBlank { item.url.ifBlank { "Direct link" } }
                    val displayName = item.fileName.trim().ifBlank { "Downloaded file" }
                    val statusLabel = item.status.trim().ifBlank { "Saved" }
                    LibraryItemCard(
                        title = displayName,
                        subtitle = host,
                        meta = "$statusLabel · ${formatShortDate(item.createdAt)}",
                        icon = Icons.Outlined.Download,
                        tag = "download_item_${item.id}",
                        onClick = { onOpenUrl(item.url) },
                        onDelete = { onRemoveDownload(item.id) }
                    )
                }
            }
        }
    }

    if (showConfirmClear) {
        ConfirmDangerDialog(
            title = "Clear downloads list?",
            message = "Removes items from Meru's download list. Saved files remain in your device Downloads folder.",
            confirmText = "Clear",
            onConfirm = {
                showConfirmClear = false
                onClearAll()
            },
            onDismiss = { showConfirmClear = false }
        )
    }
}

@Composable
private fun LibraryScaffold(
    title: String,
    searchPlaceholder: String,
    query: String,
    onQueryChange: (String) -> Unit,
    onBack: () -> Unit,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
    ) {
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
                            .testTag("library_back_button")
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
                    trailingAction?.invoke()
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = null,
                            tint = meruColors.muted,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Box(modifier = Modifier.weight(1f)) {
                            if (query.isEmpty()) {
                                Text(
                                    text = searchPlaceholder,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = meruColors.muted
                                )
                            }
                            BasicTextField(
                                value = query,
                                onValueChange = onQueryChange,
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                cursorBrush = SolidColor(meruColors.accent),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("library_search_input")
                            )
                        }
                        if (query.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = meruColors.muted,
                                modifier = Modifier
                                    .size(18.dp)
                                    .clickable { onQueryChange("") }
                            )
                        }
                    }
                }
                HorizontalDivider(color = meruColors.stroke)
            }
        }

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
            ) {
                content()
            }
        }
    }
}

@Composable
private fun LibraryItemCard(
    title: String,
    subtitle: String,
    meta: String,
    icon: ImageVector,
    monogram: String? = null,
    tag: String,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 10.dp)
        ) {
            if (!monogram.isNullOrBlank()) {
                LibraryDomainBadge(letter = monogram)
            } else {
                Surface(
                    shape = RoundedCornerShape(9.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    modifier = Modifier.size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title.ifBlank { "Untitled" },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle.ifBlank { "Direct link" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(meta, style = MaterialTheme.typography.labelSmall, color = meruColors.muted)
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = meruColors.muted
                )
            }
        }
    }
}

@Composable
private fun LibraryDomainBadge(letter: String) {
    val meruColors = LocalMeruColors.current
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier.size(34.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = letter.take(1).uppercase().ifBlank { "W" },
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = meruColors.accent
            )
        }
    }
}

@Composable
private fun HistoryItemCard(
    item: HistoryItem,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val host = UrlResolver.hostFromUrl(item.url).ifBlank { item.url.ifBlank { "Direct link" } }
    val displayTitle = item.title.trim().ifBlank { host }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, if (checked) meruColors.accent else meruColors.stroke),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("history_item_${item.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 8.dp)
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = onCheckedChange,
                colors = CheckboxDefaults.colors(
                    checkedColor = meruColors.accent,
                    checkmarkColor = meruColors.onAccent,
                    uncheckedColor = meruColors.muted
                )
            )
            LibraryDomainBadge(letter = domainMonogram(host, displayTitle))
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(displayTitle, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(host, style = MaterialTheme.typography.bodyMedium, color = meruColors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(formatShortDate(item.visitedAt), style = MaterialTheme.typography.labelSmall, color = meruColors.muted)
            }
            IconButton(onClick = onDelete, modifier = Modifier.minimumInteractiveComponentSize()) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = meruColors.muted
                )
            }
        }
    }
}

@Composable
private fun EmptyLibraryState(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    val meruColors = LocalMeruColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp)
    ) {
        Icon(icon, contentDescription = null, tint = meruColors.muted.copy(alpha = 0.6f), modifier = Modifier.size(44.dp))
        Spacer(Modifier.height(14.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.onBackground)
        Spacer(Modifier.height(6.dp))
        Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = meruColors.muted)
    }
}

@Composable
internal fun ConfirmDangerDialog(
    title: String,
    message: String,
    confirmText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = { Text(title) },
        text = { Text(message, color = meruColors.muted) },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = meruColors.danger)
            ) {
                Text(confirmText, color = Color.White)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

private fun domainMonogram(host: String, fallbackTitle: String): String {
    val cleanedHost = host.trim().removePrefix("www.")
    val candidate = cleanedHost.firstOrNull { it.isLetterOrDigit() }
        ?: fallbackTitle.trim().firstOrNull { it.isLetterOrDigit() }
        ?: 'W'
    return candidate.uppercaseChar().toString()
}

private val shortDateFormatter = object : ThreadLocal<SimpleDateFormat>() {
    override fun initialValue(): SimpleDateFormat =
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())
}

private fun formatShortDate(timestamp: Long): String {
    if (timestamp <= 0L) return "Recent"
    return runCatching {
        shortDateFormatter.get()?.format(Date(timestamp)) ?: "Recent"
    }.getOrDefault("Recent")
}
