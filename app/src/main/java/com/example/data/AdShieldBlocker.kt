package com.example.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

enum class ShieldLevel(val label: String, val description: String) {
    STANDARD(
        label = "Standard",
        description = "Blocks banner ads, popups, and trackers while keeping ZEE5 video playback smooth"
    ),
    AGGRESSIVE(
        label = "Aggressive",
        description = "Also blocks video ad SDKs (IMA/VAST/SSAI) and hides empty ad containers"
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
 * Protects first-party ZEE5 video streams, DRM licenses, and authentication while blocking
 * third-party ad networks, ad tags, and tracking beacons at the network layer.
 */
object AdShieldBlocker {

    // Essential first-party & playback/auth domains that must NEVER be blocked
    private val essentialAllowlistSuffixes = listOf(
        "zee5.com",
        "zee5.io",
        "z5.app",
        "akamaized.net",
        "akamaihd.net",
        "cloudfront.net",
        "fastly.net",
        "accounts.google.com",
        "appleid.apple.com",
        "fonts.googleapis.com",
        "fonts.gstatic.com"
    )

    // Standard third-party banner/popunder ad networks (safe for ZEE5 full-episode playback)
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

    // Cross-site analytics, fingerprinting, and behavioral tracking beacons
    private val trackerHosts = setOf(
        "www.google-analytics.com",
        "ssl.google-analytics.com",
        "analytics.google.com",
        "www.googletagmanager.com",
        "region1.google-analytics.com",
        "scorecardresearch.com",
        "sb.scorecardresearch.com",
        "connect.facebook.net",
        "www.facebook.com",
        "pixel.facebook.com",
        "moatads.com",
        "z.moatads.com",
        "doubleverify.com",
        "cdn.doubleverify.com",
        "adsafeprotected.com",
        "pixel.adsafeprotected.com",
        "hotjar.com",
        "static.hotjar.com",
        "script.hotjar.com",
        "chartbeat.com",
        "static.chartbeat.com",
        "ping.chartbeat.net",
        "quantserve.com",
        "pixel.quantserve.com",
        "edge.quantserve.com",
        "mixpanel.com",
        "api.mixpanel.com",
        "api-js.mixpanel.com",
        "clevertap.com",
        "wzrkt.com",
        "d2r1yp2w7bby2u.cloudfront.net",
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
        "krxd.net",
        "bluekai.com",
        "rlcdn.com",
        "tapad.com",
        "bat.bing.com",
        "analytics.tiktok.com",
        "snap.licdn.com",
        "px.ads.linkedin.com",
        "mc.yandex.ru",
        "fullstory.com",
        "rs.fullstory.com",
        "segment.io",
        "cdn.segment.com",
        "api.segment.io",
        "amplitude.com",
        "api.amplitude.com",
        "clarity.ms",
        "www.clarity.ms"
    )

    // Video ad SDK & VAST/IMA ad-tag endpoints (blocked in Aggressive Shields mode)
    private val videoAdSdkHosts = setOf(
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
        "fundingchoicesmessages.google.com"
    )

    private val blockedPathPatterns = listOf(
        "/pagead/",
        "/gampad/",
        "/pcs/view",
        "/fbevents.js",
        "/gtm.js",
        "/gtag/js",
        "/prebid",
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
        // Explicit exception: still allow blocking known Google ad/tracking subdomains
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

        val uri = runCatching { Uri.parse(urlString) }.getOrNull() ?: return ShieldDecision(false)
        val host = uri.host?.lowercase() ?: return ShieldDecision(false)
        val pathAndQuery = ((uri.path ?: "") + (uri.query?.let { "?$it" } ?: "")).lowercase()

        // 1. Check Aggressive video ad SDKs first (some share googleapis.com suffix)
        if (level == ShieldLevel.AGGRESSIVE && hostMatchesSet(host, videoAdSdkHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.VIDEO_AD_SDK)
        }

        // 2. Never block essential ZEE5 streaming, DRM, CDN, or authentication endpoints
        if (isEssentialFirstPartyHost(host)) {
            return ShieldDecision(blocked = false)
        }

        // 3. Standard third-party ad networks
        if (hostMatchesSet(host, standardAdHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.AD)
        }

        // 4. Cross-site trackers & telemetry beacons
        if (hostMatchesSet(host, trackerHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.TRACKER)
        }

        // 5. Generic third-party ad/tracker path heuristics
        if (blockedPathPatterns.any { pathAndQuery.contains(it) }) {
            val cat = if (pathAndQuery.contains("vast") || pathAndQuery.contains("vmap") || pathAndQuery.contains("gampad")) {
                if (level == ShieldLevel.AGGRESSIVE) BlockedCategory.VIDEO_AD_SDK else return ShieldDecision(false)
            } else {
                BlockedCategory.AD
            }
            return ShieldDecision(blocked = true, host = host, category = cat)
        }

        return ShieldDecision(blocked = false)
    }

    /**
     * Returns an instant empty 200 OK response matching the requested resource MIME type
     * so blocked ad/tracker scripts resolve cleanly without triggering retry loops or UI stalls.
     */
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

    /**
     * Non-destructive cosmetic CSS injection (Brave Shields style) that collapses empty
     * third-party ad containers & sticky promotional banners without ever touching video players,
     * sign-in modals, or official episode navigation.
     */
    val COSMETIC_SHIELD_JS: String = """
        (function() {
            try {
                var styleId = 'telugu-serials-brave-shield-css';
                var existing = document.getElementById(styleId);
                if (existing) return;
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
