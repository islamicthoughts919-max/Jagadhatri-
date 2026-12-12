package com.example.ui.web

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.media.MediaDrm
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.PermissionRequest
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.AdShieldBlocker
import com.example.data.BlockedRequestEvent
import com.example.data.DetectedVideoStream
import com.example.data.ExternalPlayerLauncher
import com.example.data.ExtractedZee5Link
import com.example.data.ShieldLevel
import com.example.data.StreamQualityMode
import com.example.data.Zee5UrlGuard
import com.example.ui.WebViewCommand
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONArray
import org.json.JSONTokener
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

/**
 * Clean Chrome User-Agents & Desktop Client Hints without Android WebView's "; wv" marker.
 * Desktop Mode is default so ZEE5 consistently serves full episodes instead of mobile-web promo previews.
 */
object OfficialBrowserUserAgents {
    const val DESKTOP_CHROME =
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Safari/537.36"

    const val MOBILE_CHROME =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/134.0.0.0 Mobile Safari/537.36"

    val DESKTOP_REQUEST_HEADERS: Map<String, String> = mapOf(
        "Sec-CH-UA-Mobile" to "?0",
        "Sec-CH-UA-Platform" to "\"Linux\""
    )

    // Standard Widevine DRM UUID (edef8ba9-79d6-4ace-a3c8-27dcd51d21ed)
    private val WIDEVINE_UUID = UUID(-0x121074568629b532L, -0x5c37d8232ae2de13L)

    fun isWidevineDrmSupported(): Boolean {
        return runCatching {
            MediaDrm.isCryptoSchemeSupported(WIDEVINE_UUID)
        }.getOrDefault(false)
    }

    /**
     * Keeps ZEE5 in consistent Desktop Browser mode (preventing intermittent mobile-web promo fallbacks)
     * and enforces the user's selected StreamQualityMode (default: "auto" adaptive bitrate + auto-play).
     */
    fun buildDesktopAndStreamModeJs(
        desktopModeEnabled: Boolean,
        streamQualityMode: StreamQualityMode
    ): String {
        val qualityVal = streamQualityMode.zee5StorageValue
        val desktopBlock = if (desktopModeEnabled) {
            """
                var vp = document.querySelector('meta[name="viewport"]');
                if (!vp) {
                    vp = document.createElement('meta');
                    vp.name = 'viewport';
                    (document.head || document.documentElement).appendChild(vp);
                }
                vp.setAttribute('content', 'width=1280, initial-scale=0.35, minimum-scale=0.25, maximum-scale=3.0, user-scalable=yes');

                if (!window.__teluguDesktopPatched) {
                    window.__teluguDesktopPatched = true;
                    try {
                        Object.defineProperty(navigator, 'platform', {
                            get: function() { return 'Linux x86_64'; },
                            configurable: true
                        });
                    } catch (e) {}
                    try {
                        Object.defineProperty(navigator, 'maxTouchPoints', {
                            get: function() { return 0; },
                            configurable: true
                        });
                    } catch (e) {}
                    try {
                        var desktopUaData = {
                            brands: [
                                { brand: 'Chromium', version: '134' },
                                { brand: 'Google Chrome', version: '134' },
                                { brand: 'Not:A-Brand', version: '24' }
                            ],
                            mobile: false,
                            platform: 'Linux',
                            getHighEntropyValues: function() {
                                return Promise.resolve({
                                    architecture: 'x86',
                                    bitness: '64',
                                    mobile: false,
                                    model: '',
                                    platform: 'Linux',
                                    platformVersion: '6.6.0',
                                    uaFullVersion: '134.0.0.0'
                                });
                            }
                        };
                        Object.defineProperty(navigator, 'userAgentData', {
                            get: function() { return desktopUaData; },
                            configurable: true
                        });
                    } catch (e) {}
                }
            """.trimIndent()
        } else {
            ""
        }

        return """
            (function() {
                try {
                    $desktopBlock
                    // Enforce selected stream quality mode (default: auto adaptive bitrate)
                    var q = '$qualityVal';
                    try {
                        localStorage.setItem('videoQuality', q);
                        localStorage.setItem('zee5_video_quality', q);
                        localStorage.setItem('playbackQuality', q);
                        localStorage.setItem('autoPlay', 'true');
                    } catch (e) {}

                    // On episode pages (/0-1-), ensure stream auto-plays in Auto mode unless user paused it
                    var path = (window.location && window.location.pathname) ? window.location.pathname : '';
                    if (path.indexOf('/0-1-') !== -1) {
                        var videos = document.querySelectorAll('video');
                        for (var i = 0; i < videos.length; i++) {
                            var v = videos[i];
                            if (v.closest && (v.closest('[class*="ima-ad"]') || v.closest('[class*="ad-container"]') || v.closest('[class*="video-ads"]'))) {
                                continue;
                            }
                            if (!v.dataset.teluguAutoStarted && v.paused && v.readyState >= 2) {
                                v.dataset.teluguAutoStarted = '1';
                                var p = v.play();
                                if (p && p.catch) p.catch(function(){});
                            }
                        }
                    }
                } catch (e) {}
            })();
        """.trimIndent()
    }

    /**
     * Scans both active <video> elements and PerformanceResourceTiming entries for official
     * HLS (.m3u8), DASH (.mpd), or MP4 video stream URLs so external players can be launched reliably.
     */
    val SCAN_STREAMS_JS: String = """
        (function() {
            try {
                var urls = [];
                var seen = {};
                var add = function(u) {
                    if (!u || typeof u !== 'string') return;
                    if (u.indexOf('https://') !== 0) return;
                    if (seen[u]) return;
                    seen[u] = true;
                    urls.push(u);
                };
                var videos = document.querySelectorAll('video');
                for (var i = 0; i < videos.length; i++) {
                    add(videos[i].currentSrc || videos[i].src || '');
                    var srcs = videos[i].querySelectorAll('source[src]');
                    for (var j = 0; j < srcs.length; j++) add(srcs[j].src || '');
                }
                if (window.performance && performance.getEntriesByType) {
                    var entries = performance.getEntriesByType('resource') || [];
                    for (var k = entries.length - 1; k >= 0 && urls.length < 16; k--) {
                        var name = entries[k].name || '';
                        var lower = name.toLowerCase();
                        if (lower.indexOf('.m3u8') !== -1 || lower.indexOf('.mpd') !== -1 || lower.indexOf('.mp4') !== -1) {
                            add(name);
                        }
                    }
                }
                return JSON.stringify(urls);
            } catch (e) {
                return '[]';
            }
        })();
    """.trimIndent()
    /**
     * In TV Fullscreen Player mode, gently expands and centers the official ZEE5 <video> player
     * to fill the TV viewport so older viewers see only the episode with zero web-page clutter.
     */
    val TV_THEATER_PLAYER_JS: String = """
        (function() {
            try {
                var path = (window.location && window.location.pathname) ? window.location.pathname : '';
                if (path.indexOf('/0-1-') === -1) return;
                var styleId = 'telugu-tv-theater-css';
                if (!document.getElementById(styleId)) {
                    var style = document.createElement('style');
                    style.id = styleId;
                    style.textContent = 'html, body { background: #000 !important; overflow: hidden !important; } header, nav, footer, [class*="header"], [class*="Header"], [class*="footer"], [class*="Footer"] { display: none !important; }';
                    (document.head || document.documentElement).appendChild(style);
                }
                var v = document.querySelector('video');
                if (v) {
                    var playerBox = v.closest('[class*="player"], [class*="Player"], [id*="player"]') || v.parentElement;
                    if (playerBox && playerBox.style) {
                        playerBox.style.position = 'fixed';
                        playerBox.style.top = '0';
                        playerBox.style.left = '0';
                        playerBox.style.width = '100vw';
                        playerBox.style.height = '100vh';
                        playerBox.style.maxHeight = '100vh';
                        playerBox.style.zIndex = '99999';
                        playerBox.style.background = '#000';
                    }
                    v.style.width = '100%';
                    v.style.height = '100%';
                    v.style.objectFit = 'contain';
                }
            } catch (e) {}
        })();
    """.trimIndent()
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun OfficialZee5WebViewContainer(
    initialUrl: String,
    teluguFilterEnabled: Boolean,
    desktopModeEnabled: Boolean,
    streamQualityMode: StreamQualityMode,
    shieldsEnabled: Boolean,
    shieldLevel: ShieldLevel,
    cosmeticBlockingEnabled: Boolean,
    isInteractiveVisible: Boolean = true,
    tvTheaterMode: Boolean = false,
    commands: SharedFlow<WebViewCommand>,
    onPageStarted: (String) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onNavigationUpdated: (url: String, title: String?, canGoBack: Boolean, canGoForward: Boolean) -> Unit,
    onPageError: (String) -> Unit,
    onLinksExtracted: (List<ExtractedZee5Link>) -> Unit,
    onRequestBlocked: (BlockedRequestEvent) -> Unit,
    onStreamDetected: (DetectedVideoStream) -> Unit,
    onBlockedExternalUrl: (String) -> Unit,
    onDrmUnavailable: () -> Unit,
    onFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val hasWidevineDrm = remember { OfficialBrowserUserAgents.isWidevineDrmSupported() }

    val latestTeluguFilter by rememberUpdatedState(teluguFilterEnabled)
    val latestDesktopMode by rememberUpdatedState(desktopModeEnabled)
    val latestStreamQuality by rememberUpdatedState(streamQualityMode)
    val latestCosmeticBlocking by rememberUpdatedState(cosmeticBlockingEnabled)
    val latestTvTheaterMode by rememberUpdatedState(tvTheaterMode)
    val latestOnPageStarted by rememberUpdatedState(onPageStarted)
    val latestOnProgressChanged by rememberUpdatedState(onProgressChanged)
    val latestOnNavigationUpdated by rememberUpdatedState(onNavigationUpdated)
    val latestOnPageError by rememberUpdatedState(onPageError)
    val latestOnLinksExtracted by rememberUpdatedState(onLinksExtracted)
    val latestOnRequestBlocked by rememberUpdatedState(onRequestBlocked)
    val latestOnStreamDetected by rememberUpdatedState(onStreamDetected)
    val latestOnBlocked by rememberUpdatedState(onBlockedExternalUrl)
    val latestOnDrmUnavailable by rememberUpdatedState(onDrmUnavailable)
    val latestOnFullscreenChanged by rememberUpdatedState(onFullscreenChanged)

    // Thread-safe atomic refs read on WebView IO thread inside shouldInterceptRequest
    val atomicShieldsEnabled = remember { AtomicBoolean(shieldsEnabled) }
    val atomicShieldLevel = remember { AtomicReference(shieldLevel) }
    SideEffect {
        atomicShieldsEnabled.set(shieldsEnabled)
        atomicShieldLevel.set(shieldLevel)
    }

    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val webView = remember {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#0E0B14"))
            isFocusable = true
            isFocusableInTouchMode = true

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                mediaPlaybackRequiresUserGesture = false
                loadWithOverviewMode = true
                useWideViewPort = true
                builtInZoomControls = true
                displayZoomControls = false
                userAgentString = if (desktopModeEnabled) {
                    OfficialBrowserUserAgents.DESKTOP_CHROME
                } else {
                    OfficialBrowserUserAgents.MOBILE_CHROME
                }
                mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
                allowFileAccess = false
                allowContentAccess = false
                setSupportMultipleWindows(false)
                javaScriptCanOpenWindowsAutomatically = false
                cacheMode = WebSettings.LOAD_DEFAULT
            }

            if (desktopModeEnabled) {
                setInitialScale(1)
            }

            val currentWebView = this
            CookieManager.getInstance().apply {
                setAcceptCookie(true)
                setAcceptThirdPartyCookies(currentWebView, true)
            }
        }
    }

    val loadUrlWithMode: (WebView, String) -> Unit = remember {
        { targetWebView, targetUrl ->
            if (latestDesktopMode) {
                targetWebView.loadUrl(targetUrl, OfficialBrowserUserAgents.DESKTOP_REQUEST_HEADERS)
            } else {
                targetWebView.loadUrl(targetUrl)
            }
        }
    }

    // Keep User-Agent synchronized when persisted Desktop Mode preference loads
    LaunchedEffect(desktopModeEnabled, webView) {
        val desiredUa = if (desktopModeEnabled) {
            OfficialBrowserUserAgents.DESKTOP_CHROME
        } else {
            OfficialBrowserUserAgents.MOBILE_CHROME
        }
        if (webView.settings.userAgentString != desiredUa) {
            webView.settings.userAgentString = desiredUa
            webView.url?.let { loadUrlWithMode(webView, it) }
        }
    }

    // Re-apply stream quality preference (Auto default) whenever user changes it
    LaunchedEffect(streamQualityMode, webView) {
        webView.evaluateJavascript(
            OfficialBrowserUserAgents.buildDesktopAndStreamModeJs(latestDesktopMode, streamQualityMode),
            null
        )
    }

    // Prevent D-Pad focus from wandering into WebView while native ZEE5-TV menu is displayed on top
    LaunchedEffect(isInteractiveVisible, tvTheaterMode, webView) {
        webView.isFocusable = isInteractiveVisible
        webView.isFocusableInTouchMode = isInteractiveVisible
        webView.descendantFocusability = if (isInteractiveVisible) {
            ViewGroup.FOCUS_AFTER_DESCENDANTS
        } else {
            ViewGroup.FOCUS_BLOCK_DESCENDANTS
        }
        if (tvTheaterMode && isInteractiveVisible) {
            webView.evaluateJavascript(OfficialBrowserUserAgents.TV_THEATER_PLAYER_JS, null)
        }
    }

    // Pause video playback cleanly when TV/device enters low-power sleep (Android TV guideline)
    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> webView.onResume()
                Lifecycle.Event.ON_STOP -> {
                    webView.evaluateJavascript(
                        "(function(){var vs=document.querySelectorAll('video');for(var i=0;i<vs.length;i++){if(!vs[i].paused)vs[i].pause();}})();",
                        null
                    )
                    webView.onPause()
                    runCatching { CookieManager.getInstance().flush() }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val triggerReadOnlyScan = remember(webView) {
        {
            webView.evaluateJavascript(Zee5EpisodeExtractor.READ_ONLY_SCAN_JS) { result ->
                val links = Zee5EpisodeExtractor.parseExtractedJson(result)
                if (links.isNotEmpty()) {
                    latestOnLinksExtracted(links)
                }
            }
        }
    }

    val triggerStreamScan = remember(webView) {
        {
            webView.evaluateJavascript(OfficialBrowserUserAgents.SCAN_STREAMS_JS) { raw ->
                if (raw.isNullOrBlank() || raw == "null") return@evaluateJavascript
                runCatching {
                    val unwrapped = when (val token = JSONTokener(raw).nextValue()) {
                        is String -> token
                        else -> raw
                    }
                    val arr = JSONArray(unwrapped)
                    for (i in 0 until arr.length()) {
                        val candidate = arr.optString(i, "")
                        val stream = ExternalPlayerLauncher.detectStreamFromUrl(candidate)
                        if (stream != null) {
                            latestOnStreamDetected(stream)
                        }
                    }
                }
            }
        }
    }

    val delayedScanRunnable = remember(triggerReadOnlyScan, triggerStreamScan) {
        Runnable {
            triggerReadOnlyScan()
            triggerStreamScan()
            webView.evaluateJavascript(
                OfficialBrowserUserAgents.buildDesktopAndStreamModeJs(latestDesktopMode, latestStreamQuality),
                null
            )
            if (latestTvTheaterMode) {
                webView.evaluateJavascript(OfficialBrowserUserAgents.TV_THEATER_PLAYER_JS, null)
            }
        }
    }

    val lateHydrationScanRunnable = remember(triggerReadOnlyScan, triggerStreamScan) {
        Runnable {
            triggerReadOnlyScan()
            triggerStreamScan()
            if (latestTvTheaterMode) {
                webView.evaluateJavascript(OfficialBrowserUserAgents.TV_THEATER_PLAYER_JS, null)
            }
        }
    }

    DisposableEffect(webView) {
        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                latestOnProgressChanged(newProgress)
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                val url = view?.url ?: return
                latestOnNavigationUpdated(url, title, view.canGoBack(), view.canGoForward())
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (customFullscreenView != null) {
                    callback?.onCustomViewHidden()
                    return
                }
                customFullscreenView = view
                customViewCallback = callback
                latestOnFullscreenChanged(true)
            }

            override fun onHideCustomView() {
                customFullscreenView = null
                customViewCallback?.onCustomViewHidden()
                customViewCallback = null
                latestOnFullscreenChanged(false)
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                if (request == null) return
                val origin: Uri? = request.origin
                val protectedMediaOnly = request.resources.filter {
                    it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                }
                if (protectedMediaOnly.isNotEmpty() &&
                    Zee5UrlGuard.isAllowedProtectedMediaOrigin(origin)
                ) {
                    if (hasWidevineDrm) {
                        request.grant(protectedMediaOnly.toTypedArray())
                    } else {
                        request.deny()
                        mainHandler.post { latestOnDrmUnavailable() }
                    }
                } else {
                    request.deny()
                }
            }
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val url = request?.url?.toString()
                val decision = AdShieldBlocker.evaluateRequest(
                    urlString = url,
                    isMainFrame = request?.isForMainFrame == true,
                    shieldsEnabled = atomicShieldsEnabled.get(),
                    level = atomicShieldLevel.get()
                )
                if (decision.blocked && decision.category != null) {
                    val event = BlockedRequestEvent(
                        host = decision.host,
                        category = decision.category
                    )
                    mainHandler.post { latestOnRequestBlocked(event) }
                    return AdShieldBlocker.createEmptyBlockedResponse(url)
                }
                val detected = ExternalPlayerLauncher.detectStreamFromUrl(url)
                if (detected != null) {
                    mainHandler.post { latestOnStreamDetected(detected) }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val targetUrl = request?.url?.toString() ?: return true
                if (!Zee5UrlGuard.isAllowedWebViewNavigation(targetUrl)) {
                    latestOnBlocked("Kept inside official ZEE5")
                    return true
                }
                val routedUrl = Zee5UrlGuard.applyTeluguRouteFilter(targetUrl, latestTeluguFilter)
                if (routedUrl != targetUrl && view != null) {
                    loadUrlWithMode(view, routedUrl)
                    return true
                }
                return false
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                if (url != null) {
                    latestOnPageStarted(url)
                }
                if (view != null) {
                    view.evaluateJavascript(
                        OfficialBrowserUserAgents.buildDesktopAndStreamModeJs(
                            latestDesktopMode,
                            latestStreamQuality
                        ),
                        null
                    )
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                if (view != null && url != null) {
                    runCatching { CookieManager.getInstance().flush() }
                    latestOnNavigationUpdated(url, view.title, view.canGoBack(), view.canGoForward())
                    view.evaluateJavascript(
                        OfficialBrowserUserAgents.buildDesktopAndStreamModeJs(
                            latestDesktopMode,
                            latestStreamQuality
                        ),
                        null
                    )
                    if (atomicShieldsEnabled.get() && latestCosmeticBlocking) {
                        view.evaluateJavascript(AdShieldBlocker.COSMETIC_SHIELD_JS, null)
                    }
                    if (latestTvTheaterMode) {
                        view.evaluateJavascript(OfficialBrowserUserAgents.TV_THEATER_PLAYER_JS, null)
                    }
                    triggerReadOnlyScan()
                    triggerStreamScan()
                    mainHandler.removeCallbacks(delayedScanRunnable)
                    mainHandler.removeCallbacks(lateHydrationScanRunnable)
                    mainHandler.postDelayed(delayedScanRunnable, 1_500L)
                    mainHandler.postDelayed(lateHydrationScanRunnable, 3_600L)
                }
            }

            override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
                if (view != null && url != null) {
                    latestOnNavigationUpdated(url, view.title, view.canGoBack(), view.canGoForward())
                    view.evaluateJavascript(
                        OfficialBrowserUserAgents.buildDesktopAndStreamModeJs(
                            latestDesktopMode,
                            latestStreamQuality
                        ),
                        null
                    )
                    if (atomicShieldsEnabled.get() && latestCosmeticBlocking) {
                        view.evaluateJavascript(AdShieldBlocker.COSMETIC_SHIELD_JS, null)
                    }
                    if (latestTvTheaterMode) {
                        view.evaluateJavascript(OfficialBrowserUserAgents.TV_THEATER_PLAYER_JS, null)
                    }
                    mainHandler.removeCallbacks(delayedScanRunnable)
                    mainHandler.removeCallbacks(lateHydrationScanRunnable)
                    mainHandler.postDelayed(delayedScanRunnable, 1_200L)
                    mainHandler.postDelayed(lateHydrationScanRunnable, 3_200L)
                }
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                if (request?.isForMainFrame == true) {
                    val desc = error?.description?.toString()?.takeIf { it.isNotBlank() }
                        ?: "Could not reach official ZEE5. Check your connection and retry."
                    latestOnPageError(desc)
                }
            }
        }

        if (webView.url == null) {
            loadUrlWithMode(webView, initialUrl)
        }

        onDispose {
            mainHandler.removeCallbacks(delayedScanRunnable)
            mainHandler.removeCallbacks(lateHydrationScanRunnable)
            customViewCallback?.onCustomViewHidden()
            runCatching { CookieManager.getInstance().flush() }
            webView.stopLoading()
            (webView.parent as? ViewGroup)?.removeView(webView)
            webView.destroy()
        }
    }

    LaunchedEffect(commands, webView) {
        commands.collect { command ->
            when (command) {
                is WebViewCommand.LoadUrl -> {
                    if (Zee5UrlGuard.isAllowedWebViewNavigation(command.url)) {
                        loadUrlWithMode(webView, command.url)
                    }
                }
                is WebViewCommand.ApplyDesktopMode -> {
                    webView.settings.userAgentString = if (command.enabled) {
                        OfficialBrowserUserAgents.DESKTOP_CHROME
                    } else {
                        OfficialBrowserUserAgents.MOBILE_CHROME
                    }
                    webView.setInitialScale(if (command.enabled) 1 else 0)
                    webView.url?.let { loadUrlWithMode(webView, it) } ?: webView.reload()
                }
                WebViewCommand.ClearSiteDataAndReload -> {
                    runCatching {
                        CookieManager.getInstance().removeAllCookies(null)
                        CookieManager.getInstance().flush()
                        webView.clearCache(true)
                        webView.clearHistory()
                    }
                    webView.url?.let { loadUrlWithMode(webView, it) } ?: webView.reload()
                }
                WebViewCommand.GoBack -> {
                    if (customFullscreenView != null) {
                        customViewCallback?.onCustomViewHidden()
                        customFullscreenView = null
                        customViewCallback = null
                        latestOnFullscreenChanged(false)
                    } else if (webView.canGoBack()) {
                        webView.goBack()
                    }
                }
                WebViewCommand.GoForward -> {
                    if (webView.canGoForward()) {
                        webView.goForward()
                    }
                }
                WebViewCommand.Reload -> {
                    webView.reload()
                }
                WebViewCommand.ScanEpisodes -> {
                    triggerReadOnlyScan()
                }
                WebViewCommand.TogglePlayPause -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v){if(v.paused){v.play();}else{v.pause();}}})();",
                        null
                    )
                }
                WebViewCommand.PauseInAppVideo -> {
                    webView.evaluateJavascript(
                        "(function(){var vs=document.querySelectorAll('video');for(var i=0;i<vs.length;i++){if(!vs[i].paused)vs[i].pause();}})();",
                        null
                    )
                }
                is WebViewCommand.SeekBySeconds -> {
                    val delta = command.seconds.coerceIn(-60, 60)
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v&&isFinite(v.currentTime)){v.currentTime=Math.max(0,v.currentTime+($delta));}})();",
                        null
                    )
                }
                WebViewCommand.RequestVideoFullscreen -> {
                    webView.evaluateJavascript(
                        "(function(){var v=document.querySelector('video');if(v){if(document.fullscreenElement){document.exitFullscreen();}else if(v.requestFullscreen){v.requestFullscreen();}else if(v.webkitEnterFullscreen){v.webkitEnterFullscreen();}}})();",
                        null
                    )
                }
                is WebViewCommand.ScrollPage -> {
                    val dy = command.deltaY.coerceIn(-1200, 1200)
                    webView.evaluateJavascript("window.scrollBy({top:$dy,behavior:'smooth'});", null)
                }
                WebViewCommand.ScanVideoStream -> {
                    triggerStreamScan()
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize()) {
        AndroidView(
            factory = { webView },
            modifier = Modifier
                .fillMaxSize()
                .testTag("official_zee5_webview")
        )

        val fullscreenView = customFullscreenView
        if (fullscreenView != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                AndroidView(
                    factory = { ctx ->
                        FrameLayout(ctx).apply {
                            (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
                            addView(
                                fullscreenView,
                                FrameLayout.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                            )
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                FilledTonalIconButton(
                    onClick = {
                        customViewCallback?.onCustomViewHidden()
                        customFullscreenView = null
                        customViewCallback = null
                        latestOnFullscreenChanged(false)
                    },
                    colors = IconButtonDefaults.filledTonalIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.65f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .testTag("exit_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = stringResource(R.string.cd_exit_fullscreen)
                    )
                }
            }
        }
    }
}
