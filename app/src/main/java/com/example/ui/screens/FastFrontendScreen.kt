package com.example.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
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
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.ExternalPlayerLauncher
import com.example.data.ExtractedZee5Link
import com.example.data.OfficialSerialEntry
import com.example.data.PreferredVideoPlayer
import com.example.data.ShieldLevel
import com.example.data.StreamQualityMode
import com.example.data.Zee5Catalog
import com.example.ui.FrontendTab
import com.example.ui.MainUiState
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.tv.tvFocusRing

/**
 * Lightweight, blazing-fast, elder-friendly native frontend for official ZEE5 Telugu Serials.
 * Runs 100% natively (zero WebView overhead while browsing!) across Android TV, Tablets, and Phones.
 */
@Composable
fun FastFrontendScreen(
    state: MainUiState,
    isHardwareTv: Boolean,
    isWideScreen: Boolean,
    onSelectTab: (FrontendTab) -> Unit,
    onSelectSerial: (OfficialSerialEntry) -> Unit,
    onPlayLatestEpisode: () -> Unit,
    onPlayEpisode: (ExtractedZee5Link) -> Unit,
    onResumeLastWatched: () -> Unit,
    onRefreshEpisodes: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSubmitOfficialSearch: (String) -> Unit,
    onOpenOfficialWeb: (url: String, title: String) -> Unit,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onSetShieldsEnabled: (Boolean) -> Unit,
    onSelectShieldLevel: (ShieldLevel) -> Unit,
    onClearSiteData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val useSideRail = isHardwareTv || isWideScreen
    val primaryPlayFocus = remember { FocusRequester() }

    LaunchedEffect(state.selectedTab, isHardwareTv) {
        if (isHardwareTv && state.selectedTab == FrontendTab.HOME) {
            runCatching { primaryPlayFocus.requestFocus() }
        }
    }

    if (useSideRail) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .statusBarsPadding()
                .padding(
                    horizontal = if (isHardwareTv) 28.dp else 16.dp,
                    vertical = if (isHardwareTv) 20.dp else 12.dp
                )
        ) {
            FrontendSideRail(
                selectedTab = state.selectedTab,
                shieldsEnabled = state.prefs.shieldsEnabled,
                onSelectTab = onSelectTab
            )
            Spacer(modifier = Modifier.width(20.dp))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                FrontendTabBody(
                    state = state,
                    isWideLayout = true,
                    primaryPlayFocus = primaryPlayFocus,
                    onSelectSerial = onSelectSerial,
                    onPlayLatestEpisode = onPlayLatestEpisode,
                    onPlayEpisode = onPlayEpisode,
                    onResumeLastWatched = onResumeLastWatched,
                    onRefreshEpisodes = onRefreshEpisodes,
                    onSearchQueryChange = onSearchQueryChange,
                    onSubmitOfficialSearch = onSubmitOfficialSearch,
                    onOpenOfficialWeb = onOpenOfficialWeb,
                    onSelectPreferredPlayer = onSelectPreferredPlayer,
                    onSelectStreamQualityMode = onSelectStreamQualityMode,
                    onSetShieldsEnabled = onSetShieldsEnabled,
                    onSelectShieldLevel = onSelectShieldLevel,
                    onClearSiteData = onClearSiteData
                )
            }
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(ObsidianBg)
                .statusBarsPadding()
        ) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                FrontendTabBody(
                    state = state,
                    isWideLayout = false,
                    primaryPlayFocus = primaryPlayFocus,
                    onSelectSerial = onSelectSerial,
                    onPlayLatestEpisode = onPlayLatestEpisode,
                    onPlayEpisode = onPlayEpisode,
                    onResumeLastWatched = onResumeLastWatched,
                    onRefreshEpisodes = onRefreshEpisodes,
                    onSearchQueryChange = onSearchQueryChange,
                    onSubmitOfficialSearch = onSubmitOfficialSearch,
                    onOpenOfficialWeb = onOpenOfficialWeb,
                    onSelectPreferredPlayer = onSelectPreferredPlayer,
                    onSelectStreamQualityMode = onSelectStreamQualityMode,
                    onSetShieldsEnabled = onSetShieldsEnabled,
                    onSelectShieldLevel = onSelectShieldLevel,
                    onClearSiteData = onClearSiteData
                )
            }

            FrontendBottomBar(
                selectedTab = state.selectedTab,
                onSelectTab = onSelectTab
            )
        }
    }
}

@Composable
private fun FrontendTabBody(
    state: MainUiState,
    isWideLayout: Boolean,
    primaryPlayFocus: FocusRequester,
    onSelectSerial: (OfficialSerialEntry) -> Unit,
    onPlayLatestEpisode: () -> Unit,
    onPlayEpisode: (ExtractedZee5Link) -> Unit,
    onResumeLastWatched: () -> Unit,
    onRefreshEpisodes: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSubmitOfficialSearch: (String) -> Unit,
    onOpenOfficialWeb: (url: String, title: String) -> Unit,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onSetShieldsEnabled: (Boolean) -> Unit,
    onSelectShieldLevel: (ShieldLevel) -> Unit,
    onClearSiteData: () -> Unit
) {
    when (state.selectedTab) {
        FrontendTab.HOME -> HomeTabContent(
            state = state,
            isWideLayout = isWideLayout,
            primaryPlayFocus = primaryPlayFocus,
            onSelectSerial = onSelectSerial,
            onPlayLatestEpisode = onPlayLatestEpisode,
            onPlayEpisode = onPlayEpisode,
            onResumeLastWatched = onResumeLastWatched,
            onRefreshEpisodes = onRefreshEpisodes,
            onOpenOfficialWeb = onOpenOfficialWeb
        )

        FrontendTab.SERIALS -> SerialsTabContent(
            selectedSerial = state.selectedSerial,
            serials = state.filteredCatalogSerials,
            searchQuery = state.serialSearchQuery,
            onSearchQueryChange = onSearchQueryChange,
            onSubmitOfficialSearch = onSubmitOfficialSearch,
            onSelectSerial = onSelectSerial
        )

        FrontendTab.SETTINGS -> SettingsTabContent(
            state = state,
            onResumeLastWatched = onResumeLastWatched,
            onSelectPreferredPlayer = onSelectPreferredPlayer,
            onSelectStreamQualityMode = onSelectStreamQualityMode,
            onSetShieldsEnabled = onSetShieldsEnabled,
            onSelectShieldLevel = onSelectShieldLevel,
            onOpenOfficialWeb = onOpenOfficialWeb,
            onClearSiteData = onClearSiteData
        )
    }
}

@Composable
private fun HomeTabContent(
    state: MainUiState,
    isWideLayout: Boolean,
    primaryPlayFocus: FocusRequester,
    onSelectSerial: (OfficialSerialEntry) -> Unit,
    onPlayLatestEpisode: () -> Unit,
    onPlayEpisode: (ExtractedZee5Link) -> Unit,
    onResumeLastWatched: () -> Unit,
    onRefreshEpisodes: () -> Unit,
    onOpenOfficialWeb: (url: String, title: String) -> Unit
) {
    val show = state.selectedSerial
    val latest = state.preferredLatestEpisode
    val hasResume = state.prefs.lastWatchedUrl.contains("/0-1-")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = if (isWideLayout) 6.dp else 16.dp,
            vertical = if (isWideLayout) 6.dp else 14.dp
        ),
        verticalArrangement = Arrangement.spacedBy(if (isWideLayout) 22.dp else 18.dp)
    ) {
        // 1. Clean Hero Banner with Giant 1-Tap Play Latest Episode Button
        item(key = "hero_stage") {
            HeroShowCard(
                show = show,
                latestEpisode = latest,
                hasResume = hasResume,
                activePlayerLabel = if (state.prefs.preferredPlayer.isExternal) {
                    state.prefs.preferredPlayer.shortLabel
                } else {
                    null
                },
                isWideLayout = isWideLayout,
                primaryPlayFocus = primaryPlayFocus,
                onPlayLatest = onPlayLatestEpisode,
                onResume = onResumeLastWatched,
                onRefresh = onRefreshEpisodes
            )
        }

        // 2. Instant 1-Tap Serial Switcher Row (Telugu + English)
        item(key = "quick_serial_pills") {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = 2.dp, vertical = 2.dp)
            ) {
                items(
                    items = Zee5Catalog.officialTeluguSerials.filter { it.isDirectSeriesPage && it.zee5ShowId != null },
                    key = { it.id }
                ) { serial ->
                    val isSelected = serial.id == show.id
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
                        border = BorderStroke(
                            width = if (isSelected) 0.dp else 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .tvFocusRing(RoundedCornerShape(16.dp), focusedScale = 1.05f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectSerial(serial) }
                            .testTag("quick_serial_${serial.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = serial.teluguTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = serial.title,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                } else {
                                    Color.White
                                }
                            )
                        }
                    }
                }
            }
        }

        // 3. Section Header: Full Episodes
        item(key = "episodes_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${show.title} • Full Episodes",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                IconButton(
                    onClick = onRefreshEpisodes,
                    modifier = Modifier
                        .tvFocusRing(CircleShape)
                        .testTag("refresh_episodes_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh episodes",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        // 4. Episodes Presentation (Horizontal TV Cards on Wide/TV, Clean Spacious Cards on Phone)
        when {
            state.isFetchingCatalog && state.showEpisodes.isEmpty() -> {
                item(key = "episodes_shimmer") {
                    EpisodeSkeletonSection(isWideLayout = isWideLayout)
                }
            }

            state.showEpisodes.isEmpty() -> {
                item(key = "episodes_empty_fallback") {
                    EmptyEpisodesFallbackCard(
                        show = show,
                        message = state.catalogMessage,
                        onRetry = onRefreshEpisodes,
                        onOpenZee5 = { onOpenOfficialWeb(show.url, show.title) }
                    )
                }
            }

            isWideLayout -> {
                item(key = "tv_episodes_carousel") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        items(state.showEpisodes, key = { it.url }) { episode ->
                            WideEpisodeCard(
                                episode = episode,
                                onClick = { onPlayEpisode(episode) }
                            )
                        }
                    }
                }
            }

            else -> {
                items(state.showEpisodes, key = { it.url }) { episode ->
                    PhoneEpisodeRowCard(
                        episode = episode,
                        onClick = { onPlayEpisode(episode) }
                    )
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun HeroShowCard(
    show: OfficialSerialEntry,
    latestEpisode: ExtractedZee5Link?,
    hasResume: Boolean,
    activePlayerLabel: String?,
    isWideLayout: Boolean,
    primaryPlayFocus: FocusRequester,
    onPlayLatest: () -> Unit,
    onResume: () -> Unit,
    onRefresh: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .fillMaxWidth()
            .height(if (isWideLayout) 236.dp else 218.dp)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (!latestEpisode?.thumbnailUrl.isNullOrBlank()) {
                AsyncImage(
                    model = latestEpisode?.thumbnailUrl,
                    contentDescription = show.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.hero_telugu_drama_stage_1797073196572),
                    contentDescription = show.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                ObsidianBg.copy(alpha = 0.96f),
                                ObsidianBg.copy(alpha = 0.78f),
                                ObsidianBg.copy(alpha = 0.25f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isWideLayout) 24.dp else 18.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.secondary
                    ) {
                        Text(
                            text = "ZEE TELUGU",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (activePlayerLabel != null) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = "Player: $activePlayerLabel",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                Column {
                    Text(
                        text = show.teluguTitle,
                        style = if (isWideLayout) MaterialTheme.typography.titleLarge else MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = show.title,
                        style = if (isWideLayout) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (latestEpisode != null) {
                        Text(
                            text = latestEpisode.subtitle.ifBlank { latestEpisode.title },
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Button(
                            onClick = onPlayLatest,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                            modifier = Modifier
                                .focusRequester(primaryPlayFocus)
                                .tvFocusRing(RoundedCornerShape(50), focusedScale = 1.06f)
                                .testTag("hero_play_latest_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Play Latest Episode",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        if (hasResume) {
                            OutlinedButton(
                                onClick = onResume,
                                border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.6f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier
                                    .tvFocusRing(RoundedCornerShape(50), focusedScale = 1.05f)
                                    .testTag("hero_resume_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.History,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Resume")
                            }
                        } else if (isWideLayout) {
                            OutlinedButton(
                                onClick = onRefresh,
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WideEpisodeCard(
    episode: ExtractedZee5Link,
    onClick: () -> Unit
) {
    val isBeforeTv = episode.badgeText.contains("Before TV", ignoreCase = true)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(276.dp)
            .tvFocusRing(RoundedCornerShape(18.dp), focusedScale = 1.06f, borderWidthDp = 3.5f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("episode_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.thumbnailUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Black.copy(alpha = 0.1f), Color.Black.copy(alpha = 0.55f))
                            )
                        )
                )
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                )
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isBeforeTv) MaterialTheme.colorScheme.secondary else VerifiedEmerald,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    Text(
                        text = if (isBeforeTv) "BEFORE TV" else "FULL EPISODE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.Black,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = episode.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneEpisodeRowCard(
    episode: ExtractedZee5Link,
    onClick: () -> Unit
) {
    val isBeforeTv = episode.badgeText.contains("Before TV", ignoreCase = true)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(RoundedCornerShape(18.dp))
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("episode_card")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(136.dp)
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.thumbnailUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.25f))
                )
                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (isBeforeTv) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                    } else {
                        VerifiedEmerald.copy(alpha = 0.18f)
                    }
                ) {
                    Text(
                        text = if (isBeforeTv) "BEFORE TV" else "FULL EPISODE",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isBeforeTv) MaterialTheme.colorScheme.secondary else VerifiedEmerald,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                    text = episode.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (episode.subtitle.isNotBlank()) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = episode.subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeSkeletonSection(isWideLayout: Boolean) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.72f,
        animationSpec = infiniteRepeatable(
            animation = tween(750),
            repeatMode = RepeatMode.Reverse
        ),
        label = "shimmer_alpha"
    )

    if (isWideLayout) {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            items(4) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
                    modifier = Modifier
                        .width(276.dp)
                        .height(215.dp)
                ) {}
            }
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(4) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(98.dp)
                ) {}
            }
        }
    }
}

@Composable
private fun EmptyEpisodesFallbackCard(
    show: OfficialSerialEntry,
    message: String?,
    onRetry: () -> Unit,
    onOpenZee5: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Text(
                text = message ?: "Tap Open on ZEE5 to watch ${show.title}",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRetry,
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Retry")
                }
                OutlinedButton(
                    onClick = onOpenZee5,
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Open on ZEE5")
                }
            }
        }
    }
}

@Composable
private fun SerialsTabContent(
    selectedSerial: OfficialSerialEntry,
    serials: List<OfficialSerialEntry>,
    searchQuery: String,
    onSearchQueryChange: (String) -> Unit,
    onSubmitOfficialSearch: (String) -> Unit,
    onSelectSerial: (OfficialSerialEntry) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text(
            text = "Telugu Serials • తెలుగు సీరియల్స్",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = onSearchQueryChange,
            placeholder = { Text("Search any Telugu serial...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { onSearchQueryChange("") }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { onSubmitOfficialSearch(searchQuery) }),
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("serials_search_input")
        )

        Spacer(modifier = Modifier.height(14.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 210.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(bottom = 16.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(serials, key = { it.id }) { serial ->
                val isActive = serial.id == selectedSerial.id
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = if (isActive) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        width = if (isActive) 2.dp else 1.dp,
                        color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusRing(RoundedCornerShape(18.dp), focusedScale = 1.05f)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable { onSelectSerial(serial) }
                        .testTag("serial_card_${serial.id}")
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = serial.teluguTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = serial.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = serial.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    state: MainUiState,
    onResumeLastWatched: () -> Unit,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onSetShieldsEnabled: (Boolean) -> Unit,
    onSelectShieldLevel: (ShieldLevel) -> Unit,
    onOpenOfficialWeb: (url: String, title: String) -> Unit,
    onClearSiteData: () -> Unit
) {
    val context = LocalContext.current
    val installedPlayers = remember(context) {
        PreferredVideoPlayer.entries.associateWith {
            ExternalPlayerLauncher.isPlayerInstalled(context, it)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Video Player Picker
        item {
            SimpleSettingsCard(title = "Video Player", icon = Icons.Rounded.Cast) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(PreferredVideoPlayer.entries) { player ->
                        val selected = state.prefs.preferredPlayer == player
                        val installed = installedPlayers[player] == true
                        SimpleChoiceTile(
                            title = player.shortLabel,
                            subtitle = when {
                                player == PreferredVideoPlayer.BUILT_IN -> "Default"
                                player == PreferredVideoPlayer.ASK_EVERY_TIME -> "Chooser"
                                installed -> "Installed"
                                else -> "Install"
                            },
                            selected = selected,
                            onClick = { onSelectPreferredPlayer(player) },
                            testTag = "settings_player_${player.name.lowercase()}"
                        )
                    }
                }
            }
        }

        // Stream Quality Mode (Auto default)
        item {
            SimpleSettingsCard(title = "Stream Quality (Auto Default)", icon = Icons.Rounded.Tv) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(StreamQualityMode.entries) { mode ->
                        SimpleChoiceTile(
                            title = mode.label,
                            subtitle = if (mode == StreamQualityMode.AUTO) "Recommended" else "Manual",
                            selected = state.prefs.streamQualityMode == mode,
                            onClick = { onSelectStreamQualityMode(mode) },
                            testTag = "settings_quality_${mode.name.lowercase()}"
                        )
                    }
                }
            }
        }

        // Ad Blocker
        item {
            SimpleSettingsCard(title = "Ad Blocker (Shields)", icon = Icons.Rounded.GppGood) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        SimpleChoiceTile(
                            title = "Aggressive",
                            subtitle = "Blocks Video Ads",
                            selected = state.prefs.shieldsEnabled && state.prefs.shieldLevel == ShieldLevel.AGGRESSIVE,
                            onClick = {
                                onSetShieldsEnabled(true)
                                onSelectShieldLevel(ShieldLevel.AGGRESSIVE)
                            },
                            testTag = "settings_shields_aggressive"
                        )
                    }
                    item {
                        SimpleChoiceTile(
                            title = "Standard",
                            subtitle = "Banners Only",
                            selected = state.prefs.shieldsEnabled && state.prefs.shieldLevel == ShieldLevel.STANDARD,
                            onClick = {
                                onSetShieldsEnabled(true)
                                onSelectShieldLevel(ShieldLevel.STANDARD)
                            },
                            testTag = "settings_shields_standard"
                        )
                    }
                    item {
                        SimpleChoiceTile(
                            title = "Off",
                            subtitle = "Disabled",
                            selected = !state.prefs.shieldsEnabled,
                            onClick = { onSetShieldsEnabled(false) },
                            testTag = "settings_shields_off"
                        )
                    }
                }
            }
        }

        // Official ZEE5 Account / Resume Actions
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = { onOpenOfficialWeb(Zee5Catalog.JAGADHATRI_SERIES_URL, "Official ZEE5") },
                    modifier = Modifier
                        .weight(1f)
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("settings_open_zee5_web")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ZEE5 Sign In / Web")
                }

                OutlinedButton(
                    onClick = onClearSiteData,
                    modifier = Modifier
                        .tvFocusRing(RoundedCornerShape(50))
                        .testTag("settings_clear_cache")
                ) {
                    Text("Clear Cache")
                }
            }
        }

        if (state.prefs.lastWatchedUrl.contains("/0-1-")) {
            item {
                OutlinedButton(
                    onClick = onResumeLastWatched,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.Rounded.History, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Resume: ${state.prefs.lastWatchedTitle}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(12.dp)) }
    }
}

@Composable
private fun SimpleSettingsCard(
    title: String,
    icon: ImageVector,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SimpleChoiceTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .tvFocusRing(RoundedCornerShape(14.dp), focusedScale = 1.05f)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
            }
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
        }
    }
}

@Composable
private fun FrontendSideRail(
    selectedTab: FrontendTab,
    shieldsEnabled: Boolean,
    onSelectTab: (FrontendTab) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .width(152.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tv,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(26.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "తెలుగు TV",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                SideRailItem(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    selected = selectedTab == FrontendTab.HOME,
                    onClick = { onSelectTab(FrontendTab.HOME) },
                    testTag = "rail_home"
                )
                SideRailItem(
                    label = "Serials",
                    icon = Icons.Rounded.LiveTv,
                    selected = selectedTab == FrontendTab.SERIALS,
                    onClick = { onSelectTab(FrontendTab.SERIALS) },
                    testTag = "rail_serials"
                )
                SideRailItem(
                    label = "Settings",
                    icon = Icons.Rounded.Settings,
                    selected = selectedTab == FrontendTab.SETTINGS,
                    onClick = { onSelectTab(FrontendTab.SETTINGS) },
                    testTag = "rail_settings"
                )
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GppGood,
                        contentDescription = null,
                        tint = if (shieldsEnabled) VerifiedEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (shieldsEnabled) "Ads Blocked" else "Ads On",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun SideRailItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(RoundedCornerShape(16.dp), focusedScale = 1.05f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else Color.White
            )
        }
    }
}

@Composable
private fun FrontendBottomBar(
    selectedTab: FrontendTab,
    onSelectTab: (FrontendTab) -> Unit
) {
    NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationBarItem(
            selected = selectedTab == FrontendTab.HOME,
            onClick = { onSelectTab(FrontendTab.HOME) },
            icon = { Icon(Icons.Rounded.Home, contentDescription = "Home") },
            label = { Text("Home") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_home")
        )
        NavigationBarItem(
            selected = selectedTab == FrontendTab.SERIALS,
            onClick = { onSelectTab(FrontendTab.SERIALS) },
            icon = { Icon(Icons.Rounded.LiveTv, contentDescription = "Serials") },
            label = { Text("Serials") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_serials")
        )
        NavigationBarItem(
            selected = selectedTab == FrontendTab.SETTINGS,
            onClick = { onSelectTab(FrontendTab.SETTINGS) },
            icon = { Icon(Icons.Rounded.Settings, contentDescription = "Settings") },
            label = { Text("Settings") },
            colors = NavigationBarItemDefaults.colors(
                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                indicatorColor = MaterialTheme.colorScheme.primary
            ),
            modifier = Modifier.testTag("nav_settings")
        )
    }
}
