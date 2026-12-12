package com.example.data

import android.content.Context
import android.net.Uri
import com.example.ui.web.OfficialBrowserUserAgents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class FastCatalogResult(
    val episodes: List<ExtractedZee5Link>,
    val fromCache: Boolean,
    val errorMessage: String? = null
)

/**
 * Lightweight, blazing-fast native frontend fetcher for official ZEE5 servers.
 * Queries official ZEE5 HTTPS endpoints directly via OkHttp (HTTP/2 + gzip) with instant
 * in-memory & disk caching so episode lists appear in milliseconds without booting WebView.
 */
class Zee5FastCatalogFetcher(private val context: Context) {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(9, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val memoryCache = ConcurrentHashMap<String, List<ExtractedZee5Link>>()

    private val allowedApiHosts = setOf(
        "www.zee5.com",
        "zee5.com",
        "gwapi.zee5.com"
    )

    fun getInstantCachedEpisodes(serial: OfficialSerialEntry): List<ExtractedZee5Link> {
        memoryCache[serial.id]?.let { if (it.isNotEmpty()) return it }
        val disk = readDiskCache(serial.id)
        if (disk.isNotEmpty()) {
            memoryCache[serial.id] = disk
        }
        return disk
    }

    suspend fun fetchEpisodesForSerial(
        serial: OfficialSerialEntry,
        forceRefresh: Boolean = false
    ): FastCatalogResult = withContext(Dispatchers.IO) {
        if (!forceRefresh) {
            val cached = memoryCache[serial.id]
            if (!cached.isNullOrEmpty()) {
                return@withContext FastCatalogResult(episodes = cached, fromCache = true)
            }
        }

        // 1. Direct official ZEE5 GWAPI JSON fetch (fastest: ~150-300ms, zero HTML/JS overhead)
        val showId = serial.zee5ShowId ?: extractShowIdFromUrl(serial.url)
        if (!showId.isNullOrBlank()) {
            val apiEpisodes = fetchFromOfficialGwapi(showId)
            if (apiEpisodes.isNotEmpty()) {
                saveCache(serial.id, apiEpisodes)
                return@withContext FastCatalogResult(episodes = apiEpisodes, fromCache = false)
            }
        }

        // 2. Direct official ZEE5 SSR HTML fetch -> parse embedded __NEXT_DATA__ JSON (pure Kotlin, no WebView!)
        if (Zee5UrlGuard.isPrimaryZee5Host(serial.url)) {
            val htmlEpisodes = fetchFromOfficialShowPageHtml(serial.url)
            if (htmlEpisodes.isNotEmpty()) {
                saveCache(serial.id, htmlEpisodes)
                return@withContext FastCatalogResult(episodes = htmlEpisodes, fromCache = false)
            }
        }

        // 3. Fallback to disk cache if offline
        val disk = readDiskCache(serial.id)
        if (disk.isNotEmpty()) {
            memoryCache[serial.id] = disk
            return@withContext FastCatalogResult(episodes = disk, fromCache = true)
        }

        FastCatalogResult(
            episodes = emptyList(),
            fromCache = false,
            errorMessage = "Could not fetch episodes directly. Tap Open on ZEE5 to browse."
        )
    }

    private fun fetchFromOfficialGwapi(showId: String): List<ExtractedZee5Link> {
        val safeShowId = showId.trim()
        if (!Regex("^0-6-[a-zA-Z0-9]+$").matches(safeShowId)) return emptyList()

        val showDetailUrl =
            "https://gwapi.zee5.com/content/tvshow/$safeShowId?translation=en&country=IN&languages=te"
        val showJson = executeSafeHttpsGet(showDetailUrl, expectJson = true) ?: return emptyList()

        return runCatching {
            val root = JSONObject(showJson)
            val collected = LinkedHashMap<String, ExtractedZee5Link>()

            // Check if episodes are embedded directly in show detail response
            extractEpisodesFromJsonTree(root, collected)

            // Look up latest season_id to fetch full paginated episode list (newest first)
            val seasons = root.optJSONArray("seasons")
            val latestSeasonId = if (seasons != null && seasons.length() > 0) {
                var picked: String? = null
                for (i in seasons.length() - 1 downTo 0) {
                    val seasonObj = seasons.optJSONObject(i)
                    val sid = seasonObj?.optString("id", "").orEmpty()
                    if (sid.startsWith("0-2-")) {
                        picked = sid
                        break
                    }
                }
                picked
            } else {
                null
            }

            if (!latestSeasonId.isNullOrBlank()) {
                val episodesUrl =
                    "https://gwapi.zee5.com/content/tvshow/episodes?season_id=${Uri.encode(latestSeasonId)}" +
                        "&type=episode&translation=en&country=IN&languages=te&page=1&limit=30&on_air=true"
                val epJson = executeSafeHttpsGet(episodesUrl, expectJson = true)
                if (!epJson.isNullOrBlank()) {
                    val epRoot = JSONObject(epJson)
                    val freshMap = LinkedHashMap<String, ExtractedZee5Link>()
                    extractEpisodesFromJsonTree(epRoot, freshMap)
                    if (freshMap.isNotEmpty()) {
                        // Put newest season episodes first
                        val ordered = LinkedHashMap<String, ExtractedZee5Link>()
                        ordered.putAll(freshMap)
                        ordered.putAll(collected)
                        return@runCatching ordered.values.toList()
                    }
                }
            }

            collected.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun fetchFromOfficialShowPageHtml(showUrl: String): List<ExtractedZee5Link> {
        val html = executeSafeHttpsGet(showUrl, expectJson = false) ?: return emptyList()
        val marker = "id=\"__NEXT_DATA__\""
        val markerIdx = html.indexOf(marker)
        if (markerIdx == -1) return emptyList()
        val jsonStart = html.indexOf('>', markerIdx)
        if (jsonStart == -1) return emptyList()
        val jsonEnd = html.indexOf("</script>", jsonStart)
        if (jsonEnd == -1 || jsonEnd <= jsonStart + 1) return emptyList()

        val rawJson = html.substring(jsonStart + 1, jsonEnd).trim()
        return runCatching {
            val root = JSONObject(rawJson)
            val collected = LinkedHashMap<String, ExtractedZee5Link>()
            extractEpisodesFromJsonTree(root, collected)
            collected.values.toList()
        }.getOrDefault(emptyList())
    }

    private fun extractEpisodesFromJsonTree(
        root: Any,
        out: LinkedHashMap<String, ExtractedZee5Link>
    ) {
        val queue = ArrayDeque<Any>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 1_800 && out.size < 45) {
            visited++
            when (val node = queue.removeFirst()) {
                is JSONArray -> {
                    for (i in 0 until node.length()) {
                        val item = node.opt(i)
                        if (item is JSONObject || item is JSONArray) {
                            queue.add(item)
                        }
                    }
                }

                is JSONObject -> {
                    tryParseEpisodeObject(node)?.let { episode ->
                        out.putIfAbsent(episode.url, episode)
                    }
                    val keys = node.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        val child = node.opt(key)
                        if (child is JSONObject || child is JSONArray) {
                            queue.add(child)
                        }
                    }
                }
            }
        }
    }

    private fun tryParseEpisodeObject(obj: JSONObject): ExtractedZee5Link? {
        val id = obj.optString("id", "").trim()
        val slug = (obj.optString("slug", "").ifBlank { obj.optString("web_url", "") }).trim()
        val assetSubtype = obj.optString("asset_subtype", "").lowercase()
        val title = obj.optString("title", "")
            .ifBlank { obj.optString("original_title", "") }
            .trim()

        val looksLikeEpisode = id.startsWith("0-1-") || slug.contains("/0-1-")
        if (!looksLikeEpisode || slug.isBlank()) return null

        // Skip promos, clips, teasers, highlights cleanly
        if (assetSubtype.contains("promo") ||
            assetSubtype.contains("clip") ||
            assetSubtype.contains("teaser") ||
            assetSubtype.contains("trailer") ||
            assetSubtype.contains("webisode")
        ) {
            return null
        }

        val durationSec = obj.optInt("duration", 0)
        if (durationSec in 1..240) {
            // Under 4 minutes is a promo/clip rather than a ~20 min full serial episode
            return null
        }

        val fullUrl = when {
            slug.startsWith("https://", ignoreCase = true) -> slug
            slug.startsWith("/") -> "https://www.zee5.com$slug"
            else -> "https://www.zee5.com/$slug"
        }.substringBefore("#")

        if (!Zee5UrlGuard.isPrimaryZee5Host(fullUrl)) return null

        val businessType = obj.optString("business_type", "").lowercase()
        val isBeforeTv = businessType.contains("premium") ||
            businessType.contains("svod") ||
            obj.optBoolean("is_before_tv", false) ||
            title.contains("before tv", ignoreCase = true)

        val releaseDate = formatReleaseDate(
            obj.optString("release_date", "").ifBlank { obj.optString("broadcast_date", "") }
        )
        val epNum = obj.optInt("episode_number", 0)
        val durationMin = if (durationSec >= 60) "${durationSec / 60} min" else ""
        val subtitleParts = buildList {
            if (epNum > 0) add("Ep $epNum")
            if (releaseDate.isNotBlank()) add(releaseDate)
            if (durationMin.isNotBlank()) add(durationMin)
        }
        val cardMeta = buildString {
            append(subtitleParts.joinToString(" • "))
            if (isBeforeTv) append(" Before TV Premium")
        }

        val thumbUrl = resolveOfficialZee5Thumb(obj, id)

        val classified = Zee5UrlGuard.classifyExtractedLink(
            url = fullUrl,
            rawTitle = title,
            cardMeta = cardMeta,
            rawThumbnailUrl = thumbUrl
        ) ?: return null

        if (classified.type != ExtractedItemType.EPISODE) return null

        return classified.copy(
            badgeText = if (isBeforeTv) "Before TV / Premium" else "Full Episode",
            subtitle = subtitleParts.joinToString(" • ").ifBlank { classified.subtitle }
        )
    }

    private fun resolveOfficialZee5Thumb(obj: JSONObject, assetId: String): String? {
        val rawCandidate = when (val img = obj.opt("image")) {
            is String -> img
            is JSONObject -> img.optString("list", "")
                .ifBlank { img.optString("cover", "") }
                .ifBlank { img.optString("app_cover", "") }
            else -> obj.optString("list_image", "")
                .ifBlank { obj.optString("cover_image", "") }
        }.trim()

        if (rawCandidate.isBlank()) return null
        val resolved = when {
            rawCandidate.startsWith("https://", ignoreCase = true) -> rawCandidate
            assetId.isNotBlank() && !rawCandidate.contains("/") ->
                "https://akamaividz2.zee5.com/image/upload/w_480,c_scale,f_webp,q_auto:eco/resources/$assetId/list/$rawCandidate"
            else -> return null
        }
        return resolved.takeIf { Zee5UrlGuard.isAllowedOfficialImageUrl(it) }
    }

    private fun formatReleaseDate(raw: String): String {
        val trimmed = raw.trim().take(10) // e.g., 2026-12-10
        val parts = trimmed.split("-")
        if (parts.size != 3) return ""
        val year = parts[0]
        val monthIdx = parts[1].toIntOrNull() ?: return ""
        val day = parts[2].toIntOrNull() ?: return ""
        val months = arrayOf(
            "", "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )
        if (monthIdx !in 1..12) return ""
        return "$day ${months[monthIdx]} $year"
    }

    private fun extractShowIdFromUrl(url: String): String? {
        val match = Regex("0-6-[a-zA-Z0-9]+").find(url)
        return match?.value
    }

    private fun executeSafeHttpsGet(url: String, expectJson: Boolean): String? {
        val uri = runCatching { Uri.parse(url) }.getOrNull() ?: return null
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        val host = uri.host?.lowercase() ?: return null
        if (host !in allowedApiHosts) return null

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", OfficialBrowserUserAgents.DESKTOP_CHROME)
            .header("Accept", if (expectJson) "application/json" else "text/html,application/xhtml+xml")
            .header("Accept-Language", "te-IN,te;q=0.9,en-IN;q=0.8,en;q=0.7")
            .header("Origin", "https://www.zee5.com")
            .header("Referer", "https://www.zee5.com/")
            .build()

        return runCatching {
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body?.string()
            }
        }.getOrNull()
    }

    private fun cacheFile(serialId: String): File {
        val safeName = serialId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val dir = File(context.cacheDir, "zee5_fast_catalog").apply { mkdirs() }
        return File(dir, "$safeName.json")
    }

    private fun saveCache(serialId: String, episodes: List<ExtractedZee5Link>) {
        memoryCache[serialId] = episodes
        runCatching {
            val arr = JSONArray()
            episodes.take(40).forEach { ep ->
                arr.put(
                    JSONObject().apply {
                        put("title", ep.title)
                        put("url", ep.url)
                        put("badge", ep.badgeText)
                        put("thumb", ep.thumbnailUrl.orEmpty())
                        put("subtitle", ep.subtitle)
                    }
                )
            }
            cacheFile(serialId).writeText(arr.toString())
        }
    }

    private fun readDiskCache(serialId: String): List<ExtractedZee5Link> {
        return runCatching {
            val file = cacheFile(serialId)
            if (!file.exists()) return emptyList()
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val url = obj.optString("url", "")
                    val title = obj.optString("title", "")
                    if (!Zee5UrlGuard.isPrimaryZee5Host(url) || title.isBlank()) continue
                    val thumb = obj.optString("thumb", "").takeIf { Zee5UrlGuard.isAllowedOfficialImageUrl(it) }
                    add(
                        ExtractedZee5Link(
                            title = title,
                            url = url,
                            type = ExtractedItemType.EPISODE,
                            badgeText = obj.optString("badge", "Full Episode"),
                            thumbnailUrl = thumb,
                            subtitle = obj.optString("subtitle", "")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
