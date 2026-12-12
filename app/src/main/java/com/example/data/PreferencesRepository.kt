package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.appPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "telugu_serials_prefs"
)

data class SavedBookmark(
    val title: String,
    val url: String
)

data class UserFilterPreferences(
    val teluguFilterEnabled: Boolean = true,
    val fullEpisodesOnly: Boolean = true,
    val hideNonTeluguLinks: Boolean = true,
    val shieldsEnabled: Boolean = true,
    val shieldLevel: ShieldLevel = ShieldLevel.AGGRESSIVE,
    val cosmeticBlockingEnabled: Boolean = true,
    val desktopModeEnabled: Boolean = true,
    val preferredPlayer: PreferredVideoPlayer = PreferredVideoPlayer.BUILT_IN,
    val streamQualityMode: StreamQualityMode = StreamQualityMode.AUTO,
    val easyTvModeOnPhone: Boolean = false,
    val lastWatchedUrl: String = Zee5Catalog.DEFAULT_START_URL,
    val lastWatchedTitle: String = Zee5Catalog.DEFAULT_START_TITLE,
    val bookmarks: List<SavedBookmark> = emptyList()
)

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val TELUGU_FILTER = booleanPreferencesKey("telugu_filter_enabled")
        val FULL_EPISODES_ONLY = booleanPreferencesKey("full_episodes_only")
        val HIDE_NON_TELUGU = booleanPreferencesKey("hide_non_telugu_links")
        val SHIELDS_ENABLED = booleanPreferencesKey("shields_enabled")
        val SHIELD_LEVEL = stringPreferencesKey("shield_level")
        val COSMETIC_BLOCKING = booleanPreferencesKey("cosmetic_blocking_enabled")
        val DESKTOP_MODE = booleanPreferencesKey("desktop_mode_enabled")
        val PREFERRED_PLAYER = stringPreferencesKey("preferred_video_player")
        val STREAM_QUALITY_MODE = stringPreferencesKey("stream_quality_mode")
        val EASY_TV_MODE_PHONE = booleanPreferencesKey("easy_tv_mode_phone")
        val LAST_URL = stringPreferencesKey("last_watched_url")
        val LAST_TITLE = stringPreferencesKey("last_watched_title")
        val BOOKMARKS = stringSetPreferencesKey("saved_bookmarks")
    }

    val preferencesFlow: Flow<UserFilterPreferences> =
        context.appPreferencesDataStore.data.map { prefs ->
            val rawLastUrl = prefs[Keys.LAST_URL]
            val safeLastUrl = if (Zee5UrlGuard.isPrimaryZee5Host(rawLastUrl)) {
                rawLastUrl!!
            } else {
                Zee5Catalog.DEFAULT_START_URL
            }
            val parsedBookmarks = prefs[Keys.BOOKMARKS]
                .orEmpty()
                .mapNotNull { entry ->
                    val sepIdx = entry.indexOf(BOOKMARK_SEPARATOR)
                    if (sepIdx <= 0) return@mapNotNull null
                    val title = entry.substring(0, sepIdx)
                    val url = entry.substring(sepIdx + BOOKMARK_SEPARATOR.length)
                    if (!Zee5UrlGuard.isPrimaryZee5Host(url)) return@mapNotNull null
                    SavedBookmark(title = title, url = url)
                }
                .sortedBy { it.title.lowercase() }

            val parsedLevel = runCatching {
                ShieldLevel.valueOf(prefs[Keys.SHIELD_LEVEL] ?: ShieldLevel.AGGRESSIVE.name)
            }.getOrDefault(ShieldLevel.AGGRESSIVE)

            val parsedPlayer = runCatching {
                PreferredVideoPlayer.valueOf(
                    prefs[Keys.PREFERRED_PLAYER] ?: PreferredVideoPlayer.BUILT_IN.name
                )
            }.getOrDefault(PreferredVideoPlayer.BUILT_IN)

            val parsedQuality = runCatching {
                StreamQualityMode.valueOf(
                    prefs[Keys.STREAM_QUALITY_MODE] ?: StreamQualityMode.AUTO.name
                )
            }.getOrDefault(StreamQualityMode.AUTO)

            UserFilterPreferences(
                teluguFilterEnabled = prefs[Keys.TELUGU_FILTER] ?: true,
                fullEpisodesOnly = prefs[Keys.FULL_EPISODES_ONLY] ?: true,
                hideNonTeluguLinks = prefs[Keys.HIDE_NON_TELUGU] ?: true,
                shieldsEnabled = prefs[Keys.SHIELDS_ENABLED] ?: true,
                shieldLevel = parsedLevel,
                cosmeticBlockingEnabled = prefs[Keys.COSMETIC_BLOCKING] ?: true,
                desktopModeEnabled = prefs[Keys.DESKTOP_MODE] ?: true,
                preferredPlayer = parsedPlayer,
                streamQualityMode = parsedQuality,
                easyTvModeOnPhone = prefs[Keys.EASY_TV_MODE_PHONE] ?: false,
                lastWatchedUrl = safeLastUrl,
                lastWatchedTitle = prefs[Keys.LAST_TITLE] ?: Zee5Catalog.DEFAULT_START_TITLE,
                bookmarks = parsedBookmarks
            )
        }

    suspend fun setTeluguFilterEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.TELUGU_FILTER] = enabled }
    }

    suspend fun setFullEpisodesOnly(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.FULL_EPISODES_ONLY] = enabled }
    }

    suspend fun setHideNonTeluguLinks(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.HIDE_NON_TELUGU] = enabled }
    }

    suspend fun setShieldsEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.SHIELDS_ENABLED] = enabled }
    }

    suspend fun setShieldLevel(level: ShieldLevel) {
        context.appPreferencesDataStore.edit { it[Keys.SHIELD_LEVEL] = level.name }
    }

    suspend fun setCosmeticBlockingEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.COSMETIC_BLOCKING] = enabled }
    }

    suspend fun setDesktopModeEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.DESKTOP_MODE] = enabled }
    }

    suspend fun setPreferredPlayer(player: PreferredVideoPlayer) {
        context.appPreferencesDataStore.edit { it[Keys.PREFERRED_PLAYER] = player.name }
    }

    suspend fun setStreamQualityMode(mode: StreamQualityMode) {
        context.appPreferencesDataStore.edit { it[Keys.STREAM_QUALITY_MODE] = mode.name }
    }

    suspend fun setEasyTvModeOnPhone(enabled: Boolean) {
        context.appPreferencesDataStore.edit { it[Keys.EASY_TV_MODE_PHONE] = enabled }
    }

    suspend fun saveLastVisited(url: String, title: String) {
        if (!Zee5UrlGuard.isPrimaryZee5Host(url)) return
        context.appPreferencesDataStore.edit {
            it[Keys.LAST_URL] = url
            it[Keys.LAST_TITLE] = title.take(100)
        }
    }

    suspend fun toggleBookmark(url: String, title: String) {
        if (!Zee5UrlGuard.isPrimaryZee5Host(url)) return
        val sanitizedTitle = title.replace(BOOKMARK_SEPARATOR, " ").trim().ifEmpty { "ZEE5 Episode" }.take(90)
        context.appPreferencesDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS].orEmpty().toMutableSet()
            val existing = current.find { it.endsWith("$BOOKMARK_SEPARATOR$url") }
            if (existing != null) {
                current.remove(existing)
            } else {
                current.add("$sanitizedTitle$BOOKMARK_SEPARATOR$url")
            }
            prefs[Keys.BOOKMARKS] = current
        }
    }

    suspend fun removeBookmark(url: String) {
        context.appPreferencesDataStore.edit { prefs ->
            val current = prefs[Keys.BOOKMARKS].orEmpty()
                .filterNot { it.endsWith("$BOOKMARK_SEPARATOR$url") }
                .toSet()
            prefs[Keys.BOOKMARKS] = current
        }
    }

    private companion object {
        const val BOOKMARK_SEPARATOR = "|||"
    }
}
