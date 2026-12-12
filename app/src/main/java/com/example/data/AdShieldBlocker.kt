package com.example.data

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream

enum class ShieldLevel(val label: String, val description: String) {
    AGGRESSIVE(
        label = "Aggressive",
        description = "Brave-grade blocking: stops video ad SDKs (IMA/VAST/DFP), ad clips, banners, app-nags, and trackers"
    ),
    STANDARD(
        label = "Standard",
        description = "Blocks display banners, popups, and social trackers while allowing ad-supported player checks"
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
 * Brave-inspired aggressive network & cosmetic ad/tracker blocker tuned for official ZEE5 playback.
 * Intercepts third-party video ad SDKs, VAST/VMAP ad pods, display ad exchanges, and trackers
 * BEFORE media-extension checks so video-ad .mp4/.m3u8 files from ad servers are blocked cleanly
 * while first-party ZEE5 episode streams and DRM licenses remain intact.
 */
object AdShieldBlocker {

    // First-party ZEE5 & legitimate auth/CDN hosts that carry actual episode playback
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

    // Dedicated video ad servers, SSAI/DAI/IMA SDKs, and ad media CDNs (checked FIRST in Aggressive mode)
    private val videoAdSdkHosts = setOf(
        "imasdk.googleapis.com",
        "pubads.g.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "googleads.g.doubleclick.net",
        "adclick.g.doubleclick.net",
        "cm.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "doubleclick.net",
        "g.doubleclick.net",
        "dai.google.com",
        "s0.2mdn.net",
        "2mdn.net",
        "fwmrm.net",
        "freewheel.tv",
        "spotxchange.com",
        "spotx.tv",
        "springserve.com",
        "innovid.com",
        "s.innovid.com",
        "dts.innovid.com",
        "vid.springserve.com",
        "fundingchoicesmessages.google.com",
        "pagead2.googlesyndication.com",
        "tpc.googlesyndication.com",
        "googlesyndication.com",
        "googleadservices.com",
        "adservice.google.com",
        "adservice.google.co.in",
        "partner.googleadservices.com",
        "ade.googlesyndication.com",
        "imasdk.google.com",
        "ads.stickyadstv.com",
        "v.lkqd.net",
        "ad.lkqd.net",
        "t.lkqd.net",
        "ads.tremorhub.com",
        "vidstat.taboola.com",
        "adserver.adtech.de",
        "adserver.adtechus.com",
        "ads.pubmatic.com",
        "hbopenbid.pubmatic.com",
        "image6.pubmatic.com",
        "vid.pubmatic.com",
        "sync.search.spotxchange.com"
    )

    // Display, banner, native, popunder, and programmatic ad exchanges
    private val displayAdHosts = setOf(
        "criteo.com",
        "criteo.net",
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
        "match.adsrvr.org",
        "pubmatic.com",
        "colombiaonline.com",
        "ade.clmbtech.com",
        "static.clmbtech.com",
        "zergnet.com",
        "adform.net",
        "adroll.com",
        "bidr.io",
        "turn.com",
        "mathtag.com",
        "rfihub.com",
        "everesttech.net",
        "serving-sys.com",
        "flashtalking.com",
        "sizmek.com",
        "gumgum.com",
        "kargo.com",
        "yieldlab.net"
    )

    // Social pixels & behavioral trackers blocked in both Standard and Aggressive modes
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

    // Extra ad-verification, telemetry & analytics beacons blocked in Aggressive mode
    private val aggressiveTrackerHosts = setOf(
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
        "api.amplitude.com",
        "conviva.com",
        "cws.conviva.com"
    )

    // URL path patterns strongly indicating ad pods/tags (even on third-party CDNs)
    private val aggressiveAdPathPatterns = listOf(
        "/gampad/",
        "/pagead/",
        "/pcs/view",
        "/adserver/",
        "/adservice/",
        "/adtag",
        "/adpod",
        "/preroll",
        "/midroll",
        "/postroll",
        "/vast?",
        "/vast/",
        "/vmap?",
        "/vmap/",
        "vast.xml",
        "vmap.xml",
        "ima3.js",
        "/gtm.js",
        "/gtag/js",
        "/fbevents.js",
        "/prebid"
    )

    // First-party ad paths on zee5/CDN that are strictly ad-tag endpoints (NOT episode content)
    private val firstPartyAdOnlyPaths = listOf(
        "/gampad/",
        "/vast?",
        "/vmap?",
        "vast.xml",
        "vmap.xml",
        "/adserver/",
        "/preroll/",
        "/midroll/"
    )

    private val drmAndCoreApiHints = listOf(
        "widevine",
        "license",
        "/drm/",
        "spapi",
        "gwapi",
        "catalogapi",
        "useraction",
        "b2bapi",
        "entitlement",
        "playback",
        "subscription",
        "authtoken",
        "session"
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

        val uri = runCatching { Uri.parse(urlString) }.getOrNull() ?: return ShieldDecision(false)
        val host = uri.host?.lowercase() ?: return ShieldDecision(false)
        val pathAndQuery = ((uri.path ?: "") + (uri.query?.let { "?$it" } ?: "")).lowercase()
        val lowerFull = urlString.lowercase()

        // 0. Never block Widevine DRM license exchanges or core ZEE5 catalog/auth APIs
        if (drmAndCoreApiHints.any { lowerFull.contains(it) }) {
            return ShieldDecision(blocked = false)
        }

        // 1. In Aggressive mode, block video ad SDKs & ad media servers FIRST (catches .mp4/.m3u8 ad clips!)
        if (level == ShieldLevel.AGGRESSIVE && hostMatchesSet(host, videoAdSdkHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.VIDEO_AD_SDK)
        }

        // 2. First-party ZEE5 / CDN protection: only block explicit VAST/VMAP/preroll ad-tag paths in Aggressive mode
        if (isEssentialFirstPartyHost(host)) {
            if (level == ShieldLevel.AGGRESSIVE && firstPartyAdOnlyPaths.any { pathAndQuery.contains(it) }) {
                return ShieldDecision(blocked = true, host = host, category = BlockedCategory.VIDEO_AD_SDK)
            }
            return ShieldDecision(blocked = false)
        }

        // 3. Block third-party display/banner/popunder ad networks in all Shield modes
        if (hostMatchesSet(host, displayAdHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.AD)
        }

        // 4. Block Google display ads in Standard mode too (without breaking IMA if Standard is chosen)
        if (host == "pagead2.googlesyndication.com" ||
            host == "tpc.googlesyndication.com" ||
            host == "googleadservices.com" ||
            host == "www.googleadservices.com" ||
            host == "adservice.google.com" ||
            host == "adservice.google.co.in"
        ) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.AD)
        }

        // 5. Block cross-site trackers
        if (hostMatchesSet(host, standardTrackerHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.TRACKER)
        }
        if (level == ShieldLevel.AGGRESSIVE && hostMatchesSet(host, aggressiveTrackerHosts)) {
            return ShieldDecision(blocked = true, host = host, category = BlockedCategory.TRACKER)
        }

        // 6. Aggressive ad-pod / VAST / VMAP / prebid path patterns on any third-party host
        if (level == ShieldLevel.AGGRESSIVE && aggressiveAdPathPatterns.any { pathAndQuery.contains(it) }) {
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
            lower.contains(".xml") || lower.contains("vast") || lower.contains("vmap") || lower.contains("gampad") -> "application/xml"
            else -> "text/plain"
        }
        val body = when (mimeType) {
            "application/json" -> "{}"
            "application/xml" -> "<?xml version=\"1.0\" encoding=\"UTF-8\"?><VAST version=\"3.0\"/>"
            else -> ""
        }
        return WebResourceResponse(
            mimeType,
            "utf-8",
            200,
            "OK",
            mapOf(
                "Cache-Control" to "no-store",
                "Access-Control-Allow-Origin" to "*",
                "X-Telugu-Shields" to "blocked"
            ),
            ByteArrayInputStream(body.toByteArray(Charsets.UTF_8))
        )
    }

    /**
     * Brave-style cosmetic CSS + lightweight MutationObserver ad-overlay cleaner:
     * - Hides display banners, GPT/DFP frames, sponsored slots, and "Open in App" nag strips
     * - Automatically skips/mutes active third-party ad overlays (e.g., IMA ad slots) without touching the main episode video.
     */
    val COSMETIC_SHIELD_JS: String = """
        (function() {
            try {
                var styleId = 'telugu-serials-brave-shield-css';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent = [
                        'ins.adsbygoogle',
                        '[id^="google_ads_iframe"]',
                        '[id*="div-gpt-ad"]',
                        '[class*="gpt-ad"]',
                        '[class*="ad-banner"]',
                        '[class*="adBanner"]',
                        '[class*="adContainer"]',
                        '[class*="ad-container"]',
                        '[class*="ima-ad-container"]',
                        '[class*="video-ads"]',
                        '[class*="sponsored"]',
                        '[class*="appDownload"]',
                        '[class*="downloadApp"]',
                        '[class*="smartBanner"]',
                        '[data-ad-slot]',
                        '[data-google-query-id]',
                        'iframe[src*="doubleclick.net"]',
                        'iframe[src*="googlesyndication.com"]',
                        'iframe[src*="taboola.com"]',
                        'iframe[src*="outbrain.com"]',
                        'iframe[src*="2mdn.net"]',
                        '.dfp-ad-unit',
                        '.sponsored-ad-slot'
                    ].join(', ') + ' { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; max-height: 0 !important; overflow: hidden !important; pointer-events: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }

                if (!window.__teluguShieldObserverInstalled) {
                    window.__teluguShieldObserverInstalled = true;
                    var cleanAds = function() {
                        try {
                            // Auto-click explicit Skip Ad buttons if any ad pod appears
                            var buttons = document.querySelectorAll('button, [role="button"], [class*="skip"]');
                            for (var i = 0; i < buttons.length; i++) {
                                var txt = (buttons[i].innerText || buttons[i].getAttribute('aria-label') || '').trim().toLowerCase();
                                if (txt === 'skip ad' || txt === 'skip ads' || txt.indexOf('skip ad') === 0) {
                                    buttons[i].click();
                                }
                            }
                            // Neutralize video elements strictly inside dedicated IMA/ad containers (never the main show player)
                            var adVideos = document.querySelectorAll('[class*="ima-ad"] video, [class*="ad-container"] video, [class*="video-ads"] video');
                            for (var j = 0; j < adVideos.length; j++) {
                                var av = adVideos[j];
                                av.muted = true;
                                if (isFinite(av.duration) && av.duration > 0 && av.duration < 180) {
                                    av.currentTime = av.duration;
                                }
                            }
                        } catch (e) {}
                    };
                    cleanAds();
                    var timer = null;
                    var obs = new MutationObserver(function() {
                        if (timer) return;
                        timer = setTimeout(function() {
                            timer = null;
                            cleanAds();
                        }, 400);
                    });
                    if (document.body) {
                        obs.observe(document.body, { childList: true, subtree: true });
                    }
                }
            } catch (e) {}
        })();
    """.trimIndent()
}
