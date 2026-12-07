package com.merubrowser.app.ui.screens

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.LibraryAdd
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.TabGroup
import com.merubrowser.app.model.TabGroupColor
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.ui.theme.SpaceGroteskFontFamily
import com.merubrowser.app.util.UrlResolver
import kotlin.math.abs

private sealed interface RegularGridEntry {
    val gridKey: String

    data class SingleTab(val tab: BrowserTab) : RegularGridEntry {
        override val gridKey: String = "tab_${tab.id}"
    }

    data class GroupStack(
        val group: TabGroup,
        val memberTabs: List<BrowserTab>
    ) : RegularGridEntry {
        override val gridKey: String = "group_${group.id}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TabSwitcherScreen(
    tabs: List<BrowserTab>,
    tabGroups: List<TabGroup>,
    activeTabId: String,
    tabThumbnails: Map<String, Bitmap>,
    initialPrivateMode: Boolean,
    onSelectTab: (String) -> Unit,
    onCloseTab: (String) -> Unit,
    onCloseAllInMode: (Boolean) -> Unit,
    onNewTab: (Boolean) -> Unit,
    onCreateGroup: (tabIds: List<String>, title: String, color: TabGroupColor) -> Unit,
    onAddTabToGroup: (tabId: String, groupId: String) -> Unit,
    onMergeTabsIntoGroup: (sourceTabId: String, targetTabId: String) -> Unit,
    onRemoveTabFromGroup: (tabId: String) -> Unit,
    onRenameAndRecolorGroup: (groupId: String, title: String, color: TabGroupColor) -> Unit,
    onNewTabInGroup: (groupId: String) -> Unit,
    onUngroupAllInGroup: (groupId: String) -> Unit,
    onCloseTabGroup: (groupId: String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val haptic = LocalHapticFeedback.current

    var viewingPrivate by rememberSaveable { mutableStateOf(initialPrivateMode) }
    var closingTabId by remember { mutableStateOf<String?>(null) }
    var showCloseAllRegularConfirm by remember { mutableStateOf(false) }

    // Tab Group UI states (strictly for Regular mode)
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedTabIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var expandedGroupId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingGroup by remember { mutableStateOf<TabGroup?>(null) }
    var pendingCloseGroup by remember { mutableStateOf<TabGroup?>(null) }

    // Drag-and-drop grouping state (plain HashMap avoids snapshot invalidations during grid scroll)
    val itemBounds = remember { HashMap<String, Rect>() }
    var draggingTabId by remember { mutableStateOf<String?>(null) }
    val dragOffsetState = remember { mutableStateOf(Offset.Zero) }
    var dropTargetKey by remember { mutableStateOf<String?>(null) }

    val regularTabs = remember(tabs) { tabs.filter { !it.isPrivate } }
    val privateTabs = remember(tabs) { tabs.filter { it.isPrivate } }
    val displayedTabs = if (viewingPrivate) privateTabs else regularTabs

    val regularGridEntries = remember(regularTabs, tabGroups) {
        val groupsById = tabGroups.associateBy { it.id }
        val membersByGroup = regularTabs
            .filter { it.groupId != null && it.groupId in groupsById }
            .groupBy { it.groupId!! }
        val emittedGroups = mutableSetOf<String>()
        buildList {
            regularTabs.forEach { tab ->
                val gid = tab.groupId
                if (gid != null && gid in groupsById) {
                    if (emittedGroups.add(gid)) {
                        add(
                            RegularGridEntry.GroupStack(
                                group = groupsById.getValue(gid),
                                memberTabs = membersByGroup[gid].orEmpty()
                            )
                        )
                    }
                } else {
                    add(RegularGridEntry.SingleTab(tab))
                }
            }
        }
    }

    val expandedGroup = remember(tabGroups, expandedGroupId) {
        expandedGroupId?.let { id -> tabGroups.firstOrNull { it.id == id } }
    }
    val expandedGroupTabs = remember(regularTabs, expandedGroup) {
        expandedGroup?.let { grp -> regularTabs.filter { it.groupId == grp.id } }.orEmpty()
    }

    LaunchedEffect(viewingPrivate) {
        if (viewingPrivate) {
            isSelectionMode = false
            selectedTabIds = emptySet()
            expandedGroupId = null
            draggingTabId = null
            dropTargetKey = null
        }
    }

    LaunchedEffect(expandedGroup, expandedGroupTabs) {
        if (expandedGroupId != null && (expandedGroup == null || expandedGroupTabs.isEmpty())) {
            expandedGroupId = null
        }
    }

    LaunchedEffect(regularTabs) {
        val validIds = regularTabs.filter { it.groupId == null }.map { it.id }.toSet()
        if (selectedTabIds.any { it !in validIds }) {
            selectedTabIds = selectedTabIds.intersect(validIds)
        }
        if (isSelectionMode && validIds.isEmpty()) {
            isSelectionMode = false
        }
    }

    BackHandler {
        when {
            pendingCloseGroup != null -> pendingCloseGroup = null
            editingGroup != null -> editingGroup = null
            showCreateGroupDialog -> showCreateGroupDialog = false
            expandedGroup != null -> expandedGroupId = null
            isSelectionMode -> {
                isSelectionMode = false
                selectedTabIds = emptySet()
            }
            else -> onDone()
        }
    }

    val regularAccent = meruColors.accent
    val activeModeAccent by animateColorAsState(
        targetValue = if (viewingPrivate) meruColors.privateAccent else regularAccent,
        animationSpec = MeruMotion.standardTween(MeruMotion.DurationMedium),
        label = "tab_switcher_accent"
    )
    val onAccentContent = when {
        !meruColors.isDark -> Color.White
        viewingPrivate -> Color(0xFF0F0D1A)
        else -> meruColors.onAccent
    }

    val backgroundWash = remember(viewingPrivate, meruColors) {
        when {
            viewingPrivate && meruColors.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF13111E), Color(0xFF050409), Color(0xFF000000))
            )
            viewingPrivate -> Brush.verticalGradient(
                listOf(Color(0xFFECEAF5), meruColors.bgDeep, meruColors.bgDeep)
            )
            meruColors.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF111317), Color(0xFF050608), Color(0xFF000000))
            )
            else -> Brush.verticalGradient(
                listOf(Color(0xFFE7EAEE), meruColors.bgDeep, meruColors.bgDeep)
            )
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .background(backgroundWash)
            .testTag("tab_switcher_fullscreen")
    ) {
        // Top Header with Prominent Segmented Pill Toggle + Regular Tab Grouping Controls
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedModeToggle(
                viewingPrivate = viewingPrivate,
                regularCount = regularTabs.size,
                privateCount = privateTabs.size,
                onSelectMode = { viewingPrivate = it }
            )

            // Regular-only subtle Group Tabs / Multi-Select bar
            val ungroupedRegularCount = remember(regularTabs) { regularTabs.count { it.groupId == null } }
            if (!viewingPrivate && (isSelectionMode || regularTabs.size >= 2)) {
                Spacer(Modifier.height(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 2.dp)
                ) {
                    if (isSelectionMode) {
                        Text(
                            text = if (selectedTabIds.isEmpty()) {
                                "Tap tabs to group"
                            } else {
                                "${selectedTabIds.size} selected · Tap a group to add"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                isSelectionMode = false
                                selectedTabIds = emptySet()
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tab_switcher_cancel_select_button")
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelMedium,
                                color = meruColors.muted
                            )
                        }
                    } else {
                        val hintText = when {
                            draggingTabId != null -> "Drop onto another tab or group"
                            tabGroups.isNotEmpty() -> "${tabGroups.size} ${if (tabGroups.size == 1) "group" else "groups"} · Hold card to drag"
                            else -> "Hold & drag a card onto another to group"
                        }
                        Text(
                            text = hintText,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (draggingTabId != null) meruColors.accent else meruColors.muted,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (ungroupedRegularCount >= 2 || (ungroupedRegularCount >= 1 && tabGroups.isNotEmpty())) {
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = meruColors.bgPanel,
                                border = BorderStroke(1.dp, meruColors.stroke),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(999.dp))
                                    .clickable {
                                        isSelectionMode = true
                                        selectedTabIds = emptySet()
                                    }
                                    .testTag("tab_switcher_group_tabs_button")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.LibraryAdd,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = stringResource(R.string.group_tabs_label),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Main Content: Regular (with Tab Groups) vs. Strictly Isolated Private Grid
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            AnimatedContent(
                targetState = viewingPrivate,
                transitionSpec = {
                    fadeIn(MeruMotion.enterTween()) togetherWith fadeOut(MeruMotion.exitTween())
                },
                label = "tab_switcher_mode_content"
            ) { isPrivateMode ->
                if (isPrivateMode) {
                    if (privateTabs.isEmpty()) {
                        EmptyPrivateTabsState(
                            onOpenPrivateTab = { onNewTab(true) }
                        )
                    } else {
                        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                            val columns = if (maxWidth >= 700.dp) 3 else 2
                            LazyVerticalGrid(
                                columns = GridCells.Fixed(columns),
                                contentPadding = PaddingValues(
                                    start = 14.dp,
                                    end = 14.dp,
                                    top = 4.dp,
                                    bottom = 20.dp
                                ),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("private_tabs_grid")
                            ) {
                                items(
                                    items = privateTabs,
                                    key = { it.id },
                                    contentType = { "private_tab" }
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
                                        enableDismissFromStartToEnd = true,
                                        enableDismissFromEndToStart = true,
                                        backgroundContent = {
                                            SwipeCloseCardBackground(
                                                direction = dismissState.dismissDirection,
                                                progressProvider = { dismissState.progress }
                                            )
                                        },
                                        modifier = Modifier.animateItem(
                                            fadeInSpec = MeruMotion.enterTween(MeruMotion.DurationQuick),
                                            placementSpec = MeruMotion.GridPlacementSpring,
                                            fadeOutSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
                                        )
                                    ) {
                                        val isCardSelected = closingTabId == tab.id || (closingTabId == null && isActive)
                                        val cardScale by animateFloatAsState(
                                            targetValue = if (closingTabId == tab.id) 1.035f else 1f,
                                            animationSpec = MeruMotion.TactileSpringFloat,
                                            label = "private_tab_card_select_scale"
                                        )
                                        TabPreviewCard(
                                            tab = tab,
                                            isActive = isCardSelected,
                                            modeAccent = meruColors.privateAccent,
                                            thumbnail = tabThumbnails[tab.id],
                                            onSelect = {
                                                if (closingTabId == null) {
                                                    closingTabId = tab.id
                                                    onSelectTab(tab.id)
                                                }
                                            },
                                            onClose = {
                                                if (closingTabId == null) {
                                                    onCloseTab(tab.id)
                                                }
                                            },
                                            modifier = Modifier.graphicsLayer {
                                                scaleX = cardScale
                                                scaleY = cardScale
                                            }
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val columns = if (maxWidth >= 700.dp) 3 else 2
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = 14.dp,
                                end = 14.dp,
                                top = 4.dp,
                                bottom = 20.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("regular_tabs_grid")
                        ) {
                            items(
                                items = regularGridEntries,
                                key = { it.gridKey },
                                contentType = {
                                    when (it) {
                                        is RegularGridEntry.GroupStack -> "group_stack"
                                        is RegularGridEntry.SingleTab -> "single_tab"
                                    }
                                }
                            ) { entry ->
                                when (entry) {
                                    is RegularGridEntry.GroupStack -> {
                                        val containsActive = entry.memberTabs.any { it.id == activeTabId }
                                        val isDropTarget = dropTargetKey == entry.gridKey
                                        TabGroupGridCard(
                                            group = entry.group,
                                            memberTabs = entry.memberTabs,
                                            containsActiveTab = containsActive,
                                            tabThumbnails = tabThumbnails,
                                            isDropTarget = isDropTarget,
                                            isSelectionMode = isSelectionMode,
                                            onOpenGroup = {
                                                if (isSelectionMode && selectedTabIds.isNotEmpty()) {
                                                    selectedTabIds.forEach { tid ->
                                                        onAddTabToGroup(tid, entry.group.id)
                                                    }
                                                    isSelectionMode = false
                                                    selectedTabIds = emptySet()
                                                } else if (!isSelectionMode) {
                                                    expandedGroupId = entry.group.id
                                                }
                                            },
                                            onCloseGroup = {
                                                pendingCloseGroup = entry.group
                                            },
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = MeruMotion.enterTween(MeruMotion.DurationQuick),
                                                    placementSpec = MeruMotion.GridPlacementSpring,
                                                    fadeOutSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
                                                )
                                                .onGloballyPositioned { coords ->
                                                    itemBounds[entry.gridKey] = coords.boundsInRoot()
                                                }
                                        )
                                    }

                                    is RegularGridEntry.SingleTab -> {
                                        val tab = entry.tab
                                        val isActive = tab.id == activeTabId
                                        val isDragging = draggingTabId == tab.id
                                        val isDropTarget = dropTargetKey == entry.gridKey
                                        val isSelected = tab.id in selectedTabIds

                                        val dismissState = rememberSwipeToDismissBoxState(
                                            confirmValueChange = { target ->
                                                if (!isSelectionMode && draggingTabId == null &&
                                                    (target == SwipeToDismissBoxValue.StartToEnd ||
                                                        target == SwipeToDismissBoxValue.EndToStart)
                                                ) {
                                                    onCloseTab(tab.id)
                                                    true
                                                } else {
                                                    false
                                                }
                                            }
                                        )

                                        val dragModifier = if (!isSelectionMode) {
                                            Modifier.pointerInput(tab.id, regularGridEntries.size) {
                                                detectDragGesturesAfterLongPress(
                                                    onDragStart = {
                                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                        draggingTabId = tab.id
                                                        dragOffsetState.value = Offset.Zero
                                                        dropTargetKey = null
                                                    },
                                                    onDragCancel = {
                                                        draggingTabId = null
                                                        dragOffsetState.value = Offset.Zero
                                                        dropTargetKey = null
                                                    },
                                                    onDragEnd = {
                                                        val target = dropTargetKey
                                                        val sourceId = draggingTabId
                                                        draggingTabId = null
                                                        dragOffsetState.value = Offset.Zero
                                                        dropTargetKey = null
                                                        if (sourceId != null && target != null) {
                                                            when {
                                                                target.startsWith("tab_") -> {
                                                                    onMergeTabsIntoGroup(
                                                                        sourceId,
                                                                        target.removePrefix("tab_")
                                                                    )
                                                                }
                                                                target.startsWith("group_") -> {
                                                                    onAddTabToGroup(
                                                                        sourceId,
                                                                        target.removePrefix("group_")
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    },
                                                    onDrag = { change, amount ->
                                                        change.consume()
                                                        val nextOffset = dragOffsetState.value + amount
                                                        dragOffsetState.value = nextOffset
                                                        val originRect = itemBounds[entry.gridKey]
                                                        if (originRect != null) {
                                                            val pointerCenter = originRect.center + nextOffset
                                                            val hit = itemBounds.entries.firstOrNull { (k, rect) ->
                                                                k != entry.gridKey && rect.contains(pointerCenter)
                                                            }?.key
                                                            if (hit != dropTargetKey) {
                                                                dropTargetKey = hit
                                                                if (hit != null) {
                                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                                }
                                                            }
                                                        }
                                                    }
                                                )
                                            }
                                        } else {
                                            Modifier
                                        }

                                        Box(
                                            modifier = Modifier
                                                .animateItem(
                                                    fadeInSpec = MeruMotion.enterTween(MeruMotion.DurationQuick),
                                                    placementSpec = MeruMotion.GridPlacementSpring,
                                                    fadeOutSpec = MeruMotion.exitTween(MeruMotion.DurationInstant)
                                                )
                                                .zIndex(if (isDragging) 20f else 0f)
                                                .onGloballyPositioned { coords ->
                                                    if (!isDragging) {
                                                        itemBounds[entry.gridKey] = coords.boundsInRoot()
                                                    }
                                                }
                                                .then(dragModifier)
                                        ) {
                                            SwipeToDismissBox(
                                                state = dismissState,
                                                enableDismissFromStartToEnd = !isSelectionMode && draggingTabId == null,
                                                enableDismissFromEndToStart = !isSelectionMode && draggingTabId == null,
                                                backgroundContent = {
                                                    SwipeCloseCardBackground(
                                                        direction = dismissState.dismissDirection,
                                                        progressProvider = { dismissState.progress }
                                                    )
                                                }
                                            ) {
                                                val isCardSelected = closingTabId == tab.id || (closingTabId == null && isActive)
                                                val cardScale by animateFloatAsState(
                                                    targetValue = when {
                                                        isDragging -> 1.045f
                                                        closingTabId == tab.id -> 1.035f
                                                        isDropTarget -> 1.025f
                                                        else -> 1f
                                                    },
                                                    animationSpec = MeruMotion.TactileSpringFloat,
                                                    label = "regular_tab_card_scale"
                                                )
                                                TabPreviewCard(
                                                    tab = tab,
                                                    isActive = isCardSelected,
                                                    modeAccent = regularAccent,
                                                    thumbnail = tabThumbnails[tab.id],
                                                    isSelectionMode = isSelectionMode,
                                                    isSelected = isSelected,
                                                    isDropTarget = isDropTarget,
                                                    onSelect = {
                                                        if (isSelectionMode) {
                                                            selectedTabIds = if (tab.id in selectedTabIds) {
                                                                selectedTabIds - tab.id
                                                            } else {
                                                                selectedTabIds + tab.id
                                                            }
                                                        } else if (closingTabId == null) {
                                                            closingTabId = tab.id
                                                            onSelectTab(tab.id)
                                                        }
                                                    },
                                                    onClose = {
                                                        if (closingTabId == null && !isSelectionMode) {
                                                            onCloseTab(tab.id)
                                                        }
                                                    },
                                                    modifier = Modifier.graphicsLayer {
                                                        scaleX = cardScale
                                                        scaleY = cardScale
                                                        if (isDragging) {
                                                            val offset = dragOffsetState.value
                                                            translationX = offset.x
                                                            translationY = offset.y
                                                            alpha = 0.94f
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Thumb-Friendly Bottom Control Bar (Normal Mode vs. Multi-Select Group Mode)
        Surface(
            color = meruColors.bgPanel,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("tab_switcher_bottom_bar")
        ) {
            Column(modifier = Modifier.navigationBarsPadding()) {
                HorizontalDivider(color = meruColors.stroke, thickness = 1.dp)
                if (isSelectionMode && !viewingPrivate) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        TextButton(
                            onClick = {
                                isSelectionMode = false
                                selectedTabIds = emptySet()
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "Cancel",
                                style = MaterialTheme.typography.labelLarge,
                                color = meruColors.muted
                            )
                        }

                        Button(
                            enabled = selectedTabIds.size >= 2,
                            onClick = { showCreateGroupDialog = true },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = regularAccent,
                                contentColor = onAccentContent
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tab_switcher_confirm_group_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.LibraryAdd,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (selectedTabIds.size >= 2) {
                                    "Group ${selectedTabIds.size} Tabs"
                                } else {
                                    "Select 2+ Tabs"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        TextButton(
                            onClick = onDone,
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = stringResource(R.string.done_label),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                    ) {
                        val canCloseAll = displayedTabs.isNotEmpty()
                        TextButton(
                            enabled = canCloseAll,
                            onClick = {
                                if (viewingPrivate) {
                                    // Instant clear for Private mode
                                    onCloseAllInMode(true)
                                } else {
                                    // Confirmation dialog for Regular mode
                                    showCloseAllRegularConfirm = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tab_switcher_close_all_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                tint = when {
                                    !canCloseAll -> meruColors.muted.copy(alpha = 0.4f)
                                    viewingPrivate -> meruColors.privateAccent
                                    else -> meruColors.danger
                                },
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = stringResource(R.string.close_all_tabs),
                                style = MaterialTheme.typography.labelLarge,
                                color = when {
                                    !canCloseAll -> meruColors.muted.copy(alpha = 0.4f)
                                    viewingPrivate -> meruColors.privateAccent
                                    else -> meruColors.danger
                                }
                            )
                        }

                        Button(
                            onClick = { onNewTab(viewingPrivate) },
                            shape = RoundedCornerShape(999.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = activeModeAccent,
                                contentColor = onAccentContent
                            ),
                            contentPadding = PaddingValues(horizontal = 18.dp, vertical = 11.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tab_switcher_new_tab_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = stringResource(
                                    if (viewingPrivate) R.string.new_private_tab else R.string.new_tab
                                ),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }

                        TextButton(
                            onClick = onDone,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("tab_switcher_done_button")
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
    }

    // Expanded In-Place Tab Group Sheet
    if (expandedGroup != null && expandedGroupTabs.isNotEmpty()) {
        TabGroupExpandedSheet(
            group = expandedGroup,
            memberTabs = expandedGroupTabs,
            activeTabId = activeTabId,
            tabThumbnails = tabThumbnails,
            onSelectTab = { tabId ->
                expandedGroupId = null
                onSelectTab(tabId)
            },
            onCloseTab = onCloseTab,
            onRemoveTabFromGroup = onRemoveTabFromGroup,
            onAddTabToGroup = {
                val gid = expandedGroup.id
                expandedGroupId = null
                onNewTabInGroup(gid)
            },
            onEditGroup = {
                editingGroup = expandedGroup
            },
            onUngroupAll = {
                val gid = expandedGroup.id
                expandedGroupId = null
                onUngroupAllInGroup(gid)
            },
            onRequestCloseGroup = {
                pendingCloseGroup = expandedGroup
            },
            onDismiss = { expandedGroupId = null }
        )
    }

    // Create New Group Dialog (from Multi-Select Mode)
    if (showCreateGroupDialog) {
        val defaultTitle = remember(tabGroups.size) { "Group ${tabGroups.size + 1}" }
        val defaultColor = remember(tabGroups) {
            val used = tabGroups.map { it.color }.toSet()
            TabGroupColor.entries.firstOrNull { it !in used } ?: TabGroupColor.SLATE
        }
        EditTabGroupDialog(
            dialogTitle = "Create Tab Group",
            confirmLabel = "Create Group",
            initialTitle = defaultTitle,
            initialColor = defaultColor,
            onConfirm = { title, color ->
                val ids = selectedTabIds.toList()
                showCreateGroupDialog = false
                isSelectionMode = false
                selectedTabIds = emptySet()
                onCreateGroup(ids, title, color)
            },
            onDismiss = { showCreateGroupDialog = false }
        )
    }

    // Rename & Recolor Existing Group Dialog
    editingGroup?.let { target ->
        EditTabGroupDialog(
            dialogTitle = "Edit Tab Group",
            confirmLabel = "Save",
            initialTitle = target.title,
            initialColor = target.color,
            onConfirm = { title, color ->
                editingGroup = null
                onRenameAndRecolorGroup(target.id, title, color)
            },
            onDismiss = { editingGroup = null }
        )
    }

    // Confirm Close Entire Tab Group Dialog
    pendingCloseGroup?.let { group ->
        val count = regularTabs.count { it.groupId == group.id }
        ConfirmDangerDialog(
            title = "Close \"${group.title}\"?",
            message = "Closes all $count ${if (count == 1) "tab" else "tabs"} inside this group.",
            confirmText = "Close Group",
            onConfirm = {
                val gid = group.id
                pendingCloseGroup = null
                if (expandedGroupId == gid) expandedGroupId = null
                onCloseTabGroup(gid)
            },
            onDismiss = { pendingCloseGroup = null }
        )
    }

    if (showCloseAllRegularConfirm) {
        ConfirmDangerDialog(
            title = "Close all regular tabs?",
            message = "Closes ${regularTabs.size} regular ${if (regularTabs.size == 1) "tab" else "tabs"} and resets to a fresh Home tab. Open private tabs will stay untouched.",
            confirmText = "Close All",
            onConfirm = {
                showCloseAllRegularConfirm = false
                onCloseAllInMode(false)
            },
            onDismiss = { showCloseAllRegularConfirm = false }
        )
    }
}

@Composable
private fun SwipeCloseCardBackground(
    direction: SwipeToDismissBoxValue,
    progressProvider: () -> Float
) {
    val meruColors = LocalMeruColors.current
    val alignment = when (direction) {
        SwipeToDismissBoxValue.StartToEnd -> Alignment.CenterStart
        else -> Alignment.CenterEnd
    }
    Box(
        contentAlignment = alignment,
        modifier = Modifier
            .fillMaxSize()
            .clip(RoundedCornerShape(18.dp))
            .background(meruColors.danger.copy(alpha = 0.16f))
            .border(
                width = 1.dp,
                color = meruColors.danger.copy(alpha = 0.4f),
                shape = RoundedCornerShape(18.dp)
            )
            .padding(horizontal = 20.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = stringResource(R.string.cd_close_tab),
            tint = meruColors.danger,
            modifier = Modifier
                .size(22.dp)
                .graphicsLayer {
                    val isSwiping = direction != SwipeToDismissBoxValue.Settled
                    val raw = if (isSwiping) progressProvider().coerceIn(0f, 1f) else 0f
                    val progress = (raw * 1.4f).coerceIn(0f, 1f)
                    val iconScale = 0.72f + (0.38f * progress)
                    scaleX = iconScale
                    scaleY = iconScale
                    alpha = 0.35f + (0.65f * progress)
                }
        )
    }
}

@Composable
private fun SegmentedModeToggle(
    viewingPrivate: Boolean,
    regularCount: Int,
    privateCount: Int,
    onSelectMode: (Boolean) -> Unit
) {
    val meruColors = LocalMeruColors.current

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(1.dp, meruColors.stroke),
        modifier = Modifier
            .widthIn(max = 340.dp)
            .fillMaxWidth()
            .testTag("tab_switcher_mode_toggle")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            ModeSegmentPill(
                selected = !viewingPrivate,
                label = stringResource(R.string.tabs_segment_label),
                count = regularCount,
                accentColor = meruColors.accent,
                isPrivate = false,
                onClick = { onSelectMode(false) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_switcher_segment_regular")
            )
            ModeSegmentPill(
                selected = viewingPrivate,
                label = stringResource(R.string.private_segment_label),
                count = privateCount,
                accentColor = meruColors.privateAccent,
                isPrivate = true,
                onClick = { onSelectMode(true) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_switcher_segment_private")
            )
        }
    }
}

@Composable
private fun ModeSegmentPill(
    selected: Boolean,
    label: String,
    count: Int,
    accentColor: Color,
    isPrivate: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val bgColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.16f) else Color.Transparent,
        animationSpec = MeruMotion.standardTween(),
        label = "segment_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentColor.copy(alpha = 0.5f) else Color.Transparent,
        animationSpec = MeruMotion.standardTween(),
        label = "segment_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) accentColor else meruColors.muted,
        animationSpec = MeruMotion.standardTween(),
        label = "segment_content"
    )
    val contentScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0.97f,
        animationSpec = MeruMotion.TactileSpringFloat,
        label = "segment_scale"
    )

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = contentScale
                    scaleY = contentScale
                }
                .padding(horizontal = 12.dp)
        ) {
            Icon(
                imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Rounded.Public,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                color = contentColor,
                maxLines = 1
            )
            Spacer(Modifier.width(6.dp))
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(
                        if (selected) accentColor.copy(alpha = 0.22f) else meruColors.bgElevated
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
            ) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = contentColor
                )
            }
        }
    }
}

@Composable
internal fun TabPreviewCard(
    tab: BrowserTab,
    isActive: Boolean,
    modeAccent: Color,
    thumbnail: Bitmap?,
    onSelect: () -> Unit,
    onClose: () -> Unit,
    isSelectionMode: Boolean = false,
    isSelected: Boolean = false,
    isDropTarget: Boolean = false,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val host = remember(tab.url) { UrlResolver.hostFromUrl(tab.url) }
    val displayTitle = remember(tab.title, tab.isStartPage, tab.isPrivate, host) {
        when {
            tab.isStartPage -> if (tab.isPrivate) "Meru Private" else "Meru Home"
            tab.title.isNotBlank() && !tab.title.equals("New Tab", ignoreCase = true) -> tab.title
            host.isNotBlank() -> host
            else -> "New Tab"
        }
    }
    val highlighted = isSelected || isDropTarget || (!isSelectionMode && isActive)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = meruColors.bgPanel,
        border = BorderStroke(
            width = if (highlighted) 2.dp else 1.dp,
            color = if (highlighted) modeAccent else meruColors.stroke
        ),
        shadowElevation = if (meruColors.isDark) 0.dp else 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onSelect)
            .testTag("tab_card_${tab.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header: Favicon + Title + Active Dot + Selection/Close Button
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        if (highlighted) modeAccent.copy(alpha = 0.11f) else meruColors.bgElevated
                    )
                    .padding(start = 10.dp, end = if (isSelectionMode) 8.dp else 2.dp, top = 4.dp, bottom = 4.dp)
            ) {
                TabFaviconBadge(
                    tab = tab,
                    host = host,
                    modeAccent = modeAccent
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (isActive && !isSelectionMode) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(modeAccent)
                            )
                            Spacer(Modifier.width(5.dp))
                        }
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (isSelectionMode) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (isSelected) modeAccent else Color.Transparent)
                            .border(
                                width = 1.5.dp,
                                color = if (isSelected) modeAccent else meruColors.muted,
                                shape = CircleShape
                            )
                            .testTag("tab_card_select_check_${tab.id}")
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = meruColors.onAccent,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                } else {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("tab_card_close_${tab.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_close_tab),
                            tint = meruColors.muted,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = if (highlighted) modeAccent.copy(alpha = 0.25f) else meruColors.stroke,
                thickness = 1.dp
            )

            // Card Preview Area (Live Captured Thumbnail, Start Page Preview, or Styled Webpage Card)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(156.dp)
                    .background(meruColors.bgDeep)
            ) {
                when {
                    tab.isStartPage -> {
                        StartPageCardPreview(
                            isPrivate = tab.isPrivate,
                            accent = modeAccent
                        )
                    }

                    thumbnail != null && !thumbnail.isRecycled -> {
                        val imageBitmap = remember(thumbnail) { thumbnail.asImageBitmap() }
                        Image(
                            bitmap = imageBitmap,
                            contentDescription = displayTitle,
                            contentScale = ContentScale.Crop,
                            alignment = Alignment.TopCenter,
                            modifier = Modifier.fillMaxSize()
                        )
                        // Subtle bottom scrim with host pill & HTTPS lock
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                    )
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (tab.isSecure) {
                                    Icon(
                                        imageVector = Icons.Rounded.Lock,
                                        contentDescription = null,
                                        tint = modeAccent,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    text = host.ifBlank { tab.url }.ifBlank { "Untitled Tab" },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.9f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (tab.blockedCount > 0) {
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        imageVector = Icons.Rounded.Shield,
                                        contentDescription = null,
                                        tint = meruColors.shieldOn,
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(Modifier.width(2.dp))
                                    Text(
                                        text = tab.blockedCount.toString(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = meruColors.shieldOn,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }

                    else -> {
                        WebPagePlaceholderPreview(
                            tab = tab,
                            host = host,
                            accent = modeAccent
                        )
                    }
                }

                if (isDropTarget) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                if (meruColors.isDark) Color.Black.copy(alpha = 0.52f)
                                else Color.White.copy(alpha = 0.65f)
                            )
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = modeAccent,
                            shadowElevation = 4.dp
                        ) {
                            Text(
                                text = "Drop to group",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = meruColors.onAccent,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun TabFaviconBadge(
    tab: BrowserTab,
    host: String,
    modeAccent: Color
) {
    val meruColors = LocalMeruColors.current
    val badgeTint = remember(host, tab.isPrivate, modeAccent, meruColors.isDark) {
        if (tab.isPrivate) {
            modeAccent
        } else if (host.isBlank()) {
            meruColors.accent
        } else {
            val palette = if (meruColors.isDark) {
                listOf(
                    Color(0xFFCBD5E1),
                    Color(0xFF8AAFD0),
                    Color(0xFF9288C9),
                    Color(0xFFA3B1C6),
                    Color(0xFFD6CEC2),
                    Color(0xFF9CA3AF)
                )
            } else {
                listOf(
                    Color(0xFF334155),
                    Color(0xFF2E5275),
                    Color(0xFF62559E),
                    Color(0xFF475569),
                    Color(0xFF57534E),
                    Color(0xFF374151)
                )
            }
            palette[abs(host.hashCode()) % palette.size]
        }
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(badgeTint.copy(alpha = if (meruColors.isDark) 0.16f else 0.12f))
            .border(1.dp, badgeTint.copy(alpha = 0.32f), RoundedCornerShape(6.dp))
    ) {
        when {
            tab.isPrivate && tab.isStartPage -> Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = null,
                tint = modeAccent,
                modifier = Modifier.size(13.dp)
            )
            tab.isStartPage -> Image(
                painter = painterResource(
                    id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                ),
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
            else -> {
                val letter = host
                    .removePrefix("www.")
                    .firstOrNull()
                    ?.uppercase()
                    ?: "W"
                Text(
                    text = letter,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = badgeTint
                )
            }
        }
    }
}

@Composable
private fun StartPageCardPreview(
    isPrivate: Boolean,
    accent: Color
) {
    val meruColors = LocalMeruColors.current
    val cardWash = remember(isPrivate, meruColors) {
        when {
            isPrivate && meruColors.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF161326), Color(0xFF06050B))
            )
            meruColors.isDark -> Brush.verticalGradient(
                listOf(Color(0xFF14171C), Color(0xFF050608))
            )
            else -> Brush.verticalGradient(
                listOf(meruColors.bgElevated, meruColors.bgDeep)
            )
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .background(cardWash)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        if (isPrivate) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f))
            ) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(16.dp)
                )
            }
        } else {
            Image(
                painter = painterResource(
                    id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                ),
                contentDescription = null,
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = if (isPrivate) "Meru Private" else "Meru Home",
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.sp,
            color = if (isPrivate) accent else MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        // Miniature resting search pill illustration
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(meruColors.bgElevated)
                .border(1.dp, meruColors.stroke, RoundedCornerShape(999.dp))
                .padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = null,
                tint = accent.copy(alpha = 0.8f),
                modifier = Modifier.size(11.dp)
            )
            Spacer(Modifier.width(5.dp))
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(5.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(meruColors.muted.copy(alpha = 0.3f))
            )
        }
        Spacer(Modifier.height(10.dp))
        // Miniature pinned site tiles preview row
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            repeat(4) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(meruColors.bgPanel)
                        .border(1.dp, meruColors.stroke, RoundedCornerShape(5.dp))
                )
            }
        }
    }
}

@Composable
private fun WebPagePlaceholderPreview(
    tab: BrowserTab,
    host: String,
    accent: Color
) {
    val meruColors = LocalMeruColors.current
    Column(
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .background(meruColors.bgDeep)
            .padding(12.dp)
    ) {
        // Stylized document header block
        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(999.dp))
                    .background(meruColors.bgElevated)
                    .border(1.dp, meruColors.stroke, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                if (tab.isSecure) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                }
                Text(
                    text = host.ifBlank { tab.url }.ifBlank { "Web Page" },
                    style = MaterialTheme.typography.labelSmall,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = tab.title.ifBlank { host }.ifBlank { "Untitled Tab" },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Subtle document preview lines & shield stat
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.9f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(meruColors.bgElevated)
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
                    .background(meruColors.bgElevated)
            )
            if (tab.blockedCount > 0) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = meruColors.shieldOn,
                        modifier = Modifier.size(12.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "${tab.blockedCount} blocked",
                        style = MaterialTheme.typography.labelSmall,
                        color = meruColors.shieldOn
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptyPrivateTabsState(
    onOpenPrivateTab: () -> Unit
) {
    val meruColors = LocalMeruColors.current
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 32.dp)
            .testTag("private_empty_state")
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(meruColors.privateAccent.copy(alpha = 0.14f))
                .border(1.5.dp, meruColors.privateAccent.copy(alpha = 0.42f), CircleShape)
        ) {
            Icon(
                imageVector = Icons.Rounded.VisibilityOff,
                contentDescription = stringResource(R.string.cd_private_badge),
                tint = meruColors.privateAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(Modifier.height(20.dp))

        Text(
            text = stringResource(R.string.private_empty_title),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 22.sp,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )

        Spacer(Modifier.height(10.dp))

        Text(
            text = stringResource(R.string.private_empty_body),
            style = MaterialTheme.typography.bodyMedium,
            color = meruColors.muted,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(max = 320.dp)
        )

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onOpenPrivateTab,
            shape = RoundedCornerShape(999.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = meruColors.privateAccent,
                contentColor = if (meruColors.isDark) Color(0xFF0C0818) else Color.White
            ),
            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("empty_open_private_tab_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = stringResource(R.string.open_private_tab_cta),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
