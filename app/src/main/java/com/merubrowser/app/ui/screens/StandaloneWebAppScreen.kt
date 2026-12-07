package com.merubrowser.app.ui.screens

import android.content.Intent
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.AddToHomeScreen
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.InstallMobile
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.merubrowser.app.R
import com.merubrowser.app.model.InstalledWebApp
import com.merubrowser.app.model.StandaloneWebAppSessionState
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.meruSwitchColors
import com.merubrowser.app.ui.viewmodel.BrowserViewModel
import com.merubrowser.app.util.UrlResolver

@Composable
fun StandaloneWebAppScreen(
    app: InstalledWebApp,
    sessionState: StandaloneWebAppSessionState,
    viewModel: BrowserViewModel,
    onReload: () -> Unit,
    onGoBack: () -> Boolean,
    onOpenInBrowser: () -> Unit,
    onPinShortcut: () -> Unit,
    onClearAppData: () -> Unit,
    onClose: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val context = LocalContext.current
    var menuExpanded by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }
    var pullProgress by remember(app.id) { mutableFloatStateOf(0f) }

    BackHandler {
        onGoBack()
    }

    val liveUrl = sessionState.url.ifBlank { app.startUrl }
    val liveHost = remember(liveUrl) { UrlResolver.hostFromUrl(liveUrl).ifBlank { app.host } }
    val displayTitle = sessionState.title.ifBlank { app.name }
    val pullEnabled = sessionState.loadError == null

    fun shareCurrentUrl() {
        runCatching {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, displayTitle)
                putExtra(Intent.EXTRA_TEXT, liveUrl)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Share ${app.name}"))
        }.onFailure {
            viewModel.postStatus("Unable to open share sheet")
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .testTag("standalone_webapp_screen")
    ) {
        // Minimal, distraction-free standalone header (no full browser address bar)
        Surface(
            color = meruColors.bgPanel,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .padding(start = 12.dp, end = 4.dp)
                ) {
                    WebAppMonogramAvatar(
                        name = app.name,
                        accentHex = app.themeColorHex ?: app.accentHex,
                        isIsolated = app.isIsolatedContainer,
                        badgeChar = app.cloneLabel.firstOrNull()?.uppercaseChar()?.toString(),
                        sizeDp = 28
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (sessionState.isSecure) {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = meruColors.muted,
                                    modifier = Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(4.dp))
                            }
                            Text(
                                text = displayTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        val subLabel = when {
                            app.isClone && app.cloneLabel.isNotBlank() -> "${app.cloneLabel} · $liveHost"
                            app.isIsolatedContainer -> "Isolated · $liveHost"
                            else -> liveHost
                        }
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = meruColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box {
                        IconButton(
                            onClick = { menuExpanded = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("standalone_webapp_menu_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.cd_webapp_menu),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false },
                            containerColor = meruColors.bgElevated
                        ) {
                            DropdownMenuItem(
                                text = { Text("Reload") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onReload()
                                },
                                modifier = Modifier.testTag("standalone_menu_reload")
                            )
                            DropdownMenuItem(
                                text = { Text("Share") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    shareCurrentUrl()
                                },
                                modifier = Modifier.testTag("standalone_menu_share")
                            )
                            DropdownMenuItem(
                                text = { Text("Pin to Home Screen") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.AddToHomeScreen, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onPinShortcut()
                                },
                                modifier = Modifier.testTag("standalone_menu_pin")
                            )
                            DropdownMenuItem(
                                text = { Text("Open in Browser") },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onOpenInBrowser()
                                },
                                modifier = Modifier.testTag("standalone_menu_open_in_browser")
                            )
                            HorizontalDivider(color = meruColors.stroke)
                            DropdownMenuItem(
                                text = { Text("Clear App Data") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    showClearConfirm = true
                                },
                                modifier = Modifier.testTag("standalone_menu_clear_data")
                            )
                            DropdownMenuItem(
                                text = { Text("Exit Web App") },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                },
                                onClick = {
                                    menuExpanded = false
                                    onClose()
                                },
                                modifier = Modifier.testTag("standalone_menu_exit")
                            )
                        }
                    }
                }

                if (sessionState.isLoading && sessionState.progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { (sessionState.progress / 100f).coerceIn(0.05f, 1f) },
                        color = meruColors.accent,
                        trackColor = meruColors.stroke.copy(alpha = 0.4f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.dp)
                    )
                } else {
                    HorizontalDivider(color = meruColors.stroke)
                }
            }
        }

        // Full-bleed Standalone GeckoView Viewport with Pull-to-Refresh & proper system insets
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
        ) {
            val coverColor = meruColors.bgDeep.toArgb()
            AndroidView(
                factory = { ctx ->
                    MeruPullToRefreshContainer(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        applyThemeBackground(coverColor)
                        isPullEnabled = pullEnabled
                        isAtTopProvider = { viewModel.isActiveWebAppScrolledToTop() }
                        onPullProgressChanged = { pullProgress = it }
                        onRefreshTriggered = { onReload() }
                        val desiredSession = viewModel.getSessionForWebApp(app)
                        viewModel.geckoManager.attachSessionToView(geckoView, desiredSession, coverColor)
                    }
                },
                update = { container ->
                    container.applyThemeBackground(coverColor)
                    container.isPullEnabled = pullEnabled
                    container.isAtTopProvider = { viewModel.isActiveWebAppScrolledToTop() }
                    container.onPullProgressChanged = { pullProgress = it }
                    container.onRefreshTriggered = { onReload() }
                    val desiredSession = viewModel.getSessionForWebApp(app)
                    if (container.geckoView.session !== desiredSession || !desiredSession.isOpen) {
                        viewModel.geckoManager.attachSessionToView(container.geckoView, desiredSession, coverColor)
                    } else {
                        viewModel.geckoManager.syncCompositorClearColor(desiredSession, coverColor)
                    }
                },
                onRelease = { container ->
                    container.resetGestureState()
                    viewModel.geckoManager.detachView(container.geckoView)
                },
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("standalone_webapp_geckoview")
            )

            if (pullProgress > 0.04f && pullEnabled) {
                val ready = pullProgress >= 1f
                Surface(
                    shape = CircleShape,
                    color = meruColors.bgElevated,
                    border = BorderStroke(
                        width = if (ready) 1.5.dp else 1.dp,
                        color = if (ready) meruColors.accent else meruColors.stroke
                    ),
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .offset(y = (12f + pullProgress.coerceAtMost(1.15f) * 34f).dp)
                        .size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.cd_reload),
                            tint = if (ready) meruColors.accent else meruColors.muted,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(pullProgress * 270f)
                        )
                    }
                }
            }

            val loadError = sessionState.loadError
            if (loadError != null) {
                BrowserErrorPage(
                    error = loadError,
                    canGoBack = sessionState.canGoBack,
                    isPrivate = false,
                    onRetry = onReload,
                    onGoBack = { onGoBack() },
                    onGoHome = onClose
                )
            }
        }
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            containerColor = meruColors.bgPanel,
            title = { Text("Clear App Data?", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = if (app.isIsolatedContainer) {
                        "Clear cookies, logins, and storage inside ${app.name}'s isolated container and reload."
                    } else {
                        "Clear site cookies and cached storage for ${app.host} and reload."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearAppData()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = meruColors.accent,
                        contentColor = meruColors.onAccent
                    )
                ) {
                    Text("Clear & Reload")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Cancel", color = meruColors.muted)
                }
            }
        )
    }
}

@Composable
fun InstallPageAsWebAppDialog(
    suggestedName: String,
    startUrl: String,
    isDetectedPwa: Boolean,
    onDismiss: () -> Unit,
    onConfirmInstall: (name: String, isolatedContainer: Boolean, cloneLabel: String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    var name by remember(suggestedName, startUrl) {
        mutableStateOf(suggestedName.ifBlank { UrlResolver.titleFromUrl(startUrl) })
    }
    var isolatedContainer by remember { mutableStateOf(false) }
    var cloneLabel by remember { mutableStateOf("") }
    val host = remember(startUrl) { UrlResolver.hostFromUrl(startUrl).ifBlank { startUrl } }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgPanel,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.InstallMobile,
                    contentDescription = null,
                    tint = meruColors.accent,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isDetectedPwa) "Install App" else "Install as Web App",
                    fontWeight = FontWeight.SemiBold
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Adds $host to Meru Web Apps so you can launch it in a distraction-free standalone window.",
                    style = MaterialTheme.typography.bodySmall,
                    color = meruColors.muted
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("App Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("install_pwa_dialog_name_input")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Layers,
                        contentDescription = null,
                        tint = meruColors.muted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Isolated Container",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Separate cookies & login session",
                            style = MaterialTheme.typography.labelSmall,
                            color = meruColors.muted
                        )
                    }
                    Switch(
                        checked = isolatedContainer,
                        onCheckedChange = { isolatedContainer = it },
                        colors = meruSwitchColors(),
                        modifier = Modifier.testTag("install_pwa_dialog_isolated_switch")
                    )
                }
                if (isolatedContainer) {
                    OutlinedTextField(
                        value = cloneLabel,
                        onValueChange = { cloneLabel = it },
                        label = { Text("Profile Label (optional)") },
                        placeholder = { Text("Work, Personal…", color = meruColors.muted) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmInstall(name, isolatedContainer, cloneLabel) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("confirm_install_pwa_dialog_button")
            ) {
                Text("Install")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = meruColors.muted)
            }
        }
    )
}
