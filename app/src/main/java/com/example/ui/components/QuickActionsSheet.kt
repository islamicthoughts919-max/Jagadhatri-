package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DetectedVideoStream
import com.example.data.ExternalPlayerLauncher
import com.example.data.PreferredVideoPlayer
import com.example.data.StreamQualityMode
import com.example.data.Zee5Catalog
import com.example.ui.theme.VerifiedEmerald
import com.example.ui.tv.tvFocusRing

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickActionsSheet(
    pageTitle: String,
    isBookmarked: Boolean,
    desktopModeEnabled: Boolean,
    teluguFilterEnabled: Boolean,
    easyTvModeEnabled: Boolean,
    preferredPlayer: PreferredVideoPlayer,
    streamQualityMode: StreamQualityMode,
    detectedStreams: List<DetectedVideoStream>,
    bestDetectedStream: DetectedVideoStream?,
    onSelectPreferredPlayer: (PreferredVideoPlayer) -> Unit,
    onSelectStreamQualityMode: (StreamQualityMode) -> Unit,
    onLaunchExternalPlayer: (DetectedVideoStream, PreferredVideoPlayer) -> Unit,
    onCopyStreamUrl: (String) -> Unit,
    onRescanVideoStream: () -> Unit,
    onOpenExternalBrowser: () -> Unit,
    onToggleBookmark: () -> Unit,
    onReloadPage: () -> Unit,
    onToggleDesktopMode: (Boolean) -> Unit,
    onToggleTeluguFilter: (Boolean) -> Unit,
    onToggleEasyTvMode: (Boolean) -> Unit,
    onQuickOpenUrl: (url: String, title: String?) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    val installedPlayerMap = remember(context) {
        PreferredVideoPlayer.entries.associateWith { player ->
            ExternalPlayerLauncher.isPlayerInstalled(context, player)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 22.dp)
        ) {
            Text(
                text = pageTitle,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))

            // In-App Video Player Switcher Card (Built-in / VLC / MX / Nova / mpv / Kodi / Ask)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Cast,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "Video Player",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Text(
                                    text = "Active: ${preferredPlayer.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VerifiedEmerald
                                )
                            }
                        }
                        IconButton(
                            onClick = onRescanVideoStream,
                            modifier = Modifier.testTag("rescan_stream_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Rescan video stream",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Selectable Player Chips (persistently changeable inside the app)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreferredVideoPlayer.entries.forEach { player ->
                            val selected = preferredPlayer == player
                            val installed = installedPlayerMap[player] == true
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPreferredPlayer(player) },
                                label = {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(player.shortLabel)
                                        if (player.isExternal &&
                                            player != PreferredVideoPlayer.ASK_EVERY_TIME &&
                                            installed
                                        ) {
                                            Spacer(modifier = Modifier.width(5.dp))
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (selected) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            VerifiedEmerald
                                                        }
                                                    )
                                            )
                                        }
                                    }
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else {
                                    null
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .tvFocusRing(RoundedCornerShape(10.dp))
                                    .testTag("player_chip_${player.name.lowercase()}")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Text(
                        text = preferredPlayer.description +
                            if (preferredPlayer.isExternal &&
                                preferredPlayer != PreferredVideoPlayer.ASK_EVERY_TIME &&
                                installedPlayerMap[preferredPlayer] == false
                            ) {
                                " (Not installed yet — falls back to system player chooser)"
                            } else {
                                ""
                            },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    if (bestDetectedStream != null) {
                        val launchTarget = if (preferredPlayer.isExternal) {
                            preferredPlayer
                        } else {
                            PreferredVideoPlayer.ASK_EVERY_TIME
                        }
                        val launchLabel = if (preferredPlayer.isExternal) {
                            "Play Now in ${preferredPlayer.shortLabel}"
                        } else {
                            "Open Stream in VLC / MX / Nova"
                        }

                        Text(
                            text = "${bestDetectedStream.qualityLabel} • ${bestDetectedStream.format.label}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = {
                                    onLaunchExternalPlayer(bestDetectedStream, launchTarget)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusRing(RoundedCornerShape(50))
                                    .testTag("launch_external_player_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(launchLabel)
                            }

                            IconButton(
                                onClick = { onCopyStreamUrl(bestDetectedStream.url) },
                                modifier = Modifier.testTag("copy_stream_url_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = "Copy stream URL",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        if (detectedStreams.size > 1) {
                            Spacer(modifier = Modifier.height(6.dp))
                            detectedStreams.filterNot { it.url == bestDetectedStream.url }
                                .take(2)
                                .forEachIndexed { idx, stream ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                onLaunchExternalPlayer(stream, launchTarget)
                                                onDismiss()
                                            }
                                            .padding(horizontal = 8.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "${stream.qualityLabel} • ${stream.format.label}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "Play",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.testTag("alt_stream_play_$idx")
                                        )
                                    }
                                }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                onOpenExternalBrowser()
                                onDismiss()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .tvFocusRing(RoundedCornerShape(50))
                                .testTag("external_browser_fallback_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Page in Browser / ZEE5 App")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Stream Mode Selector (Auto Mode Default)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Stream Quality Mode",
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StreamQualityMode.entries.forEach { mode ->
                            FilterChip(
                                selected = streamQualityMode == mode,
                                onClick = { onSelectStreamQualityMode(mode) },
                                label = { Text(mode.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .tvFocusRing(RoundedCornerShape(10.dp))
                                    .testTag("sheet_quality_${mode.name.lowercase()}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Action Buttons Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ActionPillButton(
                    label = if (isBookmarked) "Saved" else "Save",
                    icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    onClick = {
                        onToggleBookmark()
                        onDismiss()
                    },
                    testTag = "sheet_bookmark_button",
                    modifier = Modifier.weight(1f)
                )
                ActionPillButton(
                    label = "Reload",
                    icon = Icons.Rounded.Refresh,
                    onClick = {
                        onReloadPage()
                        onDismiss()
                    },
                    testTag = "sheet_reload_button",
                    modifier = Modifier.weight(1f)
                )
                ActionPillButton(
                    label = "Browser",
                    icon = Icons.AutoMirrored.Rounded.OpenInNew,
                    onClick = {
                        onOpenExternalBrowser()
                        onDismiss()
                    },
                    testTag = "sheet_browser_button",
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            // Clean Toggles
            SheetSwitchRow(
                title = "Desktop Mode (Full Episodes)",
                subtitle = "Prevents ZEE5 mobile-web promo fallbacks",
                checked = desktopModeEnabled,
                onCheckedChange = onToggleDesktopMode,
                testTag = "sheet_desktop_mode_switch"
            )
            Spacer(modifier = Modifier.height(8.dp))
            SheetSwitchRow(
                title = "Telugu Serials Filter",
                subtitle = "Routes home/TV links directly to Telugu serials",
                checked = teluguFilterEnabled,
                onCheckedChange = onToggleTeluguFilter,
                testTag = "sheet_telugu_filter_switch"
            )
            Spacer(modifier = Modifier.height(8.dp))
            SheetSwitchRow(
                title = "Easy TV Cinema View",
                subtitle = "ZEE5-TV-style large episode cards & simple remote controls",
                checked = easyTvModeEnabled,
                onCheckedChange = {
                    onToggleEasyTvMode(it)
                    onDismiss()
                },
                testTag = "sheet_easy_tv_mode_switch"
            )

            Spacer(modifier = Modifier.height(12.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Quick Official Jumps",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickJumpChip(
                    label = "Jagadhatri",
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.JAGADHATRI_SERIES_URL, "Jagadhatri")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                QuickJumpChip(
                    label = "Telugu TV",
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.TELUGU_TV_SHOWS_HUB_URL, "Telugu TV Serials")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
                QuickJumpChip(
                    label = "తెలుగు Hub",
                    onClick = {
                        onQuickOpenUrl(Zee5Catalog.TELUGU_REGIONAL_PORTAL_URL, "ZEE5 Telugu TV Shows")
                        onDismiss()
                    },
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun ActionPillButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .tvFocusRing(RoundedCornerShape(14.dp))
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SheetSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun QuickJumpChip(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .tvFocusRing(CircleShape)
            .clip(CircleShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.LiveTv,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
