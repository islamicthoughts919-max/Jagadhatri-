package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlockedRequestEvent
import com.example.data.DetectedVideoStream
import com.example.data.ExternalPlayerLauncher
import com.example.data.ExtractedItemType
import com.example.data.ExtractedZee5Link
import com.example.data.OfficialSerialEntry
import com.example.data.PreferredVideoPlayer
import com.example.data.PreferencesRepository
import com.example.data.SerialCategory
import com.example.data.ShieldLevel
import com.example.data.StreamQualityMode
import com.example.data.UserFilterPreferences
import com.example.data.Zee5Catalog
import com.example.data.Zee5FastCatalogFetcher
import com.example.data.Zee5UrlGuard
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class FrontendTab {
    HOME,
    SERIALS,
    SETTINGS
}

enum class AppScreenMode {
    FRONTEND_BROWSE,
    FULLSCREEN_PLAYER,
    OFFICIAL_WEB_BROWSER
}

sealed interface WebViewCommand {
    data class LoadUrl(val url: String) : WebViewCommand
    data class ApplyDesktopMode(val enabled: Boolean) : WebViewCommand
    data object GoBack : WebViewCommand
    data object GoForward : WebViewCommand
    data object Reload : WebViewCommand
    data object ScanEpisodes : WebViewCommand
    data object TogglePlayPause : WebViewCommand
    data object PauseInAppVideo : WebViewCommand
    data class SeekBySeconds(val seconds: Int) : WebViewCommand
    data object RequestVideoFullscreen : WebViewCommand
    data class ScrollPage(val deltaY: Int) : WebViewCommand
    data object ClearSiteDataAndReload : WebViewCommand
    data object ScanVideoStream : WebViewCommand
}

data class AutoExternalLaunchEvent(
    val stream: DetectedVideoStream,
    val title: String,
    val player: PreferredVideoPlayer
)

data class MainUiState(
    val selectedTab: FrontendTab = FrontendTab.HOME,
    val screenMode: AppScreenMode = AppScreenMode.FRONTEND_BROWSE,
    val selectedSerial: OfficialSerialEntry = Zee5Catalog.officialTeluguSerials.first(),
    val showEpisodes: List<ExtractedZee5Link> = emptyList(),
    val isFetchingCatalog: Boolean = true,
    val catalogMessage: String? = null,
    val currentPlayingEpisodeIndex: Int = -1,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = Zee5Catalog.DEFAULT_START_TITLE,
    val loadProgress: Int = 0,
    val isWebLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val pageError: String? = null,
    val statusBanner: String? = null,
    val showDrmUnavailableNotice: Boolean = false,
    val isQuickActionsSheetOpen: Boolean = false,
    val isShieldsSheetOpen: Boolean = false,
    val detectedStreams: List<DetectedVideoStream> = emptyList(),
    val pageBlockedCount: Int = 0,
    val totalBlockedCount: Int = 0,
    val recentBlockedEvents: List<BlockedRequestEvent> = emptyList(),
    val selectedSerialCategory: SerialCategory = SerialCategory.ALL,
    val serialSearchQuery: String = "",
    val filteredCatalogSerials: List<OfficialSerialEntry> = Zee5Catalog.officialTeluguSerials,
    val prefs: UserFilterPreferences = UserFilterPreferences()
) {
    val isWebViewNeeded: Boolean
        get() = screenMode != AppScreenMode.FRONTEND_BROWSE

    val isCurrentBookmarked: Boolean
        get() = prefs.bookmarks.any { it.url == currentUrl }

    val bestDetectedStream: DetectedVideoStream?
        get() = ExternalPlayerLauncher.selectPreferredStream(detectedStreams, prefs.streamQualityMode)

    // Always prefer the latest free Full Episode over locked Before TV previews for 1-click playback
    val preferredLatestEpisode: ExtractedZee5Link?
        get() = showEpisodes.firstOrNull { !it.badgeText.contains("Before TV", ignoreCase = true) }
            ?: showEpisodes.firstOrNull()

    val hasPreviousEpisode: Boolean
        get() = currentPlayingEpisodeIndex in 1 until showEpisodes.size

    val hasNextEpisode: Boolean
        get() = currentPlayingEpisodeIndex >= 0 && currentPlayingEpisodeIndex + 1 < showEpisodes.size
}

private data class InternalUiState(
    val selectedTab: FrontendTab = FrontendTab.HOME,
    val screenMode: AppScreenMode = AppScreenMode.FRONTEND_BROWSE,
    val selectedSerial: OfficialSerialEntry = Zee5Catalog.officialTeluguSerials.first(),
    val showEpisodes: List<ExtractedZee5Link> = emptyList(),
    val isFetchingCatalog: Boolean = true,
    val catalogMessage: String? = null,
    val currentPlayingEpisodeIndex: Int = -1,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = Zee5Catalog.DEFAULT_START_TITLE,
    val loadProgress: Int = 0,
    val isWebLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val pageError: String? = null,
    val statusBanner: String? = null,
    val showDrmUnavailableNotice: Boolean = false,
    val isQuickActionsSheetOpen: Boolean = false,
    val isShieldsSheetOpen: Boolean = false,
    val detectedStreams: List<DetectedVideoStream> = emptyList(),
    val pageBlockedCount: Int = 0,
    val totalBlockedCount: Int = 0,
    val recentBlockedEvents: List<BlockedRequestEvent> = emptyList(),
    val selectedSerialCategory: SerialCategory = SerialCategory.ALL,
    val serialSearchQuery: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application.applicationContext)
    private val fastFetcher = Zee5FastCatalogFetcher(application.applicationContext)
    private val internalState = MutableStateFlow(InternalUiState())

    private val _webCommands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 8)
    val webCommands: SharedFlow<WebViewCommand> = _webCommands.asSharedFlow()

    private val _autoExternalLaunchEvents = MutableSharedFlow<AutoExternalLaunchEvent>(extraBufferCapacity = 4)
    val autoExternalLaunchEvents: SharedFlow<AutoExternalLaunchEvent> = _autoExternalLaunchEvents.asSharedFlow()

    private var fetchJob: Job? = null
    private var lastAutoLaunchedPageUrl: String? = null

    val uiState: StateFlow<MainUiState> = combine(
        internalState,
        repository.preferencesFlow
    ) { internal, prefs ->
        val filteredCatalog = Zee5Catalog.officialTeluguSerials.filter { entry ->
            val categoryMatch = internal.selectedSerialCategory == SerialCategory.ALL ||
                entry.category == internal.selectedSerialCategory
            val q = internal.serialSearchQuery.trim()
            val queryMatch = q.isEmpty() ||
                entry.title.contains(q, ignoreCase = true) ||
                entry.teluguTitle.contains(q, ignoreCase = true) ||
                entry.subtitle.contains(q, ignoreCase = true)
            categoryMatch && queryMatch
        }

        val cleanEpisodes = internal.showEpisodes.filter { link ->
            link.type == ExtractedItemType.EPISODE &&
                (!prefs.hideNonTeluguLinks || !Zee5UrlGuard.isLikelyNonTelugu(link.url, link.title))
        }

        MainUiState(
            selectedTab = internal.selectedTab,
            screenMode = internal.screenMode,
            selectedSerial = internal.selectedSerial,
            showEpisodes = cleanEpisodes,
            isFetchingCatalog = internal.isFetchingCatalog,
            catalogMessage = internal.catalogMessage,
            currentPlayingEpisodeIndex = internal.currentPlayingEpisodeIndex,
            currentUrl = internal.currentUrl,
            pageTitle = internal.pageTitle,
            loadProgress = internal.loadProgress,
            isWebLoading = internal.isWebLoading,
            canGoBack = internal.canGoBack,
            pageError = internal.pageError,
            statusBanner = internal.statusBanner,
            showDrmUnavailableNotice = internal.showDrmUnavailableNotice,
            isQuickActionsSheetOpen = internal.isQuickActionsSheetOpen,
            isShieldsSheetOpen = internal.isShieldsSheetOpen,
            detectedStreams = internal.detectedStreams,
            pageBlockedCount = internal.pageBlockedCount,
            totalBlockedCount = internal.totalBlockedCount,
            recentBlockedEvents = internal.recentBlockedEvents,
            selectedSerialCategory = internal.selectedSerialCategory,
            serialSearchQuery = internal.serialSearchQuery,
            filteredCatalogSerials = filteredCatalog,
            prefs = prefs
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = MainUiState()
    )

    init {
        // Instant launch on Jagadhatri show page (0ms disk cache + fast ~200ms direct ZEE5 refresh)
        selectSerial(Zee5Catalog.officialTeluguSerials.first(), forceRefresh = false)
        prefetchTopSerialsQuietly()
    }

    private fun prefetchTopSerialsQuietly() {
        viewModelScope.launch {
            Zee5Catalog.officialTeluguSerials
                .drop(1)
                .filter { it.zee5ShowId != null }
                .take(3)
                .forEach { serial ->
                    runCatching { fastFetcher.fetchEpisodesForSerial(serial, forceRefresh = false) }
                }
        }
    }

    fun selectTab(tab: FrontendTab) {
        internalState.update {
            it.copy(
                selectedTab = tab,
                screenMode = AppScreenMode.FRONTEND_BROWSE
            )
        }
    }

    /**
     * Switches to a Telugu serial instantaneously using cached + direct OkHttp ZEE5 server data.
     * Zero WebView overhead while browsing!
     */
    fun selectSerial(serial: OfficialSerialEntry, forceRefresh: Boolean = false) {
        fetchJob?.cancel()

        // If this entry is a search/hub link with no showId, open it directly on official ZEE5
        if (!serial.isDirectSeriesPage || serial.category == SerialCategory.HUB) {
            openOfficialWebPage(serial.url, serial.title)
            return
        }

        val instantCached = fastFetcher.getInstantCachedEpisodes(serial)
        internalState.update {
            it.copy(
                selectedSerial = serial,
                selectedTab = FrontendTab.HOME,
                screenMode = AppScreenMode.FRONTEND_BROWSE,
                showEpisodes = instantCached,
                isFetchingCatalog = instantCached.isEmpty() || forceRefresh,
                catalogMessage = null,
                currentPlayingEpisodeIndex = -1,
                currentUrl = serial.url,
                pageTitle = serial.title
            )
        }

        fetchJob = viewModelScope.launch {
            val result = fastFetcher.fetchEpisodesForSerial(serial, forceRefresh = forceRefresh)
            internalState.update { current ->
                if (current.selectedSerial.id != serial.id) return@update current
                val merged = if (result.episodes.isNotEmpty()) result.episodes else current.showEpisodes
                current.copy(
                    showEpisodes = merged,
                    isFetchingCatalog = false,
                    catalogMessage = if (merged.isEmpty()) result.errorMessage else null
                )
            }
        }
    }

    fun refreshCurrentSerial() {
        selectSerial(internalState.value.selectedSerial, forceRefresh = true)
    }

    /**
     * Plays a chosen episode cleanly in the lazy on-demand fullscreen player (or auto-launches
     * the user's selected external player like VLC / MX Player / Nova when detected).
     */
    fun playEpisode(episode: ExtractedZee5Link) {
        if (!Zee5UrlGuard.isAllowedWebViewNavigation(episode.url)) {
            showStatusBanner("Only official ZEE5 episodes can play here.")
            return
        }
        val episodes = uiState.value.showEpisodes
        val idx = episodes.indexOfFirst { it.url == episode.url }
        lastAutoLaunchedPageUrl = null
        internalState.update {
            it.copy(
                screenMode = AppScreenMode.FULLSCREEN_PLAYER,
                currentPlayingEpisodeIndex = idx,
                currentUrl = episode.url,
                pageTitle = episode.title,
                isWebLoading = true,
                loadProgress = 12,
                pageError = null,
                detectedStreams = emptyList(),
                pageBlockedCount = 0,
                recentBlockedEvents = emptyList(),
                statusBanner = null
            )
        }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(episode.url))
        viewModelScope.launch {
            repository.saveLastVisited(episode.url, episode.title)
        }
    }

    fun playLatestEpisode() {
        val latest = uiState.value.preferredLatestEpisode
        if (latest != null) {
            playEpisode(latest)
        } else {
            val show = internalState.value.selectedSerial
            openOfficialWebPage(show.url, show.title)
        }
    }

    fun resumeLastWatched() {
        val prefs = uiState.value.prefs
        if (prefs.lastWatchedUrl.contains("/0-1-")) {
            playEpisode(
                ExtractedZee5Link(
                    title = prefs.lastWatchedTitle,
                    url = prefs.lastWatchedUrl,
                    type = ExtractedItemType.EPISODE,
                    badgeText = "Continue"
                )
            )
        } else {
            playLatestEpisode()
        }
    }

    fun playNextTvEpisode() {
        val snapshot = uiState.value
        val nextIdx = snapshot.currentPlayingEpisodeIndex + 1
        if (nextIdx in snapshot.showEpisodes.indices) {
            playEpisode(snapshot.showEpisodes[nextIdx])
            showStatusBanner("Playing next episode")
        }
    }

    fun playPreviousTvEpisode() {
        val snapshot = uiState.value
        val prevIdx = snapshot.currentPlayingEpisodeIndex - 1
        if (prevIdx in snapshot.showEpisodes.indices) {
            playEpisode(snapshot.showEpisodes[prevIdx])
            showStatusBanner("Playing previous episode")
        }
    }

    fun openOfficialWebPage(url: String, displayTitle: String? = null) {
        if (!Zee5UrlGuard.isAllowedWebViewNavigation(url)) {
            showStatusBanner("Only official https://www.zee5.com links can open here.")
            return
        }
        val filteredUrl = Zee5UrlGuard.applyTeluguRouteFilter(
            url,
            uiState.value.prefs.teluguFilterEnabled
        )
        val resolvedTitle = displayTitle ?: Zee5UrlGuard.deriveReadableTitle(filteredUrl, null)
        lastAutoLaunchedPageUrl = null
        internalState.update {
            it.copy(
                screenMode = AppScreenMode.OFFICIAL_WEB_BROWSER,
                currentUrl = filteredUrl,
                pageTitle = resolvedTitle,
                isWebLoading = true,
                loadProgress = 12,
                pageError = null,
                detectedStreams = emptyList(),
                statusBanner = null
            )
        }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(filteredUrl))
    }

    fun submitOfficialTeluguSearch(query: String) {
        val targetUrl = Zee5UrlGuard.buildTeluguSearchUrl(query)
        openOfficialWebPage(targetUrl, "Search: ${query.trim().ifEmpty { "Telugu Serials" }}")
    }

    fun exitPlayerToFrontend() {
        _webCommands.tryEmit(WebViewCommand.PauseInAppVideo)
        internalState.update {
            it.copy(
                screenMode = AppScreenMode.FRONTEND_BROWSE,
                isWebLoading = false,
                pageError = null,
                isQuickActionsSheetOpen = false,
                isShieldsSheetOpen = false
            )
        }
    }

    fun goBackInWebView() {
        _webCommands.tryEmit(WebViewCommand.GoBack)
    }

    fun reloadWebView() {
        lastAutoLaunchedPageUrl = null
        internalState.update { it.copy(pageError = null, detectedStreams = emptyList()) }
        _webCommands.tryEmit(WebViewCommand.Reload)
    }

    fun openQuickActionsSheet() {
        internalState.update {
            it.copy(isQuickActionsSheetOpen = true, isShieldsSheetOpen = false)
        }
        _webCommands.tryEmit(WebViewCommand.ScanVideoStream)
    }

    fun closeQuickActionsSheet() {
        internalState.update { it.copy(isQuickActionsSheetOpen = false) }
    }

    fun openShieldsSheet() {
        internalState.update {
            it.copy(isShieldsSheetOpen = true, isQuickActionsSheetOpen = false)
        }
    }

    fun closeShieldsSheet() {
        internalState.update { it.copy(isShieldsSheetOpen = false) }
    }

    fun scanVideoStream() {
        _webCommands.tryEmit(WebViewCommand.ScanVideoStream)
    }

    fun pauseInAppVideo() {
        _webCommands.tryEmit(WebViewCommand.PauseInAppVideo)
    }

    fun onStreamDetected(stream: DetectedVideoStream) {
        var added = false
        internalState.update { current ->
            if (current.detectedStreams.any { it.url == stream.url }) {
                current
            } else {
                added = true
                val merged = (listOf(stream) + current.detectedStreams)
                    .sortedByDescending { it.isAdaptiveMaster }
                    .take(8)
                current.copy(detectedStreams = merged)
            }
        }

        val snapshot = uiState.value
        val preferred = snapshot.prefs.preferredPlayer
        val isEpisodePage = snapshot.currentUrl.contains("/0-1-")
        if (added &&
            preferred.isExternal &&
            isEpisodePage &&
            lastAutoLaunchedPageUrl != snapshot.currentUrl
        ) {
            val chosenStream = ExternalPlayerLauncher.selectPreferredStream(
                streams = snapshot.detectedStreams.ifEmpty { listOf(stream) },
                qualityMode = snapshot.prefs.streamQualityMode
            ) ?: stream
            lastAutoLaunchedPageUrl = snapshot.currentUrl
            _webCommands.tryEmit(WebViewCommand.PauseInAppVideo)
            _autoExternalLaunchEvents.tryEmit(
                AutoExternalLaunchEvent(
                    stream = chosenStream,
                    title = snapshot.pageTitle,
                    player = preferred
                )
            )
        }
    }

    fun setPreferredPlayer(player: PreferredVideoPlayer) {
        viewModelScope.launch { repository.setPreferredPlayer(player) }
        val message = if (player == PreferredVideoPlayer.BUILT_IN) {
            "Video player: In-App"
        } else {
            "Video player: ${player.shortLabel} (opens automatically on episodes)"
        }
        showStatusBanner(message)
        if (player.isExternal && uiState.value.isWebViewNeeded) {
            lastAutoLaunchedPageUrl = null
            _webCommands.tryEmit(WebViewCommand.ScanVideoStream)
        }
    }

    fun setStreamQualityMode(mode: StreamQualityMode) {
        viewModelScope.launch { repository.setStreamQualityMode(mode) }
        showStatusBanner("Stream quality: ${mode.label}")
    }

    fun setShieldsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setShieldsEnabled(enabled) }
        showStatusBanner(if (enabled) "Ad Blocker ON" else "Ad Blocker OFF")
        if (uiState.value.isWebViewNeeded) {
            _webCommands.tryEmit(WebViewCommand.Reload)
        }
    }

    fun setShieldLevel(level: ShieldLevel) {
        viewModelScope.launch { repository.setShieldLevel(level) }
        showStatusBanner("Ad Blocker: ${level.label}")
        if (uiState.value.isWebViewNeeded) {
            _webCommands.tryEmit(WebViewCommand.Reload)
        }
    }

    fun setCosmeticBlockingEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setCosmeticBlockingEnabled(enabled) }
        if (uiState.value.isWebViewNeeded) {
            _webCommands.tryEmit(WebViewCommand.Reload)
        }
    }

    fun setDesktopModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDesktopModeEnabled(enabled) }
        if (uiState.value.isWebViewNeeded) {
            _webCommands.tryEmit(WebViewCommand.ApplyDesktopMode(enabled))
        }
    }

    fun setTeluguFilterEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setTeluguFilterEnabled(enabled) }
    }

    fun toggleVideoPlayPause() {
        _webCommands.tryEmit(WebViewCommand.TogglePlayPause)
    }

    fun seekVideoBy(seconds: Int) {
        _webCommands.tryEmit(WebViewCommand.SeekBySeconds(seconds))
    }

    fun requestVideoFullscreen() {
        _webCommands.tryEmit(WebViewCommand.RequestVideoFullscreen)
    }

    fun clearZee5SiteDataAndReload() {
        lastAutoLaunchedPageUrl = null
        showStatusBanner("Cleared ZEE5 cache & cookies")
        if (uiState.value.isWebViewNeeded) {
            _webCommands.tryEmit(WebViewCommand.ClearSiteDataAndReload)
        }
    }

    fun onRequestBlocked(event: BlockedRequestEvent) {
        internalState.update { current ->
            val updatedRecent = if (current.recentBlockedEvents.any { it.host == event.host && it.category == event.category }) {
                current.recentBlockedEvents
            } else {
                (listOf(event) + current.recentBlockedEvents).take(40)
            }
            current.copy(
                pageBlockedCount = current.pageBlockedCount + 1,
                totalBlockedCount = current.totalBlockedCount + 1,
                recentBlockedEvents = updatedRecent
            )
        }
    }

    fun selectSerialCategory(category: SerialCategory) {
        internalState.update { it.copy(selectedSerialCategory = category) }
    }

    fun updateSerialSearchQuery(query: String) {
        internalState.update { it.copy(serialSearchQuery = query) }
    }

    fun toggleCurrentBookmark() {
        val current = uiState.value
        val wasSaved = current.isCurrentBookmarked
        viewModelScope.launch {
            repository.toggleBookmark(current.currentUrl, current.pageTitle)
        }
        showStatusBanner(if (wasSaved) "Removed from Saved" else "Saved episode")
    }

    fun removeBookmark(url: String) {
        viewModelScope.launch { repository.removeBookmark(url) }
    }

    fun onWebPageStarted(url: String) {
        val readable = Zee5UrlGuard.deriveReadableTitle(url, null)
        lastAutoLaunchedPageUrl = null
        internalState.update {
            it.copy(
                currentUrl = url,
                pageTitle = readable,
                isWebLoading = true,
                pageError = null,
                pageBlockedCount = 0,
                recentBlockedEvents = emptyList(),
                detectedStreams = emptyList()
            )
        }
    }

    fun onWebProgressChanged(progress: Int) {
        internalState.update {
            it.copy(
                loadProgress = progress,
                isWebLoading = progress in 1..99
            )
        }
    }

    fun onWebNavigationStateUpdated(
        url: String,
        rawTitle: String?,
        canGoBack: Boolean,
        canGoForward: Boolean
    ) {
        val previousUrl = internalState.value.currentUrl
        val urlChanged = previousUrl != url
        if (urlChanged) {
            lastAutoLaunchedPageUrl = null
        }
        val readable = Zee5UrlGuard.deriveReadableTitle(url, rawTitle)
        internalState.update {
            it.copy(
                currentUrl = url,
                pageTitle = readable,
                canGoBack = canGoBack,
                detectedStreams = if (urlChanged) emptyList() else it.detectedStreams
            )
        }
        if (Zee5UrlGuard.isPrimaryZee5Host(url) && url.contains("/0-1-")) {
            viewModelScope.launch {
                repository.saveLastVisited(url, readable)
            }
        }
    }

    fun onWebPageError(message: String) {
        internalState.update {
            it.copy(
                isWebLoading = false,
                pageError = message
            )
        }
    }

    fun onExtractedLinksUpdated(links: List<ExtractedZee5Link>) {
        // Backup enrichment if user opened a show page in the web browser
        val episodes = links.filter { it.type == ExtractedItemType.EPISODE }
        if (episodes.isEmpty()) return
        internalState.update { current ->
            if (current.showEpisodes.isEmpty()) {
                current.copy(showEpisodes = episodes, catalogMessage = null)
            } else {
                current
            }
        }
    }

    fun showStatusBanner(message: String) {
        internalState.update { it.copy(statusBanner = message) }
    }

    fun dismissStatusBanner() {
        internalState.update { it.copy(statusBanner = null) }
    }

    fun onDrmUnavailable() {
        internalState.update { it.copy(showDrmUnavailableNotice = true) }
    }

    fun dismissDrmNotice() {
        internalState.update { it.copy(showDrmUnavailableNotice = false) }
    }
}
