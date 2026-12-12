package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.ui.web.OfficialBrowserUserAgents

enum class PreferredVideoPlayer(
    val label: String,
    val shortLabel: String,
    val description: String,
    val packageNames: List<String>
) {
    BUILT_IN(
        label = "In-App Player",
        shortLabel = "In-App",
        description = "Official ZEE5 web player with Shields & DRM support",
        packageNames = emptyList()
    ),
    VLC(
        label = "VLC Media Player",
        shortLabel = "VLC",
        description = "Auto-launch detected streams directly in VLC",
        packageNames = listOf("org.videolan.vlc")
    ),
    MX_PLAYER(
        label = "MX Player",
        shortLabel = "MX Player",
        description = "Auto-launch detected streams in MX Player / Pro",
        packageNames = listOf("com.mxtech.videoplayer.pro", "com.mxtech.videoplayer.ad")
    ),
    NOVA(
        label = "Nova Video Player",
        shortLabel = "Nova",
        description = "Great for Android TV & Google TV hardware playback",
        packageNames = listOf("org.courville.nova")
    ),
    MPV(
        label = "mpv-android",
        shortLabel = "mpv",
        description = "Lightweight open-source hardware video player",
        packageNames = listOf("is.xyz.mpv")
    ),
    JUST_PLAYER(
        label = "Just Video Player",
        shortLabel = "Just Player",
        description = "Clean ExoPlayer-based external video player",
        packageNames = listOf("com.brouken.player")
    ),
    KODI(
        label = "Kodi",
        shortLabel = "Kodi",
        description = "Open stream inside Kodi media center",
        packageNames = listOf("org.xbmc.kodi")
    ),
    ASK_EVERY_TIME(
        label = "Always Ask (Chooser)",
        shortLabel = "Ask",
        description = "Choose any installed external video player when playback starts",
        packageNames = emptyList()
    );

    val isExternal: Boolean
        get() = this != BUILT_IN
}

enum class StreamQualityMode(
    val label: String,
    val description: String,
    val zee5StorageValue: String
) {
    AUTO(
        label = "Auto",
        description = "Adaptive bitrate & auto-play (recommended default)",
        zee5StorageValue = "auto"
    ),
    HIGH(
        label = "High (1080p)",
        description = "Prefer sharpest Full HD stream when available",
        zee5StorageValue = "high"
    ),
    BALANCED(
        label = "Balanced (720p)",
        description = "Smooth HD playback with steady buffering",
        zee5StorageValue = "medium"
    ),
    DATA_SAVER(
        label = "Data Saver (480p)",
        description = "Lower bandwidth usage on mobile networks",
        zee5StorageValue = "low"
    )
}

enum class StreamFormat(val label: String, val mimeType: String) {
    HLS("HLS (.m3u8)", "application/x-mpegURL"),
    DASH("DASH (.mpd)", "application/dash+xml"),
    MP4("MP4 (.mp4)", "video/mp4"),
    GENERIC("Video Stream", "video/*")
}

data class DetectedVideoStream(
    val url: String,
    val format: StreamFormat,
    val host: String,
    val isAdaptiveMaster: Boolean = true,
    val qualityLabel: String = "Auto (Adaptive)"
)

data class PlayerLaunchResult(
    val launched: Boolean,
    val usedFallbackChooser: Boolean = false,
    val targetLabel: String
)

/**
 * Detects official HTTPS video stream manifests (prioritizing adaptive Auto master manifests)
 * and hands them off cleanly to user-selected external Android / Android TV players
 * (VLC, MX Player, Nova, mpv, Just Player, Kodi, or System Chooser).
 */
object ExternalPlayerLauncher {

    private val allowedStreamHostSuffixes = listOf(
        "zee5.com",
        "zee5.io",
        "z5.app",
        "zee5.tv",
        "akamaized.net",
        "akamaihd.net",
        "cloudfront.net",
        "fastly.net"
    )

    private val excludedStreamKeywords = listOf(
        "doubleclick",
        "googlesyndication",
        "2mdn.net",
        "imasdk",
        "dai.google.com",
        "fwmrm.net",
        "innovid",
        "springserve",
        "vast",
        "vmap",
        "preroll",
        "midroll",
        "adserver",
        "thumbnail",
        "sprite",
        "preview_thumb",
        ".ts",
        ".m4s",
        ".vtt"
    )

    private val subPlaylistHints = listOf(
        "chunklist",
        "index_1",
        "index_2",
        "index_3",
        "index_4",
        "240p",
        "360p",
        "480p",
        "720p",
        "1080p",
        "audio_",
        "subtitle",
        "captions"
    )

    private val masterManifestHints = listOf(
        "master.m3u8",
        "index.m3u8",
        "playlist.m3u8",
        "manifest.mpd",
        ".mpd"
    )

    fun detectStreamFromUrl(rawUrl: String?): DetectedVideoStream? {
        if (rawUrl.isNullOrBlank()) return null
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("https://", ignoreCase = true)) return null
        val lower = trimmed.lowercase()

        if (excludedStreamKeywords.any { lower.contains(it) }) return null

        val uri = runCatching { Uri.parse(trimmed) }.getOrNull() ?: return null
        val host = uri.host?.lowercase() ?: return null
        val hostAllowed = allowedStreamHostSuffixes.any { suffix ->
            host == suffix || host.endsWith(".$suffix")
        }
        if (!hostAllowed) return null

        val path = uri.path?.lowercase().orEmpty()
        val format = when {
            path.contains(".m3u8") || lower.contains(".m3u8") -> StreamFormat.HLS
            path.contains(".mpd") || lower.contains(".mpd") -> StreamFormat.DASH
            path.contains(".mp4") -> StreamFormat.MP4
            else -> return null
        }

        val isSubPlaylist = subPlaylistHints.any { path.contains(it) }
        val isAdaptiveMaster = when (format) {
            StreamFormat.DASH -> !isSubPlaylist
            StreamFormat.HLS -> masterManifestHints.any { path.contains(it) } || !isSubPlaylist
            StreamFormat.MP4, StreamFormat.GENERIC -> false
        }

        val qualityLabel = when {
            isAdaptiveMaster -> "Auto (Adaptive)"
            path.contains("1080") -> "1080p Stream"
            path.contains("720") -> "720p Stream"
            path.contains("480") -> "480p Stream"
            path.contains("360") -> "360p Stream"
            else -> format.label
        }

        return DetectedVideoStream(
            url = trimmed,
            format = format,
            host = host,
            isAdaptiveMaster = isAdaptiveMaster,
            qualityLabel = qualityLabel
        )
    }

    /**
     * Picks the best stream for the user's selected StreamQualityMode.
     * In AUTO mode (default), adaptive master HLS/DASH manifests always come first.
     */
    fun selectPreferredStream(
        streams: List<DetectedVideoStream>,
        qualityMode: StreamQualityMode
    ): DetectedVideoStream? {
        if (streams.isEmpty()) return null
        return when (qualityMode) {
            StreamQualityMode.AUTO -> streams.firstOrNull { it.isAdaptiveMaster } ?: streams.first()
            StreamQualityMode.HIGH -> streams.firstOrNull { it.url.contains("1080", ignoreCase = true) }
                ?: streams.firstOrNull { it.isAdaptiveMaster }
                ?: streams.first()
            StreamQualityMode.BALANCED -> streams.firstOrNull { it.url.contains("720", ignoreCase = true) }
                ?: streams.firstOrNull { it.isAdaptiveMaster }
                ?: streams.first()
            StreamQualityMode.DATA_SAVER -> streams.firstOrNull { it.url.contains("480", ignoreCase = true) || it.url.contains("360", ignoreCase = true) }
                ?: streams.firstOrNull { it.isAdaptiveMaster }
                ?: streams.first()
        }
    }

    fun resolveInstalledPackage(context: Context, player: PreferredVideoPlayer): String? {
        if (player.packageNames.isEmpty()) return null
        val pm = context.packageManager
        for (pkg in player.packageNames) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return null
    }

    fun isPlayerInstalled(context: Context, player: PreferredVideoPlayer): Boolean {
        return when (player) {
            PreferredVideoPlayer.BUILT_IN, PreferredVideoPlayer.ASK_EVERY_TIME -> true
            else -> resolveInstalledPackage(context, player) != null
        }
    }

    /**
     * Launches the stream in the user's selected external player (VLC, MX Player, Nova, mpv,
     * Just Player, Kodi) directly when installed, or opens Android's video player chooser.
     */
    fun launchWithPlayer(
        context: Context,
        stream: DetectedVideoStream,
        episodeTitle: String,
        preferredPlayer: PreferredVideoPlayer
    ): PlayerLaunchResult {
        if (detectStreamFromUrl(stream.url) == null) {
            return PlayerLaunchResult(launched = false, targetLabel = preferredPlayer.label)
        }

        val headers = arrayOf(
            "Referer", "https://www.zee5.com/",
            "Origin", "https://www.zee5.com",
            "User-Agent", OfficialBrowserUserAgents.DESKTOP_CHROME
        )

        val baseIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(Uri.parse(stream.url), "video/*")
            putExtra("title", episodeTitle)
            putExtra("headers", headers)
            putExtra("secure_uri", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        // Direct launch into the specific selected external player when installed
        if (preferredPlayer != PreferredVideoPlayer.BUILT_IN &&
            preferredPlayer != PreferredVideoPlayer.ASK_EVERY_TIME
        ) {
            val installedPkg = resolveInstalledPackage(context, preferredPlayer)
            if (installedPkg != null) {
                val directIntent = Intent(baseIntent).apply {
                    setPackage(installedPkg)
                    if (preferredPlayer == PreferredVideoPlayer.VLC) {
                        putExtra("from_start", false)
                    }
                }
                val launchedDirectly = runCatching {
                    context.startActivity(directIntent)
                    true
                }.getOrDefault(false)
                if (launchedDirectly) {
                    return PlayerLaunchResult(
                        launched = true,
                        usedFallbackChooser = false,
                        targetLabel = preferredPlayer.shortLabel
                    )
                }
            }
        }

        // Chooser launch (used for "Always Ask" or fallback if specific app isn't installed yet)
        val chooser = Intent.createChooser(baseIntent, "Open with External Video Player").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val launchedChooser = runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)

        return PlayerLaunchResult(
            launched = launchedChooser,
            usedFallbackChooser = preferredPlayer != PreferredVideoPlayer.ASK_EVERY_TIME &&
                preferredPlayer != PreferredVideoPlayer.BUILT_IN,
            targetLabel = preferredPlayer.shortLabel
        )
    }

    fun copyStreamUrl(context: Context, url: String) {
        if (detectStreamFromUrl(url) == null) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("ZEE5 Stream URL", url))
    }
}
