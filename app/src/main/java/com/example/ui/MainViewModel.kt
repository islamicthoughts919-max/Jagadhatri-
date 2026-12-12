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
import com.example.data.Zee5UrlGuard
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

enum class AppDestination {
    WATCH,
    SERIALS,
    SAVED
}

enum class TvDestination {
    HOME,
    SERIALS,
    SAVED,
    SETTINGS
}

enum class TvScreenMode {
    BROWSE_NATIVE,
    FULLSCREEN_PLAYER,
    FULL_WEB_MODE
}

enum class EpisodeFilterMode(val label: String) {
    FULL_EPISODES("Full Episodes"),
    SERIALS("Telugu Serials"),
    ALL("All Items")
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
    val selectedTab: AppDestination = AppDestination.WATCH,
    val tvDestination: TvDestination = TvDestination.HOME,
    val tvScreenMode: TvScreenMode = TvScreenMode.BROWSE_NATIVE,
    val selectedTvSerial: OfficialSerialEntry = Zee5Catalog.officialTeluguSerials.first(),
    val tvShowEpisodes: List<ExtractedZee5Link> = emptyList(),
    val currentPlayingEpisodeIndex: Int = -1,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = Zee5Catalog.DEFAULT_START_TITLE,
    val loadProgress: Int = 0,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val pageError: String? = null,
    val statusBanner: String? = null,
    val showDrmUnavailableNotice: Boolean = false,
    val extractedLinks: List<ExtractedZee5Link> = emptyList(),
    val filteredExtractedLinks: List<ExtractedZee5Link> = emptyList(),
    val episodeCount: Int = 0,
    val serialCount: Int = 0,
    val episodeFilterMode: EpisodeFilterMode = EpisodeFilterMode.FULL_EPISODES,
    val episodeSearchQuery: String = "",
    val isEpisodesSheetOpen: Boolean = false,
    val isShieldsSheetOpen: Boolean = false,
    val isQuickActionsSheetOpen: Boolean = false,
    val detectedStreams: List<DetectedVideoStream> = emptyList(),
    val pageBlockedCount: Int = 0,
    val totalBlockedCount: Int = 0,
    val recentBlockedEvents: List<BlockedRequestEvent> = emptyList(),
    val selectedSerialCategory: SerialCategory = SerialCategory.ALL,
    val serialSearchQuery: String = "",
    val filteredCatalogSerials: List<OfficialSerialEntry> = Zee5Catalog.officialTeluguSerials,
    val prefs: UserFilterPreferences = UserFilterPreferences()
) {
    val isCurrentBookmarked: Boolean
        get() = prefs.bookmarks.any { it.url == currentUrl }

    val parentSeriesUrl: String?
        get() = Zee5UrlGuard.extractParentSeriesUrl(currentUrl)

    val bestDetectedStream: DetectedVideoStream?
        get() = ExternalPlayerLauncher.selectPreferredStream(detectedStreams, prefs.streamQualityMode)

    // Prefer the latest free Full Episode over locked Before TV previews for 1-click elder playback
    val preferredLatestEpisode: ExtractedZee5Link?
        get() = tvShowEpisodes.firstOrNull { !it.badgeText.contains("Before TV", ignoreCase = true) }
            ?: tvShowEpisodes.firstOrNull()

    val hasPreviousEpisode: Boolean
        get() = currentPlayingEpisodeIndex in 1 until tvShowEpisodes.size

    val hasNextEpisode: Boolean
        get() = currentPlayingEpisodeIndex >= 0 && currentPlayingEpisodeIndex + 1 < tvShowEpisodes.size
}

private data class InternalUiState(
    val selectedTab: AppDestination = AppDestination.WATCH,
    val tvDestination: TvDestination = TvDestination.HOME,
    val tvScreenMode: TvScreenMode = TvScreenMode.BROWSE_NATIVE,
    val selectedTvSerial: OfficialSerialEntry = Zee5Catalog.officialTeluguSerials.first(),
    val cachedShowEpisodes: List<ExtractedZee5Link> = emptyList(),
    val currentPlayingEpisodeIndex: Int = -1,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = Zee5Catalog.DEFAULT_START_TITLE,
    val loadProgress: Int = 0,
    val isLoading: Boolean = true,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val pageError: String? = null,
    val statusBanner: String? = null,
    val showDrmUnavailableNotice: Boolean = false,
    val extractedLinks: List<ExtractedZee5Link> = emptyList(),
    val episodeFilterMode: EpisodeFilterMode = EpisodeFilterMode.FULL_EPISODES,
    val episodeSearchQuery: String = "",
    val isEpisodesSheetOpen: Boolean = false,
    val isShieldsSheetOpen: Boolean = false,
    val isQuickActionsSheetOpen: Boolean = false,
    val detectedStreams: List<DetectedVideoStream> = emptyList(),
    val pageBlockedCount: Int = 0,
    val totalBlockedCount: Int = 0,
    val recentBlockedEvents: List<BlockedRequestEvent> = emptyList(),
    val selectedSerialCategory: SerialCategory = SerialCategory.ALL,
    val serialSearchQuery: String = ""
)

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = PreferencesRepository(application.applicationContext)
    private val internalState = MutableStateFlow(InternalUiState())

    private val _webCommands = MutableSharedFlow<WebViewCommand>(extraBufferCapacity = 8)
    val webCommands: SharedFlow<WebViewCommand> = _webCommands.asSharedFlow()

    private val _autoExternalLaunchEvents = MutableSharedFlow<AutoExternalLaunchEvent>(extraBufferCapacity = 4)
    val autoExternalLaunchEvents: SharedFlow<AutoExternalLaunchEvent> = _autoExternalLaunchEvents.asSharedFlow()

    private var lastAutoLaunchedPageUrl: String? = null

    val uiState: StateFlow<MainUiState> = combine(
        internalState,
        repository.preferencesFlow
    ) { internal, prefs ->
        val visibleLinks = filterExtractedLinks(
            links = internal.extractedLinks,
            mode = internal.episodeFilterMode,
            hideNonTelugu = prefs.hideNonTeluguLinks,
            fullEpisodesOnly = prefs.fullEpisodesOnly,
            query = internal.episodeSearchQuery
        )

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

        val episodesCount = internal.extractedLinks.count {
            it.type == ExtractedItemType.EPISODE &&
                (!prefs.hideNonTeluguLinks || !Zee5UrlGuard.isLikelyNonTelugu(it.url, it.title))
        }
        val serialsCount = internal.extractedLinks.count {
            it.type == ExtractedItemType.SERIAL &&
                (!prefs.hideNonTeluguLinks || !Zee5UrlGuard.isLikelyNonTelugu(it.url, it.title))
        }

        val cleanTvEpisodes = internal.cachedShowEpisodes.filter { link ->
            link.type == ExtractedItemType.EPISODE &&
                (!prefs.hideNonTeluguLinks || !Zee5UrlGuard.isLikelyNonTelugu(link.url, link.title))
        }

        MainUiState(
            selectedTab = internal.selectedTab,
            tvDestination = internal.tvDestination,
            tvScreenMode = internal.tvScreenMode,
            selectedTvSerial = internal.selectedTvSerial,
            tvShowEpisodes = cleanTvEpisodes,
            currentPlayingEpisodeIndex = internal.currentPlayingEpisodeIndex,
            currentUrl = internal.currentUrl,
            pageTitle = internal.pageTitle,
            loadProgress = internal.loadProgress,
            isLoading = internal.isLoading,
            canGoBack = internal.canGoBack,
            canGoForward = internal.canGoForward,
            pageError = internal.pageError,
            statusBanner = internal.statusBanner,
            showDrmUnavailableNotice = internal.showDrmUnavailableNotice,
            extractedLinks = internal.extractedLinks,
            filteredExtractedLinks = visibleLinks,
            episodeCount = episodesCount,
            serialCount = serialsCount,
            episodeFilterMode = internal.episodeFilterMode,
            episodeSearchQuery = internal.episodeSearchQuery,
            isEpisodesSheetOpen = internal.isEpisodesSheetOpen,
            isShieldsSheetOpen = internal.isShieldsSheetOpen,
            isQuickActionsSheetOpen = internal.isQuickActionsSheetOpen,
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

    private fun filterExtractedLinks(
        links: List<ExtractedZee5Link>,
        mode: EpisodeFilterMode,
        hideNonTelugu: Boolean,
        fullEpisodesOnly: Boolean,
        query: String
    ): List<ExtractedZee5Link> {
        val trimmedQuery = query.trim()
        return links.filter { link ->
            if (hideNonTelugu && Zee5UrlGuard.isLikelyNonTelugu(link.url, link.title)) {
                return@filter false
            }
            val typeMatch = when (mode) {
                EpisodeFilterMode.FULL_EPISODES -> link.type == ExtractedItemType.EPISODE
                EpisodeFilterMode.SERIALS -> link.type == ExtractedItemType.SERIAL
                EpisodeFilterMode.ALL -> {
                    if (fullEpisodesOnly) link.type != ExtractedItemType.PROMO_OR_CLIP else true
                }
            }
            if (!typeMatch) return@filter false
            trimmedQuery.isEmpty() || link.title.contains(trimmedQuery, ignoreCase = true)
        }
    }

    // --- ZEE5-TV-Style Navigation & Playback Controls ---

    fun selectTvDestination(destination: TvDestination) {
        internalState.update {
            it.copy(
                tvDestination = destination,
                tvScreenMode = TvScreenMode.BROWSE_NATIVE
            )
        }
    }

    fun selectTvShow(serial: OfficialSerialEntry) {
        if (!Zee5UrlGuard.isAllowedWebViewNavigation(serial.url)) return
        lastAutoLaunchedPageUrl = null
        internalState.update {
            it.copy(
                selectedTvSerial = serial,
                tvDestination = TvDestination.HOME,
                tvScreenMode = TvScreenMode.BROWSE_NATIVE,
                cachedShowEpisodes = emptyList(),
                currentPlayingEpisodeIndex = -1,
                currentUrl = serial.url,
                pageTitle = serial.title,
                isLoading = true,
                pageError = null,
                detectedStreams = emptyList()
            )
        }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(serial.url))
    }

    fun playTvEpisode(episode: ExtractedZee5Link) {
        if (!Zee5UrlGuard.isAllowedWebViewNavigation(episode.url)) return
        val episodes = uiState.value.tvShowEpisodes
        val idx = episodes.indexOfFirst { it.url == episode.url }
        lastAutoLaunchedPageUrl = null
        internalState.update {
            it.copy(
                tvScreenMode = TvScreenMode.FULLSCREEN_PLAYER,
                currentPlayingEpisodeIndex = idx,
                currentUrl = episode.url,
                pageTitle = episode.title,
                isLoading = true,
                pageError = null,
                detectedStreams = emptyList(),
                statusBanner = null
            )
        }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(episode.url))
    }

    fun playLatestTvEpisode() {
        val latest = uiState.value.preferredLatestEpisode
        if (latest != null) {
            playTvEpisode(latest)
        } else {
            openTvFullWebMode()
        }
    }

    fun resumeLastWatchedInTv() {
        val prefs = uiState.value.prefs
        playTvEpisode(
            ExtractedZee5Link(
                title = prefs.lastWatchedTitle,
                url = prefs.lastWatchedUrl,
                type = ExtractedItemType.EPISODE,
                badgeText = "Continue"
            )
        )
    }

    fun playNextTvEpisode() {
        val snapshot = uiState.value
        val nextIdx = snapshot.currentPlayingEpisodeIndex + 1
        if (nextIdx in snapshot.tvShowEpisodes.indices) {
            playTvEpisode(snapshot.tvShowEpisodes[nextIdx])
            showStatusBanner("Playing next episode")
        }
    }

    fun playPreviousTvEpisode() {
        val snapshot = uiState.value
        val prevIdx = snapshot.currentPlayingEpisodeIndex - 1
        if (prevIdx in snapshot.tvShowEpisodes.indices) {
            playTvEpisode(snapshot.tvShowEpisodes[prevIdx])
            showStatusBanner("Playing previous episode")
        }
    }

    fun exitTvPlayerToBrowse() {
        _webCommands.tryEmit(WebViewCommand.PauseInAppVideo)
        internalState.update {
            it.copy(
                tvScreenMode = TvScreenMode.BROWSE_NATIVE,
                pageError = null
            )
        }
    }

    fun openTvFullWebMode() {
        internalState.update {
            it.copy(
                tvScreenMode = TvScreenMode.FULL_WEB_MODE,
                pageError = null
            )
        }
    }

    fun refreshTvShowEpisodes() {
        val showUrl = internalState.value.selectedTvSerial.url
        internalState.update { it.copy(isLoading = true, pageError = null) }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(showUrl))
    }

    fun setEasyTvModeOnPhone(enabled: Boolean) {
        viewModelScope.launch { repository.setEasyTvModeOnPhone(enabled) }
        showStatusBanner(if (enabled) "Switched to Easy TV Cinema View" else "Switched to Standard Phone View")
    }

    // --- Standard Phone / Shared Controls ---

    fun selectTab(destination: AppDestination) {
        internalState.update { it.copy(selectedTab = destination) }
    }

    fun openOfficialUrl(url: String, displayTitle: String? = null) {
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
                selectedTab = AppDestination.WATCH,
                currentUrl = filteredUrl,
                pageTitle = resolvedTitle,
                pageError = null,
                isEpisodesSheetOpen = false,
                detectedStreams = emptyList(),
                statusBanner = null
            )
        }
        _webCommands.tryEmit(WebViewCommand.LoadUrl(filteredUrl))
    }

    fun submitOfficialTeluguSearch(query: String) {
        val targetUrl = Zee5UrlGuard.buildTeluguSearchUrl(query)
        openOfficialUrl(targetUrl, "Search: ${query.trim().ifEmpty { "Telugu Serials" }}")
    }

    fun goBackInWebView() {
        _webCommands.tryEmit(WebViewCommand.GoBack)
    }

    fun goForwardInWebView() {
        _webCommands.tryEmit(WebViewCommand.GoForward)
    }

    fun reloadWebView() {
        lastAutoLaunchedPageUrl = null
        internalState.update { it.copy(pageError = null, detectedStreams = emptyList()) }
        _webCommands.tryEmit(WebViewCommand.Reload)
    }

    fun openEpisodesSheet() {
        internalState.update {
            it.copy(
                isEpisodesSheetOpen = true,
                isShieldsSheetOpen = false,
                isQuickActionsSheetOpen = false
            )
        }
        _webCommands.tryEmit(WebViewCommand.ScanEpisodes)
    }

    fun closeEpisodesSheet() {
        internalState.update { it.copy(isEpisodesSheetOpen = false) }
    }

    fun openShieldsSheet() {
        internalState.update {
            it.copy(
                isShieldsSheetOpen = true,
                isEpisodesSheetOpen = false,
                isQuickActionsSheetOpen = false
            )
        }
    }

    fun closeShieldsSheet() {
        internalState.update { it.copy(isShieldsSheetOpen = false) }
    }

    fun openQuickActionsSheet() {
        internalState.update {
            it.copy(
                isQuickActionsSheetOpen = true,
                isEpisodesSheetOpen = false,
                isShieldsSheetOpen = false
            )
        }
        _webCommands.tryEmit(WebViewCommand.ScanVideoStream)
    }

    fun closeQuickActionsSheet() {
        internalState.update { it.copy(isQuickActionsSheetOpen = false) }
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
            "Switched to In-App ZEE5 Player"
        } else {
            "Video player set to ${player.shortLabel} — opens automatically on episodes"
        }
        showStatusBanner(message)
        if (player.isExternal) {
            lastAutoLaunchedPageUrl = null
            _webCommands.tryEmit(WebViewCommand.ScanVideoStream)
        }
    }

    fun setStreamQualityMode(mode: StreamQualityMode) {
        viewModelScope.launch { repository.setStreamQualityMode(mode) }
        showStatusBanner("Stream quality set to ${mode.label} mode")
    }

    fun setShieldsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setShieldsEnabled(enabled) }
        showStatusBanner(if (enabled) "Shields UP — blocking ads & trackers" else "Shields DOWN for ZEE5")
        _webCommands.tryEmit(WebViewCommand.Reload)
    }

    fun setShieldLevel(level: ShieldLevel) {
        viewModelScope.launch { repository.setShieldLevel(level) }
        showStatusBanner("Shields set to ${level.label} mode")
        _webCommands.tryEmit(WebViewCommand.Reload)
    }

    fun setCosmeticBlockingEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setCosmeticBlockingEnabled(enabled) }
        _webCommands.tryEmit(WebViewCommand.Reload)
    }

    fun setDesktopModeEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setDesktopModeEnabled(enabled) }
        showStatusBanner(
            if (enabled) "Desktop Mode ON — unlocks full episodes" else "Mobile Mode ON"
        )
        _webCommands.tryEmit(WebViewCommand.ApplyDesktopMode(enabled))
    }

    fun toggleDesktopMode() {
        setDesktopModeEnabled(!uiState.value.prefs.desktopModeEnabled)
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

    fun scrollWebPage(deltaY: Int) {
        _webCommands.tryEmit(WebViewCommand.ScrollPage(deltaY))
    }

    fun clearZee5SiteDataAndReload() {
        lastAutoLaunchedPageUrl = null
        showStatusBanner("Cleared ZEE5 cookies & cache — reloading")
        internalState.update { it.copy(selectedTab = AppDestination.WATCH, detectedStreams = emptyList()) }
        _webCommands.tryEmit(WebViewCommand.ClearSiteDataAndReload)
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

    fun setEpisodeFilterMode(mode: EpisodeFilterMode) {
        internalState.update { it.copy(episodeFilterMode = mode) }
    }

    fun updateEpisodeSearchQuery(query: String) {
        internalState.update { it.copy(episodeSearchQuery = query) }
    }

    fun selectSerialCategory(category: SerialCategory) {
        internalState.update { it.copy(selectedSerialCategory = category) }
    }

    fun updateSerialSearchQuery(query: String) {
        internalState.update { it.copy(serialSearchQuery = query) }
    }

    fun toggleTeluguFilter() {
        val newValue = !uiState.value.prefs.teluguFilterEnabled
        viewModelScope.launch {
            repository.setTeluguFilterEnabled(newValue)
        }
        showStatusBanner(
            if (newValue) "Telugu Serials Filter active" else "Browsing full official ZEE5"
        )
    }

    fun setTeluguFilterEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setTeluguFilterEnabled(enabled) }
    }

    fun setFullEpisodesOnly(enabled: Boolean) {
        viewModelScope.launch { repository.setFullEpisodesOnly(enabled) }
    }

    fun setHideNonTeluguLinks(enabled: Boolean) {
        viewModelScope.launch { repository.setHideNonTeluguLinks(enabled) }
    }

    fun toggleCurrentBookmark() {
        val current = uiState.value
        val wasSaved = current.isCurrentBookmarked
        viewModelScope.launch {
            repository.toggleBookmark(current.currentUrl, current.pageTitle)
        }
        showStatusBanner(if (wasSaved) "Removed from Saved" else "Saved for quick resume")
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
                isLoading = true,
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
                isLoading = progress in 1..99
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
                canGoForward = canGoForward,
                detectedStreams = if (urlChanged) emptyList() else it.detectedStreams
            )
        }
        if (Zee5UrlGuard.isPrimaryZee5Host(url)) {
            viewModelScope.launch {
                repository.saveLastVisited(url, readable)
            }
        }
    }

    fun onWebPageError(message: String) {
        internalState.update {
            it.copy(
                isLoading = false,
                pageError = message
            )
        }
    }

    fun onExtractedLinksUpdated(links: List<ExtractedZee5Link>) {
        val episodeLinks = links.filter { it.type == ExtractedItemType.EPISODE }
        internalState.update { current ->
            val updatedCached = if (episodeLinks.isNotEmpty()) {
                episodeLinks
            } else {
                current.cachedShowEpisodes
            }
            val updatedPlayingIdx = if (current.tvScreenMode == TvScreenMode.FULLSCREEN_PLAYER) {
                updatedCached.indexOfFirst { it.url == current.currentUrl }
            } else {
                current.currentPlayingEpisodeIndex
            }
            current.copy(
                extractedLinks = links,
                cachedShowEpisodes = updatedCached,
                currentPlayingEpisodeIndex = updatedPlayingIdx
            )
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
