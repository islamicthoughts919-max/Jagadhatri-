package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.LiveTv
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.Zee5Catalog
import com.example.data.Zee5UrlGuard
import com.example.ui.components.EpisodeFilterSheet
import com.example.ui.components.ShieldsControlSheet
import com.example.ui.screens.SavedAndFilterScreen
import com.example.ui.screens.SerialsHubScreen
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.tv.rememberIsTvDevice
import com.example.ui.tv.tvFocusRing
import com.example.ui.web.OfficialZee5WebViewContainer
import kotlinx.coroutines.delay

@Composable
fun TeluguSerialsApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isVideoFullscreen by remember { mutableStateOf(false) }

    // Auto-dismiss transient status banners
    LaunchedEffect(state.statusBanner) {
        if (state.statusBanner != null) {
            delay(2_600L)
            viewModel.dismissStatusBanner()
        }
    }

    // Intercept hardware Back for fullscreen video, secondary tabs, or WebView history
    BackHandler(
        enabled = isVideoFullscreen ||
            state.selectedTab != AppDestination.WATCH ||
            state.canGoBack
    ) {
        when {
            isVideoFullscreen -> viewModel.goBackInWebView()
            state.selectedTab != AppDestination.WATCH -> viewModel.selectTab(AppDestination.WATCH)
            state.canGoBack -> viewModel.goBackInWebView()
        }
    }

    val isTv = rememberIsTvDevice()

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = isTv || maxWidth >= 600.dp

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavigationRail && !isVideoFullscreen) {
                    BottomNavigationBar(
                        selectedTab = state.selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(
                        horizontal = if (isTv && !isVideoFullscreen) 18.dp else 0.dp,
                        vertical = if (isTv && !isVideoFullscreen) 10.dp else 0.dp
                    )
            ) {
                if (useNavigationRail && !isVideoFullscreen) {
                    SideNavigationRail(
                        selectedTab = state.selectedTab,
                        onSelectTab = viewModel::selectTab
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    // Keep the official ZEE5 WebView mounted across tab switches so playback never resets
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(if (state.selectedTab == AppDestination.WATCH) 2f else 0f)
                            .alpha(if (state.selectedTab == AppDestination.WATCH) 1f else 0f)
                    ) {
                        if (!isVideoFullscreen) {
                            WatchTopChrome(
                                state = state,
                                isTv = isTv,
                                onBack = viewModel::goBackInWebView,
                                onReload = viewModel::reloadWebView,
                                onOpenShieldsSheet = viewModel::openShieldsSheet,
                                onOpenEpisodesSheet = viewModel::openEpisodesSheet,
                                onToggleBookmark = viewModel::toggleCurrentBookmark,
                                onOpenExternal = { openSafeExternalUrl(context, state.currentUrl) },
                                onToggleTeluguFilter = viewModel::toggleTeluguFilter,
                                onToggleDesktopMode = viewModel::toggleDesktopMode,
                                onQuickOpenUrl = viewModel::openOfficialUrl,
                                onTvPlayPause = viewModel::toggleVideoPlayPause,
                                onTvSeek = viewModel::seekVideoBy,
                                onTvFullscreen = viewModel::requestVideoFullscreen,
                                onTvScroll = viewModel::scrollWebPage
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            OfficialZee5WebViewContainer(
                                initialUrl = Zee5Catalog.DEFAULT_START_URL,
                                teluguFilterEnabled = state.prefs.teluguFilterEnabled,
                                desktopModeEnabled = state.prefs.desktopModeEnabled,
                                shieldsEnabled = state.prefs.shieldsEnabled,
                                shieldLevel = state.prefs.shieldLevel,
                                cosmeticBlockingEnabled = state.prefs.cosmeticBlockingEnabled,
                                commands = viewModel.webCommands,
                                onPageStarted = viewModel::onWebPageStarted,
                                onProgressChanged = viewModel::onWebProgressChanged,
                                onNavigationUpdated = viewModel::onWebNavigationStateUpdated,
                                onPageError = viewModel::onWebPageError,
                                onLinksExtracted = viewModel::onExtractedLinksUpdated,
                                onRequestBlocked = viewModel::onRequestBlocked,
                                onBlockedExternalUrl = viewModel::showStatusBanner,
                                onDrmUnavailable = viewModel::onDrmUnavailable,
                                onFullscreenChanged = { isVideoFullscreen = it }
                            )

                            // Helpful non-blocking notice on emulators/devices lacking Widevine DRM
                            if (state.showDrmUnavailableNotice && !isVideoFullscreen) {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .padding(12.dp)
                                        .fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "This device/emulator lacks Widevine DRM. Free streams work here; DRM episodes need a certified phone/TV or Chrome.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        IconButton(
                                            onClick = { openSafeExternalUrl(context, state.currentUrl) },
                                            modifier = Modifier.testTag("drm_notice_open_browser")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                                contentDescription = stringResource(R.string.cd_open_external),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(
                                            onClick = viewModel::dismissDrmNotice,
                                            modifier = Modifier.testTag("drm_notice_dismiss")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = "Dismiss DRM notice",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // Graceful offline / network error overlay
                            val errorMsg = state.pageError
                            if (errorMsg != null) {
                                WebErrorOverlay(
                                    message = errorMsg,
                                    onRetry = viewModel::reloadWebView
                                )
                            }
                        }
                    }

                    // Secondary Tab: Telugu Serials Official Hub
                    if (state.selectedTab == AppDestination.SERIALS && !isVideoFullscreen) {
                        SerialsHubScreen(
                            selectedCategory = state.selectedSerialCategory,
                            searchQuery = state.serialSearchQuery,
                            serials = state.filteredCatalogSerials,
                            onSelectCategory = viewModel::selectSerialCategory,
                            onSearchQueryChange = viewModel::updateSerialSearchQuery,
                            onSubmitOfficialSearch = viewModel::submitOfficialTeluguSearch,
                            onOpenOfficialUrl = viewModel::openOfficialUrl,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .zIndex(3f)
                        )
                    }

                    // Secondary Tab: Saved & Telugu Filters
                    if (state.selectedTab == AppDestination.SAVED && !isVideoFullscreen) {
                        SavedAndFilterScreen(
                            prefs = state.prefs,
                            totalBlockedCount = state.totalBlockedCount,
                            onOpenOfficialUrl = viewModel::openOfficialUrl,
                            onRemoveBookmark = viewModel::removeBookmark,
                            onSetTeluguFilter = viewModel::setTeluguFilterEnabled,
                            onSetFullEpisodesOnly = viewModel::setFullEpisodesOnly,
                            onSetHideNonTelugu = viewModel::setHideNonTeluguLinks,
                            onSetDesktopMode = viewModel::setDesktopModeEnabled,
                            onSetShieldsEnabled = viewModel::setShieldsEnabled,
                            onSelectShieldLevel = viewModel::setShieldLevel,
                            onClearSiteData = viewModel::clearZee5SiteDataAndReload,
                            modifier = Modifier
                                .fillMaxSize()
                                .statusBarsPadding()
                                .zIndex(3f)
                        )
                    }

                    // Transient status pill
                    androidx.compose.animation.AnimatedVisibility(
                        visible = state.statusBanner != null && !isVideoFullscreen,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                            .zIndex(5f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                            shadowElevation = 6.dp
                        ) {
                            Text(
                                text = state.statusBanner.orEmpty(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (state.isEpisodesSheetOpen) {
        EpisodeFilterSheet(
            filteredLinks = state.filteredExtractedLinks,
            episodeCount = state.episodeCount,
            serialCount = state.serialCount,
            filterMode = state.episodeFilterMode,
            searchQuery = state.episodeSearchQuery,
            parentSeriesUrl = state.parentSeriesUrl,
            onSelectFilterMode = viewModel::setEpisodeFilterMode,
            onSearchQueryChange = viewModel::updateEpisodeSearchQuery,
            onRefreshScan = viewModel::openEpisodesSheet,
            onOpenUrl = viewModel::openOfficialUrl,
            onDismiss = viewModel::closeEpisodesSheet
        )
    }

    if (state.isShieldsSheetOpen) {
        ShieldsControlSheet(
            shieldsEnabled = state.prefs.shieldsEnabled,
            shieldLevel = state.prefs.shieldLevel,
            cosmeticBlockingEnabled = state.prefs.cosmeticBlockingEnabled,
            pageBlockedCount = state.pageBlockedCount,
            totalBlockedCount = state.totalBlockedCount,
            recentBlockedEvents = state.recentBlockedEvents,
            onToggleShields = viewModel::setShieldsEnabled,
            onSelectShieldLevel = viewModel::setShieldLevel,
            onToggleCosmeticBlocking = viewModel::setCosmeticBlockingEnabled,
            onReloadPage = viewModel::reloadWebView,
            onDismiss = viewModel::closeShieldsSheet
        )
    }
}

@Composable
private fun WatchTopChrome(
    state: MainUiState,
    isTv: Boolean,
    onBack: () -> Unit,
    onReload: () -> Unit,
    onOpenShieldsSheet: () -> Unit,
    onOpenEpisodesSheet: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenExternal: () -> Unit,
    onToggleTeluguFilter: () -> Unit,
    onToggleDesktopMode: () -> Unit,
    onQuickOpenUrl: (url: String, title: String?) -> Unit,
    onTvPlayPause: () -> Unit,
    onTvSeek: (Int) -> Unit,
    onTvFullscreen: () -> Unit,
    onTvScroll: (Int) -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    enabled = state.canGoBack,
                    modifier = Modifier.testTag("webview_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = if (state.canGoBack) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                        }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 4.dp)
                ) {
                    Text(
                        text = state.pageTitle,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = VerifiedEmerald,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = stringResource(R.string.official_source_badge),
                            style = MaterialTheme.typography.labelSmall,
                            color = VerifiedEmerald
                        )
                    }
                }

                // Brave-style Shields badge with live blocked count
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (state.prefs.shieldsEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (state.prefs.shieldsEnabled) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.outlineVariant
                        }
                    ),
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenShieldsSheet)
                        .testTag("open_shields_sheet_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (state.prefs.shieldsEnabled) {
                                Icons.Rounded.GppGood
                            } else {
                                Icons.Rounded.GppMaybe
                            },
                            contentDescription = stringResource(R.string.cd_shields_button),
                            tint = if (state.prefs.shieldsEnabled) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(16.dp)
                        )
                        if (state.pageBlockedCount > 0 && state.prefs.shieldsEnabled) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = state.pageBlockedCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Live Episodes Filter button
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenEpisodesSheet)
                        .testTag("open_episodes_sheet_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FilterList,
                            contentDescription = stringResource(R.string.cd_episodes_sheet),
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        val badgeLabel = if (state.episodeCount > 0) {
                            "${stringResource(R.string.episodes_filter_button)} (${state.episodeCount})"
                        } else {
                            stringResource(R.string.episodes_filter_button)
                        }
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                IconButton(
                    onClick = onToggleBookmark,
                    modifier = Modifier.testTag("bookmark_current_button")
                ) {
                    Icon(
                        imageVector = if (state.isCurrentBookmarked) {
                            Icons.Rounded.Bookmark
                        } else {
                            Icons.Rounded.BookmarkBorder
                        },
                        contentDescription = if (state.isCurrentBookmarked) {
                            stringResource(R.string.cd_bookmarked)
                        } else {
                            stringResource(R.string.cd_bookmark)
                        },
                        tint = if (state.isCurrentBookmarked) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }

                IconButton(
                    onClick = onReload,
                    modifier = Modifier.testTag("webview_reload_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.cd_refresh),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier.testTag("open_external_browser_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = stringResource(R.string.cd_open_external),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Compact Telugu Quick-Filter + Desktop Mode Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp)
                    .padding(bottom = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QuickStripChip(
                    label = if (state.prefs.desktopModeEnabled) {
                        "${stringResource(R.string.desktop_mode_on)} (Full Ep)"
                    } else {
                        stringResource(R.string.desktop_mode_off)
                    },
                    highlighted = state.prefs.desktopModeEnabled,
                    onClick = onToggleDesktopMode,
                    testTag = "quick_toggle_desktop_mode"
                )

                QuickStripChip(
                    label = if (state.prefs.teluguFilterEnabled) {
                        stringResource(R.string.filter_telugu_active)
                    } else {
                        stringResource(R.string.filter_telugu_off)
                    },
                    highlighted = state.prefs.teluguFilterEnabled,
                    onClick = onToggleTeluguFilter,
                    testTag = "quick_toggle_telugu_filter"
                )

                QuickStripChip(
                    label = "Jagadhatri Episodes",
                    highlighted = false,
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.JAGADHATRI_SERIES_URL, "Jagadhatri — All Episodes")
                    },
                    testTag = "quick_jagadhatri_episodes"
                )

                QuickStripChip(
                    label = "Telugu Serials",
                    highlighted = false,
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.TELUGU_TV_SHOWS_HUB_URL, "Telugu TV Serials")
                    },
                    testTag = "quick_telugu_serials"
                )

                QuickStripChip(
                    label = "తెలుగు Portal",
                    highlighted = false,
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.TELUGU_REGIONAL_PORTAL_URL, "ZEE5 Telugu TV Shows")
                    },
                    testTag = "quick_telugu_portal"
                )
            }

            // Dedicated Android TV / Google TV D-Pad Playback & Scroll Bar
            if (isTv) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp)
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TvActionChip(
                        label = "Play / Pause",
                        icon = Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.cd_tv_play_pause),
                        onClick = onTvPlayPause,
                        testTag = "tv_play_pause_button"
                    )
                    TvActionChip(
                        label = "-10s",
                        icon = Icons.Rounded.Replay10,
                        contentDescription = stringResource(R.string.cd_tv_rewind),
                        onClick = { onTvSeek(-10) },
                        testTag = "tv_rewind_button"
                    )
                    TvActionChip(
                        label = "+10s",
                        icon = Icons.Rounded.Forward10,
                        contentDescription = stringResource(R.string.cd_tv_forward),
                        onClick = { onTvSeek(10) },
                        testTag = "tv_forward_button"
                    )
                    TvActionChip(
                        label = "Fullscreen",
                        icon = Icons.Rounded.Fullscreen,
                        contentDescription = stringResource(R.string.cd_tv_fullscreen),
                        onClick = onTvFullscreen,
                        testTag = "tv_fullscreen_button"
                    )
                    TvActionChip(
                        label = "Scroll Up",
                        icon = Icons.Rounded.KeyboardArrowUp,
                        contentDescription = stringResource(R.string.cd_tv_scroll_up),
                        onClick = { onTvScroll(-450) },
                        testTag = "tv_scroll_up_button"
                    )
                    TvActionChip(
                        label = "Scroll Down",
                        icon = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(R.string.cd_tv_scroll_down),
                        onClick = { onTvScroll(450) },
                        testTag = "tv_scroll_down_button"
                    )
                }
            }

            if (state.isLoading) {
                LinearProgressIndicator(
                    progress = { (state.loadProgress.coerceIn(5, 100)) / 100f },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.5.dp)
                )
            } else {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(MaterialTheme.colorScheme.outlineVariant)
                )
            }
        }
    }
}

@Composable
private fun TvActionChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .tvFocusRing(CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun QuickStripChip(
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = CircleShape,
        color = if (highlighted) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = Modifier
            .tvFocusRing(CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
        )
    }
}

@Composable
private fun WebErrorOverlay(
    message: String,
    onRetry: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.96f))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = Icons.Rounded.WifiOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(48.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Unable to load official ZEE5",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onRetry,
                modifier = Modifier.testTag("retry_webview_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
private fun BottomNavigationBar(
    selectedTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets.navigationBars
    ) {
        NavigationBarItem(
            selected = selectedTab == AppDestination.WATCH,
            onClick = { onSelectTab(AppDestination.WATCH) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.WATCH) {
                        Icons.Rounded.PlayCircle
                    } else {
                        Icons.Outlined.PlayCircle
                    },
                    contentDescription = stringResource(R.string.nav_watch)
                )
            },
            label = { Text(stringResource(R.string.nav_watch)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_tab_watch")
        )

        NavigationBarItem(
            selected = selectedTab == AppDestination.SERIALS,
            onClick = { onSelectTab(AppDestination.SERIALS) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.SERIALS) {
                        Icons.Rounded.LiveTv
                    } else {
                        Icons.Outlined.LiveTv
                    },
                    contentDescription = stringResource(R.string.nav_serials)
                )
            },
            label = { Text(stringResource(R.string.nav_serials)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_tab_serials")
        )

        NavigationBarItem(
            selected = selectedTab == AppDestination.SAVED,
            onClick = { onSelectTab(AppDestination.SAVED) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.SAVED) {
                        Icons.Rounded.Bookmark
                    } else {
                        Icons.Outlined.BookmarkBorder
                    },
                    contentDescription = stringResource(R.string.nav_saved)
                )
            },
            label = { Text(stringResource(R.string.nav_saved)) },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_tab_saved")
        )
    }
}

@Composable
private fun SideNavigationRail(
    selectedTab: AppDestination,
    onSelectTab: (AppDestination) -> Unit
) {
    NavigationRail(
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.statusBarsPadding()
    ) {
        Spacer(modifier = Modifier.height(12.dp))
        NavigationRailItem(
            selected = selectedTab == AppDestination.WATCH,
            onClick = { onSelectTab(AppDestination.WATCH) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.WATCH) {
                        Icons.Rounded.PlayCircle
                    } else {
                        Icons.Outlined.PlayCircle
                    },
                    contentDescription = stringResource(R.string.nav_watch)
                )
            },
            label = { Text(stringResource(R.string.nav_watch)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("rail_tab_watch")
        )

        NavigationRailItem(
            selected = selectedTab == AppDestination.SERIALS,
            onClick = { onSelectTab(AppDestination.SERIALS) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.SERIALS) {
                        Icons.Rounded.LiveTv
                    } else {
                        Icons.Outlined.LiveTv
                    },
                    contentDescription = stringResource(R.string.nav_serials)
                )
            },
            label = { Text(stringResource(R.string.nav_serials)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("rail_tab_serials")
        )

        NavigationRailItem(
            selected = selectedTab == AppDestination.SAVED,
            onClick = { onSelectTab(AppDestination.SAVED) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == AppDestination.SAVED) {
                        Icons.Rounded.Bookmark
                    } else {
                        Icons.Outlined.BookmarkBorder
                    },
                    contentDescription = stringResource(R.string.nav_saved)
                )
            },
            label = { Text(stringResource(R.string.nav_saved)) },
            colors = NavigationRailItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("rail_tab_saved")
        )
    }
}

private fun openSafeExternalUrl(context: Context, url: String) {
    if (!Zee5UrlGuard.isPrimaryZee5Host(url)) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
