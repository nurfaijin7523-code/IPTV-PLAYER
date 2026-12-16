package com.nurfa.iptvplayer.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.nurfa.iptvplayer.NurfaIptvApp
import com.nurfa.iptvplayer.data.local.AccentTheme
import com.nurfa.iptvplayer.data.local.AspectMode
import com.nurfa.iptvplayer.data.local.UserSettings
import com.nurfa.iptvplayer.data.model.ChannelEntity
import com.nurfa.iptvplayer.data.model.EpgProgramEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppSection {
    LIVE_TV,
    DASHBOARD,
    PLAYLISTS,
    SETTINGS
}

enum class SortOrder(val label: String) {
    NUMBER("No. Channel"),
    NAME_ASC("Nama A-Z")
}

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

data class PlayerUiState(
    val currentChannel: ChannelEntity? = null,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val errorMessage: String? = null,
    val videoResolution: String = "",
    val epgNow: EpgProgramEntity? = null,
    val epgNext: EpgProgramEntity? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val subtitleTracks: List<TrackOption> = emptyList()
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NurfaIptvApp
    private val repo = app.repository
    val settingsStore = app.settings

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val playlists: StateFlow<List<PlaylistEntity>> = repo.observePlaylists()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activePlaylist: StateFlow<PlaylistEntity?> = repo.observeActivePlaylist()
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val allChannels: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repo.observeChannels(pl.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repo.observeFavorites(pl.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val recentlyWatched: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repo.observeRecentlyWatched(pl.id)
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _selectedCategory = MutableStateFlow("ALL")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOrder = MutableStateFlow(SortOrder.NUMBER)
    val sortOrder: StateFlow<SortOrder> = _sortOrder.asStateFlow()

    private val _currentSection = MutableStateFlow(AppSection.LIVE_TV)
    val currentSection: StateFlow<AppSection> = _currentSection.asStateFlow()

    private val _isFullscreen = MutableStateFlow(false)
    val isFullscreen: StateFlow<Boolean> = _isFullscreen.asStateFlow()

    private val _isChannelPanelVisible = MutableStateFlow(true)
    val isChannelPanelVisible: StateFlow<Boolean> = _isChannelPanelVisible.asStateFlow()

    private val _showPlayerOsd = MutableStateFlow(false)
    val showPlayerOsd: StateFlow<Boolean> = _showPlayerOsd.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    val categories: StateFlow<List<String>> = allChannels
        .combine(favoriteChannels) { channels, _ ->
            val dynamic = channels.map { it.groupTitle }.distinct().sorted()
            listOf("ALL", "FAVORITES", "RECENT") + dynamic
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf("ALL", "FAVORITES", "RECENT"))

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        allChannels,
        recentlyWatched,
        _selectedCategory,
        _searchQuery,
        _sortOrder
    ) { channels, recent, category, query, sort ->
        val baseList = when (category) {
            "ALL" -> channels
            "FAVORITES" -> channels.filter { it.isFavorite }
            "RECENT" -> recent
            else -> channels.filter { it.groupTitle.equals(category, ignoreCase = true) }
        }
        val searched = if (query.isBlank()) {
            baseList
        } else {
            baseList.filter {
                it.name.contains(query, ignoreCase = true) ||
                    it.channelNumber.toString() == query.trim() ||
                    it.groupTitle.contains(query, ignoreCase = true)
            }
        }
        when (sort) {
            SortOrder.NUMBER -> searched.sortedBy { it.channelNumber }
            SortOrder.NAME_ASC -> searched.sortedBy { it.name.lowercase() }
        }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var lastOkChannelId: Long = -1L
    private var lastOkTimestamp: Long = 0L
    private var reconnectJob: Job? = null
    private var osdAutoHideJob: Job? = null

    val exoPlayer: ExoPlayer = buildExoPlayer(application)

    init {
        viewModelScope.launch {
            val prefs = settingsStore.settingsFlow.first()
            if (prefs.autoLoadLastPlaylist && prefs.autoPlayLastChannel && prefs.lastChannelId > 0) {
                val savedChannel = repo.getChannelById(prefs.lastChannelId)
                if (savedChannel != null) {
                    playChannel(savedChannel, recordHistory = false)
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(application: Application): ExoPlayer {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("NurfaIptvPlayer/1.0 (Linux; Android)")
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
            .setAllowCrossProtocolRedirects(true)

        val dataSourceFactory = DefaultDataSource.Factory(application, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)
        val trackSelector = DefaultTrackSelector(application)
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(5_000, 30_000, 1_500, 3_000)
            .build()

        return ExoPlayer.Builder(application)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(trackSelector)
            .setLoadControl(loadControl)
            .build()
            .apply {
                playWhenReady = true
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        when (playbackState) {
                            Player.STATE_BUFFERING -> {
                                _playerState.update { it.copy(isBuffering = true, errorMessage = null) }
                            }
                            Player.STATE_READY -> {
                                reconnectJob?.cancel()
                                _playerState.update {
                                    it.copy(
                                        isBuffering = false,
                                        isPlaying = isPlaying,
                                        errorMessage = null
                                    )
                                }
                            }
                            Player.STATE_ENDED -> {
                                scheduleAutoReconnect()
                            }
                            Player.STATE_IDLE -> {
                                _playerState.update { it.copy(isBuffering = false) }
                            }
                        }
                    }

                    override fun onIsPlayingChanged(isPlaying: Boolean) {
                        _playerState.update { it.copy(isPlaying = isPlaying) }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _playerState.update {
                                it.copy(videoResolution = "${videoSize.width}x${videoSize.height}")
                            }
                        }
                    }

                    override fun onTracksChanged(tracks: Tracks) {
                        extractTracks(tracks)
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        _playerState.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = "Stream terputus (${error.errorCodeName}). Mencoba menyambung ulang..."
                            )
                        }
                        scheduleAutoReconnect()
                    }
                })
            }
    }

    private fun extractTracks(tracks: Tracks) {
        val audioList = mutableListOf<TrackOption>()
        val subList = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIndex, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (tIndex in 0 until group.length) {
                    val fmt = group.getTrackFormat(tIndex)
                    val label = fmt.label ?: fmt.language?.uppercase() ?: "Audio ${audioList.size + 1}"
                    audioList.add(TrackOption(gIndex, tIndex, label, group.isTrackSelected(tIndex)))
                }
            } else if (group.type == C.TRACK_TYPE_TEXT) {
                for (tIndex in 0 until group.length) {
                    val fmt = group.getTrackFormat(tIndex)
                    val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${subList.size + 1}"
                    subList.add(TrackOption(gIndex, tIndex, label, group.isTrackSelected(tIndex)))
                }
            }
        }
        _playerState.update { it.copy(audioTracks = audioList, subtitleTracks = subList) }
    }

    private fun scheduleAutoReconnect() {
        val ch = _playerState.value.currentChannel ?: return
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            delay(3000L)
            playChannel(ch, recordHistory = false)
        }
    }

    fun onChannelOkAction(channel: ChannelEntity) {
        val now = SystemClock.elapsedRealtime()
        val isSamePlaying = _playerState.value.currentChannel?.id == channel.id
        val isDoubleClick = isSamePlaying && lastOkChannelId == channel.id && (now - lastOkTimestamp) <= 450L

        lastOkChannelId = channel.id
        lastOkTimestamp = now

        if (isDoubleClick) {
            enterFullscreen()
        } else {
            playChannel(channel, recordHistory = true)
        }
    }

    fun playChannel(channel: ChannelEntity, recordHistory: Boolean = true) {
        reconnectJob?.cancel()
        _playerState.update {
            it.copy(
                currentChannel = channel,
                isBuffering = true,
                errorMessage = null,
                videoResolution = "",
                epgNow = null,
                epgNext = null
            )
        }

        val mediaItem = MediaItem.Builder()
            .setUri(channel.streamUrl)
            .build()

        exoPlayer.setMediaItem(mediaItem)
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true

        if (recordHistory) {
            viewModelScope.launch {
                repo.markChannelWatched(channel.id)
            }
        }

        viewModelScope.launch {
            val (nowProg, nextProg) = repo.getEpgForChannel(channel.tvgId)
            _playerState.update { it.copy(epgNow = nowProg, epgNext = nextProg) }
        }
    }

    fun retryCurrentStream() {
        _playerState.value.currentChannel?.let { playChannel(it, recordHistory = false) }
    }

    fun togglePlayPause() {
        if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        revealOsdTemporarily()
    }

    fun toggleMute() {
        val nextMute = !_playerState.value.isMuted
        exoPlayer.volume = if (nextMute) 0f else 1f
        _playerState.update { it.copy(isMuted = nextMute) }
        revealOsdTemporarily()
    }

    fun cycleAspectMode() {
        val modes = AspectMode.entries
        val next = modes[(settings.value.aspectMode.ordinal + 1) % modes.size]
        viewModelScope.launch { settingsStore.setAspectMode(next) }
        revealOsdTemporarily()
    }

    fun enterFullscreen() {
        _isFullscreen.value = true
        _isChannelPanelVisible.value = false
        _showPlayerOsd.value = false
    }

    fun exitFullscreen() {
        _isFullscreen.value = false
        _isChannelPanelVisible.value = true
        _showPlayerOsd.value = false
    }

    fun toggleFullscreen() {
        if (_isFullscreen.value) exitFullscreen() else enterFullscreen()
    }

    fun showChannelPanelInFullscreen() {
        _isChannelPanelVisible.value = true
    }

    fun focusVideoPlayer() {
        if (_isFullscreen.value) {
            _isChannelPanelVisible.value = false
        }
        revealOsdTemporarily()
    }

    fun revealOsdTemporarily() {
        _showPlayerOsd.value = true
        osdAutoHideJob?.cancel()
        osdAutoHideJob = viewModelScope.launch {
            delay(5000L)
            _showPlayerOsd.value = false
        }
    }

    fun playNextChannel() {
        val list = filteredChannels.value
        val cur = _playerState.value.currentChannel ?: return
        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx >= 0 && list.isNotEmpty()) {
            val next = list[(idx + 1) % list.size]
            playChannel(next)
            revealOsdTemporarily()
        }
    }

    fun playPreviousChannel() {
        val list = filteredChannels.value
        val cur = _playerState.value.currentChannel ?: return
        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx >= 0 && list.isNotEmpty()) {
            val prev = list[(idx - 1 + list.size) % list.size]
            playChannel(prev)
            revealOsdTemporarily()
        }
    }

    fun selectSection(section: AppSection) {
        _currentSection.value = section
        if (section != AppSection.LIVE_TV && _isFullscreen.value) {
            exitFullscreen()
        }
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(q: String) {
        _searchQuery.value = q
    }

    fun toggleSortOrder() {
        _sortOrder.value = if (_sortOrder.value == SortOrder.NUMBER) SortOrder.NAME_ASC else SortOrder.NUMBER
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            repo.toggleFavorite(channel)
            if (_playerState.value.currentChannel?.id == channel.id) {
                _playerState.update {
                    it.copy(currentChannel = channel.copy(isFavorite = !channel.isFavorite))
                }
            }
        }
    }

    fun addRemotePlaylist(name: String, url: String, epgUrl: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.addRemotePlaylist(name, url, epgUrl, setActive = true)
            _isBusy.value = false
            res.onSuccess {
                _selectedCategory.value = "ALL"
                _statusBanner.value = "Playlist '${it.name}' berhasil dimuat (${it.channelCount} channel)"
                _currentSection.value = AppSection.LIVE_TV
            }.onFailure {
                _statusBanner.value = "Gagal memuat playlist: ${it.message}"
            }
        }
    }

    fun importLocalPlaylist(name: String, uri: Uri) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.importLocalPlaylist(name, uri, setActive = true)
            _isBusy.value = false
            res.onSuccess {
                _selectedCategory.value = "ALL"
                _statusBanner.value = "File '${it.name}' berhasil diimpor (${it.channelCount} channel)"
                _currentSection.value = AppSection.LIVE_TV
            }.onFailure {
                _statusBanner.value = "Gagal impor file: ${it.message}"
            }
        }
    }

    fun refreshPlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.refreshPlaylist(playlist)
            _isBusy.value = false
            res.onSuccess { count ->
                _statusBanner.value = "Playlist '${playlist.name}' diperbarui ($count channel)"
            }.onFailure {
                _statusBanner.value = "Gagal refresh: ${it.message}"
            }
        }
    }

    fun editPlaylist(playlist: PlaylistEntity, name: String, url: String, epgUrl: String) {
        viewModelScope.launch {
            repo.updatePlaylistMeta(playlist, name, url, epgUrl)
            _statusBanner.value = "Playlist diperbarui"
        }
    }

    fun activatePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.setActivePlaylist(playlist.id)
            _selectedCategory.value = "ALL"
            _statusBanner.value = "Playlist aktif: ${playlist.name}"
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.deletePlaylist(playlist)
            _statusBanner.value = "Playlist '${playlist.name}' dihapus"
        }
    }

    fun syncGlobalEpg(url: String) {
        viewModelScope.launch {
            settingsStore.setGlobalEpgUrl(url)
            if (url.isNotBlank()) {
                _isBusy.value = true
                val res = repo.syncEpg(url)
                _isBusy.value = false
                res.onSuccess {
                    _statusBanner.value = "EPG XMLTV tersinkronisasi ($it jadwal acara)"
                }.onFailure {
                    _statusBanner.value = "Gagal memuat EPG: ${it.message}"
                }
            }
        }
    }

    fun setAccentTheme(theme: AccentTheme) {
        viewModelScope.launch { settingsStore.setAccentTheme(theme) }
    }

    fun setAutoLoadPlaylist(v: Boolean) {
        viewModelScope.launch { settingsStore.setAutoLoadPlaylist(v) }
    }

    fun setAutoPlayChannel(v: Boolean) {
        viewModelScope.launch { settingsStore.setAutoPlayChannel(v) }
    }

    fun setBufferSeconds(sec: Int) {
        viewModelScope.launch { settingsStore.setBufferSeconds(sec) }
    }

    fun setPreferSubtitles(v: Boolean) {
        viewModelScope.launch { settingsStore.setPreferSubtitles(v) }
    }

    fun setPreferredAudioLang(lang: String) {
        viewModelScope.launch { settingsStore.setPreferredAudioLang(lang) }
    }

    fun clearCache() {
        repo.clearImageCache()
        _statusBanner.value = "Cache logo & gambar berhasil dibersihkan"
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }

    override fun onCleared() {
        super.onCleared()
        exoPlayer.release()
    }
}
