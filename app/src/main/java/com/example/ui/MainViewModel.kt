package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.BlockedRequestEvent
import com.example.data.DetectedVideoStream
import com.example.data.ExtractedItemType
import com.example.data.ExtractedZee5Link
import com.example.data.OfficialSerialEntry
import com.example.data.PreferencesRepository
import com.example.data.SerialCategory
import com.example.data.ShieldLevel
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
    data class SeekBySeconds(val seconds: Int) : WebViewCommand
    data object RequestVideoFullscreen : WebViewCommand
    data class ScrollPage(val deltaY: Int) : WebViewCommand
    data object ClearSiteDataAndReload : WebViewCommand
    data object ScanVideoStream : WebViewCommand
}

data class MainUiState(
    val selectedTab: AppDestination = AppDestination.WATCH,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = "Jagadhatri — December 10, 2026",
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
}

private data class InternalUiState(
    val selectedTab: AppDestination = AppDestination.WATCH,
    val currentUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val pageTitle: String = "Jagadhatri — December 10, 2026",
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

        MainUiState(
            selectedTab = internal.selectedTab,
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
        internalState.update {
            it.copy(
                selectedTab = AppDestination.WATCH,
                currentUrl = filteredUrl,
                pageTitle = resolvedTitle,
                pageError = null,
                isEpisodesSheetOpen = false,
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
        internalState.update { it.copy(pageError = null) }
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

    fun onStreamDetected(stream: DetectedVideoStream) {
        internalState.update { current ->
            if (current.detectedStreams.any { it.url == stream.url }) {
                current
            } else {
                current.copy(detectedStreams = (listOf(stream) + current.detectedStreams).take(8))
            }
        }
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
        showStatusBanner("Cleared ZEE5 cookies & cache — reloading")
        internalState.update { it.copy(selectedTab = AppDestination.WATCH) }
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
        val readable = Zee5UrlGuard.deriveReadableTitle(url, rawTitle)
        internalState.update {
            it.copy(
                currentUrl = url,
                pageTitle = readable,
                canGoBack = canGoBack,
                canGoForward = canGoForward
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
        internalState.update { it.copy(extractedLinks = links) }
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
