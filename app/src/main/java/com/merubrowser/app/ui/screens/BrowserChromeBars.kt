package com.merubrowser.app.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.merubrowser.app.R
import com.merubrowser.app.model.BrowserTab
import com.merubrowser.app.model.ToolbarLayout
import com.merubrowser.app.ui.theme.LocalMeruColors
import com.merubrowser.app.ui.theme.MeruMotion
import com.merubrowser.app.util.UrlResolver

@Composable
fun TopBrowserChrome(
    layout: ToolbarLayout,
    activeTab: BrowserTab,
    tabCount: Int,
    showBackButton: Boolean,
    siteShieldsUp: Boolean,
    updateAvailable: Boolean,
    isSearchFocused: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onSearchDismiss: () -> Unit,
    onAddressPillClick: () -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit,
    onShieldsClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    onUpdatesClick: () -> Unit,
    onTabSwitcherClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    if (layout == ToolbarLayout.BOTTOM) return

    val meruColors = LocalMeruColors.current
    val isRestingHome = activeTab.isStartPage && !isSearchFocused
    val topBarColor by animateColorAsState(
        targetValue = if (isRestingHome) Color.Transparent else meruColors.bgPanel,
        animationSpec = MeruMotion.standardTween(MeruMotion.DurationQuick),
        label = "top_bar_surface_color"
    )

    Surface(
        color = topBarColor,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            AnimatedContent(
                targetState = Triple(isSearchFocused, isRestingHome, layout),
                transitionSpec = {
                    val enteringSearch = !initialState.first && targetState.first
                    val exitingSearch = initialState.first && !targetState.first
                    when {
                        enteringSearch -> {
                            (slideInVertically(
                                animationSpec = MeruMotion.SpatialSpringIntOffset
                            ) { -it / 3 } + fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick))) togetherWith
                                fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
                        }

                        exitingSearch -> {
                            fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)) togetherWith
                                (slideOutVertically(
                                    animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                                ) { -it / 4 } + fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)))
                        }

                        else -> {
                            fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)) togetherWith
                                fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
                        }
                    }.using(SizeTransform(clip = false))
                },
                label = "top_toolbar_transition"
            ) { (focused, restingHome, currentLayout) ->
                when {
                    focused -> {
                        // Active Focused Search Pill docked cleanly in the top slot
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        ) {
                            IconButton(
                                onClick = onSearchDismiss,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("search_cancel_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = stringResource(R.string.cd_close),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            FocusedSearchPill(
                                query = searchQuery,
                                isPrivate = activeTab.isPrivate,
                                onQueryChange = onSearchQueryChange,
                                onSubmit = { onSearchSubmit(searchQuery) },
                                modifier = Modifier.weight(1f)
                            )

                            Spacer(Modifier.width(4.dp))
                        }
                    }

                    restingHome -> {
                        // Resting Home Header (Top & Split): No duplicate search pill!
                        // Home pinned top-left; Updates, Tab Switcher [count], Overflow Menu pinned top-right.
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                                .testTag("resting_home_header")
                        ) {
                            IconButton(
                                onClick = onHomeClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Home,
                                    contentDescription = stringResource(R.string.cd_home),
                                    tint = if (activeTab.isPrivate) meruColors.privateAccent else meruColors.accent
                                )
                            }

                            Spacer(Modifier.weight(1f))

                            UpdatesIconButton(
                                updateAvailable = updateAvailable,
                                onClick = onUpdatesClick,
                                tag = "top_updates_button"
                            )

                            TabCounterButton(
                                count = tabCount,
                                isPrivate = activeTab.isPrivate,
                                onClick = onTabSwitcherClick,
                                tag = "top_tabs_button"
                            )

                            IconButton(
                                onClick = onMenuClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("top_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_menu),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    currentLayout == ToolbarLayout.TOP -> {
                        // Top Mode (Single Top Bar while actively browsing):
                        // [Optional Back] [Home] | [Pill Address Bar w/ Shields] | [Updates] [Tabs] [Menu]
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 6.dp)
                                .testTag("top_mode_bar")
                        ) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .size(40.dp)
                                        .testTag("toolbar_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            IconButton(
                                onClick = onHomeClick,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("top_home_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Home,
                                    contentDescription = stringResource(R.string.cd_home),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            RestingAddressPill(
                                url = activeTab.url,
                                isStartPage = activeTab.isStartPage,
                                isPrivate = activeTab.isPrivate,
                                isSecure = activeTab.isSecure,
                                isLoading = activeTab.isLoading,
                                blockedCount = activeTab.blockedCount,
                                siteShieldsUp = siteShieldsUp,
                                showInlineReload = false,
                                onPillClick = onAddressPillClick,
                                onShieldsClick = onShieldsClick,
                                onReloadOrStopClick = onReloadOrStopClick,
                                modifier = Modifier.weight(1f)
                            )

                            UpdatesIconButton(
                                updateAvailable = updateAvailable,
                                onClick = onUpdatesClick,
                                compact = true,
                                tag = "top_updates_button"
                            )

                            TabCounterButton(
                                count = tabCount,
                                isPrivate = activeTab.isPrivate,
                                onClick = onTabSwitcherClick,
                                compact = true,
                                tag = "top_tabs_button"
                            )

                            IconButton(
                                onClick = onMenuClick,
                                modifier = Modifier
                                    .size(40.dp)
                                    .testTag("top_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_menu),
                                    tint = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    else -> {
                        // Split Mode (Top Bar while actively browsing):
                        // Full-width pill address bar flanked by optional Back button
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("split_top_bar")
                        ) {
                            if (showBackButton) {
                                IconButton(
                                    onClick = onBackClick,
                                    modifier = Modifier
                                        .size(42.dp)
                                        .testTag("toolbar_back_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = stringResource(R.string.cd_back),
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(Modifier.width(4.dp))
                            }

                            RestingAddressPill(
                                url = activeTab.url,
                                isStartPage = activeTab.isStartPage,
                                isPrivate = activeTab.isPrivate,
                                isSecure = activeTab.isSecure,
                                isLoading = activeTab.isLoading,
                                blockedCount = activeTab.blockedCount,
                                siteShieldsUp = siteShieldsUp,
                                showInlineReload = true,
                                onPillClick = onAddressPillClick,
                                onShieldsClick = onShieldsClick,
                                onReloadOrStopClick = onReloadOrStopClick,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                if (!isRestingHome) {
                    HorizontalDivider(
                        color = meruColors.stroke,
                        thickness = 1.dp,
                        modifier = Modifier.align(Alignment.BottomCenter)
                    )
                }
                SmoothAddressProgressBar(
                    visible = activeTab.isLoading && !activeTab.isStartPage && !isSearchFocused,
                    progress = activeTab.progress,
                    isPrivate = activeTab.isPrivate,
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

private enum class BottomBarMode {
    RESTING_HOME,
    SEARCH_FOCUSED,
    ACTIVE_PAGE
}

@Composable
fun BottomBrowserChrome(
    layout: ToolbarLayout,
    activeTab: BrowserTab,
    tabCount: Int,
    showBackButton: Boolean,
    siteShieldsUp: Boolean,
    updateAvailable: Boolean,
    isSearchFocused: Boolean,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: (String) -> Unit,
    onSearchDismiss: () -> Unit,
    onAddressPillClick: () -> Unit,
    onBackClick: () -> Unit,
    onHomeClick: () -> Unit,
    onNewTabClick: () -> Unit,
    onBookmarksClick: () -> Unit,
    onShieldsClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    onUpdatesClick: () -> Unit,
    onTabSwitcherClick: () -> Unit,
    onMenuClick: () -> Unit
) {
    val meruColors = LocalMeruColors.current

    when (layout) {
        ToolbarLayout.TOP -> return

        ToolbarLayout.BOTTOM -> {
            val mode = when {
                isSearchFocused -> BottomBarMode.SEARCH_FOCUSED
                activeTab.isStartPage -> BottomBarMode.RESTING_HOME
                else -> BottomBarMode.ACTIVE_PAGE
            }
            val barColor by animateColorAsState(
                targetValue = if (mode == BottomBarMode.RESTING_HOME) Color.Transparent else meruColors.bgPanel,
                animationSpec = MeruMotion.standardTween(MeruMotion.DurationQuick),
                label = "bottom_bar_surface_color"
            )

            // Single Bottom Bar synchronized smoothly with keyboard (IME) & navigation bar insets
            Surface(
                color = barColor,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bottom_mode_bar")
            ) {
                Column(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.ime.union(WindowInsets.navigationBars)
                    )
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (mode != BottomBarMode.RESTING_HOME) {
                            HorizontalDivider(
                                color = meruColors.stroke,
                                thickness = 1.dp,
                                modifier = Modifier.align(Alignment.TopCenter)
                            )
                        }
                        SmoothAddressProgressBar(
                            visible = activeTab.isLoading && !activeTab.isStartPage && !isSearchFocused,
                            progress = activeTab.progress,
                            isPrivate = activeTab.isPrivate,
                            modifier = Modifier.align(Alignment.TopCenter)
                        )
                    }

                    AnimatedContent(
                        targetState = mode,
                        transitionSpec = {
                            when {
                                initialState == BottomBarMode.RESTING_HOME &&
                                    targetState == BottomBarMode.SEARCH_FOCUSED -> {
                                    // Centered Home search pill glides smoothly down to dock above keyboard
                                    (slideInVertically(
                                        animationSpec = MeruMotion.SpatialSpringIntOffset
                                    ) { -it / 2 } + fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick))) togetherWith
                                        fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
                                }

                                initialState == BottomBarMode.SEARCH_FOCUSED &&
                                    targetState == BottomBarMode.RESTING_HOME -> {
                                    // Dismissing glides the pill cleanly back toward centered Home
                                    fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)) togetherWith
                                        (slideOutVertically(
                                            animationSpec = MeruMotion.exitTween(MeruMotion.DurationQuick)
                                        ) { -it / 2 } + fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant)))
                                }

                                else -> {
                                    fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)) togetherWith
                                        fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
                                }
                            }.using(SizeTransform(clip = false))
                        },
                        label = "bottom_bar_search_transition"
                    ) { currentMode ->
                        when (currentMode) {
                            BottomBarMode.RESTING_HOME -> {
                                // Clean minimal resting bottom bar: no duplicate address pill.
                                // Only quick-action icons evenly spaced above the gesture bar.
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("bottom_resting_home_bar")
                                ) {
                                    IconButton(
                                        onClick = onHomeClick,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("bottom_home_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Home,
                                            contentDescription = stringResource(R.string.cd_home),
                                            tint = if (activeTab.isPrivate) meruColors.privateAccent else meruColors.accent
                                        )
                                    }

                                    UpdatesIconButton(
                                        updateAvailable = updateAvailable,
                                        onClick = onUpdatesClick,
                                        compact = false,
                                        tag = "bottom_updates_button"
                                    )

                                    TabCounterButton(
                                        count = tabCount,
                                        isPrivate = activeTab.isPrivate,
                                        onClick = onTabSwitcherClick,
                                        compact = false,
                                        tag = "bottom_tabs_button"
                                    )

                                    IconButton(
                                        onClick = onMenuClick,
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("bottom_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = stringResource(R.string.cd_menu),
                                            tint = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                            }

                            BottomBarMode.SEARCH_FOCUSED -> {
                                // Focused search pill docked in bottom bar alongside quick-action icons
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                        .testTag("bottom_search_focused_bar")
                                ) {
                                    IconButton(
                                        onClick = onSearchDismiss,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("search_cancel_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = stringResource(R.string.cd_close),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    FocusedSearchPill(
                                        query = searchQuery,
                                        isPrivate = activeTab.isPrivate,
                                        onQueryChange = onSearchQueryChange,
                                        onSubmit = { onSearchSubmit(searchQuery) },
                                        modifier = Modifier.weight(1f)
                                    )

                                    Spacer(Modifier.width(2.dp))

                                    UpdatesIconButton(
                                        updateAvailable = updateAvailable,
                                        onClick = {
                                            onSearchDismiss()
                                            onUpdatesClick()
                                        },
                                        compact = true,
                                        tag = "bottom_updates_button"
                                    )

                                    TabCounterButton(
                                        count = tabCount,
                                        isPrivate = activeTab.isPrivate,
                                        onClick = {
                                            onSearchDismiss()
                                            onTabSwitcherClick()
                                        },
                                        compact = true,
                                        tag = "bottom_tabs_button"
                                    )

                                    IconButton(
                                        onClick = {
                                            onSearchDismiss()
                                            onMenuClick()
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("bottom_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = stringResource(R.string.cd_menu),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }

                            BottomBarMode.ACTIVE_PAGE -> {
                                // Full bottom address bar docked in place while browsing a webpage
                                // Matches Top mode: [Optional Back] [Home] | [Pill Address Bar] | [Updates] [Tabs] [Menu]
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 6.dp)
                                        .testTag("bottom_active_page_bar")
                                ) {
                                    if (showBackButton) {
                                        IconButton(
                                            onClick = onBackClick,
                                            modifier = Modifier
                                                .size(40.dp)
                                                .testTag("toolbar_back_button")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                                contentDescription = stringResource(R.string.cd_back),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = onHomeClick,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("bottom_home_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Home,
                                            contentDescription = stringResource(R.string.cd_home),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }

                                    RestingAddressPill(
                                        url = activeTab.url,
                                        isStartPage = activeTab.isStartPage,
                                        isPrivate = activeTab.isPrivate,
                                        isSecure = activeTab.isSecure,
                                        isLoading = activeTab.isLoading,
                                        blockedCount = activeTab.blockedCount,
                                        siteShieldsUp = siteShieldsUp,
                                        showInlineReload = false,
                                        onPillClick = onAddressPillClick,
                                        onShieldsClick = onShieldsClick,
                                        onReloadOrStopClick = onReloadOrStopClick,
                                        modifier = Modifier.weight(1f)
                                    )

                                    UpdatesIconButton(
                                        updateAvailable = updateAvailable,
                                        onClick = onUpdatesClick,
                                        compact = true,
                                        tag = "bottom_updates_button"
                                    )

                                    TabCounterButton(
                                        count = tabCount,
                                        isPrivate = activeTab.isPrivate,
                                        onClick = onTabSwitcherClick,
                                        compact = true,
                                        tag = "bottom_tabs_button"
                                    )

                                    IconButton(
                                        onClick = onMenuClick,
                                        modifier = Modifier
                                            .size(40.dp)
                                            .testTag("bottom_menu_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.MoreVert,
                                            contentDescription = stringResource(R.string.cd_menu),
                                            tint = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        ToolbarLayout.SPLIT -> {
            // Split Mode Bottom Bar: 4-icon action bar [New Tab (+), Bookmarks, Tab Switcher, Menu]
            val isRestingHome = activeTab.isStartPage && !isSearchFocused
            val splitBarColor by animateColorAsState(
                targetValue = if (isRestingHome) Color.Transparent else meruColors.bgPanel,
                animationSpec = MeruMotion.standardTween(MeruMotion.DurationQuick),
                label = "split_bottom_bar_surface_color"
            )
            AnimatedVisibility(
                visible = !isSearchFocused,
                enter = slideInVertically(MeruMotion.SpatialSpringIntOffset) { it / 2 } +
                    fadeIn(MeruMotion.enterTween(MeruMotion.DurationQuick)),
                exit = slideOutVertically(MeruMotion.exitTween(MeruMotion.DurationInstant)) { it / 2 } +
                    fadeOut(MeruMotion.exitTween(MeruMotion.DurationInstant))
            ) {
                Surface(
                    color = splitBarColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("split_bottom_bar")
                ) {
                    Column {
                        if (!isRestingHome) {
                            HorizontalDivider(color = meruColors.stroke, thickness = 1.dp)
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            modifier = Modifier
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            IconButton(
                                onClick = onNewTabClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("split_new_tab_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Add,
                                    contentDescription = stringResource(R.string.cd_new_tab),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            IconButton(
                                onClick = onBookmarksClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("split_bookmarks_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bookmarks,
                                    contentDescription = stringResource(R.string.cd_bookmarks),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            TabCounterButton(
                                count = tabCount,
                                isPrivate = activeTab.isPrivate,
                                onClick = onTabSwitcherClick,
                                tag = "split_tabs_button"
                            )

                            IconButton(
                                onClick = onMenuClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("split_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = stringResource(R.string.cd_menu),
                                    tint = MaterialTheme.colorScheme.onSurface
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
private fun SmoothAddressProgressBar(
    visible: Boolean,
    progress: Int,
    isPrivate: Boolean,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val accentColor = if (isPrivate) meruColors.privateAccent else meruColors.accent
    val animatedProgress by animateFloatAsState(
        targetValue = (progress.coerceIn(6, 100)) / 100f,
        animationSpec = MeruMotion.standardTween(MeruMotion.DurationProgress),
        label = "address_bar_progress"
    )

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(MeruMotion.enterTween(MeruMotion.DurationInstant)),
        exit = fadeOut(MeruMotion.exitTween(MeruMotion.DurationMedium)),
        modifier = modifier.fillMaxWidth()
    ) {
        LinearProgressIndicator(
            progress = { animatedProgress },
            color = accentColor,
            trackColor = accentColor.copy(alpha = if (meruColors.isDark) 0.16f else 0.14f),
            drawStopIndicator = {},
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .testTag("address_loading_progress")
        )
    }
}

@Composable
private fun RestingAddressPill(
    url: String,
    isStartPage: Boolean,
    isPrivate: Boolean,
    isSecure: Boolean,
    isLoading: Boolean,
    blockedCount: Int,
    siteShieldsUp: Boolean,
    showInlineReload: Boolean,
    onPillClick: () -> Unit,
    onShieldsClick: () -> Unit,
    onReloadOrStopClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val hostParts = remember(url, isStartPage) {
        if (isStartPage) "" to ""
        else UrlResolver.splitHostForDisplay(url)
    }
    val hasUrl = hostParts.second.isNotBlank()
    val modeAccent = if (isPrivate) meruColors.privateAccent else meruColors.accent
    val pillBorderColor by animateColorAsState(
        targetValue = when {
            isLoading && !isStartPage -> modeAccent.copy(alpha = 0.55f)
            isPrivate -> meruColors.privateAccent.copy(alpha = 0.42f)
            else -> meruColors.stroke
        },
        animationSpec = MeruMotion.standardTween(MeruMotion.DurationQuick),
        label = "resting_pill_border"
    )

    val onSurfaceColor = MaterialTheme.colorScheme.onSurface
    val formattedHost = remember(hostParts, meruColors.muted, onSurfaceColor) {
        buildAnnotatedString {
            if (hostParts.first.isNotEmpty()) {
                withStyle(
                    SpanStyle(
                        color = meruColors.muted,
                        fontWeight = FontWeight.Normal
                    )
                ) {
                    append(hostParts.first)
                }
            }
            withStyle(
                SpanStyle(
                    color = onSurfaceColor,
                    fontWeight = FontWeight.SemiBold
                )
            ) {
                append(hostParts.second)
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = meruColors.bgElevated,
        border = BorderStroke(width = 1.dp, color = pillBorderColor),
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(999.dp))
            .clickable(onClick = onPillClick)
            .testTag("active_address_pill")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 6.dp)
        ) {
            when {
                isPrivate -> Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = stringResource(R.string.cd_private_badge),
                    tint = meruColors.privateAccent,
                    modifier = Modifier.size(16.dp)
                )
                !isStartPage && isSecure -> Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = "HTTPS secure",
                    tint = meruColors.accent,
                    modifier = Modifier.size(14.dp)
                )
                isStartPage -> Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = meruColors.muted,
                    modifier = Modifier.size(16.dp)
                )
                else -> Image(
                    painter = painterResource(
                        id = if (meruColors.isDark) R.drawable.ic_meru_mark else R.drawable.ic_meru_mark_light
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
            }

            Spacer(Modifier.width(8.dp))

            if (!hasUrl) {
                Text(
                    text = stringResource(R.string.search_or_enter_address),
                    style = MaterialTheme.typography.bodyMedium,
                    color = meruColors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            } else {
                Text(
                    text = formattedHost,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("formatted_address_host")
                )
            }

            // Inline Shields button: neutral when active, subtle warning tint when disabled on site
            if (!isStartPage) {
                val shieldTint = if (siteShieldsUp) meruColors.shieldOn else meruColors.warning
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onShieldsClick)
                        .padding(horizontal = 7.dp, vertical = 6.dp)
                        .testTag("shields_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = stringResource(R.string.cd_shields),
                        tint = shieldTint,
                        modifier = Modifier.size(17.dp)
                    )
                    if (siteShieldsUp && blockedCount > 0) {
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = blockedCount.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = shieldTint,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (showInlineReload && !isStartPage) {
                IconButton(
                    onClick = onReloadOrStopClick,
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("reload_stop_button")
                ) {
                    Icon(
                        imageVector = if (isLoading) Icons.Rounded.Close else Icons.Rounded.Refresh,
                        contentDescription = stringResource(
                            if (isLoading) R.string.cd_stop else R.string.cd_reload
                        ),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun FocusedSearchPill(
    query: String,
    isPrivate: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val meruColors = LocalMeruColors.current
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
        keyboardController?.show()
    }

    DisposableEffect(Unit) {
        onDispose {
            keyboardController?.hide()
        }
    }

    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (meruColors.isDark) meruColors.bgElevated else meruColors.bgPanel,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (isPrivate) meruColors.privateAccent else meruColors.accent
        ),
        modifier = modifier.height(44.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp)
        ) {
            Icon(
                imageVector = if (isPrivate) Icons.Rounded.VisibilityOff else Icons.Outlined.Search,
                contentDescription = null,
                tint = if (isPrivate) meruColors.privateAccent else meruColors.accent,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Box(modifier = Modifier.weight(1f)) {
                if (query.isEmpty()) {
                    Text(
                        text = stringResource(R.string.start_search_placeholder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = meruColors.muted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(if (isPrivate) meruColors.privateAccent else meruColors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            keyboardController?.hide()
                            onSubmit()
                        }
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .testTag("omnibox_input")
                )
            }
            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier
                        .size(36.dp)
                        .testTag("omnibox_clear_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = meruColors.muted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun UpdatesIconButton(
    updateAvailable: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    IconButton(
        onClick = onClick,
        modifier = (if (compact) Modifier.size(40.dp) else Modifier.minimumInteractiveComponentSize())
            .testTag(tag)
    ) {
        Box(contentAlignment = Alignment.TopEnd) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = stringResource(R.string.cd_updates),
                tint = if (updateAvailable) meruColors.accent else MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(if (compact) 20.dp else 22.dp)
            )
            if (updateAvailable) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(meruColors.accent)
                )
            }
        }
    }
}

@Suppress("DEPRECATION")
@Composable
fun TabCounterButton(
    count: Int,
    isPrivate: Boolean,
    onClick: () -> Unit,
    compact: Boolean = false,
    tag: String
) {
    val meruColors = LocalMeruColors.current
    val badgeColor = if (isPrivate) meruColors.privateAccent else MaterialTheme.colorScheme.onSurface
    val label = if (count > 99) "∞" else count.toString()
    val tabsDescription = "${stringResource(R.string.cd_tabs)}, $label"

    IconButton(
        onClick = onClick,
        modifier = (if (compact) Modifier.size(40.dp) else Modifier.minimumInteractiveComponentSize())
            .semantics { contentDescription = tabsDescription }
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(21.dp)
                .border(
                    width = 1.75.dp,
                    color = badgeColor,
                    shape = RoundedCornerShape(6.dp)
                )
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (count > 9) 10.sp else 11.sp,
                    lineHeight = 11.sp,
                    fontWeight = FontWeight.Bold,
                    platformStyle = PlatformTextStyle(includeFontPadding = false)
                ),
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                color = badgeColor
            )
        }
    }
}
