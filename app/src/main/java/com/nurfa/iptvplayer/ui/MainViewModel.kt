package com.nurfa.iptvplayer.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import android.util.Log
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
import com.nurfa.iptvplayer.data.model.MixCategoryEntity
import com.nurfa.iptvplayer.data.model.MixItemEntity
import com.nurfa.iptvplayer.data.model.PlaylistEntity
import com.nurfa.iptvplayer.data.remote.GithubInput
import com.nurfa.iptvplayer.data.remote.GithubPlaylistFile
import com.nurfa.iptvplayer.data.remote.GithubRepoInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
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

/** Status dialog "Download dari GitHub". */
data class GithubBrowserState(
    val isOpen: Boolean = false,
    val query: String = "",
    val isLoading: Boolean = false,
    val isDownloading: Boolean = false,
    val error: String? = null,
    val repos: List<GithubRepoInfo> = emptyList(),
    val selectedRepo: String? = null,
    val files: List<GithubPlaylistFile> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val cameFromRepoList: Boolean = false
)

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as NurfaIptvApp
    private val repo = app.repository
    val settingsStore = app.settings

    val settings: StateFlow<UserSettings> = settingsStore.settingsFlow
        .catch { emit(UserSettings()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val playlists: StateFlow<List<PlaylistEntity>> = repo.observePlaylists()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activePlaylist: StateFlow<PlaylistEntity?> = repo.observeActivePlaylist()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    private val _isAllPlaylistsMode = MutableStateFlow(false)
    val isAllPlaylistsMode: StateFlow<Boolean> = _isAllPlaylistsMode.asStateFlow()

    val playlistNameMap: StateFlow<Map<Long, String>> = playlists
        .combine(_isAllPlaylistsMode) { list, _ ->
            list.associate { it.id to it.name }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyMap())

    private val allChannels: StateFlow<List<ChannelEntity>> = combine(
        activePlaylist,
        _isAllPlaylistsMode
    ) { pl, allMode -> pl to allMode }
        .flatMapLatest { (pl, allMode) ->
            when {
                allMode -> repo.observeAllChannelsAcrossPlaylists()
                pl == null -> flowOf(emptyList())
                else -> repo.observeChannels(pl.id)
            }
        }
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val favoriteChannels: StateFlow<List<ChannelEntity>> = repo.observeAllFavoritesAcrossPlaylists()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mixCategories: StateFlow<List<MixCategoryEntity>> = repo.observeMixCategories()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val mixItems: StateFlow<List<MixItemEntity>> = repo.observeMixItems()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** 0 = kategori bawaan "ALL" di dalam MY MIX. */
    private val _selectedMixCategoryId = MutableStateFlow(0L)
    val selectedMixCategoryId: StateFlow<Long> = _selectedMixCategoryId.asStateFlow()

    private val _mixPickerChannel = MutableStateFlow<ChannelEntity?>(null)
    val mixPickerChannel: StateFlow<ChannelEntity?> = _mixPickerChannel.asStateFlow()

    private val _showMixManager = MutableStateFlow(false)
    val showMixManager: StateFlow<Boolean> = _showMixManager.asStateFlow()

    private val _github = MutableStateFlow(GithubBrowserState())
    val githubState: StateFlow<GithubBrowserState> = _github.asStateFlow()

    val recentlyWatched: StateFlow<List<ChannelEntity>> = activePlaylist
        .flatMapLatest { pl ->
            if (pl == null) flowOf(emptyList()) else repo.observeRecentlyWatched(pl.id)
        }
        .catch { emit(emptyList()) }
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
    private var bannerJob: Job? = null

    private fun showTransientBanner(message: String?) {
        _statusBanner.value = message
        bannerJob?.cancel()
        if (message != null) {
            bannerJob = viewModelScope.launch {
                delay(2500L)
                _statusBanner.value = null
            }
        }
    }

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _playerState = MutableStateFlow(PlayerUiState())
    val playerState: StateFlow<PlayerUiState> = _playerState.asStateFlow()

    val categories: StateFlow<List<String>> = allChannels
        .combine(favoriteChannels) { channels, _ ->
            val dynamic = channels.map { it.groupTitle }.distinct().sorted()
            listOf("ALL", "MY MIX", "RECENT") + dynamic
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, listOf("ALL", "MY MIX", "RECENT"))

    val filteredChannels: StateFlow<List<ChannelEntity>> = combine(
        allChannels,
        favoriteChannels,
        recentlyWatched,
        _selectedCategory,
        _searchQuery,
        _sortOrder,
        _selectedMixCategoryId,
        mixItems
    ) { args ->
        @Suppress("UNCHECKED_CAST")
        val channels = args[0] as List<ChannelEntity>
        @Suppress("UNCHECKED_CAST")
        val globalFavs = args[1] as List<ChannelEntity>
        @Suppress("UNCHECKED_CAST")
        val recent = args[2] as List<ChannelEntity>
        val category = args[3] as String
        val query = args[4] as String
        val sort = args[5] as SortOrder
        val mixCategoryId = args[6] as Long
        @Suppress("UNCHECKED_CAST")
        val mixItemList = args[7] as List<MixItemEntity>

        val baseList = when (category) {
            "ALL" -> channels
            "MY MIX", "FAVORITES" -> if (mixCategoryId == 0L) {
                globalFavs
            } else {
                val urlsInCategory = mixItemList
                    .filter { it.categoryId == mixCategoryId }
                    .map { it.streamUrl }
                    .toHashSet()
                globalFavs.filter { it.streamUrl in urlsInCategory }
            }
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
    }
        // Filter + urut ribuan channel dikerjakan di thread latar agar remote tidak terasa macet/hang.
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private var lastOkChannelId: Long = -1L
    private var lastOkTimestamp: Long = 0L
    private var playDebounceJob: Job? = null
    private var reconnectJob: Job? = null
    private var osdAutoHideJob: Job? = null
    private var watchRecordJob: Job? = null
    private var reconnectAttempt: Int = 0

    val exoPlayer: ExoPlayer = buildExoPlayer(application)

    init {
        viewModelScope.launch {
            runCatching {
                val prefs = settingsStore.settingsFlow.first()
                if (prefs.autoLoadLastPlaylist && prefs.autoPlayLastChannel && prefs.lastChannelId > 0) {
                    val savedChannel = repo.getChannelById(prefs.lastChannelId)
                    if (savedChannel != null) {
                        playChannel(savedChannel, recordHistory = false, immediate = true)
                    }
                }
            }
        }
    }

    @OptIn(UnstableApi::class)
    private fun buildExoPlayer(application: Application): ExoPlayer {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setUserAgent("NurfaIptvPlayer/1.0 (Linux; Android)")
            .setConnectTimeoutMs(12_000)
            .setReadTimeoutMs(15_000)
            .setAllowCrossProtocolRedirects(true)

        val dataSourceFactory = DefaultDataSource.Factory(application, httpFactory)
        val mediaSourceFactory = DefaultMediaSourceFactory(dataSourceFactory)

        // Cap video resolution to 1080p so 4K/8K streams don't crash ZTE B866F hardware decoder
        val trackSelector = DefaultTrackSelector(application).apply {
            parameters = buildUponParameters()
                .setMaxVideoSize(1920, 1080)
                .setForceLowestBitrate(false)
                .build()
        }

        // Conservative memory-safe buffer for 1GB-2GB RAM STB B866F
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(2_000, 12_000, 600, 1_200)
            .setTargetBufferBytes(12 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(true)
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
                                reconnectAttempt = 0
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
                        runCatching { extractTracks(tracks) }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        Log.w("NurfaPlayer", "Playback error: ${error.errorCodeName}", error)
                        // Release stuck decoder buffers cleanly before retry
                        runCatching { exoPlayer.stop() }
                        val canRetry = reconnectAttempt < 3
                        _playerState.update {
                            it.copy(
                                isBuffering = false,
                                isPlaying = false,
                                errorMessage = if (canRetry)
                                    "Stream terputus (${error.errorCodeName}). Menyambung ulang (${reconnectAttempt + 1}/3)..."
                                else
                                    "Stream offline / tidak dapat diputar (${error.errorCodeName}). Tekan Retry."
                            )
                        }
                        if (canRetry) {
                            scheduleAutoReconnect()
                        }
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
        if (reconnectAttempt >= 3) return
        reconnectJob?.cancel()
        reconnectJob = viewModelScope.launch {
            reconnectAttempt++
            delay(2500L * reconnectAttempt)
            playChannel(ch, recordHistory = false, immediate = true)
        }
    }

    fun onChannelOkAction(channel: ChannelEntity) {
        val now = SystemClock.elapsedRealtime()
        val isAlreadyPlaying = _playerState.value.currentChannel?.id == channel.id

        lastOkChannelId = channel.id
        lastOkTimestamp = now

        if (isAlreadyPlaying) {
            enterFullscreen()
        } else {
            reconnectAttempt = 0
            playChannel(channel, recordHistory = true, immediate = false)
        }
    }

    fun playChannel(channel: ChannelEntity, recordHistory: Boolean = true, immediate: Boolean = false) {
        reconnectJob?.cancel()
        watchRecordJob?.cancel()
        playDebounceJob?.cancel()

        val cleanUrl = channel.streamUrl.trim()
        if (cleanUrl.isEmpty()) {
            _playerState.update {
                it.copy(
                    currentChannel = channel,
                    isBuffering = false,
                    errorMessage = "URL stream channel ini kosong"
                )
            }
            return
        }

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

        // Debounce MediaCodec reset by 180ms when zapping rapidly so hardware decoder on B866F never locks up
        playDebounceJob = viewModelScope.launch {
            if (!immediate) {
                delay(180L)
            }
            runCatching {
                exoPlayer.stop()
                exoPlayer.clearMediaItems()
                val mediaItem = MediaItem.Builder()
                    .setUri(cleanUrl)
                    .build()
                exoPlayer.setMediaItem(mediaItem)
                exoPlayer.prepare()
                exoPlayer.playWhenReady = true
            }.onFailure { err ->
                Log.e("NurfaPlayer", "Failed to prepare stream", err)
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Gagal membuka stream: ${err.message ?: "Format tidak didukung"}"
                    )
                }
            }
        }

        watchRecordJob = viewModelScope.launch {
            delay(1200L)
            if (recordHistory) {
                runCatching { repo.markChannelWatched(channel.id) }
            }
            if (channel.tvgId.isNotBlank()) {
                runCatching {
                    val (nowProg, nextProg) = repo.getEpgForChannel(channel.tvgId)
                    _playerState.update { it.copy(epgNow = nowProg, epgNext = nextProg) }
                }
            }
        }
    }

    fun retryCurrentStream() {
        reconnectAttempt = 0
        _playerState.value.currentChannel?.let { playChannel(it, recordHistory = false, immediate = true) }
    }

    fun togglePlayPause() {
        runCatching {
            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
        }
        revealOsdTemporarily()
    }

    fun toggleMute() {
        val nextMute = !_playerState.value.isMuted
        runCatching { exoPlayer.volume = if (nextMute) 0f else 1f }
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
            reconnectAttempt = 0
            playChannel(next, immediate = false)
            revealOsdTemporarily()
        }
    }

    fun playPreviousChannel() {
        val list = filteredChannels.value
        val cur = _playerState.value.currentChannel ?: return
        val idx = list.indexOfFirst { it.id == cur.id }
        if (idx >= 0 && list.isNotEmpty()) {
            val prev = list[(idx - 1 + list.size) % list.size]
            reconnectAttempt = 0
            playChannel(prev, immediate = false)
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

    fun toggleAllPlaylistsMode() {
        val next = !_isAllPlaylistsMode.value
        _isAllPlaylistsMode.value = next
        if (_selectedCategory.value != "MY MIX") {
            _selectedCategory.value = "ALL"
        }
        showTransientBanner(
            if (next) "Mode Gabungan: Menampilkan semua playlist"
            else "Mode Playlist Aktif: ${activePlaylist.value?.name ?: ""}"
        )
    }

    fun toggleFavorite(channel: ChannelEntity) {
        viewModelScope.launch {
            val newState = !channel.isFavorite
            runCatching { repo.toggleFavorite(channel) }
            if (_playerState.value.currentChannel?.id == channel.id) {
                _playerState.update {
                    it.copy(currentChannel = channel.copy(isFavorite = newState))
                }
            }
            showTransientBanner(
                if (newState) "♥ '${channel.name}' masuk ke MY MIX"
                else "♡ '${channel.name}' dihapus dari MY MIX"
            )
        }
    }

    // ------------------------------------------------------------ MY MIX kategori

    fun selectMixCategory(id: Long) {
        _selectedMixCategoryId.value = id
    }

    fun openMixPicker(channel: ChannelEntity) {
        _mixPickerChannel.value = channel
    }

    fun closeMixPicker() {
        _mixPickerChannel.value = null
    }

    fun openMixManager() {
        _showMixManager.value = true
    }

    fun closeMixManager() {
        _showMixManager.value = false
    }

    /** Menjaga ikon ♥ di OSD pemutar tetap sinkron bila channel yang sedang diputar diubah. */
    private fun syncCurrentChannelFavorite(channel: ChannelEntity, isFavorite: Boolean) {
        if (_playerState.value.currentChannel?.id == channel.id) {
            _playerState.update {
                it.copy(currentChannel = channel.copy(isFavorite = isFavorite))
            }
        }
    }

    /** onDone(null) = sukses, onDone("pesan") = gagal. */
    fun createMixCategory(name: String, addChannel: ChannelEntity? = null, onDone: (String?) -> Unit = {}) {
        viewModelScope.launch {
            repo.createMixCategory(name).onSuccess { newId ->
                if (addChannel != null) {
                    repo.setChannelInMixCategory(addChannel, newId, add = true)
                    syncCurrentChannelFavorite(addChannel, true)
                }
                onDone(null)
            }.onFailure {
                onDone(it.message ?: "Gagal membuat kategori")
            }
        }
    }

    fun renameMixCategory(id: Long, name: String, onDone: (String?) -> Unit = {}) {
        viewModelScope.launch {
            repo.renameMixCategory(id, name)
                .onSuccess { onDone(null) }
                .onFailure { onDone(it.message ?: "Gagal mengganti nama") }
        }
    }

    fun deleteMixCategory(id: Long) {
        viewModelScope.launch {
            repo.deleteMixCategory(id)
            if (_selectedMixCategoryId.value == id) {
                _selectedMixCategoryId.value = 0L
            }
        }
    }

    fun setChannelInMixCategory(channel: ChannelEntity, categoryId: Long, add: Boolean) {
        viewModelScope.launch {
            repo.setChannelInMixCategory(channel, categoryId, add)
            if (add) syncCurrentChannelFavorite(channel, true)
        }
    }

    // ------------------------------------------------------------ GitHub downloader

    fun openGithubBrowser() {
        _github.value = GithubBrowserState(isOpen = true, query = settings.value.githubSource)
    }

    fun closeGithubBrowser() {
        _github.value = GithubBrowserState()
    }

    fun updateGithubQuery(query: String) {
        _github.update { it.copy(query = query, error = null) }
    }

    fun githubSearch() {
        val rawQuery = _github.value.query
        val target = GithubInput.parse(rawQuery)
        if (target == null) {
            _github.update {
                it.copy(error = "Isi dengan username (mis. nurfa) atau user/repository (mis. nurfa/iptv)")
            }
            return
        }
        viewModelScope.launch {
            settingsStore.setGithubSource(rawQuery.trim())
            _github.update {
                it.copy(
                    isLoading = true,
                    error = null,
                    repos = emptyList(),
                    files = emptyList(),
                    selectedRepo = null,
                    selectedPaths = emptySet()
                )
            }
            if (target.repo == null) {
                repo.githubListRepos(target.owner).onSuccess { list ->
                    _github.update {
                        it.copy(
                            isLoading = false,
                            repos = list,
                            cameFromRepoList = true,
                            error = if (list.isEmpty()) "User ini belum punya repository publik" else null
                        )
                    }
                }.onFailure { e ->
                    _github.update { it.copy(isLoading = false, error = e.message) }
                }
            } else {
                loadGithubFiles(target.owner, target.repo, target.branch, cameFromList = false)
            }
        }
    }

    fun githubPickRepo(info: GithubRepoInfo) {
        val parts = info.fullName.split("/", limit = 2)
        if (parts.size < 2) return
        viewModelScope.launch {
            loadGithubFiles(parts[0], parts[1], info.defaultBranch, cameFromList = true)
        }
    }

    private suspend fun loadGithubFiles(owner: String, name: String, branch: String?, cameFromList: Boolean) {
        _github.update { it.copy(isLoading = true, error = null) }
        repo.githubFindPlaylists(owner, name, branch).onSuccess { files ->
            _github.update {
                it.copy(
                    isLoading = false,
                    selectedRepo = "$owner/$name",
                    files = files,
                    selectedPaths = if (files.size == 1) setOf(files[0].path) else emptySet(),
                    cameFromRepoList = cameFromList,
                    error = if (files.isEmpty()) "Tidak ada file .m3u / .m3u8 di repository ini" else null
                )
            }
        }.onFailure { e ->
            _github.update { it.copy(isLoading = false, error = e.message) }
        }
    }

    fun githubBackToRepoList() {
        _github.update {
            it.copy(selectedRepo = null, files = emptyList(), selectedPaths = emptySet(), error = null)
        }
    }

    fun githubToggleFile(path: String) {
        _github.update {
            val next = if (path in it.selectedPaths) it.selectedPaths - path else it.selectedPaths + path
            it.copy(selectedPaths = next)
        }
    }

    fun githubToggleSelectAll() {
        _github.update {
            val all = it.files.map { f -> f.path }.toSet()
            it.copy(selectedPaths = if (it.selectedPaths.size == all.size) emptySet() else all)
        }
    }

    fun githubDownloadSelected() {
        val st = _github.value
        val chosen = st.files.filter { it.path in st.selectedPaths }
        if (chosen.isEmpty() || st.isDownloading) return

        viewModelScope.launch {
            _github.update { it.copy(isDownloading = true, error = null) }
            var okCount = 0
            var failCount = 0
            var lastError: String? = null

            chosen.forEachIndexed { index, file ->
                val isLast = index == chosen.lastIndex
                val existing = playlists.value.firstOrNull { !it.isLocalFile && it.sourceUrl == file.rawUrl }
                val result: Result<Any> = if (existing != null) {
                    // Sudah pernah di-download: cukup perbarui isinya, tidak membuat duplikat.
                    repo.refreshPlaylist(existing).also {
                        if (isLast && it.isSuccess) repo.setActivePlaylist(existing.id)
                    }
                } else {
                    repo.addRemotePlaylist(file.displayName, file.rawUrl, "", setActive = isLast)
                }
                result.onSuccess { okCount++ }
                    .onFailure {
                        failCount++
                        lastError = it.message
                    }
            }

            if (failCount == 0) {
                _github.value = GithubBrowserState()
                _selectedCategory.value = "ALL"
                _currentSection.value = AppSection.LIVE_TV
                showTransientBanner("$okCount playlist berhasil di-download dari GitHub")
            } else {
                _github.update {
                    it.copy(
                        isDownloading = false,
                        error = "$okCount berhasil, $failCount gagal: ${lastError ?: "tidak diketahui"}"
                    )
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
                showTransientBanner("Playlist '${it.name}' berhasil dimuat (${it.channelCount} channel)")
                _currentSection.value = AppSection.LIVE_TV
            }.onFailure {
                showTransientBanner("Gagal memuat playlist: ${it.message}")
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
                showTransientBanner("File '${it.name}' berhasil diimpor (${it.channelCount} channel)")
                _currentSection.value = AppSection.LIVE_TV
            }.onFailure {
                showTransientBanner("Gagal impor file: ${it.message}")
            }
        }
    }

    fun refreshPlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.refreshPlaylist(playlist)
            _isBusy.value = false
            res.onSuccess { count ->
                showTransientBanner("Playlist '${playlist.name}' diperbarui ($count channel)")
            }.onFailure {
                showTransientBanner("Gagal refresh: ${it.message}")
            }
        }
    }

    fun editPlaylist(playlist: PlaylistEntity, name: String, url: String, epgUrl: String) {
        viewModelScope.launch {
            repo.updatePlaylistMeta(playlist, name, url, epgUrl)
            showTransientBanner("Playlist diperbarui")
        }
    }

    fun activatePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.setActivePlaylist(playlist.id)
            _selectedCategory.value = "ALL"
            showTransientBanner("Playlist aktif: ${playlist.name}")
        }
    }

    fun deletePlaylist(playlist: PlaylistEntity) {
        viewModelScope.launch {
            repo.deletePlaylist(playlist)
            showTransientBanner("Playlist '${playlist.name}' dihapus")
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
                    showTransientBanner("EPG XMLTV tersinkronisasi ($it jadwal acara)")
                }.onFailure {
                    showTransientBanner("Gagal memuat EPG: ${it.message}")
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
        showTransientBanner("Cache logo & gambar berhasil dibersihkan")
    }

    fun dismissBanner() {
        showTransientBanner(null)
    }

    override fun onCleared() {
        super.onCleared()
        playDebounceJob?.cancel()
        reconnectJob?.cancel()
        watchRecordJob?.cancel()
        runCatching { exoPlayer.release() }
    }
}
