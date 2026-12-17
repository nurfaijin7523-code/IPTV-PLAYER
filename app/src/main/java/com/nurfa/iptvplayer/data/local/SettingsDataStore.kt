package com.nurfa.iptvplayer.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "nurfa_iptv_settings")

enum class AccentTheme(val label: String) {
    GOLD("Luxury Gold"),
    ELECTRIC_BLUE("Electric Blue"),
    ROYAL_PURPLE("Royal Purple")
}

enum class AspectMode(val label: String) {
    FIT("Fit Screen"),
    FILL("Fill / Stretch"),
    ZOOM("Zoom 16:9")
}

data class UserSettings(
    val lastChannelId: Long = -1L,
    val autoLoadLastPlaylist: Boolean = true,
    val autoPlayLastChannel: Boolean = true,
    val bufferSeconds: Int = 15,
    val aspectMode: AspectMode = AspectMode.FIT,
    val accentTheme: AccentTheme = AccentTheme.GOLD,
    val globalEpgUrl: String = "",
    val preferSubtitles: Boolean = false,
    val preferredAudioLang: String = "ind",
    val githubSource: String = ""
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val LAST_CHANNEL_ID = longPreferencesKey("last_channel_id")
        val AUTO_LOAD_PLAYLIST = booleanPreferencesKey("auto_load_playlist")
        val AUTO_PLAY_CHANNEL = booleanPreferencesKey("auto_play_channel")
        val BUFFER_SECONDS = intPreferencesKey("buffer_seconds")
        val ASPECT_MODE = stringPreferencesKey("aspect_mode")
        val ACCENT_THEME = stringPreferencesKey("accent_theme")
        val GLOBAL_EPG_URL = stringPreferencesKey("global_epg_url")
        val PREFER_SUBTITLES = booleanPreferencesKey("prefer_subtitles")
        val PREFERRED_AUDIO_LANG = stringPreferencesKey("preferred_audio_lang")
        val GITHUB_SOURCE = stringPreferencesKey("github_source")
    }

    val settingsFlow: Flow<UserSettings> = context.dataStore.data.map { prefs ->
        UserSettings(
            lastChannelId = prefs[Keys.LAST_CHANNEL_ID] ?: -1L,
            autoLoadLastPlaylist = prefs[Keys.AUTO_LOAD_PLAYLIST] ?: true,
            autoPlayLastChannel = prefs[Keys.AUTO_PLAY_CHANNEL] ?: true,
            bufferSeconds = prefs[Keys.BUFFER_SECONDS] ?: 15,
            aspectMode = runCatching {
                AspectMode.valueOf(prefs[Keys.ASPECT_MODE] ?: AspectMode.FIT.name)
            }.getOrDefault(AspectMode.FIT),
            accentTheme = runCatching {
                AccentTheme.valueOf(prefs[Keys.ACCENT_THEME] ?: AccentTheme.GOLD.name)
            }.getOrDefault(AccentTheme.GOLD),
            globalEpgUrl = prefs[Keys.GLOBAL_EPG_URL] ?: "",
            preferSubtitles = prefs[Keys.PREFER_SUBTITLES] ?: false,
            preferredAudioLang = prefs[Keys.PREFERRED_AUDIO_LANG] ?: "ind",
            githubSource = prefs[Keys.GITHUB_SOURCE] ?: ""
        )
    }

    suspend fun setLastChannelId(id: Long) {
        context.dataStore.edit { it[Keys.LAST_CHANNEL_ID] = id }
    }

    suspend fun setAutoLoadPlaylist(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_LOAD_PLAYLIST] = enabled }
    }

    suspend fun setAutoPlayChannel(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_PLAY_CHANNEL] = enabled }
    }

    suspend fun setBufferSeconds(seconds: Int) {
        context.dataStore.edit { it[Keys.BUFFER_SECONDS] = seconds.coerceIn(5, 60) }
    }

    suspend fun setAspectMode(mode: AspectMode) {
        context.dataStore.edit { it[Keys.ASPECT_MODE] = mode.name }
    }

    suspend fun setAccentTheme(theme: AccentTheme) {
        context.dataStore.edit { it[Keys.ACCENT_THEME] = theme.name }
    }

    suspend fun setGlobalEpgUrl(url: String) {
        context.dataStore.edit { it[Keys.GLOBAL_EPG_URL] = url.trim() }
    }

    suspend fun setPreferSubtitles(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PREFER_SUBTITLES] = enabled }
    }

    suspend fun setPreferredAudioLang(lang: String) {
        context.dataStore.edit { it[Keys.PREFERRED_AUDIO_LANG] = lang.trim() }
    }

    suspend fun setGithubSource(value: String) {
        context.dataStore.edit { it[Keys.GITHUB_SOURCE] = value.trim() }
    }
}
