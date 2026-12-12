package com.example.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.ExternalPlayerLauncher
import com.example.data.Zee5UrlGuard
import com.example.ui.components.QuickActionsSheet
import com.example.ui.components.ShieldsControlSheet
import com.example.ui.screens.FastFrontendScreen
import com.example.ui.theme.ObsidianBg
import com.example.ui.tv.TvPlayerOverlay
import com.example.ui.tv.rememberIsTvDevice
import com.example.ui.tv.tvFocusRing
import com.example.ui.web.OfficialZee5WebViewContainer
import kotlinx.coroutines.delay

@Composable
fun TeluguSerialsApp(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var isVideoFullscreen by remember { mutableStateOf(false) }

    val isHardwareTv = rememberIsTvDevice()

    // Reset fullscreen state automatically whenever leaving the on-demand player
    LaunchedEffect(state.isWebViewNeeded) {
        if (!state.isWebViewNeeded) {
            isVideoFullscreen = false
        }
    }

    // Auto-dismiss transient status pills
    LaunchedEffect(state.statusBanner) {
        if (state.statusBanner != null) {
            delay(2_400L)
            viewModel.dismissStatusBanner()
        }
    }

    // Auto-launch chosen external video player (VLC, MX Player, Nova, etc.) when stream is detected
    LaunchedEffect(viewModel) {
        viewModel.autoExternalLaunchEvents.collect { event ->
            val result = ExternalPlayerLauncher.launchWithPlayer(
                context = context,
                stream = event.stream,
                episodeTitle = event.title,
                preferredPlayer = event.player
            )
            when {
                result.launched && !result.usedFallbackChooser ->
                    viewModel.showStatusBanner("Opening in ${result.targetLabel}")
                result.launched && result.usedFallbackChooser ->
                    viewModel.showStatusBanner("${result.targetLabel} not installed — choose a player")
                else ->
                    viewModel.showStatusBanner("Install VLC, MX Player, or Nova for external playback")
            }
        }
    }

    // Clean, predictable Back behavior on both TV remote and phone gestures
    val backEnabled = isVideoFullscreen ||
        state.screenMode != AppScreenMode.FRONTEND_BROWSE ||
        state.selectedTab != FrontendTab.HOME

    BackHandler(enabled = backEnabled) {
        when {
            isVideoFullscreen -> viewModel.goBackInWebView()
            state.screenMode == AppScreenMode.OFFICIAL_WEB_BROWSER && state.canGoBack ->
                viewModel.goBackInWebView()
            state.screenMode != AppScreenMode.FRONTEND_BROWSE ->
                viewModel.exitPlayerToFrontend()
            state.selectedTab != FrontendTab.HOME ->
                viewModel.selectTab(FrontendTab.HOME)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
    ) {
        val isWideScreen = maxWidth >= 600.dp

        // 1. Ultra-fast 100% Native Frontend (always instant; zero WebView while browsing!)
        FastFrontendScreen(
            state = state,
            isHardwareTv = isHardwareTv,
            isWideScreen = isWideScreen,
            onSelectTab = viewModel::selectTab,
            onSelectSerial = viewModel::selectSerial,
            onPlayLatestEpisode = viewModel::playLatestEpisode,
            onPlayEpisode = viewModel::playEpisode,
            onResumeLastWatched = viewModel::resumeLastWatched,
            onRefreshEpisodes = viewModel::refreshCurrentSerial,
            onSearchQueryChange = viewModel::updateSerialSearchQuery,
            onSubmitOfficialSearch = viewModel::submitOfficialTeluguSearch,
            onOpenOfficialWeb = viewModel::openOfficialWebPage,
            onSelectPreferredPlayer = viewModel::setPreferredPlayer,
            onSelectStreamQualityMode = viewModel::setStreamQualityMode,
            onSetShieldsEnabled = viewModel::setShieldsEnabled,
            onSelectShieldLevel = viewModel::setShieldLevel,
            onClearSiteData = viewModel::clearZee5SiteDataAndReload,
            modifier = Modifier
                .fillMaxSize()
                .zIndex(1f)
        )

        // 2. Lazy On-Demand Official ZEE5 Player / Sign-In Layer
        // Mounted ONLY when playing an episode or signing in — freed immediately when returning Home!
        if (state.isWebViewNeeded) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBg)
                    .zIndex(3f)
            ) {
                if (state.screenMode == AppScreenMode.OFFICIAL_WEB_BROWSER && !isVideoFullscreen) {
                    OfficialWebTopBar(
                        state = state,
                        onReturnHome = viewModel::exitPlayerToFrontend,
                        onOpenShields = viewModel::openShieldsSheet,
                        onOpenQuickActions = viewModel::openQuickActionsSheet
                    )
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    OfficialZee5WebViewContainer(
                        initialUrl = state.currentUrl,
                        teluguFilterEnabled = state.prefs.teluguFilterEnabled,
                        desktopModeEnabled = state.prefs.desktopModeEnabled,
                        streamQualityMode = state.prefs.streamQualityMode,
                        shieldsEnabled = state.prefs.shieldsEnabled,
                        shieldLevel = state.prefs.shieldLevel,
                        cosmeticBlockingEnabled = state.prefs.cosmeticBlockingEnabled,
                        isInteractiveVisible = true,
                        tvTheaterMode = state.screenMode == AppScreenMode.FULLSCREEN_PLAYER,
                        commands = viewModel.webCommands,
                        onPageStarted = viewModel::onWebPageStarted,
                        onProgressChanged = viewModel::onWebProgressChanged,
                        onNavigationUpdated = viewModel::onWebNavigationStateUpdated,
                        onPageError = viewModel::onWebPageError,
                        onLinksExtracted = viewModel::onExtractedLinksUpdated,
                        onRequestBlocked = viewModel::onRequestBlocked,
                        onStreamDetected = viewModel::onStreamDetected,
                        onBlockedExternalUrl = viewModel::showStatusBanner,
                        onDrmUnavailable = viewModel::onDrmUnavailable,
                        onFullscreenChanged = { isVideoFullscreen = it }
                    )

                    // Slim top loading bar while episode stream buffers
                    if (state.isWebLoading && state.screenMode == AppScreenMode.FULLSCREEN_PLAYER) {
                        LinearProgressIndicator(
                            progress = { state.loadProgress.coerceIn(8, 100) / 100f },
                            color = MaterialTheme.colorScheme.primary,
                            trackColor = ObsidianBg,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .height(3.dp)
                        )
                    }

                    // Non-blocking notice only on emulators/uncertified devices lacking Widevine DRM
                    if (state.showDrmUnavailableNotice && !isVideoFullscreen) {
                        DrmUnavailableBanner(
                            onOpenBrowser = { openSafeExternalUrl(context, state.currentUrl) },
                            onDismiss = viewModel::dismissDrmNotice,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .statusBarsPadding()
                                .padding(horizontal = 16.dp, vertical = 12.dp)
                        )
                    }

                    val errorMsg = state.pageError
                    if (errorMsg != null) {
                        WebErrorOverlay(
                            message = errorMsg,
                            onRetry = viewModel::reloadWebView,
                            onBackHome = viewModel::exitPlayerToFrontend
                        )
                    }
                }
            }

            // 3. Auto-hiding Elder-Friendly Fullscreen Player Controls Overlay
            if (state.screenMode == AppScreenMode.FULLSCREEN_PLAYER && !isVideoFullscreen) {
                TvPlayerOverlay(
                    episodeTitle = state.pageTitle,
                    showName = state.selectedSerial.title,
                    pageBlockedCount = state.pageBlockedCount,
                    qualityLabel = state.prefs.streamQualityMode.label,
                    hasPreviousEpisode = state.hasPreviousEpisode,
                    hasNextEpisode = state.hasNextEpisode,
                    hasExternalStream = state.bestDetectedStream != null,
                    onBackToEpisodes = viewModel::exitPlayerToFrontend,
                    onPlayPause = viewModel::toggleVideoPlayPause,
                    onSeek = viewModel::seekVideoBy,
                    onPreviousEpisode = viewModel::playPreviousTvEpisode,
                    onNextEpisode = viewModel::playNextTvEpisode,
                    onFullscreen = viewModel::requestVideoFullscreen,
                    onOpenPlayerSwitcher = viewModel::openQuickActionsSheet,
                    modifier = Modifier
                        .fillMaxSize()
                        .zIndex(4f)
                )
            }
        }

        // 4. Subtle Transient Status Pill
        androidx.compose.animation.AnimatedVisibility(
            visible = state.statusBanner != null && !isVideoFullscreen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(bottom = 20.dp)
                .zIndex(6f)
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
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                )
            }
        }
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

    if (state.isQuickActionsSheetOpen) {
        QuickActionsSheet(
            pageTitle = state.pageTitle,
            isBookmarked = state.isCurrentBookmarked,
            desktopModeEnabled = state.prefs.desktopModeEnabled,
            teluguFilterEnabled = state.prefs.teluguFilterEnabled,
            preferredPlayer = state.prefs.preferredPlayer,
            streamQualityMode = state.prefs.streamQualityMode,
            detectedStreams = state.detectedStreams,
            bestDetectedStream = state.bestDetectedStream,
            onSelectPreferredPlayer = viewModel::setPreferredPlayer,
            onSelectStreamQualityMode = viewModel::setStreamQualityMode,
            onLaunchExternalPlayer = { stream, player ->
                viewModel.pauseInAppVideo()
                val result = ExternalPlayerLauncher.launchWithPlayer(
                    context = context,
                    stream = stream,
                    episodeTitle = state.pageTitle,
                    preferredPlayer = player
                )
                if (!result.launched) {
                    viewModel.showStatusBanner("Install VLC, MX Player, or Nova to open externally")
                } else if (result.usedFallbackChooser) {
                    viewModel.showStatusBanner("${result.targetLabel} not installed — choose a player")
                }
            },
            onCopyStreamUrl = { url ->
                ExternalPlayerLauncher.copyStreamUrl(context, url)
                viewModel.showStatusBanner("Stream URL copied")
            },
            onRescanVideoStream = viewModel::scanVideoStream,
            onOpenExternalBrowser = { openSafeExternalUrl(context, state.currentUrl) },
            onToggleBookmark = viewModel::toggleCurrentBookmark,
            onReloadPage = viewModel::reloadWebView,
            onToggleDesktopMode = viewModel::setDesktopModeEnabled,
            onToggleTeluguFilter = viewModel::setTeluguFilterEnabled,
            onQuickOpenUrl = viewModel::openOfficialWebPage,
            onDismiss = viewModel::closeQuickActionsSheet
        )
    }
}

@Composable
private fun OfficialWebTopBar(
    state: MainUiState,
    onReturnHome: () -> Unit,
    onOpenShields: () -> Unit,
    onOpenQuickActions: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onReturnHome,
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("web_return_home_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Home")
                }

                Spacer(modifier = Modifier.width(12.dp))

                Text(
                    text = state.pageTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (state.prefs.shieldsEnabled) {
                        MaterialTheme.colorScheme.secondaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .clip(RoundedCornerShape(50))
                        .clickable(onClick = onOpenShields)
                        .testTag("open_shields_sheet_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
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

                IconButton(
                    onClick = onOpenQuickActions,
                    modifier = Modifier
                        .tvFocusRing(CircleShape)
                        .testTag("open_quick_actions_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Player and page options",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (state.isWebLoading) {
                LinearProgressIndicator(
                    progress = { state.loadProgress.coerceIn(5, 100) / 100f },
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                )
            }
        }
    }
}

@Composable
private fun DrmUnavailableBanner(
    onOpenBrowser: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 6.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "This device lacks Widevine DRM. Free streams play here; DRM episodes require a certified phone/TV or Chrome.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(8.dp))
            IconButton(
                onClick = onOpenBrowser,
                modifier = Modifier.testTag("drm_notice_open_browser")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                    contentDescription = stringResource(R.string.cd_open_external),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = onDismiss,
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

@Composable
private fun WebErrorOverlay(
    message: String,
    onRetry: () -> Unit,
    onBackHome: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.96f))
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
                text = "Unable to load episode",
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("retry_webview_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Retry")
                }
                Button(
                    onClick = onBackHome,
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("error_back_home_button")
                ) {
                    Text("Back to Home")
                }
            }
        }
    }
}

private fun openSafeExternalUrl(context: Context, url: String) {
    if (!Zee5UrlGuard.isPrimaryZee5Host(url)) return
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
}
