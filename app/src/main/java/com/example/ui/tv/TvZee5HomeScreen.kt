package com.example.ui.tv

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.example.ui.MainUiState
import com.example.ui.TvDestination
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.VerifiedEmerald

/**
 * Elder-friendly ZEE5-TV-style Living Room interface designed for effortless 10-foot D-pad remote
 * navigation: giant Focus rings, 1-click "Play Latest Episode", real official ZEE5 episode thumbnails,
 * and big Telugu + English serial posters.
 */
@Composable
fun TvZee5HomeExperience(
    state: MainUiState,
    isHardwareTv: Boolean,
    onSelectTvDestination: (TvDestination) -> Unit,
    onSelectShow: (OfficialSerialEntry) -> Unit,
    onPlayLatestEpisode: () -> Unit,
    onPlayEpisode: (ExtractedZee5Link) -> Unit,
    onResumeLastWatched: () -> Unit,
    onRefreshEpisodes: () -> Unit,
    onOpenFullWebMode: () -> Unit,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onSetShieldsEnabled: (Boolean) -> Unit,
    onSelectShieldLevel: (ShieldLevel) -> Unit,
    onToggleEasyTvModeOnPhone: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val primaryPlayFocusRequester = remember { FocusRequester() }

    LaunchedEffect(state.tvDestination) {
        if (state.tvDestination == TvDestination.HOME) {
            runCatching { primaryPlayFocusRequester.requestFocus() }
        }
    }

    Row(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .padding(
                horizontal = if (isHardwareTv) 28.dp else 12.dp,
                vertical = if (isHardwareTv) 20.dp else 12.dp
            )
    ) {
        // Left ZEE5-TV-style Navigation Rail (4 large unmistakable destinations)
        TvSideNavRail(
            selected = state.tvDestination,
            shieldsEnabled = state.prefs.shieldsEnabled,
            totalBlocked = state.totalBlockedCount,
            onSelect = onSelectTvDestination
        )

        Spacer(modifier = Modifier.width(20.dp))

        // Main 10-foot Cinema Content Pane
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            when (state.tvDestination) {
                TvDestination.HOME -> TvHomeContent(
                    state = state,
                    playFocusRequester = primaryPlayFocusRequester,
                    onPlayLatestEpisode = onPlayLatestEpisode,
                    onResumeLastWatched = onResumeLastWatched,
                    onPlayEpisode = onPlayEpisode,
                    onSelectShow = onSelectShow,
                    onRefreshEpisodes = onRefreshEpisodes,
                    onOpenFullWebMode = onOpenFullWebMode
                )

                TvDestination.SERIALS -> TvSerialsGridContent(
                    selectedShow = state.selectedTvSerial,
                    serials = Zee5Catalog.officialTeluguSerials,
                    onSelectShow = onSelectShow
                )

                TvDestination.SAVED -> TvSavedContent(
                    state = state,
                    onResumeLastWatched = onResumeLastWatched,
                    onOpenSavedUrl = { url, title ->
                        onPlayEpisode(
                            ExtractedZee5Link(
                                title = title,
                                url = url,
                                type = com.example.data.ExtractedItemType.EPISODE,
                                badgeText = "Saved"
                            )
                        )
                    }
                )

                TvDestination.SETTINGS -> TvSimpleSettingsContent(
                    state = state,
                    isHardwareTv = isHardwareTv,
                    onSelectPreferredPlayer = onSelectPreferredPlayer,
                    onSelectStreamQualityMode = onSelectStreamQualityMode,
                    onSetShieldsEnabled = onSetShieldsEnabled,
                    onSelectShieldLevel = onSelectShieldLevel,
                    onOpenFullWebMode = onOpenFullWebMode,
                    onExitEasyTvMode = { onToggleEasyTvModeOnPhone(false) }
                )
            }
        }
    }
}

@Composable
private fun TvSideNavRail(
    selected: TvDestination,
    shieldsEnabled: Boolean,
    totalBlocked: Int,
    onSelect: (TvDestination) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
        modifier = Modifier
            .width(156.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Brand Mark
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
                    Column {
                        Text(
                            text = "తెలుగు TV",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "ZEE5",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                TvRailButton(
                    label = "Home",
                    icon = Icons.Rounded.Home,
                    selected = selected == TvDestination.HOME,
                    onClick = { onSelect(TvDestination.HOME) },
                    testTag = "tv_rail_home"
                )
                TvRailButton(
                    label = "Serials",
                    icon = Icons.Rounded.LiveTv,
                    selected = selected == TvDestination.SERIALS,
                    onClick = { onSelect(TvDestination.SERIALS) },
                    testTag = "tv_rail_serials"
                )
                TvRailButton(
                    label = "Saved",
                    icon = Icons.Rounded.Bookmark,
                    selected = selected == TvDestination.SAVED,
                    onClick = { onSelect(TvDestination.SAVED) },
                    testTag = "tv_rail_saved"
                )
                TvRailButton(
                    label = "Settings",
                    icon = Icons.Rounded.Settings,
                    selected = selected == TvDestination.SETTINGS,
                    onClick = { onSelect(TvDestination.SETTINGS) },
                    testTag = "tv_rail_settings"
                )
            }

            // Quiet Ad-Shields status pill at bottom of rail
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
                    Column {
                        Text(
                            text = if (shieldsEnabled) "Ads Blocked" else "Ads Allowed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (totalBlocked > 0) {
                            Text(
                                text = "$totalBlocked stopped",
                                style = MaterialTheme.typography.labelSmall,
                                color = VerifiedEmerald
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TvRailButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            Color.Transparent
        },
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusRing(RoundedCornerShape(16.dp), focusedScale = 1.04f)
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
                tint = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(22.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
        }
    }
}

@Composable
private fun TvHomeContent(
    state: MainUiState,
    playFocusRequester: FocusRequester,
    onPlayLatestEpisode: () -> Unit,
    onResumeLastWatched: () -> Unit,
    onPlayEpisode: (ExtractedZee5Link) -> Unit,
    onSelectShow: (OfficialSerialEntry) -> Unit,
    onRefreshEpisodes: () -> Unit,
    onOpenFullWebMode: () -> Unit
) {
    val show = state.selectedTvSerial
    val episodes = state.tvShowEpisodes
    val latestEpisode = state.preferredLatestEpisode
    val hasResumeEpisode = state.prefs.lastWatchedUrl.contains("/0-1-")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 24.dp)
    ) {
        // 1. ZEE5-Style Giant Hero Stage Banner
        item(key = "tv_hero_banner") {
            Surface(
                shape = RoundedCornerShape(24.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(235.dp)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Use latest official ZEE5 episode thumbnail if loaded, else atmospheric stage art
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

                    // Rich cinema gradient scrim for effortless 10-foot reading
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        ObsidianBg.copy(alpha = 0.96f),
                                        ObsidianBg.copy(alpha = 0.80f),
                                        ObsidianBg.copy(alpha = 0.32f)
                                    )
                                )
                            )
                    )

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(24.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.secondary
                            ) {
                                Text(
                                    text = "ZEE TELUGU • ${show.badge.uppercase()}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            if (state.prefs.preferredPlayer.isExternal) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.tertiaryContainer
                                ) {
                                    Text(
                                        text = "Player: ${state.prefs.preferredPlayer.shortLabel}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }

                        Column {
                            Text(
                                text = "${show.title}  •  ${show.teluguTitle}",
                                style = MaterialTheme.typography.headlineLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = latestEpisode?.let { "Up Next: ${it.title}" } ?: show.subtitle,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White.copy(alpha = 0.88f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // GIANT 1-CLICK PLAY BUTTON (Auto-focused when TV app opens!)
                                Button(
                                    onClick = onPlayLatestEpisode,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .focusRequester(playFocusRequester)
                                        .tvFocusRing(RoundedCornerShape(50), focusedScale = 1.06f)
                                        .testTag("tv_hero_play_latest_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (latestEpisode != null) "Play Latest Episode" else "Open ${show.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }

                                if (hasResumeEpisode) {
                                    OutlinedButton(
                                        onClick = onResumeLastWatched,
                                        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.65f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
                                        modifier = Modifier
                                            .tvFocusRing(RoundedCornerShape(50), focusedScale = 1.05f)
                                            .testTag("tv_hero_resume_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.History,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Continue",
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = onRefreshEpisodes,
                                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                                    modifier = Modifier
                                        .tvFocusRing(RoundedCornerShape(50), focusedScale = 1.05f)
                                        .testTag("tv_hero_refresh_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Refresh episodes",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 2. Live Official ZEE5 Full Episodes Row (Easy Left/Right Remote Navigation)
        item(key = "tv_episodes_row_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${show.title} — Full Episodes (${episodes.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    if (state.isLoading) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                strokeWidth = 2.5.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Loading from ZEE5...",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (episodes.isEmpty()) {
                    TvEmptyEpisodesRow(
                        showTitle = show.title,
                        isLoading = state.isLoading,
                        onRefresh = onRefreshEpisodes,
                        onOpenWeb = onOpenFullWebMode
                    )
                } else {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                    ) {
                        items(episodes, key = { it.url }) { episode ->
                            TvEpisodeCard(
                                episode = episode,
                                onClick = { onPlayEpisode(episode) }
                            )
                        }
                    }
                }
            }
        }

        // 3. Telugu Serials Switcher Row (Pick any Zee Telugu serial with 1 click)
        item(key = "tv_serials_row_section") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Telugu Serials  •  తెలుగు సీరియల్స్",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
                ) {
                    items(Zee5Catalog.officialTeluguSerials, key = { it.id }) { serial ->
                        TvSerialPosterCard(
                            serial = serial,
                            isActive = serial.id == show.id,
                            onClick = { onSelectShow(serial) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvEpisodeCard(
    episode: ExtractedZee5Link,
    onClick: () -> Unit
) {
    val isBeforeTv = episode.badgeText.contains("Before TV", ignoreCase = true)
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .width(268.dp)
            .tvFocusRing(RoundedCornerShape(18.dp), focusedScale = 1.06f, borderWidthDp = 3.5f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("tv_episode_card")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.surfaceVariant
                            )
                        )
                    )
            ) {
                if (!episode.thumbnailUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = episode.thumbnailUrl,
                        contentDescription = episode.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                // Subtle bottom scrim + centered Play emblem
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Black.copy(alpha = 0.55f)
                                )
                            )
                        )
                )

                Icon(
                    imageVector = Icons.Rounded.PlayCircle,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(46.dp)
                )

                // Top-left Full Episode / Before TV badge
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = if (isBeforeTv) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.92f)
                    } else {
                        VerifiedEmerald.copy(alpha = 0.92f)
                    },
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

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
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
private fun TvSerialPosterCard(
    serial: OfficialSerialEntry,
    isActive: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
            .width(220.dp)
            .tvFocusRing(RoundedCornerShape(18.dp), focusedScale = 1.06f, borderWidthDp = 3.5f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("tv_serial_card_${serial.id}")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = CircleShape,
                    color = if (isActive) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = if (isActive) "NOW OPEN" else serial.badge,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isActive) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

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
            Spacer(modifier = Modifier.height(4.dp))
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

@Composable
private fun TvEmptyEpisodesRow(
    showTitle: String,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onOpenWeb: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isLoading) {
                        "Fetching latest $showTitle episodes from ZEE5..."
                    } else {
                        "No episode cards loaded yet for $showTitle"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Press Reload Episodes, or open the official ZEE5 page directly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onRefresh,
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Reload")
                }
                OutlinedButton(
                    onClick = onOpenWeb,
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("ZEE5 Page")
                }
            }
        }
    }
}

@Composable
private fun TvSerialsGridContent(
    selectedShow: OfficialSerialEntry,
    serials: List<OfficialSerialEntry>,
    onSelectShow: (OfficialSerialEntry) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Text(
            text = "All Telugu Serials  •  తెలుగు సీరియల్స్",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "Select any serial to see its latest full episodes in one click.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(16.dp))

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 230.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(6.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            items(serials, key = { it.id }) { serial ->
                TvSerialPosterCard(
                    serial = serial,
                    isActive = serial.id == selectedShow.id,
                    onClick = { onSelectShow(serial) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun TvSavedContent(
    state: MainUiState,
    onResumeLastWatched: () -> Unit,
    onOpenSavedUrl: (url: String, title: String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(6.dp)
    ) {
        item {
            Text(
                text = "Continue Watching & Saved",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusRing(RoundedCornerShape(20.dp))
                    .clip(RoundedCornerShape(20.dp))
                    .clickable(onClick = onResumeLastWatched)
            ) {
                Row(
                    modifier = Modifier.padding(22.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "LAST WATCHED",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = state.prefs.lastWatchedTitle,
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                    }
                    Button(
                        onClick = onResumeLastWatched,
                        contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play Now", style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        if (state.prefs.bookmarks.isEmpty()) {
            item {
                Text(
                    text = "No saved episodes yet. Your last watched episode is always saved automatically above.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            items(state.prefs.bookmarks, key = { it.url }) { bookmark ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusRing(RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenSavedUrl(bookmark.url, bookmark.title) }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Text(
                            text = bookmark.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSimpleSettingsContent(
    state: MainUiState,
    isHardwareTv: Boolean,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onSetShieldsEnabled: (Boolean) -> Unit,
    onSelectShieldLevel: (ShieldLevel) -> Unit,
    onOpenFullWebMode: () -> Unit,
    onExitEasyTvMode: () -> Unit
) {
    val context = LocalContext.current
    val installedPlayers = remember(context) {
        PreferredVideoPlayer.entries.associateWith {
            ExternalPlayerLauncher.isPlayerInstalled(context, it)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(6.dp)
    ) {
        item {
            Text(
                text = "TV Settings",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        // Video Player Picker
        item {
            TvSettingsSection(title = "Video Player (In-App or VLC / MX / Nova)", icon = Icons.Rounded.Cast) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(PreferredVideoPlayer.entries) { player ->
                        val selected = state.prefs.preferredPlayer == player
                        val installed = installedPlayers[player] == true
                        TvOptionTile(
                            title = player.shortLabel,
                            subtitle = if (player.isExternal && player != PreferredVideoPlayer.ASK_EVERY_TIME) {
                                if (installed) "Installed" else "Not Installed"
                            } else {
                                if (player == PreferredVideoPlayer.BUILT_IN) "Default" else "Chooser"
                            },
                            selected = selected,
                            onClick = { onSelectPreferredPlayer(player) }
                        )
                    }
                }
            }
        }

        // Stream Quality Picker
        item {
            TvSettingsSection(title = "Stream Quality (Auto Default)", icon = Icons.Rounded.Tv) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(StreamQualityMode.entries) { mode ->
                        TvOptionTile(
                            title = mode.label,
                            subtitle = if (mode == StreamQualityMode.AUTO) "Recommended" else "Fixed",
                            selected = state.prefs.streamQualityMode == mode,
                            onClick = { onSelectStreamQualityMode(mode) }
                        )
                    }
                }
            }
        }

        // Ad Blocker Picker
        item {
            TvSettingsSection(title = "Ad Blocker (Shields)", icon = Icons.Rounded.GppGood) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TvOptionTile(
                        title = "Aggressive",
                        subtitle = "Best (Blocks Video Ads)",
                        selected = state.prefs.shieldsEnabled && state.prefs.shieldLevel == ShieldLevel.AGGRESSIVE,
                        onClick = {
                            onSetShieldsEnabled(true)
                            onSelectShieldLevel(ShieldLevel.AGGRESSIVE)
                        }
                    )
                    TvOptionTile(
                        title = "Standard",
                        subtitle = "Banners & Trackers",
                        selected = state.prefs.shieldsEnabled && state.prefs.shieldLevel == ShieldLevel.STANDARD,
                        onClick = {
                            onSetShieldsEnabled(true)
                            onSelectShieldLevel(ShieldLevel.STANDARD)
                        }
                    )
                    TvOptionTile(
                        title = "Off",
                        subtitle = "No Ad Blocking",
                        selected = !state.prefs.shieldsEnabled,
                        onClick = { onSetShieldsEnabled(false) }
                    )
                }
            }
        }

        // Sign in / Browse full ZEE5 site
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    onClick = onOpenFullWebMode,
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 14.dp),
                    modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                ) {
                    Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Open Official ZEE5 Website (Sign In)", style = MaterialTheme.typography.titleSmall)
                }

                if (!isHardwareTv) {
                    OutlinedButton(
                        onClick = onExitEasyTvMode,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 14.dp),
                        modifier = Modifier.tvFocusRing(RoundedCornerShape(50))
                    ) {
                        Text("Switch to Phone View", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSettingsSection(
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
        Column(modifier = Modifier.padding(18.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun TvOptionTile(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(
            width = 1.5.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .tvFocusRing(RoundedCornerShape(16.dp), focusedScale = 1.05f)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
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
