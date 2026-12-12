package com.example.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

enum class ShieldLevel(val label: String, val description: String) {
    STANDARD(
        label = "Standard",
        description = "Blocks banner ads, popups, and social trackers while preserving ZEE5 full-episode playback"
    ),
    AGGRESSIVE(
        label = "Aggressive",
        description = "Also blocks video ad SDKs (IMA/VAST) and analytics beacons; disable if an episode stalls"
    )
}

enum class BlockedCategory(val label: String) {
    AD("Ad"),
    TRACKER("Tracker"),
    VIDEO_AD_SDK("Video Ad")
}

data class BlockedRequestEvent(
    val host: String,
    val category: BlockedCategory
)

data class ShieldDecision(
    val blocked: Boolean,
    val host: String = "",
    val category: BlockedCategory? = null
)

/**
 * Brave-inspired network & cosmetic ad/tracker blocker tuned for official ZEE5 Telugu playback.
 * Strictly preserves all video manifests, media segments, Widevine DRM licenses, and ZEE5 player
 * APIs so full episodes never fall back to promos.
 */
object AdShieldBlocker {

    // Essential first-party & playback/auth/DRM domains that must NEVER be blocked
    private val essentialAllowlistSuffixes = listOf(
        "zee5.com",
        "zee5.io",
        "z5.app",
        "zee5.tv",
        "akamaized.net",
        "akamaihd.net",
        "cloudfront.net",
        "fastly.net",
        "accounts.google.com",
        "appleid.apple.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com"
    )

    // Media & DRM URL hints that must NEVER be blocked at any shield level
    private val mediaAndDrmSafeHints = listOf(
        ".m3u8",
        ".mpd",
        ".m4s",
        ".mp4",
        ".ts",
        ".vtt",
        ".key",
        "widevine",
        "drm",
        "license",
        "spapi",
        "gwapi",
        "catalogapi",
        "useraction",
        "b2bapi",
        "manifest"
    )

    // Standard third-party display/banner/popunder ad networks (100% safe for full-episode playback)
    private val standardAdHosts = setOf(
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "googleadservices.com",
        "www.googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.in",
        "partner.googleadservices.com",
        "ads.pubmatic.com",
        "hbopenbid.pubmatic.com",
        "criteo.com",
        "static.criteo.net",
        "bidder.criteo.com",
        "gum.criteo.com",
        "taboola.com",
        "cdn.taboola.com",
        "trc.taboola.com",
        "outbrain.com",
        "widgets.outbrain.com",
        "amazon-adsystem.com",
        "aax.amazon-adsystem.com",
        "c.amazon-adsystem.com",
        "rubiconproject.com",
        "fastlane.rubiconproject.com",
        "openx.net",
        "adnxs.com",
        "ib.adnxs.com",
        "casalemedia.com",
        "indexww.com",
        "smartadserver.com",
        "bidswitch.net",
        "teads.tv",
        "a.teads.tv",
        "inmobi.com",
        "applovin.com",
        "vungle.com",
        "adcolony.com",
        "unityads.unity3d.com",
        "mgid.com",
        "revcontent.com",
        "propellerads.com",
        "popads.net",
        "popcash.net",
        "media.net",
        "contextual.media.net",
        "ads.yahoo.com",
        "advertising.com",
        "yieldmo.com",
        "sharethrough.com",
        "33across.com",
        "triplelift.com",
        "lijit.com",
        "sovrn.com",
        "adsrvr.org",
        "match.adsrvr.org"
    )

    // Cross-site social pixels & behavioral trackers safe to block in Standard mode
    private val standardTrackerHosts = setOf(
        "connect.facebook.net",
        "pixel.facebook.com",
        "hotjar.com",
        "static.hotjar.com",
        "script.hotjar.com",
        "quantserve.com",
        "pixel.quantserve.com",
        "edge.quantserve.com",
        "bat.bing.com",
        "analytics.tiktok.com",
        "snap.licdn.com",
        "px.ads.linkedin.com",
        "mc.yandex.ru",
        "fullstory.com",
        "rs.fullstory.com",
        "clarity.ms",
        "www.clarity.ms",
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "tapad.com"
    )

    // Analytics / video-ad SDK hosts blocked ONLY in Aggressive mode so Standard mode never blocks OTT player hooks
    private val aggressiveOnlyHosts = setOf(
        "imasdk.googleapis.com",
        "pubads.g.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "googleads.g.doubleclick.net",
        "adclick.g.doubleclick.net",
        "cm.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "doubleclick.net",
        "fwmrm.net",
        "freewheel.tv",
        "spotxchange.com",
        "spotx.tv",
        "springserve.com",
        "innovid.com",
        "s.innovid.com",
        "conviva.com",
        "cws.conviva.com",
        "dai.google.com",
        "s0.2mdn.net",
        "fundingchoicesmessages.google.com",
        "www.google-analytics.com",
        "ssl.google-analytics.com",
        "analytics.google.com",
        "www.googletagmanager.com",
        "region1.google-analytics.com",
        "scorecardresearch.com",
        "sb.scorecardresearch.com",
        "moatads.com",
        "z.moatads.com",
        "doubleverify.com",
        "cdn.doubleverify.com",
        "adsafeprotected.com",
        "pixel.adsafeprotected.com",
        "chartbeat.com",
        "static.chartbeat.com",
        "ping.chartbeat.net",
        "mixpanel.com",
        "api.mixpanel.com",
        "api-js.mixpanel.com",
        "clevertap.com",
        "wzrkt.com",
        "branch.io",
        "api2.branch.io",
        "cdn.branch.io",
        "appsflyer.com",
        "websdk.appsflyer.com",
        "newrelic.com",
        "js-agent.newrelic.com",
        "bam.nr-data.net",
        "omtrdc.net",
        "demdex.net",
        "dpm.demdex.net",
        "segment.io",
        "cdn.segment.com",
        "api.segment.io",
        "amplitude.com",
        "api.amplitude.com"
    )

    private val standardBlockedPathPatterns = listOf(
        "/pagead/",
        "/pcs/view",
        "/fbevents.js",
        "/prebid"
    )

    private val aggressiveBlockedPathPatterns = listOf(
        "/gampad/",
        "/gtm.js",
        "/gtag/js",
        "/adserver/",
        "/adservice/",
        "/vast?",
        "/vmap?"
    )

    private fun hostMatchesSet(host: String, domains: Set<String>): Boolean {
        if (host in domains) return true
        return domains.any { domain -> host.endsWith(".$domain") }
    }

    private fun isEssentialFirstPartyHost(host: String): Boolean {
        if (host == "imasdk.googleapis.com") return false
        return essentialAllowlistSuffixes.any { allowed ->
            host == allowed || host.endsWith(".$allowed")
        }
    }

    fun evaluateRequest(
        urlString: String?,
        isMainFrame: Boolean,
        shieldsEnabled: Boolean,
        level: ShieldLevel
    ): ShieldDecision {
        if (!shieldsEnabled || isMainFrame || urlString.isNullOrBlank()) {
            return ShieldDecision(blocked = false)
        }

        val lowerFull = urlString.lowercase()
        // Never block HLS/DASH video streams, subtitles, DRM licenses, or ZEE5 playback APIs
        if (mediaAndDrmSafeHints.any { lowerFull.contains(it) }) {
            return ShieldDecision(blocked = false)
        }

        val uri = runCatching { Uri.parse(urlString) }.getOrNull() ?: return ShieldDecision(false)
        val host = uri.host?.lowercase() ?: return ShieldDecision(false)
        val pathAndQuery = ((uri.path ?: "") + (uri.query?.let { "?$it" } ?: "")).lowercase()

        // 1. Aggressive-only video ad SDKs & OTT analytics hooks
        if (level == ShieldLevel.AGGRESSIVE && hostMatchesSet(host, aggressiveOnlyHosts)) {
            val cat = if (host.contains("ima") || host.contains("doubleclick") || host.contains("fwmrm") || host.contains("freewheel")) {
                BlockedCategory.VIDEO_AD_SDK
            } else {
                BlockedCategory.TRACKER
            }
            return ShieldDecision(blocked = true, host = host, category = cat)
        }

        // 2. Never block essential ZEE5 streaming, DRM, CDN, or authentication endpoints
        if (isEssentialFirstPartyHost(host)) {
            return ShieldDecision(blocked = false)
        }

        // 3. Standard third-party display/banner ad networks
        if (hostMatchesSet(host, standardAdHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.AD)
        }

        // 4. Standard third-party social pixels & trackers
        if (hostMatchesSet(host, standardTrackerHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.TRACKER)
        }

        // 5. Path heuristics
        if (standardBlockedPathPatterns.any { pathAndQuery.contains(it) }) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.AD)
        }
        if (level == ShieldLevel.AGGRESSIVE && aggressiveBlockedPathPatterns.any { pathAndQuery.contains(it) }) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.VIDEO_AD_SDK)
        }

        return ShieldDecision(blocked = false)
    }

    fun createEmptyBlockedResponse(urlString: String?): WebResourceResponse {
        val lower = urlString?.lowercase().orEmpty()
        val mimeType = when {
            lower.contains(".js") -> "application/javascript"
            lower.contains(".css") -> "text/css"
            lower.contains(".json") -> "application/json"
            lower.contains(".xml") || lower.contains("vast") || lower.contains("vmap") -> "application/xml"
            else -> "text/plain"
        }
        val body = when (mimeType) {
            "application/json" -> "{}"
            "application/xml" -> "<VAST version=\"3.0\"/>"
            else -> ""
        }
        return WebResourceResponse(
            mimeType,
            "utf-8",
            200,
            "OK",
            mapOf(
                "Cache-Control" to "no-store",
                "X-Telugu-Shields" to "blocked"
            ),
            ByteArrayInputStream(body.toByteArray(Charsets.UTF_8))
        )
    }

    val COSMETIC_SHIELD_JS: String = """
        (function() {
            try {
                var styleId = 'telugu-serials-brave-shield-css';
                if (document.getElementById(styleId)) return;
                var style = document.createElement('style');
                style.id = styleId;
                style.textContent = [
                    'ins.adsbygoogle',
                    '[id^="google_ads_iframe"]',
                    '[id*="div-gpt-ad"]',
                    '[class*="gpt-ad"]',
                    '[data-ad-slot]',
                    '[data-google-query-id]',
                    'iframe[src*="doubleclick.net"]',
                    'iframe[src*="googlesyndication.com"]',
                    'iframe[src*="taboola.com"]',
                    'iframe[src*="outbrain.com"]',
                    '.ad-banner-container',
                    '.dfp-ad-unit',
                    '.sponsored-ad-slot'
                ].join(', ') + ' { display: none !important; height: 0 !important; min-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
                (document.head || document.documentElement).appendChild(style);
            } catch (e) {}
        })();
    """.trimIndent()
}
