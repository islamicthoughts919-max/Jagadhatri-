package com.example.data

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.example.ui.web.OfficialBrowserUserAgents

enum class StreamFormat(val label: String, val mimeType: String) {
    HLS("HLS Stream (.m3u8)", "application/x-mpegURL"),
    DASH("DASH Stream (.mpd)", "application/dash+xml"),
    MP4("MP4 Video (.mp4)", "video/mp4"),
    GENERIC("Video Stream", "video/*")
}

data class DetectedVideoStream(
    val url: String,
    val format: StreamFormat,
    val host: String
)

/**
 * Detects official HTTPS video stream manifests (HLS/DASH/MP4) loaded during playback and
 * safely hands them off to external Android / Android TV video players (VLC, MX Player, Nova, Kodi).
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

        return DetectedVideoStream(
            url = trimmed,
            format = format,
            host = host
        )
    }

    /**
     * Launches an Android chooser for external video players (VLC, MX Player, Nova, Kodi, etc.)
     * with standard Referer & User-Agent headers. Returns true if an external player chooser opened.
     */
    fun launchExternalPlayer(
        context: Context,
        stream: DetectedVideoStream,
        episodeTitle: String
    ): Boolean {
        // Re-validate strict HTTPS and allowed host before creating Intent
        if (detectStreamFromUrl(stream.url) == null) return false

        val headers = arrayOf(
            "Referer", "https://www.zee5.com/",
            "Origin", "https://www.zee5.com",
            "User-Agent", OfficialBrowserUserAgents.DESKTOP_CHROME
        )

        val playIntent = Intent(Intent.ACTION_VIEW).apply {
            // Use universal video/* MIME so VLC, MX Player, Nova, Kodi, and MPV all appear in the chooser
            setDataAndType(Uri.parse(stream.url), "video/*")
            putExtra("title", episodeTitle)
            putExtra("headers", headers)
            putExtra("secure_uri", true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        val chooser = Intent.createChooser(playIntent, "Open with External Video Player").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }

        return runCatching {
            context.startActivity(chooser)
            true
        }.getOrDefault(false)
    }

    fun copyStreamUrl(context: Context, url: String) {
        if (detectStreamFromUrl(url) == null) return
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
        clipboard.setPrimaryClip(ClipData.newPlainText("ZEE5 Stream URL", url))
    }
}
