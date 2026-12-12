package com.example.data

import android.net.Uri

enum class ExtractedItemType {
    EPISODE,
    SERIAL,
    PROMO_OR_CLIP,
    OTHER
}

data class ExtractedZee5Link(
    val title: String,
    val url: String,
    val type: ExtractedItemType,
    val badgeText: String,
    val thumbnailUrl: String? = null,
    val subtitle: String = ""
)

/**
 * Enforces official HTTPS ZEE5 domain boundaries, builds safely encoded search URLs,
 * and classifies official TV serial / episode links vs promos, movies, or non-Telugu items.
 */
object Zee5UrlGuard {

    // Official ZEE5 domains allowed inside the primary browsing experience
    private val primaryZee5Domains = setOf(
        "zee5.com",
        "www.zee5.com",
        "m.zee5.com",
        "app.zee5.com"
    )

    // Legitimate auth / payment / SSO domains so official ZEE5 login & subscription flows never break
    private val authAndPlaybackSupportSuffixes = listOf(
        ".zee5.com",
        ".zee5.io",
        ".z5.app",
        "accounts.google.com",
        "appleid.apple.com",
        "api.razorpay.com",
        "checkout.razorpay.com",
        "pay.google.com"
    )

    // Non-Telugu language path indicators to filter out when Telugu Serials filter is active
    private val nonTeluguPathIndicators = listOf(
        "/hindi", "/marathi", "/bengali", "/tamil", "/kannada",
        "/malayalam", "/punjabi", "/gujarati", "/bhojpuri", "/odia",
        "/hi/", "/mr/", "/bn/", "/ta/", "/kn/", "/ml/", "/pa/", "/gu/"
    )

    private val promoOrClipKeywords = listOf(
        "promo", "teaser", "trailer", "sneak peek", "sneak-peek",
        "preview", "highlight", "behind the scenes", "bts", "clip",
        "best scene", "short", "webisode", "recap", "making of",
        "smart play", "smart-play", "catch up", "glimpse", "upcoming"
    )

    private val nonSerialPathSegments = listOf(
        "/movies/", "/movie/", "/music-videos/", "/news/",
        "/live-tv/", "/kids/", "/sports/", "/originals/"
    )

    fun isSafeHttpsUrl(rawUrl: String?): Boolean {
        if (rawUrl.isNullOrBlank()) return false
        val uri = runCatching { Uri.parse(rawUrl.trim()) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase() ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase() ?: return false
        return host.isNotBlank() && !host.contains("@")
    }

    fun isPrimaryZee5Host(rawUrl: String?): Boolean {
        if (!isSafeHttpsUrl(rawUrl)) return false
        val host = Uri.parse(rawUrl!!.trim()).host?.lowercase() ?: return false
        return host in primaryZee5Domains || host.endsWith(".zee5.com")
    }

    fun isAllowedWebViewNavigation(rawUrl: String?): Boolean {
        if (!isSafeHttpsUrl(rawUrl)) return false
        val host = Uri.parse(rawUrl!!.trim()).host?.lowercase() ?: return false
        if (host in primaryZee5Domains) return true
        return authAndPlaybackSupportSuffixes.any { suffix ->
            if (suffix.startsWith(".")) host.endsWith(suffix) else host == suffix
        }
    }

    fun isAllowedProtectedMediaOrigin(origin: Uri?): Boolean {
        if (origin == null) return false
        if (origin.scheme?.lowercase() != "https") return false
        val host = origin.host?.lowercase() ?: return false
        return host == "zee5.com" || host.endsWith(".zee5.com")
    }

    fun isAllowedOfficialImageUrl(rawUrl: String?): Boolean {
        if (!isSafeHttpsUrl(rawUrl)) return false
        val host = Uri.parse(rawUrl!!.trim()).host?.lowercase() ?: return false
        val allowedImageSuffixes = listOf(
            "zee5.com",
            "zee5.io",
            "z5.app",
            "akamaized.net",
            "akamaihd.net",
            "cloudfront.net",
            "fastly.net"
        )
        return allowedImageSuffixes.any { suffix ->
            host == suffix || host.endsWith(".$suffix")
        }
    }

    /**
     * When Telugu Filter Mode is active, gently redirects generic ZEE5 home/TV roots
     * to the official Telugu TV Shows hub without breaking login, account, search, or episode links.
     */
    fun applyTeluguRouteFilter(rawUrl: String, teluguFilterEnabled: Boolean): String {
        if (!teluguFilterEnabled || !isPrimaryZee5Host(rawUrl)) return rawUrl
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return rawUrl
        val path = uri.path?.trimEnd('/')?.lowercase().orEmpty()
        return when (path) {
            "", "/", "/tv-shows", "/tvshows" -> Zee5Catalog.TELUGU_TV_SHOWS_HUB_URL
            else -> rawUrl
        }
    }

    /**
     * Derives the official parent series URL when the user is viewing a specific episode URL:
     * e.g. /tv-shows/details/jagadhatri/0-6-4z5414712/jagadhatri-december-10-2026/0-1-6z51119864
     *   -> https://www.zee5.com/tv-shows/details/jagadhatri/0-6-4z5414712
     */
    fun extractParentSeriesUrl(rawUrl: String): String? {
        if (!isPrimaryZee5Host(rawUrl)) return null
        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return null
        val segments = uri.pathSegments.filter { it.isNotBlank() }
        val detailsIdx = segments.indexOf("details")
        if (detailsIdx >= 0 && segments.size >= detailsIdx + 3) {
            val prefix = segments.take(detailsIdx + 3).joinToString("/")
            return "https://www.zee5.com/$prefix"
        }
        return null
    }

    /**
     * Produces a clean human-readable label for the current official ZEE5 URL.
     */
    fun deriveReadableTitle(rawUrl: String, pageTitle: String?): String {
        val cleanedPageTitle = pageTitle
            ?.replace("| ZEE5", "", ignoreCase = true)
            ?.replace("- ZEE5", "", ignoreCase = true)
            ?.replace("Watch ", "", ignoreCase = true)
            ?.replace("Online in HD", "", ignoreCase = true)
            ?.trim()
            .orEmpty()

        if (cleanedPageTitle.length in 3..72 &&
            !cleanedPageTitle.equals("ZEE5", ignoreCase = true) &&
            !cleanedPageTitle.startsWith("http", ignoreCase = true)
        ) {
            return cleanedPageTitle
        }

        val uri = runCatching { Uri.parse(rawUrl) }.getOrNull() ?: return "Official ZEE5"
        val segments = uri.pathSegments.filter { it.isNotBlank() }
        val detailsIdx = segments.indexOf("details")
        if (detailsIdx >= 0) {
            val episodeSlug = segments.getOrNull(detailsIdx + 3)
            val showSlug = segments.getOrNull(detailsIdx + 1)
            val chosen = episodeSlug ?: showSlug
            if (!chosen.isNullOrBlank()) {
                return chosen.split("-")
                    .filter { it.isNotBlank() }
                    .joinToString(" ") { word ->
                        word.replaceFirstChar { it.uppercase() }
                    }
            }
        }
        if (rawUrl.contains("/tv-shows/telugu") || rawUrl.contains("/te/tv-shows")) {
            return "Telugu TV Serials"
        }
        return "Official ZEE5 Telugu"
    }

    fun buildTeluguSearchUrl(rawQuery: String): String {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) return Zee5Catalog.TELUGU_TV_SHOWS_HUB_URL
        val withTeluguContext = if (
            trimmed.contains("telugu", ignoreCase = true) ||
            trimmed.contains("jagadhatri", ignoreCase = true) ||
            trimmed.contains("saavasam", ignoreCase = true) ||
            trimmed.contains("savaasam", ignoreCase = true) ||
            trimmed.contains("meghasandesam", ignoreCase = true) ||
            trimmed.contains("trinayani", ignoreCase = true) ||
            trimmed.contains("prema entha", ignoreCase = true) ||
            trimmed.contains("kanakamahalakshmi", ignoreCase = true)
        ) {
            trimmed
        } else {
            "$trimmed Telugu serial"
        }
        return "https://www.zee5.com/search?q=${Uri.encode(withTeluguContext)}"
    }

    fun isLikelyNonTelugu(url: String, title: String): Boolean {
        val lowerUrl = url.lowercase()
        val lowerTitle = title.lowercase()
        if (nonTeluguPathIndicators.any { lowerUrl.contains(it) }) return true
        val foreignLanguageWords = listOf(
            "hindi", "marathi", "bengali", "tamil", "kannada", "malayalam", "punjabi", "gujarati"
        )
        return foreignLanguageWords.any { word ->
            lowerTitle.contains("($word)") ||
                lowerTitle.contains("$word serial") ||
                lowerTitle.contains("$word tv") ||
                lowerTitle.endsWith(" $word")
        }
    }

    fun classifyExtractedLink(
        url: String,
        rawTitle: String,
        cardMeta: String = "",
        rawThumbnailUrl: String? = null
    ): ExtractedZee5Link? {
        if (!isPrimaryZee5Host(url)) return null
        val normalizedUrl = url.trim().substringBefore("#")
        val lowerUrl = normalizedUrl.lowercase()

        // Skip non-serial sections (movies, news, live tv, etc.)
        if (nonSerialPathSegments.any { lowerUrl.contains(it) }) return null

        val uri = runCatching { Uri.parse(normalizedUrl) }.getOrNull() ?: return null
        val path = uri.path?.lowercase().orEmpty()
        if (!path.contains("/tv-shows/")) return null

        val cleanTitle = rawTitle.replace(Regex("\\s+"), " ").trim()
        val displayTitle = if (cleanTitle.length >= 3) {
            cleanTitle
        } else {
            deriveReadableTitle(normalizedUrl, null)
        }

        if (displayTitle.length < 3) return null
        val lowerTitle = displayTitle.lowercase()
        val lowerMeta = cardMeta.lowercase()
        val safeThumb = rawThumbnailUrl?.trim()?.takeIf { isAllowedOfficialImageUrl(it) }
        val episodeSubtitle = extractReadableSubtitle(cardMeta, normalizedUrl)

        // Detect promos, teasers, clips, recaps, previews, and sub-3-minute promo durations
        val shortPromoDuration = Regex("\\b(0?[0-2]\\s*m(in)?|0?[1-5]\\d\\s*s(ec)?|0[0-2]:[0-5]\\d)\\b")
            .containsMatchIn(lowerMeta)
        val isPromo = shortPromoDuration || promoOrClipKeywords.any { kw ->
            lowerTitle.contains(kw) ||
                lowerMeta.contains(kw) ||
                lowerUrl.contains(kw.replace(" ", "-"))
        }

        val segments = uri.pathSegments.filter { it.isNotBlank() }
        val detailsIdx = segments.indexOf("details")

        // ZEE5 episode URLs follow /tv-shows/details/<show>/<0-6-showId>/<episode-slug>/<0-1-episodeId>
        val hasEpisodeId = segments.any { it.startsWith("0-1-") }
        val hasShowId = segments.any { it.startsWith("0-6-") }
        val looksLikeEpisodeTitle = lowerTitle.contains("episode") ||
            Regex("\\b(ep\\.?\\s*\\d+|\\d{1,2}\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)|" +
                "(january|february|march|april|may|june|july|august|september|october|november|december)\\s+\\d{1,2})")
                .containsMatchIn(lowerTitle)

        return when {
            isPromo -> ExtractedZee5Link(
                title = displayTitle,
                url = normalizedUrl,
                type = ExtractedItemType.PROMO_OR_CLIP,
                badgeText = "Clip / Promo",
                thumbnailUrl = safeThumb,
                subtitle = episodeSubtitle
            )
            hasEpisodeId || (detailsIdx >= 0 && segments.size >= detailsIdx + 4) || looksLikeEpisodeTitle -> {
                val isBeforeTvOrPremium = lowerMeta.contains("before tv") ||
                    lowerMeta.contains("before-tv") ||
                    lowerMeta.contains("premium") ||
                    lowerTitle.contains("before tv")
                ExtractedZee5Link(
                    title = displayTitle,
                    url = normalizedUrl,
                    type = ExtractedItemType.EPISODE,
                    badgeText = if (isBeforeTvOrPremium) "Before TV / Premium" else "Full Episode",
                    thumbnailUrl = safeThumb,
                    subtitle = episodeSubtitle
                )
            }
            hasShowId || (detailsIdx >= 0 && segments.size == detailsIdx + 3) -> {
                ExtractedZee5Link(
                    title = displayTitle,
                    url = normalizedUrl,
                    type = ExtractedItemType.SERIAL,
                    badgeText = "Telugu Serial",
                    thumbnailUrl = safeThumb,
                    subtitle = episodeSubtitle
                )
            }
            else -> null
        }
    }

    private fun extractReadableSubtitle(cardMeta: String, url: String): String {
        val parts = mutableListOf<String>()
        val epMatch = Regex("\\b(E\\d+|Ep\\.?\\s*\\d+|Episode\\s*\\d+)\\b", RegexOption.IGNORE_CASE)
            .find(cardMeta)
        if (epMatch != null) parts.add(epMatch.value.trim())

        val dateMatch = Regex(
            "\\b(\\d{1,2}\\s+(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*(\\s+\\d{4})?|" +
                "(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Oct|Nov|Dec)[a-z]*\\s+\\d{1,2}(,?\\s*\\d{4})?)\\b",
            RegexOption.IGNORE_CASE
        ).find(cardMeta)
        if (dateMatch != null) parts.add(dateMatch.value.trim())

        val durationMatch = Regex("\\b(\\d{1,2}\\s*m(in)?|\\d{1,2}:\\d{2})\\b", RegexOption.IGNORE_CASE)
            .find(cardMeta)
        if (durationMatch != null) parts.add(durationMatch.value.trim())

        if (parts.isNotEmpty()) {
            return parts.distinct().take(3).joinToString(" • ")
        }

        // Fallback: extract readable date from ZEE5 episode slug if present
        val slugDate = Regex("(january|february|march|april|may|june|july|august|september|october|november|december)-(\\d{1,2})-(\\d{4})", RegexOption.IGNORE_CASE)
            .find(url)
        if (slugDate != null) {
            val month = slugDate.groupValues[1].replaceFirstChar { it.uppercase() }
            val day = slugDate.groupValues[2]
            val year = slugDate.groupValues[3]
            return "$month $day, $year"
        }
        return ""
    }
}
