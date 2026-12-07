package com.merubrowser.app.ui.screens

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.TabGroup
import com.merubrowser.app.model.TabGroupColor
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.theme.SpaceGroteskFontFamily
import com.merubrowser.app.util.UrlResolver

internal fun TabGroupColor.resolveColor(isDark: Boolean): Color {
    return Color(if (isDark) darkHex else lightHex)
}

@Composable
internal fun TabGroupGridCard(
    group: TabGroup,
    memberTabs: List<BrowserTab>,
    containsActiveTab: Boolean,
    tabThumbnails: Map<String, Bitmap>,
    isDropTarget: Boolean,
    isSelectionMode: Boolean,
    onOpenGroup: () -> Unit,
    onCloseGroup: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val groupTint = group.color.resolveColor(meruColors.isDark)
    val borderColor by animateColorAsState(
        targetValue = when {
            isDropTarget -> meruColors.accent
            containsActiveTab -> groupTint
            else -> meruColors.stroke
        },
        animationSpec = MeruMotion.standardTween(),
        label = "group_card_border"
    )
    val dropScale by animateFloatAsState(
        targetValue = if (isDropTarget) 1.035f else 1f,
        animationSpec = MeruMotion.TactileSpringFloat,
        label = "group_card_drop_scale"
    )
    val borderWidth = if (containsActiveTab || isDropTarget) 2.dp else 1.dp

    Column(
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = dropScale
                scaleY = dropScale
            }
    ) {
        // Subtle stacked-card deck lip above the main card
        Box(
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .fillMaxWidth()
                .height(4.dp)
                .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                .background(groupTint.copy(alpha = if (meruColors.isDark) 0.34f else 0.28f))
        )

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = meruColors.bgPanel,
            border = BorderStroke(borderWidth, borderColor),
            shadowElevation = if (meruColors.isDark) 0.dp else 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(18.dp))
                .clickable(onClick = onOpenGroup)
                .testTag("tab_group_card_${group.id}")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header: Color Dot + Group Title + Count Pill + Close Button
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (containsActiveTab || isDropTarget) {
                                groupTint.copy(alpha = if (meruColors.isDark) 0.16f else 0.12f)
                            } else {
                                meruColors.bgElevated
                            }
                        )
                        .padding(start = 10.dp, end = 2.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(groupTint)
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(5.dp))
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(groupTint.copy(alpha = if (meruColors.isDark) 0.24f else 0.16f))
                            .padding(horizontal = 6.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = memberTabs.size.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = groupTint
                        )
                    }
                    if (!isSelectionMode) {
                        IconButton(
                            onClick = onCloseGroup,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("tab_group_close_${group.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close_tab_group),
                                tint = meruColors.muted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(8.dp))
                    }
                }

                HorizontalDivider(
                    color = if (containsActiveTab) groupTint.copy(alpha = 0.30f) else meruColors.stroke,
                    thickness = 1.dp
                )

                // 2x2 Mini-Grid Preview Area (matches TabPreviewCard height - 4dp deck lip)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .background(meruColors.bgDeep)
                        .padding(6.dp)
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        for (row in 0..1) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                for (col in 0..1) {
                                    val idx = row * 2 + col
                                    val slotTab = memberTabs.getOrNull(idx)
                                    val overflowExtra = if (idx == 3 && memberTabs.size > 4) {
                                        memberTabs.size - 4
                                    } else {
                                        0
                                    }
                                    MiniGroupSlotCell(
                                        tab = slotTab,
                                        thumbnail = slotTab?.let { tabThumbnails[it.id] },
                                        groupTint = groupTint,
                                        overflowExtraCount = overflowExtra,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                    )
                                }
                            }
                        }
                    }

                    if (isDropTarget) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (meruColors.isDark) Color.Black.copy(alpha = 0.52f)
                                    else Color.White.copy(alpha = 0.65f)
                                )
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = groupTint,
                                shadowElevation = 4.dp
                            ) {
                                Text(
                                    text = "Add to group",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (meruColors.isDark) Color(0xFF0A0B0E) else Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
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
private fun MiniGroupSlotCell(
    tab: BrowserTab?,
    thumbnail: Bitmap?,
    groupTint: Color,
    overflowExtraCount: Int,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val shape = RoundedCornerShape(9.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(shape)
            .background(
                if (tab != null) meruColors.bgPanel else meruColors.bgElevated.copy(alpha = 0.42f)
            )
            .border(
                width = 0.75.dp,
                color = if (tab != null) meruColors.stroke else meruColors.stroke.copy(alpha = 0.45f),
                shape = shape
            )
    ) {
        if (tab != null) {
            val host = remember(tab.url) { UrlResolver.hostFromUrl(tab.url) }
            when {
                thumbnail != null && !thumbnail.isRecycled -> {
                    val imageBitmap = remember(thumbnail) { thumbnail.asImageBitmap() }
                    Image(
                        bitmap = imageBitmap,
                        contentDescription = tab.title,
                        contentScale = ContentScale.Crop,
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Crisp mini favicon badge anchored bottom-left
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(5.dp))
                            .background(Color.Black.copy(alpha = 0.56f))
                            .padding(2.dp)
                    ) {
                        TabFaviconBadge(
                            tab = tab,
                            host = host,
                            modeAccent = groupTint
                        )
                    }
                }

                tab.isStartPage -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(4.dp)
                    ) {
                        Image(
                            painter = painterResource(
                                id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                            ),
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Home",
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = meruColors.muted,
                            maxLines = 1
                        )
                    }
                }

                else -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp)
                    ) {
                        TabFaviconBadge(
                            tab = tab,
                            host = host,
                            modeAccent = groupTint
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = host.removePrefix("www.").ifBlank { tab.title }.ifBlank { "Tab" },
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = 9.sp,
                            color = meruColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (overflowExtraCount > 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (meruColors.isDark) Color(0xD90E1014) else Color(0xD9181B20)
                        )
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = "+$overflowExtraCount",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        fontSize = 10.sp
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TabGroupExpandedSheet(
    group: TabGroup,
    memberTabs: List<BrowserTab>,
    activeTabId: String,
    tabThumbnails: Map<String, Bitmap>,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onRemoveTabFromGroup: (String) -> Unit,
    onAddTabToGroup: () -> Unit,
    onEditGroup: () -> Unit,
    onUngroupAll: () -> Unit,
    onRequestCloseGroup: () -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    val groupTint = group.color.resolveColor(meruColors.isDark)
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = meruColors.bgPanel,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .testTag("tab_group_expanded_sheet")
        ) {
            // Sheet Header: Group Color Dot + Title + Edit / Ungroup / Close Group / Dismiss
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onEditGroup)
                        .padding(horizontal = 4.dp, vertical = 6.dp)
                        .testTag("tab_group_sheet_title_row")
                ) {
                    Box(
                        modifier = Modifier
                            .size(12.dp)
                            .clip(CircleShape)
                            .background(groupTint)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = group.title,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = groupTint.copy(alpha = if (meruColors.isDark) 0.20f else 0.14f)
                    ) {
                        Text(
                            text = "${memberTabs.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = groupTint,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onEditGroup,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_group_sheet_edit_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Edit,
                        contentDescription = stringResource(R.string.cd_edit_tab_group),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(19.dp)
                    )
                }
                IconButton(
                    onClick = onUngroupAll,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_group_sheet_ungroup_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.LinkOff,
                        contentDescription = "Ungroup tabs",
                        tint = meruColors.muted,
                        modifier = Modifier.size(20.dp)
                    )
                }
                IconButton(
                    onClick = onRequestCloseGroup,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_group_sheet_close_all_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = stringResource(R.string.cd_close_tab_group),
                        tint = meruColors.danger,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            HorizontalDivider(color = meruColors.stroke)

            // Tabs Grid Inside Group
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 240.dp, max = 460.dp)
            ) {
                val columns = if (maxWidth >= 640.dp) 3 else 2
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    contentPadding = PaddingValues(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tab_group_member_grid")
                ) {
                    items(
                        items = memberTabs,
                        key = { it.id },
                        contentType = { "group_member_tab" }
                    ) { tab ->
                        val isActive = tab.id == activeTabId
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { target ->
                                if (target == SwipeToDismissBoxValue.StartToEnd ||
                                    target == SwipeToDismissBoxValue.EndToStart
                                ) {
                                    onCloseTab(tab.id)
                                    true
                                } else {
                                    false
                                }
                            }
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            backgroundContent = {
                                val direction = dismissState.dismissDirection
                                Box(
                                    contentAlignment = if (direction == SwipeToDismissBoxValue.StartToEnd) {
                                        Alignment.CenterStart
                                    } else {
                                        Alignment.CenterEnd
                                    },
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(18.dp))
                                        .background(meruColors.danger.copy(alpha = 0.16f))
                                        .padding(horizontal = 16.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_close_tab),
                                        tint = meruColors.danger,
                                        modifier = Modifier
                                            .size(20.dp)
                                            .graphicsLayer {
                                                val isSwiping = direction != SwipeToDismissBoxValue.Settled
                                                val raw = if (isSwiping) dismissState.progress.coerceIn(0f, 1f) else 0f
                                                val progress = (raw * 1.4f).coerceIn(0f, 1f)
                                                val iconScale = 0.72f + (0.38f * progress)
                                                scaleX = iconScale
                                                scaleY = iconScale
                                                alpha = 0.35f + (0.65f * progress)
                                            }
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(
                                fadeInSpec = MeruMotion.enterTween(MeruMotion.DurationQuick),
                                placementSpec = MeruMotion.GridPlacementSpring,
                                fadeOutSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
                            )
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                TabPreviewCard(
                                    tab = tab,
                                    isActive = isActive,
                                    modeAccent = groupTint,
                                    thumbnail = tabThumbnails[tab.id],
                                    onSelect = { onSelectTab(tab.id) },
                                    onClose = { onCloseTab(tab.id) }
                                )
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = meruColors.bgElevated,
                                    border = BorderStroke(1.dp, meruColors.stroke),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { onRemoveTabFromGroup(tab.id) }
                                        .testTag("tab_remove_from_group_${tab.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 8.dp, vertical = 7.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.LinkOff,
                                            contentDescription = stringResource(R.string.cd_remove_from_group),
                                            tint = meruColors.muted,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(Modifier.width(5.dp))
                                        Text(
                                            text = "Ungroup",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = meruColors.muted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = meruColors.stroke)

            // Bottom Action Bar: + New Tab in Group | Done
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Button(
                    onClick = onAddTabToGroup,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = groupTint,
                        contentColor = if (meruColors.isDark) Color(0xFF0A0B0E) else Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_group_add_tab_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.cd_add_tab_to_group),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "New Tab in Group",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("tab_group_sheet_done_button")
                ) {
                    Text(
                        text = stringResource(R.string.done_label),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

@Composable
internal fun EditTabGroupDialog(
    dialogTitle: String,
    confirmLabel: String,
    initialTitle: String,
    initialColor: TabGroupColor,
    onConfirm: (title: String, color: TabGroupColor) -> Unit,
    onDismiss: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    var title by remember(initialTitle) { mutableStateOf(initialTitle) }
    var selectedColor by remember(initialColor) { mutableStateOf(initialColor) }

    val submit = {
        onConfirm(title.trim().ifBlank { "Tab Group" }, selectedColor)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = meruColors.bgElevated,
        title = {
            Text(
                text = dialogTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { if (it.length <= 36) title = it },
                    label = { Text("Group name") },
                    placeholder = { Text("e.g. Research, Work, Reading") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { submit() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = selectedColor.resolveColor(meruColors.isDark),
                        unfocusedBorderColor = meruColors.stroke,
                        focusedLabelColor = selectedColor.resolveColor(meruColors.isDark),
                        cursorColor = selectedColor.resolveColor(meruColors.isDark)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("tab_group_name_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Tag Color",
                            style = MaterialTheme.typography.labelMedium,
                            color = meruColors.muted
                        )
                        Text(
                            text = selectedColor.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = selectedColor.resolveColor(meruColors.isDark)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TabGroupColor.entries.forEach { colorOption ->
                            val swatch = colorOption.resolveColor(meruColors.isDark)
                            val isSelected = selectedColor == colorOption
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(swatch)
                                    .border(
                                        width = if (isSelected) 2.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else meruColors.stroke,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedColor = colorOption }
                                    .testTag("tab_group_color_${colorOption.name.lowercase()}")
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = colorOption.label,
                                        tint = if (meruColors.isDark) Color(0xFF0A0B0E) else Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = submit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = meruColors.accent,
                    contentColor = meruColors.onAccent
                ),
                modifier = Modifier.testTag("tab_group_dialog_confirm")
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("tab_group_dialog_cancel")
            ) {
                Text("Cancel")
            }
        }
    )
}

@Composable
internal fun QuickGroupTabStrip(
    group: TabGroup,
    siblingTabs: List<BrowserTab>,
    activeTabId: String,
    addBottomNavPadding: Boolean,
    onSelectTab: (String) -> Unit,
    onNewTabInGroup: () -> Unit,
    onOpenTabSwitcher: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val groupTint = group.color.resolveColor(meruColors.isDark)
    var collapsed by remember(group.id) { mutableStateOf(false) }

    AnimatedContent(
        targetState = collapsed,
        transitionSpec = {
            (slideInVertically(MeruMotion.SpatialSpringIntOffset) { it / 3 } +
                fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick))) togetherWith
                (slideOutVertically(MeruMotion.exitTween(MeruMotion.DurationInstant)) { it / 3 } +
                    fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))) using
                SizeTransform(clip = false)
        },
        label = "quick_group_strip_toggle",
        modifier = modifier
            .fillMaxWidth()
            .then(if (addBottomNavPadding) Modifier.navigationBarsPadding() else Modifier)
    ) { isCollapsed ->
        if (isCollapsed) {
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = meruColors.bgPanel.copy(alpha = 0.94f),
                    border = BorderStroke(1.dp, groupTint.copy(alpha = 0.55f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { collapsed = false }
                        .testTag("quick_group_strip_expand_pill")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(groupTint)
                        )
                        Text(
                            text = "${group.title} · ${siblingTabs.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowUp,
                            contentDescription = stringResource(R.string.cd_collapse_group_strip),
                            tint = meruColors.muted,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
            }
        } else {
            Surface(
                color = meruColors.bgPanel,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("quick_group_tab_strip")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(color = meruColors.stroke, thickness = 1.dp)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(42.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        // Group badge pill (tap to open Tab Switcher)
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = groupTint.copy(alpha = if (meruColors.isDark) 0.18f else 0.13f),
                            border = BorderStroke(1.dp, groupTint.copy(alpha = 0.42f)),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable(onClick = onOpenTabSwitcher)
                                .testTag("quick_group_strip_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(groupTint)
                                )
                                Text(
                                    text = group.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = groupTint,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 76.dp)
                                )
                            }
                        }

                        Spacer(Modifier.width(6.dp))

                        // Scrollable Sibling Tabs Row
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            items(
                                items = siblingTabs,
                                key = { it.id },
                                contentType = { "quick_group_chip" }
                            ) { tab ->
                                val isActive = tab.id == activeTabId
                                val host = remember(tab.url) { UrlResolver.hostFromUrl(tab.url) }
                                val chipLabel = remember(tab.title, tab.isStartPage, host) {
                                    when {
                                        tab.isStartPage -> "Home"
                                        tab.title.isNotBlank() && !tab.title.equals("New Tab", ignoreCase = true) -> tab.title
                                        host.isNotBlank() -> host.removePrefix("www.")
                                        else -> "Tab"
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (isActive) {
                                        groupTint.copy(alpha = if (meruColors.isDark) 0.20f else 0.14f)
                                    } else {
                                        meruColors.bgElevated
                                    },
                                    border = BorderStroke(
                                        width = if (isActive) 1.25.dp else 1.dp,
                                        color = if (isActive) groupTint else meruColors.stroke
                                    ),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable {
                                            if (!isActive) onSelectTab(tab.id)
                                        }
                                        .testTag("quick_group_chip_${tab.id}")
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                    ) {
                                        val initial = if (tab.isStartPage) {
                                            "M"
                                        } else {
                                            host.removePrefix("www.").firstOrNull()?.uppercase() ?: "W"
                                        }
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(16.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isActive) groupTint else meruColors.bgPanel
                                                )
                                        ) {
                                            Text(
                                                text = initial,
                                                fontFamily = SpaceGroteskFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 9.sp,
                                                color = if (isActive) {
                                                    if (meruColors.isDark) Color(0xFF0A0B0E) else Color.White
                                                } else {
                                                    meruColors.muted
                                                }
                                            )
                                        }
                                        Text(
                                            text = chipLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (isActive) MaterialTheme.colorScheme.onSurface else meruColors.muted,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 96.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Compact + Add Sibling Tab
                        IconButton(
                            onClick = onNewTabInGroup,
                            modifier = Modifier
                                .size(34.dp)
                                .testTag("quick_group_add_tab")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_tab_to_group),
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Collapse Strip Toggle
                        IconButton(
                            onClick = { collapsed = true },
                            modifier = Modifier
                                .size(32.dp)
                                .testTag("quick_group_strip_collapse")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = stringResource(R.string.cd_collapse_group_strip),
                                tint = meruColors.muted,
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}
