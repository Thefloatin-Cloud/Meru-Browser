package com.merubrowser.app.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ChromeReaderMode
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.MediaSettings
import com.merubrowser.app.ui.theme.JetBrainsMonoFontFamily
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.util.UrlResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class PowerToolSection(val title: String) {
    HUB("Power Tools"),
    MEDIA_GRABBER("Media & Stream Grabber"),
    PAGE_EDITOR("Live Page Editor"),
    JS_CONSOLE("JS Console"),
    QR_SCANNER("QR Scanner & Share")
}

private data class PowerToolTileSpec(
    val id: String,
    val label: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val badge: String? = null,
    val highlighted: Boolean = false,
    val enabled: Boolean = true,
    val onClick: () -> Unit
)

@Composable
fun PowerToolsSheetContent(
    activeTab: BrowserTab,
    mediaSettings: MediaSettings = MediaSettings(),
    onInjectCss: (String) -> Unit,
    onResetCss: () -> Unit,
    onEvalJs: (String) -> Unit,
    onClearConsole: () -> Unit,
    onRescanMedia: () -> Unit,
    onDownloadMedia: (url: String, kind: String) -> Unit = { _, _ -> },
    onToggleReaderMode: (Boolean) -> Unit,
    onSavePdfToUri: (Uri, String) -> Unit,
    onOpenSafeVault: () -> Unit,
    enabledExtensionsCount: Int = 0,
    onOpenExtensions: () -> Unit = {},
    onOpenScannedInput: (String) -> Unit,
    onCopyFeedback: (String) -> Unit,
    onDismissSheet: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var activeSection by remember { mutableStateOf(PowerToolSection.HUB) }
    var pendingPdfFileName by remember { mutableStateOf("meru-page.pdf") }

    val savePdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            onSavePdfToUri(uri, pendingPdfFileName)
            onDismissSheet()
        }
    }

    val hasActivePage = !activeTab.isStartPage

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .testTag("power_tools_sheet")
    ) {
        // Sheet Header with Back-to-Hub navigation when inside a sub-tool
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            if (activeSection != PowerToolSection.HUB) {
                IconButton(
                    onClick = { activeSection = PowerToolSection.HUB },
                    modifier = Modifier
                        .size(40.dp)
                        .testTag("power_tools_back_to_hub")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back to Power Tools",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = activeSection.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (hasActivePage) {
                        UrlResolver.hostFromUrl(activeTab.url).ifBlank { activeTab.title }
                    } else {
                        "Meru built-in browser utilities"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(14.dp))

        AnimatedContent(
            targetState = activeSection,
            transitionSpec = {
                fadeIn(com.merubrowser.app.ui.theme.MeruMotion.enterTween()) togetherWith
                    fadeOut(com.merubrowser.app.ui.theme.MeruMotion.exitTween())
            },
            label = "power_tools_section_transition"
        ) { section ->
            when (section) {
                PowerToolSection.HUB -> {
                    PowerToolsGridHub(
                        activeTab = activeTab,
                        onOpenMedia = {
                            onRescanMedia()
                            activeSection = PowerToolSection.MEDIA_GRABBER
                        },
                        onOpenEditor = { activeSection = PowerToolSection.PAGE_EDITOR },
                        onOpenConsole = { activeSection = PowerToolSection.JS_CONSOLE },
                        onOpenQrScanner = { activeSection = PowerToolSection.QR_SCANNER },
                        onToggleReaderMode = {
                            onToggleReaderMode(meruColors.isDark)
                            if (hasActivePage) onDismissSheet()
                        },
                        onSaveAsPdf = {
                            if (!hasActivePage) {
                                onCopyFeedback("Open a webpage to save as PDF")
                            } else {
                                val suggested = UrlResolver.suggestedPdfFileName(activeTab.title, activeTab.url)
                                pendingPdfFileName = suggested
                                savePdfLauncher.launch(suggested)
                            }
                        },
                        onOpenSafeVault = {
                            onDismissSheet()
                            onOpenSafeVault()
                        },
                        enabledExtensionsCount = enabledExtensionsCount,
                        onOpenExtensions = {
                            onDismissSheet()
                            onOpenExtensions()
                        }
                    )
                }

                PowerToolSection.MEDIA_GRABBER -> {
                    MediaSnifferToolPanel(
                        activeTab = activeTab,
                        mediaSettings = mediaSettings,
                        onRescanMedia = onRescanMedia,
                        onDownloadMedia = onDownloadMedia,
                        onCopyFeedback = onCopyFeedback
                    )
                }

                PowerToolSection.PAGE_EDITOR -> {
                    EditPageToolPanel(
                        activeTab = activeTab,
                        onInjectCss = onInjectCss,
                        onResetCss = onResetCss,
                        onEvalJs = onEvalJs
                    )
                }

                PowerToolSection.JS_CONSOLE -> {
                    JsConsoleToolPanel(
                        activeTab = activeTab,
                        onEvalJs = onEvalJs,
                        onClearConsole = onClearConsole
                    )
                }

                PowerToolSection.QR_SCANNER -> {
                    QrScannerAndSharePanel(
                        activeTab = activeTab,
                        onOpenScannedInput = { value ->
                            onDismissSheet()
                            onOpenScannedInput(value)
                        },
                        onCopyFeedback = onCopyFeedback
                    )
                }
            }
        }

        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun PowerToolsGridHub(
    activeTab: BrowserTab,
    onOpenMedia: () -> Unit,
    onOpenEditor: () -> Unit,
    onOpenConsole: () -> Unit,
    onOpenQrScanner: () -> Unit,
    onToggleReaderMode: () -> Unit,
    onSaveAsPdf: () -> Unit,
    onOpenSafeVault: () -> Unit,
    enabledExtensionsCount: Int,
    onOpenExtensions: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val hasActivePage = !activeTab.isStartPage
    val isDark = meruColors.isDark

    val tiles = listOf(
        PowerToolTileSpec(
            id = "media_grabber",
            label = "Media Grabber",
            subtitle = "Streams & HLS",
            icon = Icons.Outlined.VideoLibrary,
            tint = if (isDark) Color(0xFF38BDF8) else Color(0xFF0284C7),
            badge = activeTab.sniffedMedia.size.takeIf { it > 0 }?.toString(),
            onClick = onOpenMedia
        ),
        PowerToolTileSpec(
            id = "page_editor",
            label = "Page Editor",
            subtitle = "Live CSS & JS",
            icon = Icons.Outlined.Code,
            tint = meruColors.accent,
            badge = if (activeTab.lastCustomCss.isNotBlank()) "CSS" else null,
            highlighted = activeTab.lastCustomCss.isNotBlank(),
            onClick = onOpenEditor
        ),
        PowerToolTileSpec(
            id = "js_console",
            label = "JS Console",
            subtitle = "Logs & Eval",
            icon = Icons.Outlined.Terminal,
            tint = meruColors.privateAccent,
            badge = activeTab.consoleLogs.size.takeIf { it > 0 }?.toString(),
            onClick = onOpenConsole
        ),
        PowerToolTileSpec(
            id = "qr_scanner",
            label = "QR Scanner",
            subtitle = "Scan & Share",
            icon = Icons.Outlined.QrCodeScanner,
            tint = if (isDark) Color(0xFFF472B6) else Color(0xFFBE185D),
            onClick = onOpenQrScanner
        ),
        PowerToolTileSpec(
            id = "reader_mode",
            label = "Reader Mode",
            subtitle = if (activeTab.isReaderMode) "Active" else "Clean view",
            icon = Icons.AutoMirrored.Rounded.ChromeReaderMode,
            tint = meruColors.accent,
            badge = if (activeTab.isReaderMode) "ON" else null,
            highlighted = activeTab.isReaderMode,
            enabled = hasActivePage,
            onClick = onToggleReaderMode
        ),
        PowerToolTileSpec(
            id = "save_pdf",
            label = "Save as PDF",
            subtitle = "Export page",
            icon = Icons.Outlined.PictureAsPdf,
            tint = if (isDark) Color(0xFFFB7185) else Color(0xFFE11D48),
            enabled = hasActivePage,
            onClick = onSaveAsPdf
        ),
        PowerToolTileSpec(
            id = "safe_vault",
            label = "Safe Vault",
            subtitle = "Privacy & Sync",
            icon = Icons.Outlined.Lock,
            tint = meruColors.shieldOn,
            onClick = onOpenSafeVault
        ),
        PowerToolTileSpec(
            id = "extensions",
            label = "Extensions",
            subtitle = if (enabledExtensionsCount > 0) "$enabledExtensionsCount active" else "Add-ons & Popups",
            icon = Icons.Outlined.Extension,
            tint = meruColors.accent,
            badge = enabledExtensionsCount.takeIf { it > 0 }?.toString(),
            highlighted = enabledExtensionsCount > 0,
            onClick = onOpenExtensions
        )
    )

    val columns = 3
    val rows = (tiles.size + columns - 1) / columns

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .testTag("power_tools_grid")
    ) {
        for (rowIdx in 0 until rows) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                for (colIdx in 0 until columns) {
                    val idx = rowIdx * columns + colIdx
                    if (idx < tiles.size) {
                        PowerToolGridTile(
                            spec = tiles[idx],
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerToolGridTile(
    spec: PowerToolTileSpec,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val resolvedTint = if (spec.enabled) spec.tint else meruColors.muted.copy(alpha = 0.45f)
    val containerColor = when {
        spec.highlighted && spec.enabled -> meruColors.accent.copy(alpha = if (meruColors.isDark) 0.14f else 0.10f)
        meruColors.isDark -> meruColors.bgElevated
        else -> meruColors.bgDeep
    }
    val borderColor = if (spec.highlighted && spec.enabled) meruColors.accent else meruColors.stroke

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = containerColor,
        border = BorderStroke(if (spec.highlighted && spec.enabled) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = spec.onClick)
            .testTag("power_tool_tile_${spec.id}")
    ) {
        Box(modifier = Modifier.padding(horizontal = 8.dp, vertical = 12.dp)) {
            if (spec.badge != null) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = resolvedTint.copy(alpha = if (meruColors.isDark) 0.22f else 0.15f),
                    modifier = Modifier.align(Alignment.TopEnd)
                ) {
                    Text(
                        text = spec.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = resolvedTint,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(resolvedTint.copy(alpha = if (meruColors.isDark) 0.16f else 0.12f))
                ) {
                    Icon(
                        imageVector = spec.icon,
                        contentDescription = spec.label,
                        tint = resolvedTint,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = spec.label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = if (spec.enabled) MaterialTheme.colorScheme.onSurface else meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
private fun EditPageToolPanel(
    activeTab: BrowserTab,
    onInjectCss: (String) -> Unit,
    onResetCss: () -> Unit,
    onEvalJs: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    var cssInput by remember(activeTab.id) {
        mutableStateOf(
            activeTab.lastCustomCss.ifBlank {
                "body { font-family: system-ui !important; }\nimg { border-radius: 10px; }"
            }
        )
    }
    var jsSnippet by remember { mutableStateOf("document.title") }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "Live CSS Injector",
            style = MaterialTheme.typography.labelMedium,
            color = meruColors.accent
        )
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = meruColors.bgDeep,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier
                .fillMaxWidth()
                .height(104.dp)
        ) {
            BasicTextField(
                value = cssInput,
                onValueChange = { cssInput = it },
                textStyle = TextStyle(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface
                ),
                cursorBrush = SolidColor(meruColors.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(10.dp)
                    .testTag("live_css_input")
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onInjectCss(cssInput) },
                enabled = !activeTab.isStartPage,
                modifier = Modifier
                    .weight(1f)
                    .testTag("apply_css_button")
            ) {
                Text("Inject CSS")
            }
            OutlinedButton(
                onClick = {
                    cssInput = ""
                    onResetCss()
                },
                enabled = !activeTab.isStartPage,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.testTag("reset_css_button")
            ) {
                Text("Reset")
            }
        }

        HorizontalDivider(color = meruColors.stroke)

        Text(
            text = "Quick JS Runner",
            style = MaterialTheme.typography.labelMedium,
            color = meruColors.accent
        )
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = meruColors.bgDeep,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.weight(1f)
            ) {
                BasicTextField(
                    value = jsSnippet,
                    onValueChange = { jsSnippet = it },
                    singleLine = true,
                    textStyle = TextStyle(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(meruColors.accent),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 10.dp, vertical = 12.dp)
                        .testTag("quick_js_input")
                )
            }
            Button(
                onClick = { onEvalJs(jsSnippet) },
                enabled = !activeTab.isStartPage && jsSnippet.isNotBlank(),
                modifier = Modifier.testTag("run_quick_js_button")
            ) {
                Text("Run")
            }
        }
    }
}

@Composable
private fun JsConsoleToolPanel(
    activeTab: BrowserTab,
    onEvalJs: (String) -> Unit,
    onClearConsole: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var command by remember { mutableStateOf("") }
    val warnColor = if (meruColors.isDark) Color(0xFFF472B6) else Color(0xFFBE185D)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "Console Output (${activeTab.consoleLogs.size})",
                style = MaterialTheme.typography.labelMedium,
                color = meruColors.muted
            )
            IconButton(
                onClick = onClearConsole,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Clear console",
                    tint = meruColors.muted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(10.dp),
            color = meruColors.bgDeep,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
        ) {
            if (activeTab.consoleLogs.isEmpty()) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = if (activeTab.isStartPage) {
                            "Load a webpage to inspect console logs"
                        } else {
                            "No console logs captured yet. Run JS below."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(10.dp)
                ) {
                    items(
                        items = activeTab.consoleLogs,
                        key = { it.id },
                        contentType = { "console_entry" }
                    ) { entry ->
                        val levelColor = when (entry.level) {
                            "error" -> meruColors.danger
                            "warn" -> warnColor
                            "result" -> meruColors.accent
                            else -> MaterialTheme.colorScheme.onSurface
                        }
                        Row(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "[${entry.level.uppercase()}] ",
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = levelColor
                            )
                            Text(
                                text = entry.message,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = levelColor,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = meruColors.bgDeep,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.weight(1f)
            ) {
                Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
                    if (command.isEmpty()) {
                        Text(
                            text = "return window.location.href",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = meruColors.muted
                        )
                    }
                    BasicTextField(
                        value = command,
                        onValueChange = { command = it },
                        singleLine = true,
                        textStyle = TextStyle(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(meruColors.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("console_eval_input")
                    )
                }
            }
            IconButton(
                onClick = {
                    if (command.isNotBlank()) {
                        onEvalJs(command)
                        command = ""
                    }
                },
                enabled = !activeTab.isStartPage && command.isNotBlank(),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("console_eval_send")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = "Evaluate JavaScript",
                    tint = if (!activeTab.isStartPage && command.isNotBlank()) meruColors.accent else meruColors.muted
                )
            }
        }
    }
}

@Composable
private fun MediaSnifferToolPanel(
    activeTab: BrowserTab,
    mediaSettings: MediaSettings,
    onRescanMedia: () -> Unit,
    onDownloadMedia: (url: String, kind: String) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Detected Streams (${activeTab.sniffedMedia.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Auto-detect: ${if (mediaSettings.mediaGrabberAutoDetect) "On" else "Off"} · ${mediaSettings.mediaGrabberDirectory.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(8.dp))
            OutlinedButton(
                onClick = onRescanMedia,
                enabled = !activeTab.isStartPage,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.testTag("rescan_media_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text("Rescan")
            }
        }

        if (activeTab.sniffedMedia.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = meruColors.bgDeep,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = if (mediaSettings.mediaGrabberAutoDetect) {
                            "No video, audio, HLS (.m3u8), or DASH (.mpd) streams detected on this page yet."
                        } else {
                            "Auto-detect is paused in Settings → Media. Tap Rescan to scan this page now."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                items(
                    items = activeTab.sniffedMedia,
                    key = { it.url },
                    contentType = { "sniffed_media" }
                ) { media ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = meruColors.bgElevated,
                        border = BorderStroke(1.dp, meruColors.stroke),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = media.kind,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = meruColors.accent,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = media.url,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { onDownloadMedia(media.url, media.kind) },
                                modifier = Modifier.testTag("download_media_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = stringResource(R.string.cd_download_media),
                                    tint = meruColors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(media.url))
                                    onCopyFeedback("Media URL copied")
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy media URL",
                                    tint = meruColors.muted,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(media.url))
                                        context.startActivity(Intent.createChooser(intent, "Open media stream"))
                                    }.onFailure {
                                        onCopyFeedback("No external player available")
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open in external player",
                                    tint = meruColors.muted,
                                    modifier = Modifier.size(18.dp)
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
private fun QrScannerAndSharePanel(
    activeTab: BrowserTab,
    onOpenScannedInput: (String) -> Unit,
    onCopyFeedback: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var modeTab by remember { mutableIntStateOf(0) } // 0 = Scan QR, 1 = Share Page QR
    var scannedResult by remember { mutableStateOf<String?>(null) }
    var scanStatus by remember { mutableStateOf<String?>(null) }
    var pendingCaptureUri by remember { mutableStateOf<Uri?>(null) }

    fun decodeUriAsync(uri: Uri) {
        scope.launch {
            scanStatus = "Decoding QR code…"
            val decoded = withContext(Dispatchers.IO) { decodeQrFromUri(context, uri) }
            if (!decoded.isNullOrBlank()) {
                scannedResult = decoded
                scanStatus = null
            } else {
                scanStatus = "No QR code detected in that image. Try a clearer frame."
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCaptureUri
        if (success && uri != null) {
            decodeUriAsync(uri)
        }
    }

    fun launchCameraCapture() {
        runCatching {
            val dir = File(context.cacheDir, "qr_captures").apply { mkdirs() }
            val file = File(dir, "qr_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            pendingCaptureUri = uri
            takePictureLauncher.launch(uri)
        }.onFailure {
            scanStatus = "Camera app unavailable on this device"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            scanStatus = "Camera permission denied. You can still scan a QR code using From Photo."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            decodeUriAsync(uri)
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
    ) {
        // Sub-mode pill switcher: Scan QR | Share Page QR
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = meruColors.bgDeep,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(4.dp)
            ) {
                listOf(
                    Pair("Scan QR", Icons.Outlined.QrCodeScanner),
                    Pair("Share Page QR", Icons.Outlined.QrCode2)
                ).forEachIndexed { idx, (label, icon) ->
                    val selected = modeTab == idx
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) meruColors.accent.copy(alpha = 0.16f) else Color.Transparent,
                        border = BorderStroke(
                            1.dp,
                            if (selected) meruColors.accent.copy(alpha = 0.5f) else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(999.dp))
                            .clickable { modeTab = idx }
                            .testTag("qr_mode_tab_$idx")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp)
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (selected) meruColors.accent else meruColors.muted,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) meruColors.accent else meruColors.muted
                            )
                        }
                    }
                }
            }
        }

        if (modeTab == 0) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = meruColors.bgDeep,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(meruColors.accent.copy(alpha = 0.14f))
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.QrCodeScanner,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                    Text(
                        text = "Scan a QR Code",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Capture a QR code with your camera or pick a screenshot from your gallery to open links privately.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted,
                        textAlign = TextAlign.Center
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                val hasCameraPerm = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.CAMERA
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasCameraPerm) {
                                    launchCameraCapture()
                                } else {
                                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_scan_camera_button")
                        ) {
                            Icon(Icons.Outlined.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            border = BorderStroke(1.dp, meruColors.stroke),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("qr_scan_gallery_button")
                        ) {
                            Icon(Icons.Outlined.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("From Photo")
                        }
                    }

                    if (!scanStatus.isNullOrBlank()) {
                        Text(
                            text = scanStatus.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = meruColors.muted,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            scannedResult?.let { decoded ->
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = meruColors.bgElevated,
                    border = BorderStroke(1.dp, meruColors.accent.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "Decoded QR Result",
                            style = MaterialTheme.typography.labelMedium,
                            color = meruColors.accent,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = decoded,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 4,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onOpenScannedInput(decoded) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("qr_open_result_button")
                            ) {
                                Text(if (UrlResolver.looksLikeUrl(decoded)) "Open Link" else "Search")
                            }
                            OutlinedButton(
                                onClick = {
                                    clipboard.setText(AnnotatedString(decoded))
                                    onCopyFeedback("QR text copied")
                                },
                                border = BorderStroke(1.dp, meruColors.stroke)
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Copy")
                            }
                        }
                    }
                }
            }
        } else {
            QrShareToolPanel(
                activeTab = activeTab,
                onCopyFeedback = onCopyFeedback
            )
        }
    }
}

private fun decodeQrFromUri(context: Context, uri: Uri): String? {
    return runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
        var sampleSize = 1
        while (maxDim / sampleSize > 1200) {
            sampleSize *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val bitmap = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: return null

        try {
            val width = bitmap.width
            val height = bitmap.height
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)
            val binaryBitmap = BinaryBitmap(HybridBinarizer(source))
            val reader = MultiFormatReader().apply {
                setHints(
                    mapOf(
                        DecodeHintType.TRY_HARDER to true,
                        DecodeHintType.POSSIBLE_FORMATS to listOf(BarcodeFormat.QR_CODE)
                    )
                )
            }
            reader.decode(binaryBitmap).text
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }.getOrNull()
}

@Composable
private fun QrShareToolPanel(
    activeTab: BrowserTab,
    onCopyFeedback: (String) -> Unit
) {
    val meruColors = LocalMeruColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val targetUrl = activeTab.url

    if (activeTab.isStartPage || targetUrl.isBlank()) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = meruColors.bgDeep,
            border = BorderStroke(1.dp, meruColors.stroke),
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Open a webpage to generate a scannable QR code for instant desktop handoff.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted,
                    textAlign = TextAlign.Center
                )
            }
        }
        return
    }

    val matrix = remember(targetUrl) {
        runCatching {
            QRCodeWriter().encode(targetUrl, BarcodeFormat.QR_CODE, 41, 41)
        }.getOrNull()
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (matrix != null) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = Color.White,
                border = BorderStroke(1.dp, meruColors.stroke),
                modifier = Modifier.padding(top = 4.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .size(172.dp)
                        .padding(12.dp)
                ) {
                    val cols = matrix.width
                    val rows = matrix.height
                    val cellW = size.width / cols
                    val cellH = size.height / rows
                    for (y in 0 until rows) {
                        for (x in 0 until cols) {
                            if (matrix.get(x, y)) {
                                drawRect(
                                    color = Color.Black,
                                    topLeft = Offset(x * cellW, y * cellH),
                                    size = Size(cellW + 0.5f, cellH + 0.5f)
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = targetUrl,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 11.sp,
            color = meruColors.muted,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = {
                    clipboard.setText(AnnotatedString(targetUrl))
                    onCopyFeedback("URL copied to clipboard")
                },
                border = BorderStroke(1.dp, meruColors.stroke)
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Copy URL")
            }
            Button(
                onClick = {
                    runCatching {
                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, activeTab.title)
                            putExtra(Intent.EXTRA_TEXT, targetUrl)
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share link"))
                    }
                }
            ) {
                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Share")
            }
        }
    }
}
