package com.merubrowser.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merubrowser.app.R
import com.merubrowser.app.model.PinnedSite
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruExtraColors
import com.merubrowser.app.ui.theme.SpaceGroteskFontFamily
import com.merubrowser.app.util.UrlResolver
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Unified full-bleed edge-to-edge Home canvas with a subtle mountain-inspired
 * ambient gradient tint blending softly from the top edge into pure Obsidian AMOLED
 * black (Dark/Private) or crisp Alabaster (Light).
 */
fun Modifier.homeAmbientCanvas(
    meruColors: MeruExtraColors,
    isPrivate: Boolean,
    ambientGradientEnabled: Boolean
): Modifier = drawWithCache {
    val bgColor = meruColors.bgDeep
    val w = size.width
    val h = size.height
    if (!ambientGradientEnabled || w <= 0f || h <= 0f) {
        return@drawWithCache onDrawBehind {
            drawRect(color = bgColor)
        }
    }

    // 1. Soft top-down slate / silver-mist atmospheric wash fading smoothly into base canvas
    val topWash = when {
        isPrivate -> Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF1A172A).copy(alpha = 0.72f),
                0.22f to Color(0xFF0E0C17).copy(alpha = 0.34f),
                0.48f to Color.Transparent
            ),
            startY = 0f,
            endY = h
        )
        meruColors.isDark -> Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFF1A1E24).copy(alpha = 0.76f),
                0.22f to Color(0xFF0D0F13).copy(alpha = 0.36f),
                0.48f to Color.Transparent
            ),
            startY = 0f,
            endY = h
        )
        else -> Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to Color(0xFFDCE0E6).copy(alpha = 0.72f),
                0.24f to Color(0xFFE9ECF0).copy(alpha = 0.38f),
                0.50f to Color.Transparent
            ),
            startY = 0f,
            endY = h
        )
    }

    // 2. Subtle high-center summit radial bloom behind the greeting and clock
    val bloomTint = when {
        isPrivate -> meruColors.privateAccent.copy(alpha = 0.13f)
        meruColors.isDark -> meruColors.accent.copy(alpha = 0.085f)
        else -> meruColors.accent.copy(alpha = 0.055f)
    }
    val radialBloom = Brush.radialGradient(
        colors = listOf(bloomTint, Color.Transparent),
        center = Offset(w * 0.5f, h * 0.09f),
        radius = w * 0.92f
    )

    // 3. Whisper-subtle Mount Meru twin-ridge horizon silhouette dissolving cleanly downward
    val ridgeTint = when {
        isPrivate -> meruColors.privateAccent
        else -> meruColors.accent
    }
    val farRidgeAlpha = if (meruColors.isDark) 0.045f else 0.038f
    val nearRidgeAlpha = if (meruColors.isDark) 0.06f else 0.048f

    val farRidge = Path().apply {
        moveTo(0f, h * 0.25f)
        lineTo(w * 0.24f, h * 0.16f)
        lineTo(w * 0.48f, h * 0.22f)
        lineTo(w * 0.74f, h * 0.135f)
        lineTo(w, h * 0.23f)
        lineTo(w, h * 0.38f)
        lineTo(0f, h * 0.38f)
        close()
    }
    val farRidgeBrush = Brush.verticalGradient(
        colors = listOf(ridgeTint.copy(alpha = farRidgeAlpha), Color.Transparent),
        startY = h * 0.13f,
        endY = h * 0.37f
    )

    val nearRidge = Path().apply {
        moveTo(0f, h * 0.29f)
        lineTo(w * 0.34f, h * 0.19f)
        lineTo(w * 0.56f, h * 0.245f)
        lineTo(w * 0.86f, h * 0.185f)
        lineTo(w, h * 0.26f)
        lineTo(w, h * 0.42f)
        lineTo(0f, h * 0.42f)
        close()
    }
    val nearRidgeBrush = Brush.verticalGradient(
        colors = listOf(ridgeTint.copy(alpha = nearRidgeAlpha), Color.Transparent),
        startY = h * 0.18f,
        endY = h * 0.41f
    )

    onDrawBehind {
        drawRect(color = bgColor)
        drawRect(brush = topWash)
        drawRect(brush = radialBloom)
        drawPath(path = farRidge, brush = farRidgeBrush)
        drawPath(path = nearRidge, brush = nearRidgeBrush)
    }
}

@Composable
private fun LiveClockAndGreeting(isPrivate: Boolean) {
    val meruColors = LocalMeruColors.current
    var currentMinuteBucket by remember { mutableStateOf(System.currentTimeMillis() / 60_000L) }
    val timeFormatter = remember { SimpleDateFormat("h:mm", Locale.getDefault()) }
    val periodFormatter = remember { SimpleDateFormat("a", Locale.getDefault()) }

    LaunchedEffect(Unit) {
        while (true) {
            val now = System.currentTimeMillis()
            currentMinuteBucket = now / 60_000L
            val delayToNextMinute = (60_000L - (now % 60_000L)).coerceIn(1_000L, 60_000L)
            delay(delayToNextMinute)
        }
    }

    val (timeStr, periodStr, greetingResId) = remember(currentMinuteBucket) {
        val sampleMillis = currentMinuteBucket * 60_000L
        val date = Date(sampleMillis)
        val hour = Calendar.getInstance().apply { timeInMillis = sampleMillis }.get(Calendar.HOUR_OF_DAY)
        val greeting = when (hour) {
            in 5..11 -> R.string.greeting_morning
            in 12..16 -> R.string.greeting_afternoon
            in 17..20 -> R.string.greeting_evening
            else -> R.string.greeting_night
        }
        Triple(timeFormatter.format(date), periodFormatter.format(date), greeting)
    }

    // Minimalist Contextual Time-of-Day Greeting paired with Clock
    Text(
        text = stringResource(greetingResId),
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        letterSpacing = 0.4.sp,
        color = if (isPrivate) meruColors.privateAccent.copy(alpha = 0.88f) else meruColors.muted,
        modifier = Modifier.testTag("home_contextual_greeting")
    )

    Spacer(Modifier.height(4.dp))

    // Live Digital Clock
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.Center
    ) {
        Text(
            text = timeStr,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Medium,
            fontSize = 54.sp,
            letterSpacing = (-1.6).sp,
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = periodStr,
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Normal,
            fontSize = 18.sp,
            color = meruColors.muted,
            modifier = Modifier.padding(bottom = 10.dp)
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun StartPage(
    isPrivate: Boolean,
    pinnedSites: List<PinnedSite>,
    onSearchPillClick: () -> Unit,
    onNewPrivateTab: () -> Unit,
    onOpenDownloads: () -> Unit,
    onOpenPinnedSite: (String) -> Unit,
    onSavePinnedSite: (id: String?, title: String, url: String) -> Boolean,
    onRemovePinnedSite: (id: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    var managePinsMode by remember { mutableStateOf(false) }
    var editingPin by remember { mutableStateOf<PinnedSite?>(null) }
    var showAddPinDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(22.dp))

            LiveClockAndGreeting(isPrivate = isPrivate)

            Spacer(Modifier.height(16.dp))

            // Meru Brand Emblem & Wordmark
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(
                        id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                    ),
                    contentDescription = stringResource(R.string.cd_meru_logo),
                    modifier = Modifier.size(38.dp)
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = stringResource(
                        if (isPrivate) R.string.brand_private_name else R.string.brand_full_name
                    ),
                    style = MaterialTheme.typography.displayMedium,
                    color = if (isPrivate) meruColors.privateAccent else MaterialTheme.colorScheme.onBackground
                )
            }

            if (isPrivate) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VisibilityOff,
                        contentDescription = stringResource(R.string.cd_private_badge),
                        tint = meruColors.privateAccent,
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Isolated Gecko private session — no history or cookies saved",
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted
                    )
                }
            }

            Spacer(Modifier.height(28.dp))

            // Centered Chrome-Style Resting Search Pill (triggers animated focus transition)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgPanel,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isPrivate) meruColors.privateAccent.copy(alpha = 0.45f) else meruColors.stroke
                ),
                shadowElevation = if (meruColors.isDark) 0.dp else 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onSearchPillClick)
                    .testTag("start_page_search_pill")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 15.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = if (isPrivate) meruColors.privateAccent else meruColors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = stringResource(R.string.start_search_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = meruColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            // Compact Two-Pill Quick-Action Row: Private Tab (Deep Iris) & Downloads
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.privateAccent.copy(alpha = 0.13f),
                    border = BorderStroke(1.dp, meruColors.privateAccent.copy(alpha = 0.42f)),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onNewPrivateTab)
                        .testTag("home_quick_private_tab")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VisibilityOff,
                            contentDescription = null,
                            tint = meruColors.privateAccent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.private_tab_pill),
                            style = MaterialTheme.typography.labelLarge,
                            color = meruColors.privateAccent,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.bgPanel,
                    border = BorderStroke(1.dp, meruColors.stroke),
                    shadowElevation = if (meruColors.isDark) 0.dp else 1.dp,
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenDownloads)
                        .testTag("home_quick_downloads")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            tint = meruColors.accent,
                            modifier = Modifier.size(17.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.downloads_title),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))

            // Customizable Pinned Sites Rounded Surface Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = meruColors.bgPanel,
                border = BorderStroke(1.dp, meruColors.stroke),
                shadowElevation = if (meruColors.isDark) 0.dp else 2.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .testTag("pinned_sites_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = stringResource(R.string.pinned_sites_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        TextButton(
                            onClick = { managePinsMode = !managePinsMode },
                            modifier = Modifier.testTag("manage_pinned_sites_button")
                        ) {
                            Icon(
                                imageVector = if (managePinsMode) Icons.Rounded.Check else Icons.Outlined.Edit,
                                contentDescription = null,
                                tint = if (managePinsMode) meruColors.accent else meruColors.muted,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = if (managePinsMode) "Done" else "Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (managePinsMode) meruColors.accent else meruColors.muted
                            )
                        }
                    }

                    Spacer(Modifier.height(6.dp))

                    // 4-column responsive grid of Pinned Sites + trailing "+ Add" slot
                    val totalItems = pinnedSites.size + 1
                    val columns = 4
                    val rows = (totalItems + columns - 1) / columns

                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (rowIndex in 0 until rows) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                for (colIndex in 0 until columns) {
                                    val idx = rowIndex * columns + colIndex
                                    when {
                                        idx < pinnedSites.size -> {
                                            val site = pinnedSites[idx]
                                            PinnedSiteTile(
                                                site = site,
                                                editMode = managePinsMode,
                                                onClick = {
                                                    if (managePinsMode) {
                                                        editingPin = site
                                                    } else {
                                                        onOpenPinnedSite(site.url)
                                                    }
                                                },
                                                onLongClick = { editingPin = site },
                                                onQuickUnpin = { onRemovePinnedSite(site.id) },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        idx == pinnedSites.size -> {
                                            AddPinTile(
                                                onClick = { showAddPinDialog = true },
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        else -> {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(32.dp))
        }
    }

    if (showAddPinDialog) {
        PinnedSiteEditorDialog(
            existing = null,
            onSave = { title, url ->
                if (onSavePinnedSite(null, title, url)) {
                    showAddPinDialog = false
                }
            },
            onDelete = null,
            onDismiss = { showAddPinDialog = false }
        )
    }

    editingPin?.let { pin ->
        PinnedSiteEditorDialog(
            existing = pin,
            onSave = { title, url ->
                if (onSavePinnedSite(pin.id, title, url)) {
                    editingPin = null
                }
            },
            onDelete = {
                onRemovePinnedSite(pin.id)
                editingPin = null
            },
            onDismiss = { editingPin = null }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PinnedSiteTile(
    site: PinnedSite,
    editMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onQuickUnpin: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val rawAccent = Color(site.accentHex)
    val accent = remember(rawAccent, meruColors.isDark) {
        when {
            !meruColors.isDark && rawAccent.luminance() > 0.34f ->
                lerp(rawAccent, Color(0xFF0F172A), 0.32f)
            meruColors.isDark && rawAccent.luminance() < 0.25f ->
                lerp(rawAccent, Color(0xFFE4E7EC), 0.55f)
            else -> rawAccent
        }
    }
    val displayTitle = remember(site.title, site.url) {
        site.title.trim().ifBlank {
            UrlResolver.hostFromUrl(site.url).removePrefix("www.").ifBlank { "Site" }
        }
    }
    val monogram = remember(displayTitle) {
        val parts = displayTitle.split(" ", ".", "-").filter { it.isNotBlank() }
        when {
            parts.size >= 2 -> "${parts[0].first()}${parts[1].first()}".uppercase()
            displayTitle.isNotEmpty() -> displayTitle.take(2).uppercase()
            else -> "W"
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("pinned_site_${site.id}")
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = if (meruColors.isDark) 0.16f else 0.12f))
                    .border(
                        width = 1.dp,
                        color = if (editMode) meruColors.accent else accent.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(14.dp)
                    )
            ) {
                Text(
                    text = monogram,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = accent
                )
            }

            if (editMode) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(20.dp)
                        .clip(CircleShape)
                        .background(meruColors.danger)
                        .clickable(onClick = onQuickUnpin)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Unpin $displayTitle",
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        Text(
            text = displayTitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun AddPinTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp, horizontal = 2.dp)
            .testTag("add_pinned_site_tile")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(meruColors.bgElevated)
                .border(1.dp, meruColors.stroke, RoundedCornerShape(14.dp))
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add pinned site",
                tint = meruColors.accent,
                modifier = Modifier.size(22.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Add",
            style = MaterialTheme.typography.labelSmall,
            color = meruColors.muted,
            maxLines = 1
        )
    }
}
